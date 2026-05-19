package reading.runyan.data.importer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import reading.runyan.domain.model.Block;
import reading.runyan.domain.model.Book;
import reading.runyan.domain.model.Chapter;
import reading.runyan.domain.model.Mark;

/**
 * Parse Markdown via commonmark-java (transitive from Markwon core).
 *
 * Chapter rule:
 *   H1 count == 1 → use H2 as chapter boundary
 *   H1 count >= 2 → use H1
 *   no H1 nor H2  → single virtual chapter ("全文" / filename)
 *
 * The boundary heading itself becomes the chapter's first block (HEADING_*).
 * Content before any boundary heading goes to a leading "前言" chapter.
 */
public final class MdImporter implements BookImporter {

    @NonNull
    @Override
    public ParseResult parse(@NonNull InputStream in,
                             @NonNull String filename,
                             @NonNull String bookId,
                             @Nullable ProgressCallback progress) throws IOException {

        String md = readAll(in, progress); // 0-80%
        Parser parser = Parser.builder().build();
        Node root = parser.parse(md);
        if (progress != null) progress.onProgress(90);

        // Pass 1: decide boundary level (H1 if >=2 H1; else H2 if any; else none).
        int h1Count = countHeadings(root, 1);
        int h2Count = countHeadings(root, 2);
        int boundaryLevel;
        if (h1Count >= 2) {
            boundaryLevel = 1;
        } else if (h2Count >= 1) {
            boundaryLevel = 2;
        } else {
            boundaryLevel = -1; // no chaptering
        }

        String defaultTitle = stripExtension(filename);

        // Pass 2: walk top-level children, group blocks by chapter.
        List<Chapter> chapters = new ArrayList<>();
        Map<String, List<Block>> blocksByChapter = new LinkedHashMap<>();

        // Buffer for the current chapter; flushed when boundary heading hit.
        String currentChapterId = null;
        String currentChapterTitle = null;
        List<Block> currentBlocks = new ArrayList<>();

        Node child = root.getFirstChild();
        while (child != null) {
            Node next = child.getNext();

            boolean isBoundary = boundaryLevel > 0
                    && child instanceof Heading
                    && ((Heading) child).getLevel() == boundaryLevel;

            if (isBoundary) {
                // Flush previous chapter if any.
                if (currentChapterId != null) {
                    chapters.add(new Chapter(
                            currentChapterId, bookId,
                            chapters.size(),
                            currentChapterTitle,
                            currentBlocks.size()));
                    blocksByChapter.put(currentChapterId, currentBlocks);
                }

                // Open new chapter.
                int newOrdinal = chapters.size();
                currentChapterId = Chapter.makeId(bookId, newOrdinal);
                currentChapterTitle = headingText((Heading) child);
                currentBlocks = new ArrayList<>();
                // Heading itself becomes block 0 of the new chapter.
                currentBlocks.add(toHeadingBlock((Heading) child, currentChapterId, 0));
            } else {
                // First content before any boundary → open implicit "前言" chapter.
                if (currentChapterId == null) {
                    int newOrdinal = chapters.size();
                    currentChapterId = Chapter.makeId(bookId, newOrdinal);
                    currentChapterTitle = boundaryLevel > 0 ? "前言" : defaultTitle;
                    currentBlocks = new ArrayList<>();
                }
                List<Block> generated = nodeToBlocks(child, currentChapterId, currentBlocks.size());
                currentBlocks.addAll(generated);
            }
            child = next;
        }

        // Flush trailing chapter.
        if (currentChapterId != null) {
            chapters.add(new Chapter(
                    currentChapterId, bookId,
                    chapters.size(),
                    currentChapterTitle,
                    currentBlocks.size()));
            blocksByChapter.put(currentChapterId, currentBlocks);
        }

        // Title preference: first H1 text > filename.
        String bookTitle = firstHeadingText(root, 1);
        if (bookTitle == null || bookTitle.isEmpty()) bookTitle = defaultTitle;

        return new ParseResult(bookId, bookTitle, Book.BookFormat.MD, chapters, blocksByChapter);
    }

    // ---------- helpers ----------

    private static int countHeadings(Node root, int level) {
        int[] count = {0};
        root.accept(new AbstractVisitor() {
            @Override
            public void visit(Heading heading) {
                if (heading.getLevel() == level) count[0]++;
                visitChildren(heading);
            }
        });
        return count[0];
    }

    private static String firstHeadingText(Node root, int level) {
        Node n = root.getFirstChild();
        while (n != null) {
            if (n instanceof Heading && ((Heading) n).getLevel() == level) {
                return headingText((Heading) n);
            }
            n = n.getNext();
        }
        return null;
    }

    private static Block toHeadingBlock(Heading h, String chapterId, int ordinal) {
        Block.BlockType type;
        switch (h.getLevel()) {
            case 1: type = Block.BlockType.HEADING_1; break;
            case 2: type = Block.BlockType.HEADING_2; break;
            default: type = Block.BlockType.HEADING_3; break;
        }
        TextWithMarks twm = collectInline(h);
        return new Block(
                Block.makeId(chapterId, ordinal),
                chapterId, ordinal,
                type,
                twm.text,
                twm.marks,
                null);
    }

    /**
     * Convert a top-level CommonMark node into one or more Block(s).
     * Lists expand into LIST_ITEM blocks. Code blocks become CODE.
     * Paragraphs / quotes become PARAGRAPH / QUOTE.
     */
    private static List<Block> nodeToBlocks(Node node, String chapterId, int startOrdinal) {
        List<Block> out = new ArrayList<>();
        if (node instanceof Heading) {
            // Non-boundary heading: keep as HEADING_2/3 inline in chapter.
            out.add(toHeadingBlock((Heading) node, chapterId, startOrdinal));
        } else if (node instanceof Paragraph) {
            TextWithMarks twm = collectInline(node);
            // An image-only paragraph becomes IMAGE_REF placeholder.
            if (isImageOnly(node)) {
                Image img = (Image) node.getFirstChild();
                String alt = textOf(img);
                List<Mark> marks = new ArrayList<>();
                if (img.getDestination() != null) {
                    marks.add(new Mark(0, alt.length(), Mark.MarkType.LINK, img.getDestination()));
                }
                out.add(new Block(
                        Block.makeId(chapterId, startOrdinal),
                        chapterId, startOrdinal,
                        Block.BlockType.IMAGE_REF,
                        alt, marks, null));
            } else {
                out.add(new Block(
                        Block.makeId(chapterId, startOrdinal),
                        chapterId, startOrdinal,
                        Block.BlockType.PARAGRAPH,
                        twm.text, twm.marks, null));
            }
        } else if (node instanceof BlockQuote) {
            TextWithMarks twm = collectInline(node);
            out.add(new Block(
                    Block.makeId(chapterId, startOrdinal),
                    chapterId, startOrdinal,
                    Block.BlockType.QUOTE,
                    twm.text, twm.marks, null));
        } else if (node instanceof FencedCodeBlock) {
            String code = ((FencedCodeBlock) node).getLiteral();
            out.add(new Block(
                    Block.makeId(chapterId, startOrdinal),
                    chapterId, startOrdinal,
                    Block.BlockType.CODE,
                    code == null ? "" : code, null, null));
        } else if (node instanceof IndentedCodeBlock) {
            String code = ((IndentedCodeBlock) node).getLiteral();
            out.add(new Block(
                    Block.makeId(chapterId, startOrdinal),
                    chapterId, startOrdinal,
                    Block.BlockType.CODE,
                    code == null ? "" : code, null, null));
        } else if (node instanceof BulletList || node instanceof OrderedList) {
            int idx = startOrdinal;
            Node li = node.getFirstChild();
            while (li != null) {
                if (li instanceof ListItem) {
                    TextWithMarks twm = collectInline(li);
                    out.add(new Block(
                            Block.makeId(chapterId, idx),
                            chapterId, idx++,
                            Block.BlockType.LIST_ITEM,
                            twm.text, twm.marks, null));
                }
                li = li.getNext();
            }
        }
        return out;
    }

    private static boolean isImageOnly(Node paragraph) {
        Node first = paragraph.getFirstChild();
        return first instanceof Image && first.getNext() == null;
    }

    /**
     * Walk inline children, building plain text + offset-based Mark list.
     * Bold / italic / inline code / link recognized.
     */
    private static TextWithMarks collectInline(Node container) {
        StringBuilder sb = new StringBuilder();
        List<Mark> marks = new ArrayList<>();
        appendInline(container, sb, marks);
        return new TextWithMarks(sb.toString(), marks);
    }

    private static void appendInline(Node container, StringBuilder sb, List<Mark> marks) {
        Node n = container.getFirstChild();
        while (n != null) {
            int start = sb.length();
            if (n instanceof Text) {
                sb.append(((Text) n).getLiteral());
            } else if (n instanceof StrongEmphasis) {
                appendInline(n, sb, marks);
                marks.add(Mark.of(start, sb.length(), Mark.MarkType.BOLD));
            } else if (n instanceof Emphasis) {
                appendInline(n, sb, marks);
                marks.add(Mark.of(start, sb.length(), Mark.MarkType.ITALIC));
            } else if (n instanceof Code) {
                sb.append(((Code) n).getLiteral());
                marks.add(Mark.of(start, sb.length(), Mark.MarkType.CODE));
            } else if (n instanceof Link) {
                appendInline(n, sb, marks);
                String href = ((Link) n).getDestination();
                marks.add(Mark.link(start, sb.length(), href == null ? "" : href));
            } else if (n instanceof Image) {
                String alt = textOf(n);
                sb.append(alt);
            } else if (n instanceof SoftLineBreak) {
                sb.append('\n');
            } else {
                appendInline(n, sb, marks);
            }
            n = n.getNext();
        }
    }

    private static String headingText(Heading h) {
        StringBuilder sb = new StringBuilder();
        Node n = h.getFirstChild();
        while (n != null) {
            sb.append(textOf(n));
            n = n.getNext();
        }
        return sb.toString().trim();
    }

    private static String textOf(Node n) {
        StringBuilder sb = new StringBuilder();
        if (n instanceof Text) sb.append(((Text) n).getLiteral());
        else {
            Node c = n.getFirstChild();
            while (c != null) {
                sb.append(textOf(c));
                c = c.getNext();
            }
        }
        return sb.toString();
    }

    private static String stripExtension(String filename) {
        if (filename == null) return "Untitled";
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        String base = slash >= 0 ? filename.substring(slash + 1) : filename;
        int dot = base.lastIndexOf('.');
        return dot > 0 ? base.substring(0, dot) : base;
    }

    private static String readAll(InputStream in, @Nullable ProgressCallback progress) throws IOException {
        // Read into byte array first to get total size for progress.
        byte[] bytes = in.readAllBytes();
        if (progress != null) progress.onProgress(80);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static final class TextWithMarks {
        final String text;
        final List<Mark> marks;
        TextWithMarks(String text, List<Mark> marks) {
            this.text = text;
            this.marks = marks;
        }
    }
}
