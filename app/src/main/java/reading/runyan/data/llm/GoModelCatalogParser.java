package reading.runyan.data.llm;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import reading.runyan.domain.model.ModelConfig;

/**
 * Parses OpenCode Go's OpenAI-compatible /v1/models response.
 *
 * The endpoint also returns models whose documented endpoint is /v1/messages.
 * Those are intentionally filtered until this app has an Anthropic messages
 * request builder.
 */
public final class GoModelCatalogParser {

    private GoModelCatalogParser() {}

    @NonNull
    public static List<ModelConfig> parseSupportedChatModels(@NonNull String json)
            throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONArray data = root.optJSONArray("data");
        List<ModelConfig> out = new ArrayList<>();
        if (data == null) return out;

        for (int i = 0; i < data.length(); i++) {
            JSONObject obj = data.optJSONObject(i);
            if (obj == null) continue;
            String id = obj.optString("id", "");
            if (id.isEmpty()) continue;
            ModelConfig config = ModelConfig.fromOpenCodeGoChatModelId(id);
            if (config != null) out.add(config);
        }
        return out;
    }
}
