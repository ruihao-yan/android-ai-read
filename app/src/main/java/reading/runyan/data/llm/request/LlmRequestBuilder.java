package reading.runyan.data.llm.request;

import androidx.annotation.NonNull;

import okhttp3.Request;
import reading.runyan.data.llm.LlmConversation;

/**
 * Provider-specific request builder. Each provider has its own subclass to
 * handle fields like reasoning_effort, base URL, auth header format, etc.
 */
public interface LlmRequestBuilder {

    @NonNull
    Request build(@NonNull String baseUrl,
                  @NonNull String apiKey,
                  @NonNull LlmConversation conversation);

    /**
     * Parse one SSE data event JSON and emit deltas to the callback handler.
     * Returns true if the [DONE] sentinel was seen and the stream should end.
     */
    boolean parseEvent(@NonNull String dataJson, @NonNull EventHandler handler);

    interface EventHandler {
        void onContentDelta(@NonNull String delta);
        void onReasoningDelta(@NonNull String delta);
        /** Optional finish_reason; "stop" / "length" / etc. */
        void onFinishReason(@NonNull String reason);
    }
}
