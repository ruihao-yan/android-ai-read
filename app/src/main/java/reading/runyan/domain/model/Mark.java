package reading.runyan.domain.model;

import androidx.annotation.Nullable;

/**
 * Inline mark applied to a {@link Block}'s text.
 * Indices are char offsets within {@link Block#text} (0-based, end exclusive).
 */
public final class Mark {
    public final int start;
    public final int end;
    public final MarkType type;
    @Nullable public final String href;

    public Mark(int start, int end, MarkType type, @Nullable String href) {
        this.start = start;
        this.end = end;
        this.type = type;
        this.href = href;
    }

    public static Mark of(int start, int end, MarkType type) {
        return new Mark(start, end, type, null);
    }

    public static Mark link(int start, int end, String href) {
        return new Mark(start, end, MarkType.LINK, href);
    }

    public enum MarkType {
        BOLD,
        ITALIC,
        CODE,
        LINK
    }
}
