package reading.runyan.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * One render unit of a book chapter. Three formats (MD / TXT / PDF) all
 * normalize to a stream of Block.
 */
public final class Block {

    @NonNull public final String id;
    @NonNull public final String chapterId;
    public final int ordinal;
    @NonNull public final BlockType type;
    @NonNull public final String text;
    /** Inline marks for rendering. Empty for TXT / typical PDF blocks. */
    @NonNull public final List<Mark> inlineMarks;
    /** PDF-only: page number (1-based) where this block originated. Null otherwise. */
    @Nullable public final Integer pdfPage;

    public Block(@NonNull String id,
                 @NonNull String chapterId,
                 int ordinal,
                 @NonNull BlockType type,
                 @NonNull String text,
                 @Nullable List<Mark> inlineMarks,
                 @Nullable Integer pdfPage) {
        this.id = id;
        this.chapterId = chapterId;
        this.ordinal = ordinal;
        this.type = type;
        this.text = text;
        this.inlineMarks = inlineMarks == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(inlineMarks);
        this.pdfPage = pdfPage;
    }

    public static String makeId(String chapterId, int ordinal) {
        return chapterId + "#" + ordinal;
    }

    public enum BlockType {
        HEADING_1,
        HEADING_2,
        HEADING_3,
        PARAGRAPH,
        LIST_ITEM,
        QUOTE,
        CODE,
        IMAGE_REF
    }
}
