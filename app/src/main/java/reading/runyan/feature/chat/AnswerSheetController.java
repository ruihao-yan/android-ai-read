package reading.runyan.feature.chat;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import io.noties.markwon.Markwon;
import java.util.ArrayList;
import java.util.List;

import reading.runyan.R;
import reading.runyan.domain.model.Message;

/**
 * Controls the AnswerSheet view (header + message list).
 *
 * Two states: COLLAPSED (42dp height, body hidden) and EXPANDED (~280dp).
 * The composer's compact mode is wired externally based on this state.
 */
public final class AnswerSheetController {

    public interface Listener {
        /** Called when sheet expand/collapse changes. */
        void onSheetStateChanged(boolean expanded);
        /** Called when sessions toggle button tapped. */
        void onSessionsToggle();
        /** Called when user clicks a failed assistant message to retry. */
        void onRetry(@NonNull Message failed);
    }

    private final View root;
    private final View dragHandleArea;
    private final View body;
    private final TextView providerName;
    private final ImageButton sessionsToggle;
    private final ImageButton collapseBtn;
    private final RecyclerView list;
    private final TextView empty;
    private final AnswerListAdapter adapter;

    @Nullable private Listener listener;
    @Nullable private LiveData<List<Message>> currentMessages;
    @Nullable private Observer<List<Message>> currentObserver;
    @Nullable private LifecycleOwner currentOwner;

    private boolean expanded = true;
    private float resizeStartRawY;
    private int resizeStartHeight;
    private int expandedHeightPx;

    /** Default expanded height in dp. */
    private static final int EXPANDED_HEIGHT_DP = 280;
    private static final int COLLAPSED_HEIGHT_DP = 42;

    public AnswerSheetController(@NonNull View answerSheetRoot, @NonNull Markwon markwon) {
        this.root = answerSheetRoot;
        this.dragHandleArea = answerSheetRoot.findViewById(R.id.answer_drag_handle_area);
        this.body = answerSheetRoot.findViewById(R.id.answer_body);
        this.providerName = answerSheetRoot.findViewById(R.id.provider_name);
        this.sessionsToggle = answerSheetRoot.findViewById(R.id.sessions_toggle);
        this.collapseBtn = answerSheetRoot.findViewById(R.id.answer_collapse);
        this.list = answerSheetRoot.findViewById(R.id.answer_list);
        this.empty = answerSheetRoot.findViewById(R.id.answer_empty);

        this.adapter = new AnswerListAdapter(markwon);
        list.setLayoutManager(new LinearLayoutManager(answerSheetRoot.getContext()));
        list.setAdapter(adapter);
        expandedHeightPx = dp(EXPANDED_HEIGHT_DP);

        collapseBtn.setOnClickListener(v -> setExpanded(!expanded));
        dragHandleArea.setOnTouchListener(this::onDragHandleTouch);
        sessionsToggle.setOnClickListener(v -> {
            if (listener != null) listener.onSessionsToggle();
        });
        adapter.setOnRetry(failed -> {
            if (listener != null) listener.onRetry(failed);
        });
    }

    public void setListener(@Nullable Listener l) { this.listener = l; }

    public void setProviderLabel(@NonNull String label) { providerName.setText(label); }

    public boolean isExpanded() { return expanded; }

    public void setExpanded(boolean expand) {
        this.expanded = expand;
        ViewGroup.LayoutParams lp = root.getLayoutParams();
        lp.height = expand ? expandedHeightPx : dp(COLLAPSED_HEIGHT_DP);
        root.setLayoutParams(lp);
        body.setVisibility(expand ? View.VISIBLE : View.GONE);
        collapseBtn.setImageResource(expand ? R.drawable.ic_chevron_down : R.drawable.ic_chevron_up);
        if (listener != null) listener.onSheetStateChanged(expand);
    }

    private boolean onDragHandleTouch(@NonNull View view, @NonNull MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                resizeStartRawY = event.getRawY();
                resizeStartHeight = root.getHeight();
                view.getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                int delta = Math.round(event.getRawY() - resizeStartRawY);
                applySheetHeight(resizeStartHeight - delta);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                view.getParent().requestDisallowInterceptTouchEvent(false);
                finishResize();
                return true;
            default:
                return false;
        }
    }

    private void applySheetHeight(int requestedHeight) {
        int collapsedHeight = dp(COLLAPSED_HEIGHT_DP);
        int maxHeight = Math.max(dp(180),
                Math.min(dp(520), root.getResources().getDisplayMetrics().heightPixels - dp(180)));
        int height = Math.max(collapsedHeight, Math.min(requestedHeight, maxHeight));
        ViewGroup.LayoutParams lp = root.getLayoutParams();
        if (lp.height != height) {
            lp.height = height;
            root.setLayoutParams(lp);
        }
        boolean nowExpanded = height > collapsedHeight + dp(16);
        body.setVisibility(nowExpanded ? View.VISIBLE : View.GONE);
        collapseBtn.setImageResource(nowExpanded ? R.drawable.ic_chevron_down : R.drawable.ic_chevron_up);
        if (nowExpanded) expandedHeightPx = height;
        if (expanded != nowExpanded) {
            expanded = nowExpanded;
            if (listener != null) listener.onSheetStateChanged(nowExpanded);
        }
    }

    private void finishResize() {
        int collapsedHeight = dp(COLLAPSED_HEIGHT_DP);
        if (root.getHeight() <= collapsedHeight + dp(16)) {
            setExpanded(false);
        } else {
            expandedHeightPx = root.getHeight();
            setExpanded(true);
        }
    }

    public void bindMessages(@NonNull LifecycleOwner owner,
                             @NonNull LiveData<List<Message>> messages) {
        // Detach old observer if rebinding.
        if (currentMessages != null && currentObserver != null) {
            currentMessages.removeObserver(currentObserver);
        }
        currentOwner = owner;
        currentMessages = messages;
        currentObserver = list -> render(list);
        messages.observe(owner, currentObserver);
    }

    public void clearMessages() {
        if (currentMessages != null && currentObserver != null) {
            currentMessages.removeObserver(currentObserver);
        }
        currentMessages = null;
        currentObserver = null;
        adapter.submitList(new ArrayList<>());
        empty.setVisibility(View.VISIBLE);
    }

    private void render(@Nullable List<Message> messages) {
        if (messages == null) messages = new ArrayList<>();
        // Filter out compaction summaries — UI does not render them.
        List<Message> visible = new ArrayList<>(messages.size());
        for (Message m : messages) if (!m.isCompaction) visible.add(m);
        adapter.submitList(visible, () -> {
            if (!visible.isEmpty()) list.scrollToPosition(visible.size() - 1);
        });
        empty.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private int dp(int v) {
        return Math.round(root.getResources().getDisplayMetrics().density * v);
    }
}
