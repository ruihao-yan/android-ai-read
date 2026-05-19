package reading.runyan.feature.chat;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import reading.runyan.R;
import reading.runyan.domain.model.ModelConfig;
import reading.runyan.domain.model.Session;

public final class SessionListAdapter extends ListAdapter<Session, SessionListAdapter.VH> {

    public interface OnSessionClick {
        void onClick(@NonNull Session session);
    }

    @Nullable private OnSessionClick listener;
    @Nullable private String selectedSessionId;

    public SessionListAdapter() { super(DIFF); }

    public void setListener(@Nullable OnSessionClick l) { listener = l; }

    public void setSelected(@Nullable String sessionId) {
        if (eq(selectedSessionId, sessionId)) return;
        selectedSessionId = sessionId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_session_row, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Session s = getItem(position);
        h.title.setText(s.title);
        String modelName = s.modelId != null
                ? labelOf(s.modelId)
                : "—";
        String when = DateUtils.getRelativeTimeSpanString(
                s.updatedAt, System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS).toString();
        h.meta.setText(h.itemView.getResources().getString(
                R.string.session_meta_template, modelName, when));
        boolean isSel = selectedSessionId != null && selectedSessionId.equals(s.id);
        h.indicator.setVisibility(isSel ? View.VISIBLE : View.INVISIBLE);
        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(s);
        });
    }

    private static String labelOf(@NonNull String modelId) {
        ModelConfig m = ModelConfig.findById(modelId);
        return m == null ? modelId : m.displayName;
    }

    private static boolean eq(@Nullable Object a, @Nullable Object b) {
        return a == null ? b == null : a.equals(b);
    }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView meta;
        final View indicator;

        VH(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.session_title);
            meta = itemView.findViewById(R.id.session_meta);
            indicator = itemView.findViewById(R.id.session_indicator);
        }
    }

    private static final DiffUtil.ItemCallback<Session> DIFF = new DiffUtil.ItemCallback<Session>() {
        @Override
        public boolean areItemsTheSame(@NonNull Session a, @NonNull Session b) {
            return a.id.equals(b.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Session a, @NonNull Session b) {
            return a.title.equals(b.title) && a.updatedAt == b.updatedAt
                    && eq(a.modelId, b.modelId)
                    && eq(a.providerId, b.providerId);
        }
    };
}
