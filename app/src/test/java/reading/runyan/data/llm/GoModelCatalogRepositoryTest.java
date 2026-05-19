package reading.runyan.data.llm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import reading.runyan.domain.model.ModelConfig;

public final class GoModelCatalogRepositoryTest {

    @Test
    public void load_usesFreshCacheWithoutCallingRemote() throws Exception {
        FakeCache cache = new FakeCache(Arrays.asList(
                ModelConfig.fromOpenCodeGoChatModelId("deepseek-v4-pro")));
        FakeRemote remote = new FakeRemote();
        remote.toThrow = new IOException("network should not be called");
        GoModelCatalogRepository repo = new GoModelCatalogRepository(cache, remote);

        List<ModelConfig> models = repo.load("key");

        assertEquals(1, models.size());
        assertEquals("deepseek-v4-pro", models.get(0).id);
        assertEquals(0, remote.calls);
    }

    @Test
    public void load_writesRemoteModelsOnCacheMiss() throws Exception {
        FakeCache cache = new FakeCache(new ArrayList<>());
        FakeRemote remote = new FakeRemote();
        remote.models = Arrays.asList(
                ModelConfig.fromOpenCodeGoChatModelId("glm-5.1"),
                ModelConfig.fromOpenCodeGoChatModelId("deepseek-v4-pro"));
        GoModelCatalogRepository repo = new GoModelCatalogRepository(cache, remote);

        List<ModelConfig> models = repo.load("key");

        assertEquals(2, models.size());
        assertEquals(1, remote.calls);
        assertEquals(2, cache.written.size());
        assertEquals("deepseek-v4-pro", cache.written.get(1).id);
    }

    @Test
    public void load_clearsCacheWhenRemoteFails() throws Exception {
        FakeCache cache = new FakeCache(new ArrayList<>());
        FakeRemote remote = new FakeRemote();
        remote.toThrow = new IOException("HTTP 401 Unauthorized");
        GoModelCatalogRepository repo = new GoModelCatalogRepository(cache, remote);

        try {
            repo.load("bad-key");
        } catch (IOException expected) {
            // Expected: callers fall back to the built-in list.
        }

        assertTrue(cache.cleared);
    }

    private static final class FakeCache implements GoModelCatalogRepository.Cache {
        private final List<ModelConfig> cached;
        private List<ModelConfig> written = new ArrayList<>();
        private boolean cleared;

        private FakeCache(List<ModelConfig> cached) {
            this.cached = cached;
        }

        @Override
        public List<ModelConfig> readFresh() {
            return cached;
        }

        @Override
        public void write(List<ModelConfig> models) {
            written = new ArrayList<>(models);
        }

        @Override
        public void clear() {
            cleared = true;
        }
    }

    private static final class FakeRemote implements GoModelCatalogRepository.Remote {
        private List<ModelConfig> models = new ArrayList<>();
        private IOException toThrow;
        private int calls;

        @Override
        public List<ModelConfig> fetch(String apiKey) throws IOException {
            calls++;
            if (toThrow != null) throw toThrow;
            return models;
        }
    }
}
