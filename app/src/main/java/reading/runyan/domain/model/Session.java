package reading.runyan.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class Session {

    @NonNull public final String id;
    @NonNull public final String bookId;
    @NonNull public final String title;
    public final long createdAt;
    public final long updatedAt;
    @Nullable public final String providerId;
    @Nullable public final String modelId;
    @Nullable public final String thinkingLevel;

    public Session(@NonNull String id,
                   @NonNull String bookId,
                   @NonNull String title,
                   long createdAt,
                   long updatedAt,
                   @Nullable String providerId,
                   @Nullable String modelId,
                   @Nullable String thinkingLevel) {
        this.id = id;
        this.bookId = bookId;
        this.title = title;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.providerId = providerId;
        this.modelId = modelId;
        this.thinkingLevel = thinkingLevel;
    }
}
