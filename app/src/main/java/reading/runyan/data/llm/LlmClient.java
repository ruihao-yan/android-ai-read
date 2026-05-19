package reading.runyan.data.llm;

import androidx.annotation.NonNull;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.sse.EventSource;
import okhttp3.sse.EventSourceListener;
import okhttp3.sse.EventSources;
import reading.runyan.data.llm.request.DeepSeekRequestBuilder;
import reading.runyan.data.llm.request.LlmRequestBuilder;
import reading.runyan.data.llm.request.OpenAiRequestBuilder;
import reading.runyan.domain.model.ProviderId;

/**
 * Streams a chat completion. Picks a {@link LlmRequestBuilder} based on
 * providerId and converts SSE events into {@link LlmStreamCallback} calls.
 *
 * Lifecycle: returns an {@link EventSource} the caller can {@code cancel()}
 * to abort mid-stream (e.g. on Service stop).
 */
public final class LlmClient {

    private final OkHttpClient httpClient;

    public LlmClient() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS) // no read timeout for long streams
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    @NonNull
    public EventSource stream(@NonNull ProviderId providerId,
                              @NonNull String baseUrl,
                              @NonNull String apiKey,
                              @NonNull LlmConversation conv,
                              @NonNull LlmStreamCallback callback) {
        final LlmRequestBuilder builder = pickBuilder(providerId);
        Request request = builder.build(baseUrl, apiKey, conv);

        EventSourceListener listener = new EventSourceListener() {
            private final LlmRequestBuilder.EventHandler handler = new LlmRequestBuilder.EventHandler() {
                @Override
                public void onContentDelta(@NonNull String delta) {
                    callback.onDelta(delta);
                }

                @Override
                public void onReasoningDelta(@NonNull String delta) {
                    callback.onReasoningDelta(delta);
                }

                @Override
                public void onFinishReason(@NonNull String reason) {
                    // No-op; final onFinish() is fired in onClosed.
                }
            };

            @Override
            public void onEvent(@NonNull EventSource es,
                                String id, String type, @NonNull String data) {
                boolean done = builder.parseEvent(data, handler);
                if (done) {
                    es.cancel();
                    callback.onFinish();
                }
            }

            @Override
            public void onClosed(@NonNull EventSource es) {
                callback.onFinish();
            }

            @Override
            public void onFailure(@NonNull EventSource es, Throwable t, Response response) {
                if (t == null) {
                    String msg = response != null
                            ? "HTTP " + response.code() + " " + response.message()
                            : "stream failed";
                    callback.onError(new RuntimeException(msg));
                } else {
                    callback.onError(t);
                }
            }
        };

        EventSource.Factory factory = EventSources.createFactory(httpClient);
        return factory.newEventSource(request, listener);
    }

    private static LlmRequestBuilder pickBuilder(ProviderId providerId) {
        switch (providerId) {
            case DEEPSEEK:
                return new DeepSeekRequestBuilder();
            case OPENCODE_GO:
            default:
                return new OpenAiRequestBuilder();
        }
    }
}
