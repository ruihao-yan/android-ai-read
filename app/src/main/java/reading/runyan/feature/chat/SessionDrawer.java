package reading.runyan.feature.chat;

import android.app.Activity;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageButton;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import reading.runyan.R;
import reading.runyan.domain.model.Session;

/**
 * Drawer-style popup with session list. Slides in from left.
 *
 * Used as overlay in ReaderActivity. Tapping the dim area outside the panel
 * dismisses; selecting a session emits {@link Listener#onSessionSelected}.
 */
public final class SessionDrawer {

    public interface Listener {
        void onSessionSelected(@NonNull Session s);
        void onNewSession();
    }

    private final Activity activity;
    @Nullable private Listener listener;
    @Nullable private PopupWindow popup;
    @Nullable private LiveData<List<Session>> currentLiveData;
    @Nullable private Observer<List<Session>> currentObserver;
    @Nullable private LifecycleOwner currentOwner;

    private final SessionListAdapter adapter = new SessionListAdapter();

    public SessionDrawer(@NonNull Activity activity) {
        this.activity = activity;
    }

    public void setListener(@Nullable Listener l) { this.listener = l; }

    public void show(@NonNull LifecycleOwner owner,
                     @NonNull LiveData<List<Session>> sessionsLive,
                     @Nullable String currentSessionId) {

        if (popup != null && popup.isShowing()) return;

        View root = LayoutInflater.from(activity)
                .inflate(R.layout.view_session_drawer, null);
        RecyclerView list = root.findViewById(R.id.session_list);
        TextView empty = root.findViewById(R.id.session_empty);
        ImageButton newBtn = root.findViewById(R.id.session_new);
        View panel = root.findViewById(R.id.session_drawer_panel);

        list.setLayoutManager(new LinearLayoutManager(activity));
        list.setAdapter(adapter);
        adapter.setSelected(currentSessionId);
        adapter.setListener(s -> {
            if (listener != null) listener.onSessionSelected(s);
            dismiss();
        });

        // Re-attach observer on each show.
        if (currentLiveData != null && currentObserver != null) {
            currentLiveData.removeObserver(currentObserver);
        }
        currentOwner = owner;
        currentLiveData = sessionsLive;
        currentObserver = sessions -> {
            adapter.submitList(sessions);
            empty.setVisibility(sessions.isEmpty() ? View.VISIBLE : View.GONE);
        };
        sessionsLive.observe(owner, currentObserver);

        newBtn.setOnClickListener(v -> {
            if (listener != null) listener.onNewSession();
            dismiss();
        });

        // Tap outside panel to dismiss.
        root.setOnClickListener(v -> dismiss());
        panel.setOnClickListener(null); // swallow taps on panel itself

        popup = new PopupWindow(
                root,
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        popup.setFocusable(true);
        popup.setOutsideTouchable(true);
        popup.showAtLocation(activity.getWindow().getDecorView(),
                Gravity.START | Gravity.TOP, 0, 0);

        // Slide-in animation.
        panel.setTranslationX(-dp(240));
        panel.animate()
                .translationX(0f)
                .setDuration(220)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    public void dismiss() {
        if (popup != null && popup.isShowing()) popup.dismiss();
        popup = null;
        if (currentLiveData != null && currentObserver != null) {
            currentLiveData.removeObserver(currentObserver);
        }
        currentLiveData = null;
        currentObserver = null;
    }

    private int dp(int v) {
        return Math.round(activity.getResources().getDisplayMetrics().density * v);
    }
}
