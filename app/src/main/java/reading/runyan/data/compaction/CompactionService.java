package reading.runyan.data.compaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import reading.runyan.data.llm.LlmClient;
import reading.runyan.data.llm.LlmConversation;
import reading.runyan.data.llm.LlmStreamCallback;
import reading.runyan.data.provider.ProviderConfigStore;
import reading.runyan.data.repo.MessageRepository;
import reading.runyan.domain.model.Message;
import reading.runyan.domain.model.ModelConfig;
import reading.runyan.domain.model.ProviderId;

/**
 * Auto-compaction inspired by opencode's compaction.ts, simplified for the
 * reading use case (no tool calls, no agent, no fork).
 *
 * Trigger: estimated tokens of full session history > 70% of model context window.
 * Strategy:
 *   1. Find the latest compaction summary (if any).
 *   2. Take all messages after that summary as 'tail candidates'.
 *   3. Keep the most recent {@link #TAIL_TURNS} user turns as 'tail' (sent verbatim).
 *   4. Older messages -> 'head', summarized via the model into structured Markdown.
 *   5. Persist a new compaction summary message.
 *
 * The summarization itself is a synchronous call (CountDownLatch) since the
 * caller is already on a worker thread and we need to block until the summary
 * is complete before sending the user's actual question.
 */
public final class CompactionService {

    /** Compact when token estimate > this fraction of context window. */
    public static final double THRESHOLD_RATIO = 0.70;

    /** Most recent N user turns are kept verbatim, not compacted. */
    public static final int TAIL_TURNS = 3;

    /** Hard cap on time spent waiting for a compaction summary. */
    private static final long COMPACTION_TIMEOUT_SECONDS = 60;

    private static final String SUMMARY_PROMPT_TEMPLATE =
            "Output exactly the Markdown structure shown inside <template> and keep the\n"
          + "section order unchanged. Do not include the <template> tags in your response.\n\n"
          + "<template>\n"
          + "## Goal\n"
          + "- [single-sentence task summary]\n\n"
          + "## Progress\n"
          + "### Done\n"
          + "- [completed work or \"(none)\"]\n"
          + "### In Progress\n"
          + "- [current work or \"(none)\"]\n\n"
          + "## Key Points\n"
          + "- [important facts the user mentioned, key terms, definitions, or \"(none)\"]\n\n"
          + "## Critical Context\n"
          + "- [important technical facts, errors, open questions, or \"(none)\"]\n\n"
          + "## Recent Quotes\n"
          + "- [recent passages the user quoted from the book, or \"(none)\"]\n"
          + "</template>\n\n"
          + "Rules:\n"
          + "- Keep every section even when empty.\n"
          + "- Use terse bullets, not prose paragraphs.\n"
          + "- Preserve exact terms, names, and quoted passages.\n"
          + "- Do not mention the summary process or that context was compacted.";

    private final MessageRepository messageRepository;
    private final ProviderConfigStore providerConfigStore;
    private final LlmClient llmClient;

    public CompactionService(@NonNull MessageRepository messageRepository,
                             @NonNull ProviderConfigStore providerConfigStore,
                             @NonNull LlmClient llmClient) {
        this.messageRepository = messageRepository;
        this.providerConfigStore = providerConfigStore;
        this.llmClient = llmClient;
    }

    /**
     * Decide whether the session needs compaction before adding more messages.
     */
    @WorkerThread
    public boolean shouldCompact(@NonNull String sessionId, @NonNull ModelConfig model) {
        List<Message> all = messageRepository.findBySession(sessionId);
        int tokens = TokenEstimator.estimateMessages(all);
        return tokens > (int) (model.contextWindowTokens * THRESHOLD_RATIO);
    }

    /**
     * Run compaction synchronously. Returns true on success.
     */
    @WorkerThread
    public boolean compact(@NonNull String sessionId, @NonNull ModelConfig model) {
        ProviderId provider = model.provider;
        String apiKey = providerConfigStore.getApiKey(provider);
        if (apiKey == null || apiKey.isEmpty()) return false;

        List<Message> all = messageRepository.findBySession(sessionId);
        Split split = splitForCompaction(all);
        if (split.head.isEmpty()) return false;

        // Build the conversation we send to the summarizer.
        List<LlmConversation.TurnMessage> turns = new ArrayList<>();
        if (split.previousSummary != null) {
            turns.add(new LlmConversation.TurnMessage(
                    "system",
                    "<previous-summary>\n" + split.previousSummary + "\n</previous-summary>"));
        }
        for (Message m : split.head) {
            String role = m.role == Message.MessageRole.USER ? "user" : "assistant";
            String content = renderMessageForSummary(m);
            if (content != null && !content.isEmpty()) {
                turns.add(new LlmConversation.TurnMessage(role, content));
            }
        }
        turns.add(new LlmConversation.TurnMessage("user", SUMMARY_PROMPT_TEMPLATE));

        LlmConversation conv = new LlmConversation(model.id, turns, null);

        final StringBuilder summary = new StringBuilder();
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<Throwable> errorRef = new AtomicReference<>();

        llmClient.stream(provider, provider.defaultBaseUrl, apiKey, conv,
                new LlmStreamCallback() {
                    @Override
                    public void onDelta(@NonNull String delta) {
                        summary.append(delta);
                    }

                    @Override
                    public void onFinish() {
                        latch.countDown();
                    }

                    @Override
                    public void onError(@NonNull Throwable t) {
                        errorRef.set(t);
                        latch.countDown();
                    }
                });

        try {
            if (!latch.await(COMPACTION_TIMEOUT_SECONDS, TimeUnit.SECONDS)) return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        if (errorRef.get() != null || summary.length() == 0) return false;

        messageRepository.insertCompactionSummary(
                sessionId, summary.toString(), provider.id, model.id);
        return true;
    }

    /**
     * Build the messages to send to the model for the next user turn.
     * Replaces all messages before the latest compaction summary with that summary.
     */
    @WorkerThread
    @NonNull
    public List<LlmConversation.TurnMessage> buildSendMessages(
            @NonNull String sessionId,
            @NonNull String systemPrompt,
            @Nullable String quoteText,
            @NonNull String userQuestion) {

        List<Message> all = messageRepository.findBySession(sessionId);
        List<LlmConversation.TurnMessage> turns = new ArrayList<>();

        turns.add(new LlmConversation.TurnMessage("system", systemPrompt));

        // Find latest compaction summary; everything before+including it is replaced
        // by the summary itself, then we tack on whatever messages came after.
        int lastSummaryIdx = -1;
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).isCompaction) {
                lastSummaryIdx = i;
                break;
            }
        }

        if (lastSummaryIdx >= 0) {
            Message s = all.get(lastSummaryIdx);
            if (s.compactionSummary != null) {
                turns.add(new LlmConversation.TurnMessage(
                        "system",
                        "Earlier conversation summary:\n" + s.compactionSummary));
            }
        }

        int startFrom = lastSummaryIdx + 1;
        for (int i = startFrom; i < all.size(); i++) {
            Message m = all.get(i);
            if (m.isCompaction) continue;
            String content;
            if (m.role == Message.MessageRole.USER) {
                content = renderUserMessage(m.quoteText, m.userQuestion);
            } else {
                content = m.answerMarkdown == null ? "" : m.answerMarkdown;
            }
            if (content.isEmpty()) continue;
            turns.add(new LlmConversation.TurnMessage(
                    m.role == Message.MessageRole.USER ? "user" : "assistant",
                    content));
        }

        // Current user turn.
        turns.add(new LlmConversation.TurnMessage(
                "user",
                renderUserMessage(quoteText, userQuestion)));

        return turns;
    }

    // ---------- internals ----------

    @NonNull
    public static String renderUserMessage(@Nullable String quoteText, @NonNull String userQuestion) {
        if (quoteText == null || quoteText.isEmpty()) return userQuestion;
        return "<quote>\n" + quoteText + "\n</quote>\n\n" + userQuestion;
    }

    @Nullable
    private static String renderMessageForSummary(@NonNull Message m) {
        if (m.role == Message.MessageRole.USER) {
            return renderUserMessage(m.quoteText,
                    m.userQuestion == null ? "" : m.userQuestion);
        }
        return m.answerMarkdown;
    }

    private static final class Split {
        @NonNull final List<Message> head;
        @NonNull final List<Message> tail;
        @Nullable final String previousSummary;

        Split(@NonNull List<Message> head,
              @NonNull List<Message> tail,
              @Nullable String previousSummary) {
            this.head = head;
            this.tail = tail;
            this.previousSummary = previousSummary;
        }
    }

    @NonNull
    private static Split splitForCompaction(@NonNull List<Message> all) {
        // Find the last compaction summary; we only re-summarize messages *after* it
        // (and pass the previous summary as anchor to the model).
        int lastSummaryIdx = -1;
        String previousSummary = null;
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).isCompaction) {
                lastSummaryIdx = i;
                previousSummary = all.get(i).compactionSummary;
                break;
            }
        }
        List<Message> candidates = lastSummaryIdx < 0
                ? new ArrayList<>(all)
                : new ArrayList<>(all.subList(lastSummaryIdx + 1, all.size()));

        // Walk back through user turns; keep TAIL_TURNS most recent as tail.
        int userTurnCount = 0;
        int tailStartIdx = candidates.size();
        for (int i = candidates.size() - 1; i >= 0; i--) {
            if (candidates.get(i).role == Message.MessageRole.USER && !candidates.get(i).isCompaction) {
                userTurnCount++;
                if (userTurnCount > TAIL_TURNS) {
                    tailStartIdx = i + 1; // keep messages from i+1 onwards as tail
                    break;
                }
                tailStartIdx = i;
            }
        }
        if (userTurnCount <= TAIL_TURNS) {
            // Not enough turns to compact; head empty.
            return new Split(Collections.emptyList(), candidates, previousSummary);
        }
        List<Message> head = new ArrayList<>(candidates.subList(0, tailStartIdx));
        List<Message> tail = new ArrayList<>(candidates.subList(tailStartIdx, candidates.size()));
        return new Split(head, tail, previousSummary);
    }
}
