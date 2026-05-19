package reading.runyan.feature.reader;

final class ChoicePopupMetrics {

    private static final int MAX_VISIBLE_ROWS = 5;

    private ChoicePopupMetrics() {}

    static int visibleRows(int itemCount) {
        if (itemCount <= 0) return 0;
        return Math.min(MAX_VISIBLE_ROWS, itemCount);
    }

    static int popupWidth(int longestTextWidthPx,
                          int horizontalPaddingEachSidePx,
                          int minWidthPx,
                          int maxWidthPx) {
        int preferred = longestTextWidthPx + horizontalPaddingEachSidePx * 2;
        return Math.max(minWidthPx, Math.min(preferred, maxWidthPx));
    }
}
