package reading.runyan.feature.reader;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.BackgroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;

import androidx.annotation.NonNull;

import java.util.List;

import reading.runyan.domain.model.Mark;

/**
 * Apply {@link Mark} list to a plain text and produce a Spannable suitable for
 * a TextView. Renders bold / italic / inline-code / link.
 */
public final class BlockTextRenderer {

    private BlockTextRenderer() {}

    @NonNull
    public static CharSequence render(@NonNull String text, @NonNull List<Mark> marks) {
        if (marks.isEmpty()) return text;
        SpannableString sp = new SpannableString(text);
        int len = text.length();
        for (Mark m : marks) {
            int start = clamp(m.start, 0, len);
            int end = clamp(m.end, start, len);
            if (start >= end) continue;
            switch (m.type) {
                case BOLD:
                    sp.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case ITALIC:
                    sp.setSpan(new StyleSpan(Typeface.ITALIC), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case CODE:
                    sp.setSpan(new TypefaceSpan("monospace"), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sp.setSpan(new BackgroundColorSpan(Color.parseColor("#ECE7DC")),
                            start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case LINK:
                    if (m.href != null && isSafeScheme(m.href)) {
                        sp.setSpan(new URLSpan(m.href), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
            }
        }
        return sp;
    }

    private static int clamp(int v, int lo, int hi) {
        if (v < lo) return lo;
        if (v > hi) return hi;
        return v;
    }

    private static boolean isSafeScheme(String href) {
        String l = href.toLowerCase();
        return l.startsWith("http://") || l.startsWith("https://") || l.startsWith("mailto:");
    }
}
