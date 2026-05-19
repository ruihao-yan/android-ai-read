package reading.runyan.feature.reader;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import reading.runyan.App;
import reading.runyan.core.concurrent.AppExecutors;
import reading.runyan.data.provider.ProviderConfigStore;
import reading.runyan.data.repo.BookRepository;
import reading.runyan.data.repo.ChapterRepository;
import reading.runyan.data.repo.MessageRepository;
import reading.runyan.data.repo.SessionRepository;
import reading.runyan.domain.model.Block;
import reading.runyan.domain.model.Book;
import reading.runyan.domain.model.Chapter;
import reading.runyan.domain.model.Message;
import reading.runyan.domain.model.ModelConfig;
import reading.runyan.domain.model.ProviderId;
import reading.runyan.domain.model.Session;
import reading.runyan.feature.chat.ChatStreamService;

public final class ReaderViewModel extends ViewModel {

    private static final String TAG = "ReaderViewModel";

    public static final class ReaderUi {
        @NonNull public final Book book;
        @NonNull public final List<Chapter> chapters;
        @NonNull public final Chapter currentChapter;
        /** Accumulated blocks across all loaded chapters. */
        @NonNull public final List<Block> blocks;
        /** Index of the last loaded chapter in chapters list. */
        public final int loadedChapterIndex;
        public final boolean hasNextChapter;

        public ReaderUi(@NonNull Book book,
                        @NonNull List<Chapter> chapters,
                        @NonNull Chapter currentChapter,
                        @NonNull List<Block> blocks,
                        int loadedChapterIndex) {
            this.book = book;
            this.chapters = chapters;
            this.currentChapter = currentChapter;
            this.blocks = blocks;
            this.loadedChapterIndex = loadedChapterIndex;
            this.hasNextChapter = loadedChapterIndex + 1 < chapters.size();
        }
    }

    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;
    private final AppExecutors executors;
    private final SessionRepository sessionRepository;
    private final MessageRepository messageRepository;
    private final ProviderConfigStore providerConfigStore;

    private final MutableLiveData<ReaderUi> ui = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loadingNext = new MutableLiveData<>(false);

    private final MutableLiveData<Session> currentSession = new MutableLiveData<>();
    private final MutableLiveData<ProviderId> currentProvider = new MutableLiveData<>();
    private final MutableLiveData<ModelConfig> currentModel = new MutableLiveData<>();
    private final MutableLiveData<List<ModelConfig>> currentProviderModels =
            new MutableLiveData<>(Collections.emptyList());
    /** Thinking level may be null when current model has no thinking levels. */
    private final MutableLiveData<String> currentThinking = new MutableLiveData<>();

    private boolean isLoadingNext = false;

    public ReaderViewModel() {
        this.bookRepository = App.get().container().bookRepository();
        this.chapterRepository = App.get().container().chapterRepository();
        this.executors = App.get().container().executors();
        this.sessionRepository = App.get().container().sessionRepository();
        this.messageRepository = App.get().container().messageRepository();
        this.providerConfigStore = App.get().container().providerConfigStore();
    }

    public LiveData<ReaderUi> ui() { return ui; }
    public LiveData<String> error() { return error; }
    public LiveData<Boolean> loadingNext() { return loadingNext; }
    public LiveData<Session> currentSession() { return currentSession; }
    public LiveData<ProviderId> currentProvider() { return currentProvider; }
    public LiveData<ModelConfig> currentModel() { return currentModel; }
    public LiveData<List<ModelConfig>> currentProviderModels() { return currentProviderModels; }
    public LiveData<String> currentThinking() { return currentThinking; }

    public LiveData<List<Message>> observeMessages(@NonNull String sessionId) {
        return messageRepository.observeBySession(sessionId);
    }

    public LiveData<List<reading.runyan.domain.model.Session>> observeSessions(@NonNull String bookId) {
        return sessionRepository.observeByBook(bookId);
    }

    public void load(@NonNull String bookId) {
        executors.io().execute(() -> {
            Book book = bookRepository.findById(bookId);
            if (book == null) {
                executors.main().execute(() -> error.setValue("图书不存在"));
                return;
            }
            List<Chapter> chapters = chapterRepository.chaptersOfBook(bookId);
            if (chapters.isEmpty()) {
                executors.main().execute(() -> error.setValue("无章节数据"));
                return;
            }
            int startIndex = 0;
            if (book.lastChapterId != null) {
                for (int i = 0; i < chapters.size(); i++) {
                    if (chapters.get(i).id.equals(book.lastChapterId)) {
                        startIndex = i;
                        break;
                    }
                }
            }
            Chapter target = chapters.get(startIndex);
            List<Block> blocks = chapterRepository.blocksOf(target);
            if (blocks == null) blocks = Collections.emptyList();
            bookRepository.touchLastReadAt(bookId, System.currentTimeMillis());
            final ReaderUi result = new ReaderUi(book, chapters, target,
                    new ArrayList<>(blocks), startIndex);
            executors.main().execute(() -> ui.setValue(result));
        });
    }

    /** Append next chapter's blocks to the current list. No-op if already loading or no next. */
    public void loadNextChapter() {
        ReaderUi cur = ui.getValue();
        if (cur == null || !cur.hasNextChapter || isLoadingNext) return;
        isLoadingNext = true;
        loadingNext.setValue(true);
        executors.io().execute(() -> {
            int nextIndex = cur.loadedChapterIndex + 1;
            Chapter next = cur.chapters.get(nextIndex);
            List<Block> nextBlocks = chapterRepository.blocksOf(next);
            if (nextBlocks == null) nextBlocks = Collections.emptyList();

            // Append: new blocks get ordinals starting after last existing block.
            // We keep original ordinals per chapter; the adapter uses position index.
            List<Block> combined = new ArrayList<>(cur.blocks);
            combined.addAll(nextBlocks);

            final ReaderUi result = new ReaderUi(
                    cur.book, cur.chapters, next, combined, nextIndex);
            executors.main().execute(() -> {
                isLoadingNext = false;
                loadingNext.setValue(false);
                ui.setValue(result);
            });
        });
    }

    public void switchChapter(@NonNull String chapterId) {
        ReaderUi cur = ui.getValue();
        if (cur == null) return;
        executors.io().execute(() -> {
            int targetIndex = -1;
            for (int i = 0; i < cur.chapters.size(); i++) {
                if (cur.chapters.get(i).id.equals(chapterId)) { targetIndex = i; break; }
            }
            if (targetIndex < 0) return;
            Chapter target = cur.chapters.get(targetIndex);
            List<Block> blocks = chapterRepository.blocksOf(target);
            if (blocks == null) blocks = Collections.emptyList();
            bookRepository.updatePosition(cur.book.id, chapterId, 0, 0);
            Book refreshed = bookRepository.findById(cur.book.id);
            if (refreshed == null) refreshed = cur.book;
            final ReaderUi result = new ReaderUi(
                    refreshed, cur.chapters, target, new ArrayList<>(blocks), targetIndex);
            executors.main().execute(() -> ui.setValue(result));
        });
    }

    public void saveReadingPosition(@NonNull String bookId,
                                    @NonNull String chapterId,
                                    int blockOrdinal,
                                    int offsetPx) {
        executors.single().execute(() ->
                bookRepository.updatePosition(bookId, chapterId, blockOrdinal, offsetPx));
    }

    // ---------- chat ----------

    private static final String SYSTEM_PROMPT =
            "You are a thoughtful reading companion. The user is reading a book and may "
          + "quote a passage (wrapped in <quote>...</quote>) followed by a question. "
          + "Answer in the user's language with concise, accurate explanations. Reference "
          + "the quoted passage when relevant; do not invent content not in the quote.";

    /**
     * Initialize chat state for the book. Pick first configured provider, latest
     * session (or create one), and apply session's last-used model + thinking.
     */
    public void initChat(@NonNull String bookId) {
        executors.io().execute(() -> {
            Book book = bookRepository.findById(bookId);
            List<Session> existing = sessionRepository.findByBook(bookId);

            ProviderId provider = null;
            ModelConfig model = null;
            String thinking = null;
            Session session = existing.isEmpty() ? null : existing.get(0);

            // 1. Try book-level persisted chat state first.
            if (book != null && book.currentProviderId != null) {
                provider = ProviderId.fromId(book.currentProviderId);
            }
            if (book != null && book.currentModelId != null) {
                model = ModelConfig.findById(book.currentModelId);
            }
            if (book != null) thinking = book.currentThinkingLevel;

            // 2. Fallback to session's last-used config.
            if (provider == null && session != null && session.providerId != null) {
                provider = ProviderId.fromId(session.providerId);
            }
            if (model == null && session != null && session.modelId != null) {
                model = ModelConfig.findById(session.modelId);
            }
            if (thinking == null && session != null) thinking = session.thinkingLevel;

            // 3. Fallback to first configured provider.
            if (provider == null) {
                for (ProviderId p : ProviderId.values()) {
                    if (providerConfigStore.isConfigured(p)) { provider = p; break; }
                }
            }
            if (model == null && provider != null) {
                List<ModelConfig> models = ModelConfig.forProvider(provider);
                if (!models.isEmpty()) model = models.get(0);
            }
            if (model != null && thinking == null && !model.thinkingLevels.isEmpty()) {
                thinking = model.thinkingLevels.get(0);
            }

            final Session finalSession = session;
            final ProviderId finalProvider = provider;
            final ModelConfig finalModel = model;
            final String finalThinking = thinking;
            executors.main().execute(() -> {
                currentSession.setValue(finalSession);
                currentProvider.setValue(finalProvider);
                currentModel.setValue(finalModel);
                currentThinking.setValue(finalThinking);
                refreshModelsForProvider(finalProvider);
            });
        });
    }

    /**
     * Send a user message to the current session, creating a session if needed.
     * Returns false if no provider configured.
     */
    public boolean sendMessage(@NonNull Context context,
                               @NonNull String bookId,
                               @Nullable String quoteText,
                               @Nullable String quoteChapterId,
                               @NonNull String userQuestion) {
        ProviderId provider = currentProvider.getValue();
        ModelConfig model = currentModel.getValue();
        if (provider == null || model == null) return false;
        if (!providerConfigStore.isConfigured(provider)) return false;
        final String thinking = currentThinking.getValue();

        executors.io().execute(() -> {
            Session session = currentSession.getValue();
            if (session == null) {
                session = sessionRepository.createSession(
                        bookId, provider.id, model.id, thinking);
                final Session created = session;
                executors.main().execute(() -> currentSession.setValue(created));
            } else if (!provider.id.equals(session.providerId)
                    || !model.id.equals(session.modelId)
                    || !eq(thinking, session.thinkingLevel)) {
                sessionRepository.updateModelState(
                        session.id, provider.id, model.id, thinking);
            }
            // Persist chat state to book so it survives process death.
            bookRepository.updateChatState(bookId, provider.id, model.id, thinking);
            startStreamService(context, session.id, bookId, provider, model, thinking,
                    quoteText, quoteChapterId, userQuestion);
        });
        return true;
    }

    private static boolean eq(@Nullable String a, @Nullable String b) {
        return a == null ? b == null : a.equals(b);
    }

    private void startStreamService(@NonNull Context context,
                                    @NonNull String sessionId,
                                    @NonNull String bookId,
                                    @NonNull ProviderId provider,
                                    @NonNull ModelConfig model,
                                    @Nullable String thinking,
                                    @Nullable String quoteText,
                                    @Nullable String quoteChapterId,
                                    @NonNull String userQuestion) {
        Intent i = new Intent(context, ChatStreamService.class)
                .putExtra(ChatStreamService.EXTRA_SESSION_ID, sessionId)
                .putExtra(ChatStreamService.EXTRA_BOOK_ID, bookId)
                .putExtra(ChatStreamService.EXTRA_PROVIDER_ID, provider.id)
                .putExtra(ChatStreamService.EXTRA_MODEL_ID, model.id)
                .putExtra(ChatStreamService.EXTRA_THINKING_LEVEL, thinking)
                .putExtra(ChatStreamService.EXTRA_QUOTE_TEXT, quoteText)
                .putExtra(ChatStreamService.EXTRA_QUOTE_CHAPTER_ID, quoteChapterId)
                .putExtra(ChatStreamService.EXTRA_USER_QUESTION, userQuestion)
                .putExtra(ChatStreamService.EXTRA_SYSTEM_PROMPT, SYSTEM_PROMPT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(i);
        } else {
            context.startService(i);
        }
    }

    public void selectProvider(@NonNull ProviderId p) {
        currentProvider.setValue(p);
        // Reset model to first model of new provider; reset thinking accordingly.
        List<ModelConfig> models = ModelConfig.forProvider(p);
        ModelConfig m = models.isEmpty() ? null : models.get(0);
        currentModel.setValue(m);
        currentThinking.setValue(m != null && !m.thinkingLevels.isEmpty()
                ? m.thinkingLevels.get(0) : null);
        refreshModelsForProvider(p);
    }

    public void selectModel(@NonNull ModelConfig m) {
        currentModel.setValue(m);
        currentThinking.setValue(m.thinkingLevels.isEmpty() ? null : m.thinkingLevels.get(0));
    }

    public void selectThinking(@Nullable String level) {
        currentThinking.setValue(level);
    }

    public void refreshCurrentProviderModels() {
        refreshModelsForProvider(currentProvider.getValue());
    }

    public void selectSession(@NonNull Session s) {
        currentSession.setValue(s);
        // Best-effort: align provider/model to session's saved config.
        if (s.providerId != null) {
            ProviderId p = ProviderId.fromId(s.providerId);
            if (p != null) currentProvider.setValue(p);
        }
        if (s.modelId != null) {
            ModelConfig m = ModelConfig.findById(s.modelId);
            if (m != null) currentModel.setValue(m);
        }
        currentThinking.setValue(s.thinkingLevel);
        refreshModelsForProvider(currentProvider.getValue());
    }

    public void newSession(@NonNull String bookId) {
        ProviderId p = currentProvider.getValue();
        ModelConfig m = currentModel.getValue();
        String t = currentThinking.getValue();
        executors.io().execute(() -> {
            Session s = sessionRepository.createSession(
                    bookId, p == null ? null : p.id, m == null ? null : m.id, t);
            executors.main().execute(() -> currentSession.setValue(s));
        });
    }

    private void refreshModelsForProvider(@Nullable ProviderId provider) {
        if (provider == null) {
            currentProviderModels.setValue(Collections.emptyList());
            return;
        }

        List<ModelConfig> fallback = ModelConfig.forProvider(provider);
        currentProviderModels.setValue(fallback);
        if (provider != ProviderId.OPENCODE_GO) return;

        executors.io().execute(() -> {
            String apiKey = providerConfigStore.getApiKey(ProviderId.OPENCODE_GO);
            try {
                List<ModelConfig> fetched = App.get().container()
                        .goModelCatalogRepository()
                        .load(apiKey);
                if (fetched.isEmpty()) return;
                executors.main().execute(() -> applyFetchedModels(fetched));
            } catch (java.io.IOException e) {
                Log.w(TAG, "Failed to fetch OpenCode Go models; using built-in list", e);
            }
        });
    }

    private void applyFetchedModels(@NonNull List<ModelConfig> fetched) {
        if (currentProvider.getValue() != ProviderId.OPENCODE_GO) return;
        currentProviderModels.setValue(fetched);
        ModelConfig current = currentModel.getValue();
        if (current == null || current.provider != ProviderId.OPENCODE_GO
                || !containsModel(fetched, current.id)) {
            selectModel(fetched.get(0));
        }
    }

    private static boolean containsModel(@NonNull List<ModelConfig> models,
                                         @NonNull String id) {
        for (ModelConfig m : models) {
            if (m.id.equals(id)) return true;
        }
        return false;
    }
}
