package reading.runyan.data.compaction;

import androidx.annotation.NonNull;

import java.util.List;

import reading.runyan.data.llm.LlmConversation;
import reading.runyan.domain.model.Message;

/**
 * Crude token estimator: chars / 4. Off by ~50% for CJK but cheap and good
 * enough to drive a 70% threshold check. Replace with a proper tokenizer
 * (tiktoken-java) if accuracy becomes important.
 */
public final class TokenEstimator {

    private TokenEstimator() {}

    public static int estimate(@NonNull String s) {
        if (s.isEmpty()) return 0;
        return Math.max(1, s.length() / 4);
    }

    public static int estimateConversation(@NonNull LlmConversation conv) {
        int total = 0;
        for (LlmConversation.TurnMessage m : conv.messages) {
            total += estimate(m.role) + estimate(m.content);
            total += 4; // role/content JSON envelope overhead
        }
        return total;
    }

    /**
     * Estimate tokens for a list of stored messages. Compaction summaries are
     * counted by their summary text, not the original quote/question/answer.
     */
    public static int estimateMessages(@NonNull List<Message> messages) {
        int total = 0;
        for (Message m : messages) {
            if (m.isCompaction) {
                if (m.compactionSummary != null) total += estimate(m.compactionSummary);
                continue;
            }
            if (m.role == Message.MessageRole.USER) {
                if (m.quoteText != null) total += estimate(m.quoteText);
                if (m.userQuestion != null) total += estimate(m.userQuestion);
            } else {
                if (m.answerMarkdown != null) total += estimate(m.answerMarkdown);
            }
            total += 4;
        }
        return total;
    }
}
