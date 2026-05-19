package reading.runyan.feature.chat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import okhttp3.sse.EventSource;
import reading.runyan.App;
import reading.runyan.R;
import reading.runyan.data.compaction.CompactionService;
import reading.runyan.data.llm.LlmClient;
import reading.runyan.data.llm.LlmConversation;
import reading.runyan.data.llm.LlmStreamCallback;
import reading.runyan.data.provider.ProviderConfigStore;
import reading.runyan.data.repo.MessageRepository;
import reading.runyan.data.repo.SessionRepository;
import reading.runyan.di.AppContainer;
import reading.runyan.domain.model.ModelConfig;
import reading.runyan.domain.model.ProviderId;
import reading.runyan.feature.reader.ReaderActivity;

/**
 * Foreground Service that runs a single streaming LLM request and writes
 * deltas back to the database. Multiple concurrent streams are supported
 * (keyed by messageId).
 *
 * Lifecycle:
 *   - startForegroundService(intent) with EXTRA_* (sessionId, bookId, ...)
 *   - service inserts user + assistant placeholder, kicks off the stream
 *   - on each delta, calls MessageRepository.appendAnswerDelta (LiveData updates UI)
 *   - on finish/error, marks message status and stops self if no other streams
 *
 * runningMessageIds is a static set the orphan checker (Task LLM-10) reads
 * when deciding which 'generating' messages to mark failed.
 */
public final class ChatStreamService extends Service {

    private static final String TAG = "ChatStreamService";
    private static final String CHANNEL_ID = "chat_stream";
    private static final int NOTIF_ID_BASE = 1000;

    public static final String EXTRA_SESSION_ID = "session_id";
    public static final String EXTRA_BOOK_ID = "book_id";
    public static final String EXTRA_PROVIDER_ID = "provider_id";
    public static final String EXTRA_MODEL_ID = "model_id";
    public static final String EXTRA_THINKING_LEVEL = "thinking_level";
    public static final String EXTRA_QUOTE_TEXT = "quote_text";
    public static final String EXTRA_QUOTE_CHAPTER_ID = "quote_chapter_id";
    public static final String EXTRA_USER_QUESTION = "user_question";
    public static final String EXTRA_SYSTEM_PROMPT = "system_prompt";

    /** Set of messageIds currently being generated. Read by orphan checker. */
    public static final Set<String> runningMessageIds = new HashSet<>();

    /** Map sessionId -> EventSource so we can cancel mid-stream. */
    private final ConcurrentHashMap<String, EventSource> activeStreams = new ConcurrentHashMap<>();

    private NotificationManager notifManager;

    @Override
    public void onCreate() {
        super.onCreate();
        notifManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        ensureChannel();
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        if (intent == null) {
            stopIfIdle();
            return START_NOT_STICKY;
        }
        final String sessionId = intent.getStringExtra(EXTRA_SESSION_ID);
        final String bookId = intent.getStringExtra(EXTRA_BOOK_ID);
        final String providerIdStr = intent.getStringExtra(EXTRA_PROVIDER_ID);
        final String modelIdStr = intent.getStringExtra(EXTRA_MODEL_ID);
        final String thinkingLevel = intent.getStringExtra(EXTRA_THINKING_LEVEL);
        final String quoteText = intent.getStringExtra(EXTRA_QUOTE_TEXT);
        final String quoteChapterId = intent.getStringExtra(EXTRA_QUOTE_CHAPTER_ID);
        final String userQuestion = intent.getStringExtra(EXTRA_USER_QUESTION);
        final String systemPrompt = intent.getStringExtra(EXTRA_SYSTEM_PROMPT);

        if (sessionId == null || bookId == null || providerIdStr == null
                || modelIdStr == null || userQuestion == null || systemPrompt == null) {
            Log.w(TAG, "Missing extras; aborting");
            stopIfIdle();
            return START_NOT_STICKY;
        }

        startForeground(NOTIF_ID_BASE, buildNotification(bookId, "正在生成…"));

        final AppContainer c = ((App) getApplication()).container();
        c.executors().io().execute(() -> runStream(c,
                sessionId, bookId, providerIdStr, modelIdStr, thinkingLevel,
                quoteText, quoteChapterId, userQuestion, systemPrompt));
        return START_NOT_STICKY;
    }

    private void runStream(@NonNull AppContainer c,
                           @NonNull String sessionId,
                           @NonNull String bookId,
                           @NonNull String providerIdStr,
                           @NonNull String modelIdStr,
                           @Nullable String thinkingLevel,
                           @Nullable String quoteText,
                           @Nullable String quoteChapterId,
                           @NonNull String userQuestion,
                           @NonNull String systemPrompt) {

        final SessionRepository sessionRepo = c.sessionRepository();
        final MessageRepository msgRepo = c.messageRepository();
        final LlmClient llm = c.llmClient();
        final ProviderConfigStore configStore = c.providerConfigStore();
        final CompactionService compactor = c.compactionService();

        final ProviderId provider = ProviderId.fromId(providerIdStr);
        if (provider == null) {
            Log.e(TAG, "Unknown providerId: " + providerIdStr);
            stopIfIdle();
            return;
        }
        final ModelConfig model = ModelConfig.findById(modelIdStr);
        if (model == null) {
            Log.e(TAG, "Unknown modelId: " + modelIdStr);
            stopIfIdle();
            return;
        }
        final String apiKey = configStore.getApiKey(provider);
        if (apiKey == null || apiKey.isEmpty()) {
            Log.e(TAG, "No api key for provider: " + provider);
            stopIfIdle();
            return;
        }

        // 1. Insert user message + assistant placeholder.
        msgRepo.insertUserMessage(sessionId, quoteText, quoteChapterId, userQuestion,
                provider.id, model.id, thinkingLevel);
        sessionRepo.touch(sessionId);
        final String assistantId = msgRepo.insertAssistantPlaceholder(
                sessionId, provider.id, model.id, thinkingLevel);
        runningMessageIds.add(assistantId);

        // 2. Compact if needed (synchronous).
        if (compactor.shouldCompact(sessionId, model)) {
            compactor.compact(sessionId, model);
        }

        // 3. Build the full conversation to send.
        List<LlmConversation.TurnMessage> turns = compactor.buildSendMessages(
                sessionId, systemPrompt, quoteText, userQuestion);
        LlmConversation conv = new LlmConversation(model.id, turns, thinkingLevel);

        final AtomicReference<Boolean> finishedRef = new AtomicReference<>(false);

        EventSource es = llm.stream(provider, provider.defaultBaseUrl, apiKey, conv,
                new LlmStreamCallback() {
                    @Override
                    public void onDelta(@NonNull String delta) {
                        c.executors().io().execute(() ->
                                msgRepo.appendAnswerDelta(assistantId, delta));
                    }

                    @Override
                    public void onReasoningDelta(@NonNull String delta) {
                        c.executors().io().execute(() ->
                                msgRepo.appendReasoningDelta(assistantId, delta));
                    }

                    @Override
                    public void onFinish() {
                        synchronized (finishedRef) {
                            if (finishedRef.get()) return;
                            finishedRef.set(true);
                        }
                        c.executors().io().execute(() -> {
                            msgRepo.markSuccess(assistantId);
                            cleanup(sessionId, assistantId);
                        });
                    }

                    @Override
                    public void onError(@NonNull Throwable t) {
                        synchronized (finishedRef) {
                            if (finishedRef.get()) return;
                            finishedRef.set(true);
                        }
                        Log.e(TAG, "stream error", t);
                        c.executors().io().execute(() -> {
                            msgRepo.markFailed(assistantId, classifyError(t));
                            cleanup(sessionId, assistantId);
                        });
                    }
                });
        activeStreams.put(sessionId, es);
    }

    private void cleanup(@NonNull String sessionId, @NonNull String assistantId) {
        runningMessageIds.remove(assistantId);
        activeStreams.remove(sessionId);
        stopIfIdle();
    }

    private void stopIfIdle() {
        // Always run on main thread (Service lifecycle methods must be).
        new android.os.Handler(getMainLooper()).post(() -> {
            if (activeStreams.isEmpty()) {
                stopForeground(true);
                stopSelf();
            }
        });
    }

    @Override
    public void onDestroy() {
        // Cancel all active streams; pending writes already in flight via io exec.
        for (EventSource es : activeStreams.values()) {
            es.cancel();
        }
        activeStreams.clear();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // ---------- helpers ----------

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notif_channel_chat),
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription(getString(R.string.notif_channel_chat_desc));
            notifManager.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(@NonNull String bookId, @NonNull String text) {
        Intent openIntent = new Intent(this, ReaderActivity.class)
                .putExtra(ReaderActivity.EXTRA_BOOK_ID, bookId)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent, flags);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_chat_notif)
                .setContentTitle(getString(R.string.notif_chat_title))
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .setSilent(true)
                .build();
    }

    @NonNull
    private static String classifyError(@NonNull Throwable t) {
        String msg = t.getMessage();
        if (msg == null) msg = t.getClass().getSimpleName();
        if (msg.startsWith("HTTP 401")) return "API key 无效或权限不足";
        if (msg.startsWith("HTTP 403")) return "访问被拒绝";
        if (msg.startsWith("HTTP 429")) return "请求过于频繁，请稍后再试";
        if (msg.startsWith("HTTP 5")) return "服务暂时不可用";
        if (t instanceof java.net.UnknownHostException) return "网络异常，无法连接服务";
        if (t instanceof java.net.SocketTimeoutException) return "请求超时";
        return msg;
    }
}
