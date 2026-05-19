package reading.runyan.feature.reader;

public final class TextSelectionRange {

    private static final int MAX_CHARS = 100;

    public final int start;
    public final int end;

    public TextSelectionRange(int start, int end) {
        this.start = start;
        this.end = end;
    }

    public static TextSelectionRange aroundOffset(String text, int offset) {
        int len = text.length();
        if (len == 0) return new TextSelectionRange(0, 0);
        int hit = clamp(offset, 0, len - 1);

        int start = 0;
        for (int i = hit - 1; i >= 0; i--) {
            if (isBoundaryAt(text, i)) {
                start = i + 1;
                break;
            }
        }
        start = skipLeadingWhitespace(text, start, hit);

        int end = len;
        for (int i = hit; i < len; i++) {
            if (isBoundaryAt(text, i)) {
                end = i + 1;
                break;
            }
        }

        if (end - start > MAX_CHARS) {
            if (hit - start >= MAX_CHARS) {
                start = Math.max(0, hit - MAX_CHARS + 1);
                start = skipLeadingWhitespace(text, start, hit);
            }
            end = Math.min(len, start + MAX_CHARS);
        }
        return normalized(start, end, len);
    }

    public TextSelectionRange withStart(String text, int start) {
        int nextStart = clamp(start, 0, text.length());
        if (nextStart >= end) nextStart = Math.max(0, end - 1);
        return normalized(nextStart, end, text.length());
    }

    public TextSelectionRange withEnd(String text, int end) {
        int nextEnd = clamp(end, 0, text.length());
        if (nextEnd <= start) nextEnd = Math.min(text.length(), start + 1);
        return normalized(start, nextEnd, text.length());
    }

    public String slice(String text) {
        TextSelectionRange r = normalized(start, end, text.length());
        return text.substring(r.start, r.end).trim();
    }

    private static boolean isBoundaryAt(String text, int index) {
        char c = text.charAt(index);
        if (c == '\n' || c == '\r' || c == '\uFF0C' || c == '\u3002') {
            return true;
        }
        if (c != ',' && c != '.') return false;
        char prev = index > 0 ? text.charAt(index - 1) : '\0';
        char next = index + 1 < text.length() ? text.charAt(index + 1) : '\0';
        return !(isAsciiTokenChar(prev) && isAsciiTokenChar(next));
    }

    private static boolean isAsciiTokenChar(char c) {
        return (c >= 'A' && c <= 'Z')
                || (c >= 'a' && c <= 'z')
                || (c >= '0' && c <= '9')
                || c == '_';
    }

    private static int skipLeadingWhitespace(String text, int start, int limit) {
        int i = start;
        while (i < limit && Character.isWhitespace(text.charAt(i))) i++;
        return i;
    }

    private static TextSelectionRange normalized(int start, int end, int len) {
        int s = clamp(start, 0, len);
        int e = clamp(end, 0, len);
        if (e < s) e = s;
        return new TextSelectionRange(s, e);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
