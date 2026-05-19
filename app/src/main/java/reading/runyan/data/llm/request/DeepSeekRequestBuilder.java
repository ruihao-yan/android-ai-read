package reading.runyan.data.llm.request;

import androidx.annotation.NonNull;

import org.json.JSONException;
import org.json.JSONObject;

import reading.runyan.data.llm.LlmConversation;

/**
 * DeepSeek-specific tweaks:
 *   - When the model supports reasoning and a thinking level is set,
 *     attach reasoning_effort: "medium" | "high".
 *   - reasoning_content delta parsing already happens in the parent.
 *
 * Inherits OpenAi parseEvent because DeepSeek's wire format is OpenAI-compatible
 * with the addition of a reasoning_content delta field.
 */
public final class DeepSeekRequestBuilder extends OpenAiRequestBuilder {

    private static final String REASONER_MODEL_ID = "deepseek-reasoner";

    @Override
    protected void attachProviderSpecific(@NonNull JSONObject body,
                                          @NonNull LlmConversation conv) throws JSONException {
        if ((REASONER_MODEL_ID.equals(conv.modelId) || supportsReasoningEffort(conv.modelId))
                && conv.thinkingLevel != null
                && !conv.thinkingLevel.isEmpty()) {
            body.put("reasoning_effort", conv.thinkingLevel);
            body.put("thinking", new JSONObject().put("type", "enabled"));
        }
    }
}
