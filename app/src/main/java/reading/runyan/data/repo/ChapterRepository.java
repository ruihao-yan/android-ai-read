package reading.runyan.data.repo;

import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.util.ArrayList;
import java.util.List;

import reading.runyan.data.cache.PdfChapterCache;
import reading.runyan.data.db.BlockDao;
import reading.runyan.data.db.ChapterDao;
import reading.runyan.data.db.converters.InlineMarksConverter;
import reading.runyan.data.entity.BlockEntity;
import reading.runyan.data.entity.ChapterEntity;
import reading.runyan.domain.model.Block;
import reading.runyan.domain.model.Chapter;

/**
 * blocksOf dispatches by chapter source:
 *   pdfCacheRelPath != null → read from PdfChapterCache (PDF)
 *   else                    → read from blocks table (MD/TXT)
 */
public final class ChapterRepository {

    private final ChapterDao chapterDao;
    private final BlockDao blockDao;
    private final PdfChapterCache pdfCache;

    public ChapterRepository(ChapterDao chapterDao,
                             BlockDao blockDao,
                             PdfChapterCache pdfCache) {
        this.chapterDao = chapterDao;
        this.blockDao = blockDao;
        this.pdfCache = pdfCache;
    }

    @WorkerThread
    public List<Chapter> chaptersOfBook(String bookId) {
        List<ChapterEntity> entities = chapterDao.findByBook(bookId);
        List<Chapter> out = new ArrayList<>(entities.size());
        for (ChapterEntity e : entities) out.add(toDomain(e));
        return out;
    }

    @WorkerThread
    @Nullable
    public Chapter findChapterById(String id) {
        ChapterEntity e = chapterDao.findById(id);
        return e == null ? null : toDomain(e);
    }

    @WorkerThread
    public List<Block> blocksOf(Chapter chapter) {
        ChapterEntity entity = chapterDao.findById(chapter.id);
        if (entity == null) return new ArrayList<>();
        if (entity.pdfCacheRelPath != null) {
            return pdfCache.read(entity.pdfCacheRelPath, chapter.id);
        }
        List<BlockEntity> rows = blockDao.findByChapter(chapter.id);
        List<Block> out = new ArrayList<>(rows.size());
        for (BlockEntity be : rows) {
            Block.BlockType type;
            try {
                type = Block.BlockType.valueOf(be.type);
            } catch (IllegalArgumentException ex) {
                type = Block.BlockType.PARAGRAPH;
            }
            out.add(new Block(
                    be.id,
                    be.chapterId,
                    be.ordinal,
                    type,
                    be.text,
                    InlineMarksConverter.fromJson(be.inlineMarksJson),
                    null));
        }
        return out;
    }

    private static Chapter toDomain(ChapterEntity e) {
        return new Chapter(e.id, e.bookId, e.ordinal, e.title, e.blockCount);
    }
}
