package reading.runyan.data.llm;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import org.json.JSONException;

import java.util.Collections;
import java.util.List;

import reading.runyan.domain.model.ModelConfig;

public final class GoModelCatalogSharedPrefsCache implements GoModelCatalogRepository.Cache {

    private static final String PREFS = "go_model_catalog_cache";
    private static final String KEY_OPENCODE_GO = "opencode_go_catalog";

    private final SharedPreferences prefs;

    public GoModelCatalogSharedPrefsCache(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @NonNull
    @Override
    public List<ModelConfig> readFresh() {
        String json = prefs.getString(KEY_OPENCODE_GO, null);
        if (json == null || json.isEmpty()) return Collections.emptyList();
        try {
            List<ModelConfig> models = GoModelCatalogCacheCodec.decodeFresh(
                    json, System.currentTimeMillis());
            if (models.isEmpty()) clear();
            return models;
        } catch (JSONException e) {
            clear();
            return Collections.emptyList();
        }
    }

    @Override
    public void write(@NonNull List<ModelConfig> models) {
        try {
            prefs.edit()
                    .putString(KEY_OPENCODE_GO, GoModelCatalogCacheCodec.encode(
                            models, System.currentTimeMillis()))
                    .apply();
        } catch (JSONException e) {
            clear();
        }
    }

    @Override
    public void clear() {
        prefs.edit().remove(KEY_OPENCODE_GO).apply();
    }
}
