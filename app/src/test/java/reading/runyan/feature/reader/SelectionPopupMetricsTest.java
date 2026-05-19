package reading.runyan.feature.reader;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class SelectionPopupMetricsTest {

    @Test
    public void position_centersAboveSelectionAnchor() {
        SelectionPopupMetrics.Position p =
                SelectionPopupMetrics.position(200, 120, 100, 40, 360, 16, 8);

        assertEquals(150, p.x);
        assertEquals(72, p.y);
    }

    @Test
    public void position_clampsToHorizontalMargins() {
        SelectionPopupMetrics.Position left =
                SelectionPopupMetrics.position(10, 120, 100, 40, 360, 16, 8);
        SelectionPopupMetrics.Position right =
                SelectionPopupMetrics.position(350, 120, 100, 40, 360, 16, 8);

        assertEquals(16, left.x);
        assertEquals(244, right.x);
    }

    @Test
    public void position_keepsAboveTopMargin() {
        SelectionPopupMetrics.Position p =
                SelectionPopupMetrics.position(200, 20, 100, 40, 360, 16, 8);

        assertEquals(16, p.y);
    }
}
