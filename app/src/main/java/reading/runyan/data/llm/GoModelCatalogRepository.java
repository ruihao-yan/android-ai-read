package reading.runyan.data.llm;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.util.List;

import reading.runyan.domain.model.ModelConfig;

public final class GoModelCatalogRepository {

    public interface Cache {
        @NonNull List<ModelConfig> readFresh();
        void write(@NonNull List<ModelConfig> models);
        void clear();
    }

    public interface Remote {
        @NonNull List<ModelConfig> fetch(@Nullable String apiKey) throws IOException;
    }

    private final Cache cache;
    private final Remote remote;

    public GoModelCatalogRepository(@NonNull Cache cache, @NonNull Remote remote) {
        this.cache = cache;
        this.remote = remote;
    }

    @NonNull
    public List<ModelConfig> load(@Nullable String apiKey) throws IOException {
        List<ModelConfig> cached = cache.readFresh();
        if (!cached.isEmpty()) return cached;

        try {
            List<ModelConfig> fetched = remote.fetch(apiKey);
            if (fetched.isEmpty()) {
                cache.clear();
                throw new IOException("empty model metadata response");
            }
            cache.write(fetched);
            return fetched;
        } catch (IOException e) {
            cache.clear();
            throw e;
        }
    }
}
