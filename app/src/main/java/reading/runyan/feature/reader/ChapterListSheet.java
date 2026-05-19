package reading.runyan.feature.reader;

import android.content.Context;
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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;

import reading.runyan.domain.model.Chapter;

/**
 * BottomSheet showing the table of contents. Constructed programmatically to
 * avoid an extra XML file.
 */
public final class ChapterListSheet {

    public interface OnChapterSelected {
        void onChapterSelected(@NonNull Chapter chapter);
    }

    public static void show(@NonNull Context ctx,
                            @NonNull List<Chapter> chapters,
                            @Nullable String currentChapterId,
                            @NonNull OnChapterSelected callback) {
        BottomSheetDialog dialog = new BottomSheetDialog(ctx);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#FFFDF8"));

        TextView header = new TextView(ctx);
        header.setText("目录");
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextColor(Color.parseColor("#24211D"));
        int dp16 = dp(ctx, 16);
        header.setPadding(dp16, dp16, dp16, dp(ctx, 8));
        root.addView(header);

        RecyclerView rv = new RecyclerView(ctx);
        rv.setLayoutManager(new LinearLayoutManager(ctx));
        rv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        ChapterAdapter adapter = new ChapterAdapter(new ArrayList<>(chapters), currentChapterId,
                chapter -> {
                    callback.onChapterSelected(chapter);
                    dialog.dismiss();
                });
        rv.setAdapter(adapter);
        root.addView(rv);

        dialog.setContentView(root);
        dialog.show();
    }

    private static int dp(Context ctx, int dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }

    // ---------- adapter ----------

    private static final class ChapterAdapter extends RecyclerView.Adapter<ChapterAdapter.VH> {

        private final List<Chapter> data;
        private final String currentId;
        private final OnChapterSelected callback;

        ChapterAdapter(List<Chapter> data, String currentId, OnChapterSelected callback) {
            this.data = data;
            this.currentId = currentId;
            this.callback = callback;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            Context ctx = parent.getContext();
            TextView tv = new TextView(ctx);
            int hPad = dp(ctx, 16);
            int vPad = dp(ctx, 14);
            tv.setPadding(hPad, vPad, hPad, vPad);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tv.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            return new VH(tv);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Chapter c = data.get(position);
            holder.tv.setText((position + 1) + ". " + c.title);
            boolean active = currentId != null && currentId.equals(c.id);
            holder.tv.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            holder.tv.setTextColor(active
                    ? Color.parseColor("#2563EB")
                    : Color.parseColor("#24211D"));
            holder.tv.setBackgroundColor(active
                    ? Color.parseColor("#E8EFFF")
                    : Color.TRANSPARENT);
            holder.tv.setOnClickListener(v -> callback.onChapterSelected(c));
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static final class VH extends RecyclerView.ViewHolder {
            final TextView tv;
            VH(@NonNull TextView itemView) {
                super(itemView);
                this.tv = itemView;
            }
        }
    }
}
