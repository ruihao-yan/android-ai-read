package reading.runyan.feature.reader;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class ChoicePopupMetricsTest {

    @Test
    public void visibleRows_capsAtFive() {
        assertEquals(0, ChoicePopupMetrics.visibleRows(0));
        assertEquals(3, ChoicePopupMetrics.visibleRows(3));
        assertEquals(5, ChoicePopupMetrics.visibleRows(8));
    }

    @Test
    public void popupWidth_usesLongestTextPlusHorizontalPadding() {
        assertEquals(120, ChoicePopupMetrics.popupWidth(100, 10, 80, 240));
    }

    @Test
    public void popupWidth_clampsToScreenMaximum() {
        assertEquals(160, ChoicePopupMetrics.popupWidth(220, 10, 80, 160));
    }

    @Test
    public void popupWidth_keepsUsableMinimum() {
        assertEquals(80, ChoicePopupMetrics.popupWidth(20, 10, 80, 160));
    }
}
