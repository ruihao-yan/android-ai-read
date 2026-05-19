package reading.runyan.data.importer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.PDPage;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDDestination;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import com.tom_roush.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import reading.runyan.domain.model.Block;
import reading.runyan.domain.model.Book;
import reading.runyan.domain.model.Chapter;

/**
 * PDF importer. Strategy:
 *   1. Open PDF via PdfBox-Android.
 *   2. Try outline-based chapter split (top-level outline items only).
 *      For each outline node compute [startPage, endPage).
 *   3. If no outline -> fall back to 30-pages-per-chapter.
 *   4. Per chapter: extract text page-by-page, normalize blank lines into
 *      paragraphs, attach pdfPage to each block.
 *   5. Whole document yields zero text -> NoTextLayerException
 *      (UI maps this to "暂不支持扫描版").
 *
 * The block list is returned via ParseResult; the caller is expected to write
 * each chapter's blocks to {@link reading.runyan.data.cache.PdfChapterCache}
 * and patch ChapterEntity.pdfCacheRelPath. We do not persist via Room here.
 */
public final class PdfTextImporter implements BookImporter {

    private static final int FALLBACK_PAGES_PER_CHAPTER = 30;

    @NonNull
    @Override
    public ParseResult parse(@NonNull InputStream in,
                             @NonNull String filename,
                             @NonNull String bookId,
                             @Nullable ProgressCallback progress) throws IOException {

        String defaultTitle = stripExtension(filename);

        try (PDDocument doc = PDDocument.load(in)) {
            int pageCount = doc.getNumberOfPages();
            if (pageCount <= 0) {
                throw new NoTextLayerException("PDF 无内容页");
            }

            List<Section> sections = readOutlineSections(doc, pageCount);
            if (sections.isEmpty()) {
                sections = fallbackSections(pageCount);
            }

            List<Chapter> chapters = new ArrayList<>(sections.size());
            Map<String, List<Block>> blocksByChapter = new LinkedHashMap<>();

            int totalChars = 0;

            for (int i = 0; i < sections.size(); i++) {
                Section s = sections.get(i);
                String chapterId = Chapter.makeId(bookId, i);
                List<Block> blocks = extractChapter(doc, s.startPage, s.endPage, chapterId);
                int chars = 0;
                for (Block b : blocks) chars += b.text.length();
                totalChars += chars;
                chapters.add(new Chapter(chapterId, bookId, i, s.title, blocks.size()));
                blocksByChapter.put(chapterId, blocks);
                if (progress != null) progress.onProgress((i + 1) * 100 / sections.size());
            }

            if (totalChars == 0) {
                throw new NoTextLayerException("PDF 文本层为空");
            }

            return new ParseResult(bookId, defaultTitle, Book.BookFormat.PDF, chapters, blocksByChapter);
        }
    }

    // ---------- chapter split ----------

    private static List<Section> readOutlineSections(PDDocument doc, int pageCount) {
        PDDocumentOutline outline = doc.getDocumentCatalog().getDocumentOutline();
        List<Section> out = new ArrayList<>();
        if (outline == null) return out;

        // Collect (title, startPage) for top-level items only.
        List<int[]> startPages = new ArrayList<>(); // index aligned with titles
        List<String> titles = new ArrayList<>();
        PDOutlineItem item = outline.getFirstChild();
        while (item != null) {
            int page = resolveOutlinePage(doc, item);
            if (page >= 0) {
                String t = item.getTitle();
                if (t == null || t.trim().isEmpty()) t = "章节 " + (startPages.size() + 1);
                titles.add(t.trim());
                startPages.add(new int[]{page});
            }
            item = item.getNextSibling();
        }
        if (titles.isEmpty()) return out;

        for (int i = 0; i < titles.size(); i++) {
            int start = startPages.get(i)[0];
            int end = (i + 1 < startPages.size()) ? startPages.get(i + 1)[0] : pageCount;
            if (end <= start) continue; // skip degenerate
            out.add(new Section(titles.get(i), start, end));
        }
        return out;
    }

    private static int resolveOutlinePage(PDDocument doc, PDOutlineItem item) {
        try {
            PDDestination dest = item.getDestination();
            if (dest instanceof PDPageDestination) {
                return ((PDPageDestination) dest).retrievePageNumber();
            }
            if (dest instanceof PDPageFitDestination) {
                return ((PDPageFitDestination) dest).retrievePageNumber();
            }
            if (dest instanceof PDPageXYZDestination) {
                return ((PDPageXYZDestination) dest).retrievePageNumber();
            }
            // Try via action (e.g. GoTo).
            PDPage page = item.findDestinationPage(doc);
            if (page != null) {
                return doc.getPages().indexOf(page);
            }
        } catch (Throwable ignored) {}
        return -1;
    }

    private static List<Section> fallbackSections(int pageCount) {
        List<Section> out = new ArrayList<>();
        int idx = 0;
        for (int start = 0; start < pageCount; start += FALLBACK_PAGES_PER_CHAPTER) {
            int end = Math.min(start + FALLBACK_PAGES_PER_CHAPTER, pageCount);
            out.add(new Section("第 " + (idx + 1) + " 章 · 第 " + (start + 1) + "-" + end + " 页",
                    start, end));
            idx++;
        }
        return out;
    }

    // ---------- per-chapter text extraction ----------

    private static List<Block> extractChapter(PDDocument doc,
                                              int startPage,
                                              int endPage,
                                              String chapterId) throws IOException {
        List<Block> blocks = new ArrayList<>();
        int ordinal = 0;
        PDFTextStripper stripper = new PDFTextStripper();
        for (int p = startPage; p < endPage; p++) {
            stripper.setStartPage(p + 1); // PDFTextStripper is 1-based
            stripper.setEndPage(p + 1);
            String pageText = stripper.getText(doc);
            if (pageText == null) continue;
            List<String> paragraphs = paragraphize(pageText);
            for (String para : paragraphs) {
                blocks.add(new Block(
                        Block.makeId(chapterId, ordinal),
                        chapterId, ordinal++,
                        Block.BlockType.PARAGRAPH,
                        para,
                        null,
                        p + 1));
            }
        }
        return blocks;
    }

    /**
     * Heuristic paragraph join: collapse single line breaks within a soft paragraph,
     * split at blank lines.
     */
    private static List<String> paragraphize(String pageText) {
        String normalized = pageText.replace("\r\n", "\n").replace('\r', '\n');
        String[] paras = normalized.split("\\n{2,}");
        List<String> out = new ArrayList<>();
        for (String para : paras) {
            // Within a paragraph, treat single \n as a soft break: replace with space
            // unless preceded by punctuation that suggests intentional line break.
            StringBuilder sb = new StringBuilder();
            String[] lines = para.split("\\n");
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                if (sb.length() > 0) sb.append(' ');
                sb.append(line);
            }
            String joined = sb.toString().trim();
            if (!joined.isEmpty()) out.add(joined);
        }
        return out;
    }

    // ---------- helpers ----------

    private static String stripExtension(String filename) {
        if (filename == null) return "Untitled";
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        String base = slash >= 0 ? filename.substring(slash + 1) : filename;
        int dot = base.lastIndexOf('.');
        return dot > 0 ? base.substring(0, dot) : base;
    }

    private static final class Section {
        final String title;
        final int startPage;
        final int endPage;
        Section(String title, int startPage, int endPage) {
            this.title = title;
            this.startPage = startPage;
            this.endPage = endPage;
        }
    }
}
