package reading.runyan.data.repo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import reading.runyan.data.db.AppDatabase;
import reading.runyan.data.db.BlockDao;
import reading.runyan.data.db.BookDao;
import reading.runyan.data.db.ChapterDao;
import reading.runyan.data.db.converters.InlineMarksConverter;
import reading.runyan.data.entity.BlockEntity;
import reading.runyan.data.entity.BookEntity;
import reading.runyan.data.entity.ChapterEntity;
import reading.runyan.data.importer.ParseResult;
import reading.runyan.domain.model.Block;
import reading.runyan.domain.model.Book;
import reading.runyan.domain.model.Chapter;

/**
 * Read / write façade over BookDao / ChapterDao / BlockDao.
 * Methods are blocking; call from io executor.
 */
public final class BookRepository {

    private final AppDatabase db;
    private final BookDao bookDao;
    private final ChapterDao chapterDao;
    private final BlockDao blockDao;

    public BookRepository(AppDatabase db) {
        this.db = db;
        this.bookDao = db.bookDao();
        this.chapterDao = db.chapterDao();
        this.blockDao = db.blockDao();
    }

    @WorkerThread
    @Nullable
    public Book findById(String id) {
        BookEntity e = bookDao.findById(id);
        return e == null ? null : toDomain(e);
    }

    @WorkerThread
    public List<Book> recent(int limit) {
        List<BookEntity> entities = bookDao.findRecent(limit);
        List<Book> out = new ArrayList<>(entities.size());
        for (BookEntity e : entities) out.add(toDomain(e));
        return out;
    }

    @WorkerThread
    public List<Book> all() {
        List<BookEntity> entities = bookDao.findAllByLastRead();
        List<Book> out = new ArrayList<>(entities.size());
        for (BookEntity e : entities) out.add(toDomain(e));
        return out;
    }

    @WorkerThread
    public void deleteBook(String id) {
        bookDao.deleteById(id); // CASCADE deletes chapters + blocks
    }

    @WorkerThread
    public void touchLastReadAt(String id, long timestamp) {
        bookDao.touchLastReadAt(id, timestamp);
    }

    @WorkerThread
    public void updatePosition(String id, String chapterId, int blockOrdinal, int offsetPx) {
        bookDao.updatePosition(id, chapterId, blockOrdinal, offsetPx);
    }

    /**
     * Persist a parsed book in a single transaction:
     *   books row + chapters rows + (for MD/TXT) blocks rows.
     * For PDF the caller must additionally write per-chapter cache files and
     * patch ChapterEntity.pdfCacheRelPath via {@link ChapterDao#insertAll};
     * this method already inserts chapter rows, so PDF callers must overwrite
     * those rows after writing cache files (insertAll uses REPLACE).
     */
    @WorkerThread
    public void persist(final ParseResult result, final String sourceUri) {
        final long now = System.currentTimeMillis();
        db.runInTransaction(() -> {
            BookEntity be = new BookEntity();
            be.id = result.bookId;
            be.title = result.title;
            be.format = result.format.name();
            be.sourceUri = sourceUri;
            be.importedAt = now;
            be.lastReadAt = now;
            // Position defaults: first chapter, ordinal 0, offset 0.
            if (!result.chapters.isEmpty()) {
                be.lastChapterId = result.chapters.get(0).id;
            }
            be.lastBlockOrdinal = 0;
            be.lastBlockOffsetPx = 0;
            bookDao.insert(be);

            List<ChapterEntity> chapterEntities = new ArrayList<>(result.chapters.size());
            for (Chapter c : result.chapters) {
                ChapterEntity ce = new ChapterEntity();
                ce.id = c.id;
                ce.bookId = c.bookId;
                ce.ordinal = c.ordinal;
                ce.title = c.title;
                ce.blockCount = c.blockCount;
                ce.pdfCacheRelPath = null; // PDF caller patches later
                chapterEntities.add(ce);
            }
            chapterDao.insertAll(chapterEntities);

            // For MD/TXT, write blocks. PDF blocks live in file cache, not Room.
            if (result.format != Book.BookFormat.PDF) {
                List<BlockEntity> blockEntities = new ArrayList<>();
                for (Map.Entry<String, List<Block>> entry : result.blocksByChapter.entrySet()) {
                    for (Block b : entry.getValue()) {
                        BlockEntity row = new BlockEntity();
                        row.id = b.id;
                        row.chapterId = b.chapterId;
                        row.ordinal = b.ordinal;
                        row.type = b.type.name();
                        row.text = b.text;
                        row.inlineMarksJson = InlineMarksConverter.toJson(b.inlineMarks);
                        blockEntities.add(row);
                    }
                }
                if (!blockEntities.isEmpty()) {
                    blockDao.insertAll(blockEntities);
                }
            }
        });
    }

    @WorkerThread
    public void insertChapterEntities(List<ChapterEntity> chapters) {
        chapterDao.insertAll(chapters);
    }

    /**
     * PDF-specific persistence: same transaction as {@link #persist}, but for
     * each chapter additionally writes the block list to a PDF cache file and
     * patches ChapterEntity.pdfCacheRelPath.
     *
     * Cache file IO happens outside the Room transaction (file system can fail
     * independently), but chapter rows are re-inserted with REPLACE so the
     * end state is consistent: every chapter row carries its cache path.
     */
    @WorkerThread
    public void persistPdf(final ParseResult result,
                           final String sourceUri,
                           final reading.runyan.data.cache.PdfChapterCache cache) throws java.io.IOException {
        // Step 1: insert book + chapters (PDF skips blocks via persist()).
        persist(result, sourceUri);

        // Step 2: write cache files + update chapter rows with pdfCacheRelPath.
        List<ChapterEntity> patched = new ArrayList<>(result.chapters.size());
        for (Chapter c : result.chapters) {
            String relPath = cache.relPathFor(result.bookId, c.ordinal);
            List<reading.runyan.domain.model.Block> blocks = result.blocksByChapter.get(c.id);
            if (blocks == null) blocks = new ArrayList<>();
            cache.write(relPath, blocks);

            ChapterEntity ce = new ChapterEntity();
            ce.id = c.id;
            ce.bookId = c.bookId;
            ce.ordinal = c.ordinal;
            ce.title = c.title;
            ce.blockCount = c.blockCount;
            ce.pdfCacheRelPath = relPath;
            patched.add(ce);
        }
        chapterDao.insertAll(patched); // REPLACE -> path applied
    }

    @WorkerThread
    public void updateChatState(@NonNull String bookId,
                                @Nullable String providerId,
                                @Nullable String modelId,
                                @Nullable String thinkingLevel) {
        bookDao.updateChatState(bookId, providerId, modelId, thinkingLevel);
    }

    private static Book toDomain(BookEntity e) {
        Book.BookFormat fmt;
        try {
            fmt = Book.BookFormat.valueOf(e.format);
        } catch (IllegalArgumentException ex) {
            fmt = Book.BookFormat.TXT;
        }
        return new Book(
                e.id,
                e.title,
                fmt,
                e.sourceUri,
                e.importedAt,
                e.lastReadAt,
                e.lastChapterId,
                e.lastBlockOrdinal,
                e.lastBlockOffsetPx,
                e.currentProviderId,
                e.currentModelId,
                e.currentThinkingLevel);
    }
}
