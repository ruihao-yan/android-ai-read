package reading.runyan.data.importer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import reading.runyan.domain.model.Block;
import reading.runyan.domain.model.Book;
import reading.runyan.domain.model.Chapter;

/**
 * Plain text importer ported from legado's TextFile.kt strategy:
 *   1. Score each candidate regex by counting matches whose adjacent gap > 1000 chars.
 *   2. Pick the highest-scoring regex.
 *   3. If best score < 3 -> single virtual chapter.
 *   4. Otherwise split at each match line; pre-content -> "前言".
 *   5. Hard-split chapters longer than 100KB to keep RecyclerView responsive.
 */
public final class TxtImporter implements BookImporter {

    private static final int MIN_GAP = 1000;
    private static final int MIN_VALID_CHAPTERS = 3;
    private static final int MAX_CHAPTER_BYTES = 100 * 1024;

    /** Patterns ported from legado's defaultData/txtTocRule.json (selection of enabled rules). */
    private static final Pattern[] CANDIDATES = new Pattern[] {
            // R1: 第N章 / 节 / 卷 / 集（最常见）
            Pattern.compile(
                    "^[ \\t]{0,4}(?:序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|"
                  + "第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?"
                  + "\\s{0,4}(?:章|节(?!课)|卷|集(?![合和]))).{0,30}$",
                    Pattern.MULTILINE),
            // R2: Chapter / Section / Part / Episode N
            Pattern.compile(
                    "^[ \\t]{0,4}(?:[Cc]hapter|[Ss]ection|[Pp]art|[Ee]pisode)\\s{0,4}\\d{1,4}.{0,30}$",
                    Pattern.MULTILINE),
            // R3: 数字+分隔符+标题  e.g. "1、xxx"
            Pattern.compile(
                    "^[ \\t]{0,4}\\d{1,5}[:：,.， 、_—\\-].{1,30}$",
                    Pattern.MULTILINE),
            // R4: 卷N / 章N + 标题  e.g. "卷五 开源盛世"
            Pattern.compile(
                    "^[ \\t]{0,4}(?:序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|"
                  + "[卷章][\\d零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8})"
                  + "[ ]{0,4}.{0,30}$",
                    Pattern.MULTILINE),
            // R5: 特殊符号 + 第N章
            Pattern.compile(
                    "(?<=[\\s ])[【〔〖「『〈［\\[](?:第|[Cc]hapter)"
                  + "[\\d零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,10}[章节].{0,20}$",
                    Pattern.MULTILINE),
    };

    @NonNull
    @Override
    public ParseResult parse(@NonNull InputStream in,
                             @NonNull String filename,
                             @NonNull String bookId,
                             @Nullable ProgressCallback progress) throws IOException {

        String text = readAll(in);
        if (progress != null) progress.onProgress(50);
        String defaultTitle = stripExtension(filename);

        Pattern best = pickBestPattern(text);

        if (best == null) {
            if (progress != null) progress.onProgress(100);
            return singleChapter(text, bookId, defaultTitle);
        }

        // Collect match boundaries.
        List<Match> matches = new ArrayList<>();
        Matcher m = best.matcher(text);
        while (m.find()) {
            matches.add(new Match(m.start(), m.end(), text.substring(m.start(), m.end()).trim()));
        }
        if (matches.size() < MIN_VALID_CHAPTERS) {
            if (progress != null) progress.onProgress(100);
            return singleChapter(text, bookId, defaultTitle);
        }

        List<Chapter> chapters = new ArrayList<>();
        Map<String, List<Block>> blocksByChapter = new LinkedHashMap<>();

        // Optional 前言 chapter from any pre-match content.
        if (matches.get(0).start > 0) {
            String pre = text.substring(0, matches.get(0).start).trim();
            if (!pre.isEmpty()) {
                appendChapter(chapters, blocksByChapter, bookId, "前言", pre);
            }
        }

        for (int i = 0; i < matches.size(); i++) {
            Match cur = matches.get(i);
            int contentStart = cur.end;
            int contentEnd = (i + 1 < matches.size()) ? matches.get(i + 1).start : text.length();
            String body = text.substring(contentStart, contentEnd);
            appendChapter(chapters, blocksByChapter, bookId, cur.title, body);
            if (progress != null) progress.onProgress(50 + (i + 1) * 50 / matches.size());
        }

        return new ParseResult(bookId, defaultTitle, Book.BookFormat.TXT, chapters, blocksByChapter);
    }

    // ---------- helpers ----------

    private static Pattern pickBestPattern(String text) {
        Pattern best = null;
        int bestScore = 0;
        for (Pattern p : CANDIDATES) {
            int score = scorePattern(p, text);
            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return bestScore >= MIN_VALID_CHAPTERS ? best : null;
    }

    private static int scorePattern(Pattern p, String text) {
        Matcher m = p.matcher(text);
        int count = 0;
        int lastEnd = -MIN_GAP - 1;
        while (m.find()) {
            if (m.start() - lastEnd > MIN_GAP) {
                count++;
                lastEnd = m.end();
            }
        }
        return count;
    }

    /**
     * Append a chapter; split body into PARAGRAPH blocks; if chapter byte size
     * exceeds {@link #MAX_CHAPTER_BYTES}, split into "title(1)", "title(2)"...
     * sub-chapters by paragraph chunks.
     */
    private static void appendChapter(List<Chapter> chapters,
                                      Map<String, List<Block>> blocksByChapter,
                                      String bookId,
                                      String title,
                                      String body) {
        List<String> paragraphs = splitParagraphs(body);
        if (paragraphs.isEmpty()) return;

        // Estimate size (UTF-8 byte length is roughly char-length * 3 for CJK).
        int totalBytes = body.getBytes(StandardCharsets.UTF_8).length;
        if (totalBytes <= MAX_CHAPTER_BYTES) {
            addChapterEntry(chapters, blocksByChapter, bookId, title, paragraphs);
            return;
        }

        // Hard split: greedily fill sub-chapters up to MAX_CHAPTER_BYTES.
        List<String> bucket = new ArrayList<>();
        int bucketBytes = 0;
        int subIndex = 1;
        for (String para : paragraphs) {
            int b = para.getBytes(StandardCharsets.UTF_8).length;
            if (!bucket.isEmpty() && bucketBytes + b > MAX_CHAPTER_BYTES) {
                addChapterEntry(chapters, blocksByChapter, bookId,
                        title + "(" + subIndex + ")", bucket);
                subIndex++;
                bucket = new ArrayList<>();
                bucketBytes = 0;
            }
            bucket.add(para);
            bucketBytes += b;
        }
        if (!bucket.isEmpty()) {
            addChapterEntry(chapters, blocksByChapter, bookId,
                    title + "(" + subIndex + ")", bucket);
        }
    }

    private static void addChapterEntry(List<Chapter> chapters,
                                        Map<String, List<Block>> blocksByChapter,
                                        String bookId,
                                        String title,
                                        List<String> paragraphs) {
        int ordinal = chapters.size();
        String chapterId = Chapter.makeId(bookId, ordinal);
        List<Block> blocks = new ArrayList<>(paragraphs.size());
        for (int i = 0; i < paragraphs.size(); i++) {
            blocks.add(new Block(
                    Block.makeId(chapterId, i),
                    chapterId, i,
                    Block.BlockType.PARAGRAPH,
                    paragraphs.get(i),
                    null, null));
        }
        chapters.add(new Chapter(chapterId, bookId, ordinal, title, blocks.size()));
        blocksByChapter.put(chapterId, blocks);
    }

    private static ParseResult singleChapter(String text, String bookId, String title) {
        List<Chapter> chapters = new ArrayList<>();
        Map<String, List<Block>> blocksByChapter = new LinkedHashMap<>();
        appendChapter(chapters, blocksByChapter, bookId, "全文", text);
        return new ParseResult(bookId, title, Book.BookFormat.TXT, chapters, blocksByChapter);
    }

    /** Split by blank-line paragraphs; trim; drop empties. */
    private static List<String> splitParagraphs(String body) {
        List<String> out = new ArrayList<>();
        // Normalize newlines, then split on 2+ newlines.
        String[] paras = body.replace("\r\n", "\n").replace('\r', '\n').split("\\n{2,}");
        for (String p : paras) {
            String trimmed = p.trim();
            if (!trimmed.isEmpty()) out.add(trimmed);
        }
        return out;
    }

    private static String stripExtension(String filename) {
        if (filename == null) return "Untitled";
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        String base = slash >= 0 ? filename.substring(slash + 1) : filename;
        int dot = base.lastIndexOf('.');
        return dot > 0 ? base.substring(0, dot) : base;
    }

    private static String readAll(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
        }
        return sb.toString();
    }

    private static final class Match {
        final int start;
        final int end;
        final String title;
        Match(int start, int end, String title) {
            this.start = start;
            this.end = end;
            this.title = title;
        }
    }
}
