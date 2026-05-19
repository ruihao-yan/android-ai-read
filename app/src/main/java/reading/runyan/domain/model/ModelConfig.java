package reading.runyan.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Static model catalog. First version: 2 models hard-coded.
 * If we move to dynamic catalogs later, replace with Repository.
 */
public final class ModelConfig {

    @NonNull public final String id;
    @NonNull public final String displayName;
    @NonNull public final ProviderId provider;
    @NonNull public final List<String> thinkingLevels; // empty = no thinking
    /** Estimated context window in tokens, used to decide when to compact. */
    public final int contextWindowTokens;

    private ModelConfig(@NonNull String id,
                        @NonNull String displayName,
                        @NonNull ProviderId provider,
                        @NonNull List<String> thinkingLevels,
                        int contextWindowTokens) {
        this.id = id;
        this.displayName = displayName;
        this.provider = provider;
        this.thinkingLevels = thinkingLevels;
        this.contextWindowTokens = contextWindowTokens;
    }

    public static final ModelConfig DEEPSEEK_REASONER = new ModelConfig(
            "deepseek-reasoner",
            "DeepSeek V4 Pro",
            ProviderId.DEEPSEEK,
            Arrays.asList("medium", "high"),
            64_000);

    public static final ModelConfig GLM_FLASH = new ModelConfig(
            "glm-5.1",
            "GLM-5.1",
            ProviderId.OPENCODE_GO,
            Collections.emptyList(),
            128_000);

    private static final Map<String, String> OPENCODE_GO_CHAT_MODELS;
    static {
        LinkedHashMap<String, String> m = new LinkedHashMap<>();
        m.put("glm-5.1", "GLM-5.1");
        m.put("glm-5", "GLM-5");
        m.put("kimi-k2.6", "Kimi K2.6");
        m.put("kimi-k2.5", "Kimi K2.5");
        m.put("deepseek-v4-pro", "DeepSeek V4 Pro");
        m.put("deepseek-v4-flash", "DeepSeek V4 Flash");
        m.put("mimo-v2.5", "MiMo-V2.5");
        m.put("mimo-v2.5-pro", "MiMo-V2.5-Pro");
        m.put("qwen3.6-plus", "Qwen3.6 Plus");
        m.put("qwen3.5-plus", "Qwen3.5 Plus");
        OPENCODE_GO_CHAT_MODELS = Collections.unmodifiableMap(m);
    }

    public static final List<ModelConfig> ALL =
            Collections.unmodifiableList(Arrays.asList(DEEPSEEK_REASONER, GLM_FLASH));

    @Nullable
    public static ModelConfig findById(String id) {
        for (ModelConfig m : ALL) if (m.id.equals(id)) return m;
        return fromOpenCodeGoChatModelId(id);
    }

    public static List<ModelConfig> forProvider(ProviderId provider) {
        java.util.List<ModelConfig> out = new java.util.ArrayList<>();
        for (ModelConfig m : ALL) if (m.provider == provider) out.add(m);
        return out;
    }

    @Nullable
    public static ModelConfig fromOpenCodeGoChatModelId(@NonNull String id) {
        String displayName = OPENCODE_GO_CHAT_MODELS.get(id);
        if (displayName == null) return null;
        return new ModelConfig(id, displayName, ProviderId.OPENCODE_GO,
                thinkingLevelsForOpenCodeGo(id), contextWindowForOpenCodeGo(id));
    }

    @NonNull
    private static List<String> thinkingLevelsForOpenCodeGo(@NonNull String id) {
        if ("deepseek-v4-pro".equals(id) || "deepseek-v4-flash".equals(id)) {
            return Arrays.asList("medium", "high", "xhigh");
        }
        return Collections.emptyList();
    }

    private static int contextWindowForOpenCodeGo(@NonNull String id) {
        if (id.startsWith("kimi-") || id.startsWith("mimo-")) return 256_000;
        return 128_000;
    }
}
