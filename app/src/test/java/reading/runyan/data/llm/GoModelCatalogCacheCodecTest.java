package reading.runyan.data.llm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import reading.runyan.domain.model.ModelConfig;

public final class GoModelCatalogCacheCodecTest {

    @Test
    public void decode_returnsModelsWithThinkingBeforeExpiry() throws Exception {
        long now = 1_000_000L;
        String json = GoModelCatalogCacheCodec.encode(Arrays.asList(
                ModelConfig.fromOpenCodeGoChatModelId("glm-5.1"),
                ModelConfig.fromOpenCodeGoChatModelId("deepseek-v4-pro")),
                now);

        List<ModelConfig> models = GoModelCatalogCacheCodec.decodeFresh(json,
                now + GoModelCatalogCacheCodec.TTL_MS - 1);

        assertEquals(2, models.size());
        assertEquals("glm-5.1", models.get(0).id);
        assertTrue(models.get(0).thinkingLevels.isEmpty());
        assertEquals("deepseek-v4-pro", models.get(1).id);
        assertFalse(models.get(1).thinkingLevels.isEmpty());
        assertEquals("medium", models.get(1).thinkingLevels.get(0));
    }

    @Test
    public void decode_returnsEmptyAfterSevenDays() throws Exception {
        long now = 1_000_000L;
        String json = GoModelCatalogCacheCodec.encode(Arrays.asList(
                ModelConfig.fromOpenCodeGoChatModelId("deepseek-v4-pro")),
                now);

        List<ModelConfig> models = GoModelCatalogCacheCodec.decodeFresh(json,
                now + GoModelCatalogCacheCodec.TTL_MS);

        assertTrue(models.isEmpty());
    }
}
