package reading.runyan.data.llm.request;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import reading.runyan.data.llm.LlmConversation;

/**
 * Generic OpenAI-compatible builder: POST {baseUrl}/v1/chat/completions
 * with standard fields. Used for OpenCode Go and any other vanilla OpenAI
 * compatible endpoint.
 */
public class OpenAiRequestBuilder implements LlmRequestBuilder {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    @NonNull
    @Override
    public Request build(@NonNull String baseUrl,
                         @NonNull String apiKey,
                         @NonNull LlmConversation conv) {
        JSONObject body = new JSONObject();
        try {
            body.put("model", conv.modelId);
            body.put("stream", true);
            body.put("temperature", 0.7);

            JSONArray msgs = new JSONArray();
            for (LlmConversation.TurnMessage m : conv.messages) {
                JSONObject obj = new JSONObject();
                obj.put("role", m.role);
                obj.put("content", m.content);
                msgs.put(obj);
            }
            body.put("messages", msgs);
            attachProviderSpecific(body, conv);
        } catch (JSONException e) {
            throw new RuntimeException("build request failed", e);
        }

        return new Request.Builder()
                .url(trimTrailingSlash(baseUrl) + "/v1/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .header("Accept", "text/event-stream")
                .post(RequestBody.create(body.toString(), JSON))
                .build();
    }

    @NonNull
    private static String trimTrailingSlash(@NonNull String url) {
        int end = url.length();
        while (end > 0 && url.charAt(end - 1) == '/') end--;
        return url.substring(0, end);
    }

    /** Hook for subclasses to add provider-specific fields. Default no-op. */
    protected void attachProviderSpecific(@NonNull JSONObject body,
                                          @NonNull LlmConversation conv) throws JSONException {
        if (supportsReasoningEffort(conv.modelId)
                && conv.thinkingLevel != null
                && !conv.thinkingLevel.isEmpty()) {
            body.put("reasoning_effort", conv.thinkingLevel);
            body.put("thinking", new JSONObject().put("type", "enabled"));
        }
    }

    protected boolean supportsReasoningEffort(@NonNull String modelId) {
        return "deepseek-v4-pro".equals(modelId)
                || "deepseek-v4-flash".equals(modelId);
    }

    @Override
    public boolean parseEvent(@NonNull String dataJson, @NonNull EventHandler handler) {
        if ("[DONE]".equals(dataJson.trim())) return true;
        try {
            JSONObject obj = new JSONObject(dataJson);
            JSONArray choices = obj.optJSONArray("choices");
            if (choices == null || choices.length() == 0) return false;
            JSONObject first = choices.getJSONObject(0);
            JSONObject delta = first.optJSONObject("delta");
            if (delta != null) {
                String content = optNonNullString(delta, "content");
                if (!content.isEmpty()) handler.onContentDelta(content);
                // Also emit reasoning_content if present (DeepSeek subclass uses it).
                String reasoning = optNonNullString(delta, "reasoning_content");
                if (!reasoning.isEmpty()) handler.onReasoningDelta(reasoning);
            }
            String finishReason = first.optString("finish_reason", "");
            if (!finishReason.isEmpty() && !"null".equals(finishReason)) {
                handler.onFinishReason(finishReason);
            }
        } catch (JSONException ignored) {
            // Skip malformed events; SSE may include keep-alive lines.
        }
        return false;
    }

    @NonNull
    private static String optNonNullString(@NonNull JSONObject object, @NonNull String key) {
        if (!object.has(key) || object.isNull(key)) return "";
        return object.optString(key, "");
    }
}
