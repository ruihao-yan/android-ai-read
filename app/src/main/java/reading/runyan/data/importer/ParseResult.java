package reading.runyan.data.importer;

import androidx.annotation.NonNull;

import java.util.List;

import reading.runyan.domain.model.Block;
import reading.runyan.domain.model.Book;
import reading.runyan.domain.model.Chapter;

/**
 * Result of parsing a source file. Importers return this; persistence layer
 * decides whether to write blocks to Room (MD/TXT) or to PDF cache files.
 */
public final class ParseResult {

    @NonNull public final String bookId;
    @NonNull public final String title;
    @NonNull public final Book.BookFormat format;
    @NonNull public final List<Chapter> chapters;
    /**
     * Block stream grouped by chapterId in the same order as {@link #chapters}.
     * Index aligns with chapters when iterating; lookup by chapterId for any chapter.
     * For PDF this still holds the parsed blocks; PdfTextImporter caller writes them
     * to file cache.
     */
    @NonNull public final java.util.Map<String, List<Block>> blocksByChapter;

    public ParseResult(@NonNull String bookId,
                       @NonNull String title,
                       @NonNull Book.BookFormat format,
                       @NonNull List<Chapter> chapters,
                       @NonNull java.util.Map<String, List<Block>> blocksByChapter) {
        this.bookId = bookId;
        this.title = title;
        this.format = format;
        this.chapters = chapters;
        this.blocksByChapter = blocksByChapter;
    }
}
