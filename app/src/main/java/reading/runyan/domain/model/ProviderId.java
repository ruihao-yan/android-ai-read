package reading.runyan.domain.model;

/**
 * Hard-coded provider identifiers. If we ever support custom base URLs, this
 * becomes a string id loaded from config; for the first version it's fixed.
 */
public enum ProviderId {
    DEEPSEEK("deepseek", "DeepSeek", "https://api.deepseek.com"),
    OPENCODE_GO("opencode_go", "OpenCode Go", "https://opencode.ai/zen/go");

    public final String id;
    public final String displayName;
    public final String defaultBaseUrl;

    ProviderId(String id, String displayName, String defaultBaseUrl) {
        this.id = id;
        this.displayName = displayName;
        this.defaultBaseUrl = defaultBaseUrl;
    }

    public static ProviderId fromId(String id) {
        for (ProviderId p : values()) {
            if (p.id.equals(id)) return p;
        }
        return null;
    }
}
