package reading.runyan.feature.reader.composer;

import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import reading.runyan.R;

/**
 * Composer = quote box + input field + model/thinking chips + send button.
 *
 * State machine:
 *   QUOTE_INACTIVE: quote_box gone
 *   QUOTE_ACTIVE  : quote_box visible, light bg, no actions
 *   QUOTE_ACTION  : quote_box dark bg, cancel + delete buttons visible
 *
 * Long-press (>= 520ms) on quote box transitions ACTIVE -> ACTION.
 */
public final class ComposerView {

    private static final long QUOTE_LONG_PRESS_MS = 520;

    public interface Listener {
        void onSend(@Nullable String quoteText, @NonNull String userQuestion);
        void onModelChipClick();
        void onThinkingChipClick();
    }

    private final View root;
    private final LinearLayout quoteBox;
    private final TextView quoteText;
    private final LinearLayout quoteActions;
    private final TextView quoteCancel;
    private final TextView quoteDelete;
    private final EditText promptInput;
    private final TextView modelChip;
    private final TextView thinkingChip;
    private final ImageButton sendButton;
    private final View modelChipsRow;

    @Nullable private String currentQuote;
    @Nullable private Listener listener;

    private final Handler longPressHandler = new Handler(Looper.getMainLooper());
    private final Runnable longPressTask = this::enterQuoteActionMode;

    public ComposerView(@NonNull View root) {
        this.root = root;
        this.quoteBox = root.findViewById(R.id.quote_box);
        this.quoteText = root.findViewById(R.id.quote_text);
        this.quoteActions = root.findViewById(R.id.quote_actions);
        this.quoteCancel = root.findViewById(R.id.quote_cancel);
        this.quoteDelete = root.findViewById(R.id.quote_delete);
        this.promptInput = root.findViewById(R.id.prompt_input);
        this.modelChip = root.findViewById(R.id.model_chip);
        this.thinkingChip = root.findViewById(R.id.thinking_chip);
        this.sendButton = root.findViewById(R.id.send_button);
        this.modelChipsRow = root.findViewById(R.id.model_chips_row);
        wireQuoteLongPress();
        wireActions();
    }

    public void setListener(@Nullable Listener l) { this.listener = l; }

    public void injectQuote(@NonNull String text) {
        currentQuote = text;
        quoteText.setText(root.getResources().getString(R.string.quote_prefix) + text);
        quoteBox.setVisibility(View.VISIBLE);
        exitQuoteActionMode();
        promptInput.requestFocus();
    }

    public void clearQuote() {
        currentQuote = null;
        quoteBox.setVisibility(View.GONE);
        exitQuoteActionMode();
    }

    @Nullable
    public String currentQuote() { return currentQuote; }

    public void setModelLabel(@NonNull String label) { modelChip.setText(label); }

    public void setThinking(@Nullable String level, boolean visible) {
        thinkingChip.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (level != null) thinkingChip.setText(level);
    }

    public void setSendEnabled(boolean enabled) {
        sendButton.setEnabled(enabled);
        sendButton.setAlpha(enabled ? 1f : 0.4f);
    }

    public void clearInput() { promptInput.setText(""); }

    /** Compact mode (answer sheet collapsed): hide quote only; model controls stay visible. */
    public void setCompact(boolean compact) {
        if (compact) {
            quoteBox.setVisibility(View.GONE);
        } else {
            if (currentQuote != null) quoteBox.setVisibility(View.VISIBLE);
        }
        modelChipsRow.setVisibility(View.VISIBLE);
    }

    // ---------- internals ----------

    private void wireQuoteLongPress() {
        quoteBox.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    longPressHandler.removeCallbacks(longPressTask);
                    longPressHandler.postDelayed(longPressTask, QUOTE_LONG_PRESS_MS);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    longPressHandler.removeCallbacks(longPressTask);
                    return true;
                default:
                    return false;
            }
        });
    }

    private void wireActions() {
        quoteCancel.setOnClickListener(v -> exitQuoteActionMode());
        quoteDelete.setOnClickListener(v -> clearQuote());
        modelChip.setOnClickListener(v -> {
            if (listener != null) listener.onModelChipClick();
        });
        thinkingChip.setOnClickListener(v -> {
            if (listener != null) listener.onThinkingChipClick();
        });
        sendButton.setOnClickListener(v -> doSend());
    }

    private void enterQuoteActionMode() {
        quoteBox.setBackgroundResource(R.drawable.bg_quote_box_action);
        quoteText.setTextColor(0xFFFFFFFF);
        quoteActions.setVisibility(View.VISIBLE);
    }

    private void exitQuoteActionMode() {
        quoteBox.setBackgroundResource(R.drawable.bg_quote_box);
        quoteText.setTextColor(0xFF33415C);
        quoteActions.setVisibility(View.GONE);
    }

    private void doSend() {
        String q = promptInput.getText() == null ? "" : promptInput.getText().toString().trim();
        if (TextUtils.isEmpty(q)) return;
        if (listener != null) listener.onSend(currentQuote, q);
    }
}
