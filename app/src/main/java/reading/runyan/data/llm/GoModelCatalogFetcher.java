package reading.runyan.data.llm;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import reading.runyan.domain.model.ModelConfig;
import reading.runyan.domain.model.ProviderId;

public final class GoModelCatalogFetcher implements GoModelCatalogRepository.Remote {

    private final OkHttpClient httpClient;

    public GoModelCatalogFetcher() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    @NonNull
    @Override
    public List<ModelConfig> fetch(@Nullable String apiKey) throws IOException {
        Request.Builder request = new Request.Builder()
                .url(ProviderId.OPENCODE_GO.defaultBaseUrl + "/v1/models")
                .get();
        if (apiKey != null && !apiKey.isEmpty()) {
            request.header("Authorization", "Bearer " + apiKey);
        }
        try (Response response = httpClient.newCall(request.build()).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("HTTP " + response.code() + " " + response.message());
            }
            ResponseBody body = response.body();
            if (body == null) throw new IOException("empty model metadata response");
            try {
                return GoModelCatalogParser.parseSupportedChatModels(body.string());
            } catch (org.json.JSONException e) {
                throw new IOException("invalid model metadata response", e);
            }
        }
    }
}
