package reading.runyan.domain.model;

import androidx.annotation.NonNull;

public final class Chapter {

    @NonNull public final String id;
    @NonNull public final String bookId;
    public final int ordinal;
    @NonNull public final String title;
    public final int blockCount;

    public Chapter(@NonNull String id,
                   @NonNull String bookId,
                   int ordinal,
                   @NonNull String title,
                   int blockCount) {
        this.id = id;
        this.bookId = bookId;
        this.ordinal = ordinal;
        this.title = title;
        this.blockCount = blockCount;
    }

    public static String makeId(String bookId, int ordinal) {
        return bookId + "#" + ordinal;
    }
}
