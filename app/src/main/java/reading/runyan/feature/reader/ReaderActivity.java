package reading.runyan.feature.reader;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import io.noties.markwon.Markwon;

import reading.runyan.R;
import reading.runyan.databinding.ActivityReaderBinding;
import reading.runyan.domain.model.Block;
import reading.runyan.domain.model.Book;
import reading.runyan.domain.model.Chapter;
import reading.runyan.domain.model.ModelConfig;
import reading.runyan.domain.model.ProviderId;
import reading.runyan.domain.model.Session;
import reading.runyan.feature.chat.AnswerSheetController;
import reading.runyan.feature.chat.SessionDrawer;

public final class ReaderActivity extends AppCompatActivity {

    public static final String EXTRA_BOOK_ID = "extra_book_id";

    private static final long SAVE_DEBOUNCE_MS = 200;

    private ActivityReaderBinding binding;
    private ReaderViewModel viewModel;
    private BlockAdapter adapter;
    private LinearLayoutManager layoutManager;
    private reading.runyan.feature.reader.composer.ComposerView composer;
    private View selectionPopover;
    private View selectionStartHandle;
    private View selectionEndHandle;
    private PopupWindow modelPopup;
    private android.widget.LinearLayout modelPopupList;
    private ScrollView modelPopupScroll;
    private View modelPopupAnchor;
    private int modelPopupKind;
    private AnswerSheetController answerSheet;
    private Markwon markwon;
    private SessionDrawer sessionDrawer;
    private float selectionTouchDownX;
    private float selectionTouchDownY;

    private static final int POPUP_NONE = 0;
    private static final int POPUP_MODEL = 1;
    private static final int POPUP_THINKING = 2;

    private final Handler debounceHandler = new Handler(Looper.getMainLooper());
    private final Runnable savePositionTask = this::savePositionNow;

    /** Tracks last known position observed in scroll listener so onPause can flush. */
    private String lastSavedChapterId;
    private int lastSavedBlockOrdinal;
    private int lastSavedOffsetPx;

    /** Whether we already restored scroll for the current ui. */
    private boolean restoredScrollForCurrentUi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityReaderBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.topbar.topbarBack.setOnClickListener(v -> finish());
        binding.topbar.topbarTitle.setText(R.string.reader_loading);
        binding.topbar.topbarAction.setVisibility(View.VISIBLE);
        binding.topbar.topbarAction.setImageResource(R.drawable.ic_menu);
        binding.topbar.topbarAction.setOnClickListener(v -> {
            ReaderViewModel.ReaderUi cur = viewModel.ui().getValue();
            if (cur == null) return;
            ChapterListSheet.show(
                    this,
                    cur.chapters,
                    cur.currentChapter.id,
                    chapter -> viewModel.switchChapter(chapter.id));
        });

        adapter = new BlockAdapter();
        layoutManager = new LinearLayoutManager(this);
        binding.readerList.setLayoutManager(layoutManager);
        binding.readerList.setAdapter(adapter);
        binding.readerList.addOnScrollListener(scrollListener);

        // Composer + selection popover
        selectionPopover = findViewById(R.id.selection_popover);
        selectionStartHandle = findViewById(R.id.selection_start_handle);
        selectionEndHandle = findViewById(R.id.selection_end_handle);
        composer = new reading.runyan.feature.reader.composer.ComposerView(
                findViewById(R.id.composer_root));
        composer.setListener(new reading.runyan.feature.reader.composer.ComposerView.Listener() {
            @Override
            public void onSend(@androidx.annotation.Nullable String quoteText,
                               @NonNull String userQuestion) {
                handleSend(quoteText, userQuestion);
            }

            @Override
            public void onModelChipClick() {
                cycleModel();
            }

            @Override
            public void onThinkingChipClick() {
                showThinkingDialog();
            }
        });
        adapter.setSelectionListener((block, selectedText, x, y,
                                      startX, startY, startHeight,
                                      endX, endY, endHeight, showPopover) ->
                showSelectionPopover(block, selectedText, x, y,
                        startX, startY, startHeight, endX, endY, endHeight, showPopover));
        binding.readerList.setOnTouchListener((v, ev) -> {
            if (currentSelection == null) {
                return false;
            }
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    selectionTouchDownX = ev.getX();
                    selectionTouchDownY = ev.getY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    return true;
                case MotionEvent.ACTION_UP:
                    if (isSelectionTap(ev)) {
                        hideSelectionPopover();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    return true;
                default:
                    return true;
            }
        });
        View copyBtn = findViewById(R.id.selection_copy_btn);
        copyBtn.setOnClickListener(v -> copyCurrentSelection());
        View chatBtn = findViewById(R.id.selection_chat_btn);
        chatBtn.setOnClickListener(v -> chatFromCurrentSelection());
        setupSelectionHandleDrag(selectionStartHandle, -1);
        setupSelectionHandleDrag(selectionEndHandle, 1);

        // Answer sheet
        markwon = Markwon.create(this);
        answerSheet = new AnswerSheetController(findViewById(R.id.answer_sheet_root), markwon);
        answerSheet.setListener(new AnswerSheetController.Listener() {
            @Override
            public void onSheetStateChanged(boolean expanded) {
                composer.setCompact(!expanded);
            }

            @Override
            public void onSessionsToggle() {
                openSessionDrawer();
            }

            @Override
            public void onRetry(@NonNull reading.runyan.domain.model.Message failed) {
                retryMessage(failed);
            }
        });
        answerSheet.setExpanded(false);
        composer.setCompact(true);

        // Session drawer
        sessionDrawer = new SessionDrawer(this);
        sessionDrawer.setListener(new SessionDrawer.Listener() {
            @Override
            public void onSessionSelected(@NonNull Session s) {
                viewModel.selectSession(s);
            }

            @Override
            public void onNewSession() {
                ReaderViewModel.ReaderUi ui = viewModel.ui().getValue();
                if (ui != null) viewModel.newSession(ui.book.id);
            }
        });

        viewModel = new ViewModelProvider(this).get(ReaderViewModel.class);
        viewModel.ui().observe(this, this::onUi);
        viewModel.error().observe(this, msg -> {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            finish();
        });

        // Chat-state observers
        viewModel.currentProvider().observe(this, this::renderProvider);
        viewModel.currentModel().observe(this, this::renderModel);
        viewModel.currentProviderModels().observe(this, models -> renderModelPopupList());
        viewModel.currentThinking().observe(this, this::renderThinking);
        viewModel.currentSession().observe(this, this::onSessionChanged);

        String bookId = getIntent().getStringExtra(EXTRA_BOOK_ID);
        if (bookId == null || bookId.isEmpty()) {
            Toast.makeText(this, "缺少图书 ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        binding.readerProgress.setVisibility(View.VISIBLE);
        viewModel.load(bookId);
        viewModel.initChat(bookId);
    }

    private void onUi(@NonNull ReaderViewModel.ReaderUi ui) {
        binding.topbar.topbarTitle.setText(ui.currentChapter.title);
        binding.readerList.setVisibility(View.VISIBLE);
        binding.readerProgress.setVisibility(View.GONE);

        boolean isAppend = restoredScrollForCurrentUi; // already restored = this is an append
        if (!isAppend) {
            restoredScrollForCurrentUi = false;
            adapter.submitList(ui.blocks, () -> restoreScroll(ui));
            lastSavedChapterId = ui.book.lastChapterId == null
                    ? ui.currentChapter.id : ui.book.lastChapterId;
            lastSavedBlockOrdinal = ui.book.lastBlockOrdinal;
            lastSavedOffsetPx = ui.book.lastBlockOffsetPx;
        } else {
            // Append: just update list, don't touch scroll position.
            adapter.submitList(ui.blocks);
        }
    }

    /**
     * After {@link android.widget.ListAdapter#submitList} completes, restore the
     * previous scroll. We use {@link LinearLayoutManager#scrollToPositionWithOffset}
     * which positions item top at given px offset (negative = item top above viewport).
     */
    private void restoreScroll(ReaderViewModel.ReaderUi ui) {
        if (restoredScrollForCurrentUi) return;
        Book book = ui.book;
        if (book.lastChapterId == null
                || !book.lastChapterId.equals(ui.currentChapter.id)) {
            // Position belongs to another chapter; current chapter starts at top.
            restoredScrollForCurrentUi = true;
            return;
        }
        int target = -1;
        for (int i = 0; i < ui.blocks.size(); i++) {
            if (ui.blocks.get(i).ordinal == book.lastBlockOrdinal) {
                target = i;
                break;
            }
        }
        if (target < 0) target = 0;
        layoutManager.scrollToPositionWithOffset(target, -book.lastBlockOffsetPx);
        restoredScrollForCurrentUi = true;
    }

    private final RecyclerView.OnScrollListener scrollListener = new RecyclerView.OnScrollListener() {
        @Override
        public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
            if (!restoredScrollForCurrentUi) return;
            debounceHandler.removeCallbacks(savePositionTask);
            debounceHandler.postDelayed(savePositionTask, SAVE_DEBOUNCE_MS);

            // Trigger next chapter load when near bottom.
            if (dy > 0) {
                int last = layoutManager.findLastVisibleItemPosition();
                int total = adapter.getItemCount();
                if (total > 0 && last >= total - 3) {
                    viewModel.loadNextChapter();
                }
            }
        }
    };

    private void savePositionNow() {
        ReaderViewModel.ReaderUi ui = viewModel.ui().getValue();
        if (ui == null) return;
        int pos = layoutManager.findFirstVisibleItemPosition();
        if (pos == RecyclerView.NO_POSITION) return;
        View view = layoutManager.findViewByPosition(pos);
        if (view == null) return;
        int offsetPx = -view.getTop(); // negative top => positive offset (scrolled down)
        if (pos >= ui.blocks.size()) return;
        Block b = ui.blocks.get(pos);
        Chapter ch = ui.currentChapter;
        if (lastSavedChapterId != null
                && lastSavedChapterId.equals(ch.id)
                && lastSavedBlockOrdinal == b.ordinal
                && lastSavedOffsetPx == offsetPx) {
            return; // no change
        }
        lastSavedChapterId = ch.id;
        lastSavedBlockOrdinal = b.ordinal;
        lastSavedOffsetPx = offsetPx;
        viewModel.saveReadingPosition(ui.book.id, ch.id, b.ordinal, offsetPx);
    }

    @Override
    protected void onPause() {
        // Force flush so the user always returns to the freshest position.
        debounceHandler.removeCallbacks(savePositionTask);
        dismissModelPopup();
        savePositionNow();
        super.onPause();
    }

    // ---------- selection popover ----------

    @androidx.annotation.Nullable
    private Block currentSelection;
    @androidx.annotation.Nullable
    private String currentSelectionText;

    private void showSelectionPopover(@NonNull Block block,
                                      @NonNull String selectedText,
                                      int xOnScreen,
                                      int yOnScreen,
                                      int startHandleX,
                                      int startHandleY,
                                      int startHandleHeight,
                                      int endHandleX,
                                      int endHandleY,
                                      int endHandleHeight,
                                      boolean showPopover) {
        if (selectionPopover == null) return;
        currentSelection = block;
        currentSelectionText = selectedText;
        showSelectionHandle(selectionStartHandle, startHandleX, startHandleY, startHandleHeight, true);
        showSelectionHandle(selectionEndHandle, endHandleX, endHandleY, endHandleHeight, false);
        if (!showPopover) {
            hideSelectionPopoverOnly();
            return;
        }
        View overlay = (View) selectionPopover.getParent();
        int[] containerLoc = new int[2];
        overlay.getLocationOnScreen(containerLoc);
        if (selectionPopover.getMeasuredWidth() == 0
                || selectionPopover.getMeasuredHeight() == 0) {
            selectionPopover.measure(
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        }
        int popoverWidth = selectionPopover.getMeasuredWidth();
        int popoverHeight = selectionPopover.getMeasuredHeight();
        SelectionPopupMetrics.Position pos = SelectionPopupMetrics.position(
                xOnScreen - containerLoc[0],
                yOnScreen - containerLoc[1],
                popoverWidth,
                popoverHeight,
                overlay.getWidth(),
                dp(16),
                dp(8));
        selectionPopover.setTranslationX(pos.x);
        selectionPopover.setTranslationY(pos.y);
        selectionPopover.bringToFront();
        selectionPopover.setVisibility(View.VISIBLE);
    }

    private void showSelectionHandle(@androidx.annotation.Nullable View handle,
                                     int xOnScreen,
                                     int yOnScreen,
                                     int heightPx,
                                     boolean startHandle) {
        if (handle == null) return;
        View overlay = (View) handle.getParent();
        int[] containerLoc = new int[2];
        overlay.getLocationOnScreen(containerLoc);
        int handleWidth = handle.getLayoutParams().width > 0
                ? handle.getLayoutParams().width : dp(22);
        int handleHeight = handle.getLayoutParams().height > 0
                ? handle.getLayoutParams().height : dp(54);
        int topOnScreen = startHandle
                ? yOnScreen - dp(2)
                : yOnScreen + heightPx - dp(46);
        int left = xOnScreen - containerLoc[0] - handleWidth / 2;
        int top = topOnScreen - containerLoc[1];
        int maxLeft = Math.max(0, overlay.getWidth() - handleWidth);
        int maxTop = Math.max(0, overlay.getHeight() - handleHeight);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) handle.getLayoutParams();
        lp.leftMargin = Math.max(0, Math.min(left, maxLeft));
        lp.topMargin = Math.max(0, Math.min(top, maxTop));
        handle.setLayoutParams(lp);
        handle.setTranslationX(0f);
        handle.setTranslationY(0f);
        handle.bringToFront();
        handle.setVisibility(View.VISIBLE);
    }

    private void setupSelectionHandleDrag(@androidx.annotation.Nullable View handle, int edge) {
        if (handle == null) return;
        handle.setOnTouchListener((v, ev) -> {
            if (currentSelection == null || adapter == null) return false;
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    hideSelectionPopoverOnly();
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    adapter.updateSelectionFromScreen(binding.readerList,
                            ev.getRawX(), ev.getRawY(), edge, false);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    adapter.updateSelectionFromScreen(binding.readerList,
                            ev.getRawX(), ev.getRawY(), edge, false);
                    return true;
                case MotionEvent.ACTION_UP:
                    adapter.updateSelectionFromScreen(binding.readerList,
                            ev.getRawX(), ev.getRawY(), edge, true);
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    adapter.updateSelectionFromScreen(binding.readerList,
                            ev.getRawX(), ev.getRawY(), edge, true);
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                    return true;
                default:
                    return false;
            }
        });
    }

    private void hideSelectionPopoverOnly() {
        if (selectionPopover != null) selectionPopover.setVisibility(View.GONE);
    }

    private boolean isSelectionTap(@NonNull MotionEvent ev) {
        int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        float dx = ev.getX() - selectionTouchDownX;
        float dy = ev.getY() - selectionTouchDownY;
        return dx * dx + dy * dy <= slop * slop;
    }

    private void hideSelectionPopover() {
        if (selectionPopover != null) selectionPopover.setVisibility(View.GONE);
        if (selectionStartHandle != null) selectionStartHandle.setVisibility(View.GONE);
        if (selectionEndHandle != null) selectionEndHandle.setVisibility(View.GONE);
        currentSelection = null;
        currentSelectionText = null;
        if (adapter != null) adapter.clearSelection();
    }

    private void chatFromCurrentSelection() {
        if (currentSelection == null || currentSelectionText == null) return;
        composer.injectQuote(currentSelectionText);
        if (!answerSheet.isExpanded()) answerSheet.setExpanded(true);
        hideSelectionPopover();
    }

    private void copyCurrentSelection() {
        if (currentSelectionText == null || currentSelectionText.isEmpty()) return;
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(
                    getString(R.string.reader_copy_btn), currentSelectionText));
            Toast.makeText(this, R.string.reader_copied, Toast.LENGTH_SHORT).show();
        }
        hideSelectionPopover();
    }

    // ---------- chat ----------

    private void handleSend(@androidx.annotation.Nullable String quoteText,
                            @NonNull String userQuestion) {
        ReaderViewModel.ReaderUi ui = viewModel.ui().getValue();
        if (ui == null) return;
        String quoteChapterId = quoteText != null ? ui.currentChapter.id : null;
        boolean ok = viewModel.sendMessage(getApplicationContext(), ui.book.id,
                quoteText, quoteChapterId, userQuestion);
        if (!ok) {
            // No provider configured — offer to go to settings.
            new android.app.AlertDialog.Builder(this)
                    .setMessage(R.string.answer_no_provider)
                    .setPositiveButton(R.string.go_to_settings, (d, w) -> {
                        Intent intent = new Intent(this,
                                reading.runyan.feature.providers.ProvidersActivity.class)
                                .putExtra(reading.runyan.feature.providers.ProvidersActivity
                                        .EXTRA_RETURN_TO_READER, true);
                        startActivity(intent);
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
            return;
        }
        composer.clearInput();
        composer.clearQuote();
        if (!answerSheet.isExpanded()) answerSheet.setExpanded(true);
    }

    private void retryMessage(@NonNull reading.runyan.domain.model.Message failed) {
        // Find the user message that preceded this failed assistant message.
        // The simplest approach: re-send the same question from the failed message's session.
        if (failed.userQuestion == null) return;
        ReaderViewModel.ReaderUi ui = viewModel.ui().getValue();
        if (ui == null) return;
        boolean ok = viewModel.sendMessage(getApplicationContext(), ui.book.id,
                failed.quoteText, failed.quoteChapterId, failed.userQuestion);
        if (!ok) {
            Toast.makeText(this, R.string.answer_no_provider, Toast.LENGTH_LONG).show();
        }
    }

    private void cycleModel() {
        showModelDialog();
    }

    private void showModelDialog() {
        viewModel.refreshCurrentProviderModels();
        dismissModelPopup();

        View anchor = findViewById(R.id.model_chip);
        if (anchor == null) return;
        modelPopupKind = POPUP_MODEL;
        showChoicePopup(anchor);
    }

    private void showThinkingDialog() {
        ModelConfig m = viewModel.currentModel().getValue();
        if (m == null || m.thinkingLevels.isEmpty()) return;
        dismissModelPopup();

        View anchor = findViewById(R.id.thinking_chip);
        if (anchor == null) return;
        modelPopupKind = POPUP_THINKING;
        showChoicePopup(anchor);
    }

    private void showChoicePopup(@NonNull View anchor) {
        modelPopupAnchor = anchor;
        modelPopupScroll = new ScrollView(this);
        modelPopupScroll.setFillViewport(false);
        modelPopupScroll.setBackgroundResource(R.drawable.bg_model_dialog);
        modelPopupScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        modelPopupList = new android.widget.LinearLayout(this);
        modelPopupList.setOrientation(android.widget.LinearLayout.VERTICAL);
        modelPopupScroll.addView(modelPopupList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        renderModelPopupList();

        int width = choicePopupWidth(currentChoiceLabels());
        int height = choicePopupHeight(currentChoiceLabels().size());
        modelPopup = new PopupWindow(modelPopupScroll, width, height, false);
        modelPopup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        modelPopup.setOutsideTouchable(true);
        modelPopup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        modelPopup.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        modelPopup.setOnDismissListener(() -> {
            modelPopup = null;
            modelPopupList = null;
            modelPopupScroll = null;
            modelPopupAnchor = null;
            modelPopupKind = POPUP_NONE;
        });

        int[] pos = choicePopupPosition(anchor, width, height);
        modelPopup.showAtLocation(binding.getRoot(), Gravity.TOP | Gravity.START, pos[0], pos[1]);
    }

    private int[] choicePopupPosition(@NonNull View anchor, int width, int height) {
        int[] anchorLoc = new int[2];
        int[] rootLoc = new int[2];
        anchor.getLocationOnScreen(anchorLoc);
        binding.getRoot().getLocationOnScreen(rootLoc);
        int anchorCenter = anchorLoc[0] - rootLoc[0] + anchor.getWidth() / 2;
        int x = anchorCenter - width / 2;
        x = Math.max(dp(12), Math.min(x, binding.getRoot().getWidth() - width - dp(12)));
        int y = anchorLoc[1] - rootLoc[1] - height - dp(8);
        y = Math.max(dp(12), y);
        return new int[] { x, y };
    }

    private void updateChoicePopupBounds() {
        if (modelPopup == null || modelPopupAnchor == null) return;
        int width = choicePopupWidth(currentChoiceLabels());
        int height = choicePopupHeight(currentChoiceLabels().size());
        int[] pos = choicePopupPosition(modelPopupAnchor, width, height);
        modelPopup.update(pos[0], pos[1], width, height);
    }

    private void dismissModelPopup() {
        if (modelPopup != null) {
            modelPopup.dismiss();
            modelPopup = null;
            modelPopupList = null;
            modelPopupScroll = null;
            modelPopupAnchor = null;
            modelPopupKind = POPUP_NONE;
        }
    }

    private void renderModelPopupList() {
        if (modelPopupList == null) return;
        modelPopupList.removeAllViews();
        if (modelPopupKind == POPUP_THINKING) {
            renderThinkingPopupList();
            updateChoicePopupBounds();
            return;
        }
        List<ModelConfig> models = currentModelOptions();
        if (models.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.reader_models_empty);
            empty.setGravity(Gravity.CENTER);
            empty.setTextColor(getColor(R.color.muted));
            empty.setTextSize(14);
            empty.setPadding(dp(10), 0, dp(10), 0);
            modelPopupList.addView(empty, new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            updateChoicePopupBounds();
            return;
        }
        for (ModelConfig model : models) {
            modelPopupList.addView(createModelOptionView(model),
                    new android.widget.LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        }
        updateChoicePopupBounds();
    }

    @NonNull
    private TextView createModelOptionView(@NonNull ModelConfig model) {
        ModelConfig current = viewModel.currentModel().getValue();
        boolean selected = current != null && current.id.equals(model.id);
        TextView item = new TextView(this);
        item.setText(model.displayName);
        item.setGravity(Gravity.CENTER);
        item.setSingleLine(true);
        item.setTextSize(14);
        item.setTextColor(selected ? getColor(R.color.accent) : getColor(R.color.ink));
        item.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        item.setPadding(dp(10), 0, dp(10), 0);
        item.setBackgroundResource(selected
                ? R.drawable.bg_model_option_selected
                : android.R.color.transparent);
        item.setOnClickListener(v -> {
            viewModel.selectModel(model);
            dismissModelPopup();
        });
        return item;
    }

    private void renderThinkingPopupList() {
        ModelConfig m = viewModel.currentModel().getValue();
        if (m == null) return;
        String current = viewModel.currentThinking().getValue();
        for (String level : m.thinkingLevels) {
            modelPopupList.addView(createThinkingOptionView(level, level.equals(current)),
                    new android.widget.LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        }
    }

    @NonNull
    private TextView createThinkingOptionView(@NonNull String level, boolean selected) {
        TextView item = new TextView(this);
        item.setText(level);
        item.setGravity(Gravity.CENTER);
        item.setSingleLine(true);
        item.setTextSize(14);
        item.setTextColor(selected ? getColor(R.color.accent) : getColor(R.color.ink));
        item.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        item.setPadding(dp(10), 0, dp(10), 0);
        item.setBackgroundResource(selected
                ? R.drawable.bg_model_option_selected
                : android.R.color.transparent);
        item.setOnClickListener(v -> {
            viewModel.selectThinking(level);
            dismissModelPopup();
        });
        return item;
    }

    @NonNull
    private List<ModelConfig> currentModelOptions() {
        List<ModelConfig> live = viewModel.currentProviderModels().getValue();
        if (live != null && !live.isEmpty()) {
            return live;
        }
        ProviderId provider = viewModel.currentProvider().getValue();
        return provider == null ? java.util.Collections.emptyList() : ModelConfig.forProvider(provider);
    }

    @NonNull
    private List<String> currentChoiceLabels() {
        List<String> labels = new ArrayList<>();
        if (modelPopupKind == POPUP_THINKING) {
            ModelConfig m = viewModel.currentModel().getValue();
            if (m != null) labels.addAll(m.thinkingLevels);
            return labels;
        }
        for (ModelConfig model : currentModelOptions()) {
            labels.add(model.displayName);
        }
        if (labels.isEmpty()) labels.add(getString(R.string.reader_models_empty));
        return labels;
    }

    private int choicePopupWidth(@NonNull List<String> labels) {
        TextPaint paint = new TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 14f);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        int longest = 0;
        for (String label : labels) {
            longest = Math.max(longest, Math.round(paint.measureText(label)));
        }
        int maxWidth = Math.max(dp(80), getResources().getDisplayMetrics().widthPixels - dp(32));
        return ChoicePopupMetrics.popupWidth(longest, dp(10), dp(72), maxWidth);
    }

    private int choicePopupHeight(int itemCount) {
        return dp(42) * ChoicePopupMetrics.visibleRows(itemCount);
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }

    private void renderProvider(@androidx.annotation.Nullable ProviderId p) {
        if (answerSheet == null) return;
        if (p == null) {
            answerSheet.setProviderLabel(getString(R.string.answer_no_provider));
        } else {
            answerSheet.setProviderLabel(p.displayName);
        }
    }

    private void renderModel(@androidx.annotation.Nullable ModelConfig m) {
        if (composer == null) return;
        composer.setModelLabel(m == null
                ? getString(R.string.reader_model_default)
                : m.displayName);
        // Hide thinking chip if model has no thinking levels.
        if (m == null || m.thinkingLevels.isEmpty()) {
            composer.setThinking(null, false);
            if (modelPopupKind == POPUP_THINKING) dismissModelPopup();
        } else {
            composer.setThinking(viewModel.currentThinking().getValue(), true);
        }
        renderModelPopupList();
    }

    private void renderThinking(@androidx.annotation.Nullable String level) {
        if (composer == null) return;
        ModelConfig m = viewModel.currentModel().getValue();
        boolean visible = m != null && !m.thinkingLevels.isEmpty();
        composer.setThinking(level, visible);
        renderModelPopupList();
    }

    private void onSessionChanged(@androidx.annotation.Nullable Session s) {
        if (answerSheet == null) return;
        if (s == null) {
            answerSheet.clearMessages();
            return;
        }
        answerSheet.bindMessages(this, viewModel.observeMessages(s.id));
    }

    private void openSessionDrawer() {
        ReaderViewModel.ReaderUi ui = viewModel.ui().getValue();
        if (ui == null) return;
        Session current = viewModel.currentSession().getValue();
        sessionDrawer.show(this,
                viewModel.observeSessions(ui.book.id),
                current == null ? null : current.id);
    }
}
