package reading.runyan.data.llm;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import reading.runyan.domain.model.ModelConfig;

final class GoModelCatalogCacheCodec {

    static final long TTL_MS = TimeUnit.DAYS.toMillis(7);

    private static final String KEY_FETCHED_AT = "fetched_at";
    private static final String KEY_MODEL_IDS = "model_ids";

    private GoModelCatalogCacheCodec() {}

    @NonNull
    static String encode(@NonNull List<ModelConfig> models, long fetchedAtMs)
            throws JSONException {
        JSONObject root = new JSONObject();
        root.put(KEY_FETCHED_AT, fetchedAtMs);
        JSONArray ids = new JSONArray();
        for (ModelConfig model : models) {
            if (model != null && model.provider == reading.runyan.domain.model.ProviderId.OPENCODE_GO) {
                ids.put(model.id);
            }
        }
        root.put(KEY_MODEL_IDS, ids);
        return root.toString();
    }

    @NonNull
    static List<ModelConfig> decodeFresh(@NonNull String json, long nowMs)
            throws JSONException {
        JSONObject root = new JSONObject(json);
        long fetchedAt = root.optLong(KEY_FETCHED_AT, -1L);
        if (fetchedAt < 0L || nowMs - fetchedAt >= TTL_MS) {
            return new ArrayList<>();
        }

        JSONArray ids = root.optJSONArray(KEY_MODEL_IDS);
        List<ModelConfig> models = new ArrayList<>();
        if (ids == null) return models;
        for (int i = 0; i < ids.length(); i++) {
            String id = ids.optString(i, "");
            if (id.isEmpty()) continue;
            ModelConfig model = ModelConfig.fromOpenCodeGoChatModelId(id);
            if (model != null) models.add(model);
        }
        return models;
    }
}
