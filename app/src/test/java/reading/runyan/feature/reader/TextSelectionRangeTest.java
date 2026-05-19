package reading.runyan.feature.reader;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class TextSelectionRangeTest {

    @Test
    public void aroundOffset_selectsToNextChineseComma() {
        String text = "另一方面，坚持\"一个工作例子一节\"的策略有一个很大的好处。后文";

        TextSelectionRange range = TextSelectionRange.aroundOffset(text, 1);

        assertEquals("另一方面，", range.slice(text));
    }

    @Test
    public void aroundOffset_startsAfterPreviousBoundary() {
        String text = "前一句。另一方面，坚持策略。";

        TextSelectionRange range = TextSelectionRange.aroundOffset(text, text.indexOf("坚持"));

        assertEquals("坚持策略。", range.slice(text));
    }

    @Test
    public void aroundOffset_doesNotUseCodeIdentifierDotAsSentenceBoundary() {
        String text = "d2l.plt.xlabel('x1')\n接下来，可以看到。";

        TextSelectionRange range = TextSelectionRange.aroundOffset(text, text.indexOf("可以"));

        assertEquals("可以看到。", range.slice(text));
    }

    @Test
    public void aroundOffset_capsLongSelectionsAtOneHundredChars() {
        String text = "开头，" + repeat("很长", 70) + "。";

        TextSelectionRange range = TextSelectionRange.aroundOffset(text, 4);

        assertEquals(100, range.end - range.start);
    }

    @Test
    public void dragRange_canShrinkBothSides() {
        String text = "另一方面，坚持策略。";
        TextSelectionRange range = TextSelectionRange.aroundOffset(text, 1)
                .withStart(text, 2)
                .withEnd(text, 5);

        assertEquals("方面，", range.slice(text));
    }

    private static String repeat(String s, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) sb.append(s);
        return sb.toString();
    }
}
