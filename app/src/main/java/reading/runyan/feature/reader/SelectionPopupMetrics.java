package reading.runyan.feature.reader;

public final class SelectionPopupMetrics {

    private SelectionPopupMetrics() {}

    public static Position position(int anchorX,
                                    int topY,
                                    int popupWidth,
                                    int popupHeight,
                                    int containerWidth,
                                    int margin,
                                    int gap) {
        int maxX = Math.max(margin, containerWidth - popupWidth - margin);
        int x = clamp(anchorX - popupWidth / 2, margin, maxX);
        int y = Math.max(margin, topY - popupHeight - gap);
        return new Position(x, y);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static final class Position {
        public final int x;
        public final int y;

        Position(int x, int y) {
            this.x = x;
            this.y = y;
        }
    }
}
