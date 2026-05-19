package reading.runyan.feature.library;

import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import reading.runyan.R;
import reading.runyan.domain.model.Book;

public final class BookListAdapter extends ListAdapter<Book, BookListAdapter.VH> {

    public interface OnClick {
        void onBookClick(@NonNull Book book);
    }

    public interface OnDelete {
        void onBookDelete(@NonNull Book book);
    }

    private final OnClick onClick;
    private final OnDelete onDelete;

    /** id of the book currently in action-mode (null = none) */
    @Nullable private String actionModeBookId = null;

    public BookListAdapter(OnClick onClick, OnDelete onDelete) {
        super(DIFF);
        this.onClick = onClick;
        this.onDelete = onDelete;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_book_row, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Book b = getItem(position);
        boolean inAction = b.id.equals(actionModeBookId);

        holder.title.setText(b.title);
        holder.cover.setText(b.format.name());
        holder.cover.setBackgroundResource(coverBgFor(b.format));
        holder.subtitle.setText(b.format.name());
        holder.progress.setText("");

        if (inAction) {
            // Darken background, show action buttons.
            holder.itemView.setBackgroundColor(Color.parseColor("#283142"));
            holder.title.setTextColor(Color.WHITE);
            holder.subtitle.setTextColor(Color.parseColor("#AAAAAA"));
            holder.progress.setVisibility(View.GONE);
            holder.actionRow.setVisibility(View.VISIBLE);
        } else {
            holder.itemView.setBackgroundResource(R.drawable.bg_row);
            holder.title.setTextColor(Color.parseColor("#24211D"));
            holder.subtitle.setTextColor(Color.parseColor("#6F6A61"));
            holder.progress.setVisibility(View.VISIBLE);
            holder.actionRow.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (actionModeBookId != null) {
                exitActionMode();
            } else {
                if (onClick != null) onClick.onBookClick(b);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            enterActionMode(b.id);
            return true;
        });

        holder.cancelBtn.setOnClickListener(v -> exitActionMode());
        holder.deleteBtn.setOnClickListener(v -> {
            exitActionMode();
            if (onDelete != null) onDelete.onBookDelete(b);
        });
    }

    private void enterActionMode(String bookId) {
        String prev = actionModeBookId;
        actionModeBookId = bookId;
        if (prev != null) notifyItemChanged(indexOfId(prev));
        notifyItemChanged(indexOfId(bookId));
    }

    private void exitActionMode() {
        if (actionModeBookId == null) return;
        String prev = actionModeBookId;
        actionModeBookId = null;
        notifyItemChanged(indexOfId(prev));
    }

    private int indexOfId(String id) {
        for (int i = 0; i < getCurrentList().size(); i++) {
            if (getCurrentList().get(i).id.equals(id)) return i;
        }
        return -1;
    }

    private static int coverBgFor(Book.BookFormat fmt) {
        switch (fmt) {
            case MD: return R.drawable.bg_cover_md;
            case TXT: return R.drawable.bg_cover_txt;
            default: return R.drawable.bg_cover_pdf;
        }
    }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView cover;
        final TextView title;
        final TextView subtitle;
        final TextView progress;
        final LinearLayout actionRow;
        final TextView cancelBtn;
        final TextView deleteBtn;

        VH(@NonNull View itemView) {
            super(itemView);
            cover = itemView.findViewById(R.id.book_cover);
            title = itemView.findViewById(R.id.book_title);
            subtitle = itemView.findViewById(R.id.book_subtitle);
            progress = itemView.findViewById(R.id.book_progress);

            // Build action row programmatically and inject into the existing item layout.
            ViewGroup root = (ViewGroup) itemView;
            actionRow = new LinearLayout(itemView.getContext());
            actionRow.setOrientation(LinearLayout.HORIZONTAL);
            actionRow.setVisibility(View.GONE);
            int dp8 = dp(itemView, 8);
            int dp28 = dp(itemView, 28);
            int dp60 = dp(itemView, 60);

            cancelBtn = makeActionBtn(itemView, "取消", Color.parseColor("#FFFFFF29"), dp60, dp28);
            deleteBtn = makeActionBtn(itemView, "删除", Color.parseColor("#DC2626"), dp60, dp28);

            LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(dp60, dp28);
            cancelLp.setMarginEnd(dp8);
            actionRow.addView(cancelBtn, cancelLp);
            actionRow.addView(deleteBtn, new LinearLayout.LayoutParams(dp60, dp28));

            // Add to the root ViewGroup (LinearLayout from item_book_row).
            ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            root.addView(actionRow, lp);
        }

        private static TextView makeActionBtn(View ctx, String label, int bgColor, int w, int h) {
            TextView tv = new TextView(ctx.getContext());
            tv.setText(label);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setGravity(android.view.Gravity.CENTER);
            tv.setBackgroundColor(bgColor);
            // Rounded corners via background drawable would need XML; use solid color for now.
            return tv;
        }

        private static int dp(View v, int dp) {
            return Math.round(dp * v.getResources().getDisplayMetrics().density);
        }
    }

    private static final DiffUtil.ItemCallback<Book> DIFF = new DiffUtil.ItemCallback<Book>() {
        @Override
        public boolean areItemsTheSame(@NonNull Book oldItem, @NonNull Book newItem) {
            return oldItem.id.equals(newItem.id);
        }
        @Override
        public boolean areContentsTheSame(@NonNull Book oldItem, @NonNull Book newItem) {
            return oldItem.title.equals(newItem.title)
                    && oldItem.lastReadAt == newItem.lastReadAt
                    && oldItem.format == newItem.format;
        }
    };
}
