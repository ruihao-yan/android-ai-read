package reading.runyan.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class Book {

    @NonNull public final String id;
    @NonNull public final String title;
    @NonNull public final BookFormat format;
    @NonNull public final String sourceUri;
    public final long importedAt;
    public final long lastReadAt;

    /** Reading position, all may be null/0 for a freshly imported book. */
    @Nullable public final String lastChapterId;
    public final int lastBlockOrdinal;
    public final int lastBlockOffsetPx;

    /** Last-used chat state, persisted so it survives process death. */
    @Nullable public final String currentProviderId;
    @Nullable public final String currentModelId;
    @Nullable public final String currentThinkingLevel;

    public Book(@NonNull String id,
                @NonNull String title,
                @NonNull BookFormat format,
                @NonNull String sourceUri,
                long importedAt,
                long lastReadAt,
                @Nullable String lastChapterId,
                int lastBlockOrdinal,
                int lastBlockOffsetPx,
                @Nullable String currentProviderId,
                @Nullable String currentModelId,
                @Nullable String currentThinkingLevel) {
        this.id = id;
        this.title = title;
        this.format = format;
        this.sourceUri = sourceUri;
        this.importedAt = importedAt;
        this.lastReadAt = lastReadAt;
        this.lastChapterId = lastChapterId;
        this.lastBlockOrdinal = lastBlockOrdinal;
        this.lastBlockOffsetPx = lastBlockOffsetPx;
        this.currentProviderId = currentProviderId;
        this.currentModelId = currentModelId;
        this.currentThinkingLevel = currentThinkingLevel;
    }

    public enum BookFormat {
        MD,
        TXT,
        PDF;

        public static BookFormat fromExtension(String filename) {
            if (filename == null) return null;
            String lower = filename.toLowerCase();
            if (lower.endsWith(".md") || lower.endsWith(".markdown")) return MD;
            if (lower.endsWith(".txt")) return TXT;
            if (lower.endsWith(".pdf")) return PDF;
            return null;
        }
    }
}
