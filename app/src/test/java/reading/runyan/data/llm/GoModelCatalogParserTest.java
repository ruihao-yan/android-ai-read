package reading.runyan.data.llm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.List;

import reading.runyan.domain.model.ModelConfig;
import reading.runyan.domain.model.ProviderId;

public final class GoModelCatalogParserTest {

    @Test
    public void parse_keepsOpenAiChatModelsFromGoMetadata() throws Exception {
        String json = "{"
                + "\"object\":\"list\","
                + "\"data\":["
                + "{\"id\":\"minimax-m2.7\",\"object\":\"model\",\"created\":1779070093,\"owned_by\":\"opencode\"},"
                + "{\"id\":\"glm-5.1\",\"object\":\"model\",\"created\":1779070093,\"owned_by\":\"opencode\"},"
                + "{\"id\":\"deepseek-v4-pro\",\"object\":\"model\",\"created\":1779070093,\"owned_by\":\"opencode\"}"
                + "]}";

        List<ModelConfig> models = GoModelCatalogParser.parseSupportedChatModels(json);

        assertEquals(2, models.size());
        assertEquals("glm-5.1", models.get(0).id);
        assertEquals("GLM-5.1", models.get(0).displayName);
        assertEquals(ProviderId.OPENCODE_GO, models.get(0).provider);
        assertEquals("deepseek-v4-pro", models.get(1).id);
        assertEquals("DeepSeek V4 Pro", models.get(1).displayName);
        assertFalse(models.get(1).thinkingLevels.isEmpty());
        assertEquals("medium", models.get(1).thinkingLevels.get(0));
    }

    @Test
    public void opencodeGoDefaultModelUsesCurrentGoId() {
        assertNotNull(ModelConfig.findById("glm-5.1"));
        assertNull(ModelConfig.findById("glm-4-flash"));
    }
}
