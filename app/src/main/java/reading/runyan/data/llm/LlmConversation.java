package reading.runyan.data.llm;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Provider-neutral conversation payload. Contains role+content list ready to
 * be serialized by a {@link reading.runyan.data.llm.request.LlmRequestBuilder}.
 *
 * The thinking field is provider-specific. Builders may serialize it as
 * reasoning_effort for models that support reasoning controls.
 */
public final class LlmConversation {

    public static final class TurnMessage {
        @NonNull public final String role;    // "system" | "user" | "assistant"
        @NonNull public final String content;

        public TurnMessage(@NonNull String role, @NonNull String content) {
            this.role = role;
            this.content = content;
        }
    }

    @NonNull public final String modelId;
    @NonNull public final List<TurnMessage> messages;
    @Nullable public final String thinkingLevel; // e.g. "medium" | "high" | "xhigh" | null

    public LlmConversation(@NonNull String modelId,
                           @NonNull List<TurnMessage> messages,
                           @Nullable String thinkingLevel) {
        this.modelId = modelId;
        this.messages = Collections.unmodifiableList(new ArrayList<>(messages));
        this.thinkingLevel = thinkingLevel;
    }
}
