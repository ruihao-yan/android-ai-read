package reading.runyan.feature.reader;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroup.MarginLayoutParams;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import reading.runyan.R;
import reading.runyan.domain.model.Block;

/**
 * BlockType-aware adapter. Single underlying layout (item_block_text); we
 * mutate textSize, typeface, paddings, background per BlockType in onBind.
 *
 * Visual goals (loose match to shared.css):
 *   HEADING_1 : 24sp bold,    margins 16/16
 *   HEADING_2 : 18sp bold,    margins 26/16
 *   HEADING_3 : 16sp bold,    margins 18/12
 *   PARAGRAPH : 18sp serif,   margins 0/16
 *   LIST_ITEM : 18sp serif,   indent + bullet prefix
 *   QUOTE     : 16sp serif,   left bg + padding
 *   CODE      : 13sp mono,    full bg + padding
 *   IMAGE_REF : 13sp,         bracketed alt placeholder
 */
public final class BlockAdapter extends ListAdapter<Block, BlockAdapter.VH> {

    public interface OnBlockSelectionChange {
        /** Called when text selection changes. coords are in screen-relative pixels. */
        void onBlockSelectionChange(@NonNull Block block,
                                    @NonNull String selectedText,
                                    int xOnScreen,
                                    int yOnScreen,
                                    int startHandleXOnScreen,
                                    int startHandleYOnScreen,
                                    int startHandleHeight,
                                    int endHandleXOnScreen,
                                    int endHandleYOnScreen,
                                    int endHandleHeight,
                                    boolean showPopover);
    }

    @androidx.annotation.Nullable
    private OnBlockSelectionChange selectionListener;
    @androidx.annotation.Nullable
    private String selectedBlockId;
    @androidx.annotation.Nullable
    private TextSelectionRange selectedRange;

    public BlockAdapter() {
        super(DIFF);
    }

    public void setSelectionListener(@androidx.annotation.Nullable OnBlockSelectionChange l) {
        this.selectionListener = l;
    }

    public void clearSelection() {
        String old = selectedBlockId;
        selectedBlockId = null;
        selectedRange = null;
        notifyBlockChanged(old);
    }

    public boolean updateSelectionFromScreen(@NonNull RecyclerView rv,
                                             float rawX,
                                             float rawY,
                                             int edge,
                                             boolean showPopover) {
        if (selectedBlockId == null || selectedRange == null || edge == 0) return false;
        for (int i = 0; i < rv.getChildCount(); i++) {
            View child = rv.getChildAt(i);
            RecyclerView.ViewHolder holder = rv.getChildViewHolder(child);
            if (!(holder instanceof VH)) continue;
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION || pos >= getItemCount()) continue;
            Block block = getItem(pos);
            if (!selectedBlockId.equals(block.id)) continue;

            TextView tv = ((VH) holder).text;
            int[] loc = new int[2];
            tv.getLocationOnScreen(loc);
            updateDraggedSelection(block, tv, edge, rawX - loc[0], rawY - loc[1], showPopover);
            return true;
        }
        return false;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_block_text, parent, false);
        return new VH(v);
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type.ordinal();
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Block b = getItem(position);
        TextView tv = holder.text;
        applyStyle(tv, b);
        if (selectedBlockId != null && selectedBlockId.equals(b.id) && selectedRange != null) {
            applySelectedRange(tv, selectedRange);
        }
        if (selectionListener != null) {
            wireSelection(holder, b);
        } else {
            holder.text.setOnTouchListener(null);
            holder.text.setOnLongClickListener(null);
            holder.itemView.setOnLongClickListener(null);
        }
    }

    private void wireSelection(@NonNull VH holder, @NonNull Block block) {
        TextView tv = holder.text;
        holder.itemView.setOnLongClickListener(null);
        tv.setOnTouchListener((v, ev) -> handleSelectionTouch(holder, block, ev));
        tv.setOnLongClickListener(v -> {
            startSelection(block, tv, holder.lastTouchX, holder.lastTouchY);
            return true;
        });
    }

    private boolean handleSelectionTouch(@NonNull VH holder,
                                         @NonNull Block block,
                                         @NonNull MotionEvent ev) {
        TextView tv = holder.text;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                holder.lastTouchX = ev.getX();
                holder.lastTouchY = ev.getY();
                if (selectedBlockId != null && selectedBlockId.equals(block.id)
                        && selectedRange != null) {
                    holder.dragEdge = dragEdgeFor(tv, selectedRange, ev.getX(), ev.getY());
                    if (holder.dragEdge != 0) {
                        tv.getParent().requestDisallowInterceptTouchEvent(true);
                        notifySelectionChanged(block, tv, selectedRange, false);
                        return true;
                    }
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (holder.dragEdge == 0 || selectedRange == null
                        || selectedBlockId == null || !selectedBlockId.equals(block.id)) {
                    return false;
                }
                updateDraggedSelection(block, tv, holder.dragEdge, ev.getX(), ev.getY(), false);
                return true;
            case MotionEvent.ACTION_UP:
                if (holder.dragEdge != 0) {
                    updateDraggedSelection(block, tv, holder.dragEdge, ev.getX(), ev.getY(), true);
                    holder.dragEdge = 0;
                    tv.getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                }
                return false;
            case MotionEvent.ACTION_CANCEL:
                if (holder.dragEdge != 0) {
                    holder.dragEdge = 0;
                    tv.getParent().requestDisallowInterceptTouchEvent(false);
                    if (selectedRange != null) notifySelectionChanged(block, tv, selectedRange, true);
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    private void startSelection(@NonNull Block block,
                                @NonNull TextView tv,
                                float x,
                                float y) {
        String text = tv.getText().toString();
        TextSelectionRange range = TextSelectionRange.aroundOffset(text,
                offsetForTouch(tv, x, y));
        String oldBlockId = selectedBlockId;
        selectedBlockId = block.id;
        selectedRange = range;
        if (oldBlockId != null && !oldBlockId.equals(block.id)) {
            notifyBlockChanged(oldBlockId);
        }
        notifySelectionChanged(block, tv, range, true);
        applyStyle(tv, block);
        applySelectedRange(tv, range);
    }

    private void updateDraggedSelection(@NonNull Block block,
                                        @NonNull TextView tv,
                                        int edge,
                                        float x,
                                        float y,
                                        boolean showPopover) {
        if (selectedRange == null) return;
        String text = tv.getText().toString();
        int offset = offsetForTouch(tv, x, y);
        selectedRange = edge < 0
                ? selectedRange.withStart(text, offset)
                : selectedRange.withEnd(text, offset + 1);
        notifySelectionChanged(block, tv, selectedRange, showPopover);
        applyStyle(tv, block);
        applySelectedRange(tv, selectedRange);
    }

    private void notifySelectionChanged(@NonNull Block block,
                                        @NonNull TextView tv,
                                        @NonNull TextSelectionRange range,
                                        boolean showPopover) {
        if (selectionListener == null) return;
        int[] loc = new int[2];
        tv.getLocationOnScreen(loc);
        int[] start = handleBounds(tv, range.start, loc);
        int[] end = handleBounds(tv, range.end, loc);
        int[] firstLine = firstLineSelectionAnchor(tv, range, loc);
        selectionListener.onBlockSelectionChange(
                block,
                range.slice(tv.getText().toString()),
                firstLine[0],
                firstLine[1],
                start[0],
                start[1],
                start[2],
                end[0],
                end[1],
                end[2],
                showPopover);
    }

    private static int dragEdgeFor(@NonNull TextView tv,
                                   @NonNull TextSelectionRange range,
                                   float x,
                                   float y) {
        int start = range.start;
        int end = range.end;
        int hit = offsetForTouch(tv, x, y);
        if (hit < start - 1 || hit > end + 1) return 0;
        return Math.abs(hit - start) <= Math.abs(end - hit) ? -1 : 1;
    }

    private static int offsetForTouch(@NonNull TextView tv, float x, float y) {
        return tv.getOffsetForPosition(x, y);
    }

    @NonNull
    private static int[] handleBounds(@NonNull TextView tv, int offset, @NonNull int[] loc) {
        Layout layout = tv.getLayout();
        if (layout == null) {
            return new int[] { loc[0], loc[1], tv.getLineHeight() };
        }
        int safeOffset = Math.max(0, Math.min(offset, tv.getText().length()));
        int line = layout.getLineForOffset(safeOffset);
        int lineTop = layout.getLineTop(line);
        int lineBottom = layout.getLineBottom(line);
        int x = loc[0] + tv.getTotalPaddingLeft()
                + Math.round(layout.getPrimaryHorizontal(safeOffset))
                - tv.getScrollX();
        int y = loc[1] + tv.getTotalPaddingTop() + lineTop - tv.getScrollY();
        return new int[] { x, y, Math.max(1, lineBottom - lineTop) };
    }

    @NonNull
    private static int[] firstLineSelectionAnchor(@NonNull TextView tv,
                                                  @NonNull TextSelectionRange range,
                                                  @NonNull int[] loc) {
        Layout layout = tv.getLayout();
        if (layout == null) {
            return new int[] { loc[0] + tv.getWidth() / 2, loc[1] };
        }
        int textLength = tv.getText().length();
        int start = Math.max(0, Math.min(range.start, textLength));
        int end = Math.max(start, Math.min(range.end, textLength));
        int line = layout.getLineForOffset(start);
        int lineStart = Math.max(start, layout.getLineStart(line));
        int lineEnd = Math.min(end, layout.getLineEnd(line));
        if (lineEnd > lineStart && tv.getText().charAt(lineEnd - 1) == '\n') {
            lineEnd--;
        }
        if (lineEnd <= lineStart) lineEnd = Math.min(textLength, lineStart + 1);
        float startX = layout.getPrimaryHorizontal(lineStart);
        float endX = layout.getPrimaryHorizontal(lineEnd);
        int x = loc[0] + tv.getTotalPaddingLeft()
                + Math.round((startX + endX) / 2f)
                - tv.getScrollX();
        int y = loc[1] + tv.getTotalPaddingTop() + layout.getLineTop(line) - tv.getScrollY();
        return new int[] { x, y };
    }

    private static void applyStyle(TextView tv, Block b) {
        // Reset to defaults each bind (RV reuses views).
        tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL), Typeface.NORMAL);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        tv.setTextColor(Color.parseColor("#24211D"));
        tv.setBackground(null);
        tv.setPadding(0, 0, 0, 0);
        tv.setLineSpacing(0f, 1.0f);
        tv.setLetterSpacing(0f);
        setMargins(tv, 0, 0, 0, dp(tv, 16));

        CharSequence rendered = BlockTextRenderer.render(b.text, b.inlineMarks);

        switch (b.type) {
            case HEADING_1:
                tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f);
                setMargins(tv, 0, dp(tv, 16), 0, dp(tv, 16));
                tv.setText(rendered);
                break;
            case HEADING_2:
                tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
                setMargins(tv, 0, dp(tv, 26), 0, dp(tv, 16));
                tv.setText(rendered);
                break;
            case HEADING_3:
                tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
                setMargins(tv, 0, dp(tv, 18), 0, dp(tv, 12));
                tv.setText(rendered);
                break;
            case PARAGRAPH:
                tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
                tv.setLineSpacing(0f, 1.5f);
                tv.setLetterSpacing(0.02f);
                setMargins(tv, 0, 0, 0, dp(tv, 18)); // 1 line ≈ 18sp paragraph spacing
                tv.setText(rendered);
                break;
            case LIST_ITEM:
                setMargins(tv, dp(tv, 16), 0, 0, dp(tv, 8));
                tv.setText(prefix("• ", rendered));
                break;
            case QUOTE:
                tv.setBackgroundColor(Color.parseColor("#E8EFFF"));
                tv.setPadding(dp(tv, 12), dp(tv, 10), dp(tv, 12), dp(tv, 10));
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
                tv.setTextColor(Color.parseColor("#253044"));
                setMargins(tv, 0, dp(tv, 6), 0, dp(tv, 16));
                tv.setText(rendered);
                break;
            case CODE:
                tv.setTypeface(Typeface.MONOSPACE);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                tv.setBackgroundColor(Color.parseColor("#F0ECE4"));
                tv.setPadding(dp(tv, 12), dp(tv, 10), dp(tv, 12), dp(tv, 10));
                setMargins(tv, 0, dp(tv, 6), 0, dp(tv, 16));
                tv.setText(b.text); // raw text, ignore inline marks for code
                break;
            case IMAGE_REF:
                tv.setTypeface(Typeface.SANS_SERIF, Typeface.NORMAL);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                tv.setTextColor(Color.parseColor("#6F6A61"));
                tv.setBackgroundColor(Color.parseColor("#F8F6F1"));
                tv.setPadding(dp(tv, 12), dp(tv, 18), dp(tv, 12), dp(tv, 18));
                setMargins(tv, 0, dp(tv, 6), 0, dp(tv, 16));
                tv.setText("[图片] " + (b.text == null ? "" : b.text));
                break;
        }
    }

    private void notifyBlockChanged(@androidx.annotation.Nullable String blockId) {
        if (blockId == null) return;
        for (int i = 0; i < getItemCount(); i++) {
            if (blockId.equals(getItem(i).id)) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    private static void applySelectedRange(TextView tv, @NonNull TextSelectionRange range) {
        SpannableString sp = new SpannableString(tv.getText());
        int start = Math.max(0, Math.min(range.start, sp.length()));
        int end = Math.max(start, Math.min(range.end, sp.length()));
        if (start < end) {
            sp.setSpan(new BackgroundColorSpan(Color.parseColor("#FFF1A8")),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tv.setText(sp);
    }

    private static CharSequence prefix(String pre, CharSequence body) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        sb.append(pre).append(body);
        return sb;
    }

    private static void setMargins(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof MarginLayoutParams) {
            MarginLayoutParams m = (MarginLayoutParams) lp;
            m.setMargins(l, t, r, b);
            v.setLayoutParams(m);
        }
    }

    private static int dp(View v, int dp) {
        float density = v.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView text;
        float lastTouchX;
        float lastTouchY;
        int dragEdge;
        VH(@NonNull View itemView) {
            super(itemView);
            text = itemView.findViewById(R.id.block_text);
        }
    }

    private static final DiffUtil.ItemCallback<Block> DIFF = new DiffUtil.ItemCallback<Block>() {
        @Override
        public boolean areItemsTheSame(@NonNull Block oldItem, @NonNull Block newItem) {
            return oldItem.id.equals(newItem.id);
        }
        @Override
        public boolean areContentsTheSame(@NonNull Block oldItem, @NonNull Block newItem) {
            return oldItem.type == newItem.type
                    && oldItem.text.equals(newItem.text)
                    && oldItem.inlineMarks.size() == newItem.inlineMarks.size();
        }
    };
}
