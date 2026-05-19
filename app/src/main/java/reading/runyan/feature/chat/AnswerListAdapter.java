package reading.runyan.feature.chat;

import android.text.TextUtils;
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

import io.noties.markwon.Markwon;
import reading.runyan.R;
import reading.runyan.domain.model.Message;

/**
 * Renders message list in AnswerSheet.
 *
 * Hides messages with {@code isCompaction == true}.
 * User messages: optional quote card + question bubble (right-aligned).
 * Assistant messages: optional reasoning block + Markdown answer + status row.
 */
public final class AnswerListAdapter extends ListAdapter<Message, RecyclerView.ViewHolder> {

    private static final int TYPE_USER = 0;
    private static final int TYPE_ASSISTANT = 1;

    private final Markwon markwon;
    @Nullable private OnRetry onRetry;

    public interface OnRetry {
        void onRetry(@NonNull Message failed);
    }

    public AnswerListAdapter(@NonNull Markwon markwon) {
        super(DIFF);
        this.markwon = markwon;
    }

    public void setOnRetry(@Nullable OnRetry r) { this.onRetry = r; }

    @Override
    public int getItemViewType(int position) {
        Message m = getItem(position);
        return m.role == Message.MessageRole.USER ? TYPE_USER : TYPE_ASSISTANT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_USER) {
            return new UserVH(inf.inflate(R.layout.item_answer_user, parent, false));
        }
        return new AssistantVH(inf.inflate(R.layout.item_answer_assistant, parent, false));
    }

    private static final String PAYLOAD_CONTENT = "content";

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position,
                                 @NonNull java.util.List<Object> payloads) {
        if (!payloads.isEmpty() && holder instanceof AssistantVH) {
            // Partial update: only refresh text content, skip full rebind to avoid
            // interrupting the user's scroll gesture during streaming.
            Message m = getItem(position);
            AssistantVH vh = (AssistantVH) holder;
            String md = AssistantMessagePresentation.cleanAnswerMarkdown(m.answerMarkdown);
            if (AssistantMessagePresentation.shouldShowReasoning(m.reasoningMarkdown, md)) {
                vh.reasoningWrap.setVisibility(View.VISIBLE);
                vh.reasoningText.setText(m.reasoningMarkdown);
            }
            if (!md.isEmpty()) {
                vh.answer.setVisibility(View.VISIBLE);
                markwon.setMarkdown(vh.answer, md);
            }
            return;
        }
        super.onBindViewHolder(holder, position, payloads);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Message m = getItem(position);
        if (holder instanceof UserVH) ((UserVH) holder).bind(m);
        else if (holder instanceof AssistantVH) ((AssistantVH) holder).bind(m, markwon, onRetry);
    }

    static final class UserVH extends RecyclerView.ViewHolder {
        private final LinearLayout quoteCard;
        private final TextView quoteText;
        private final TextView question;

        UserVH(@NonNull View itemView) {
            super(itemView);
            quoteCard = itemView.findViewById(R.id.user_quote_card);
            quoteText = itemView.findViewById(R.id.user_quote_text);
            question = itemView.findViewById(R.id.user_question);
        }

        void bind(@NonNull Message m) {
            if (TextUtils.isEmpty(m.quoteText)) {
                quoteCard.setVisibility(View.GONE);
            } else {
                quoteCard.setVisibility(View.VISIBLE);
                quoteText.setText(m.quoteText);
            }
            question.setText(m.userQuestion == null ? "" : m.userQuestion);
        }
    }

    static final class AssistantVH extends RecyclerView.ViewHolder {
        final LinearLayout reasoningWrap;
        final TextView reasoningText;
        final TextView answer;
        private final LinearLayout statusRow;
        private final TextView statusText;
        private final View spinner;

        AssistantVH(@NonNull View itemView) {
            super(itemView);
            reasoningWrap = itemView.findViewById(R.id.asst_reasoning_wrap);
            reasoningText = itemView.findViewById(R.id.asst_reasoning_text);
            answer = itemView.findViewById(R.id.asst_answer);
            statusRow = itemView.findViewById(R.id.asst_status_row);
            statusText = itemView.findViewById(R.id.asst_status_text);
            spinner = itemView.findViewById(R.id.asst_spinner);
        }

        void bind(@NonNull Message m, @NonNull Markwon markwon, @Nullable OnRetry retry) {
            // Answer
            String md = AssistantMessagePresentation.cleanAnswerMarkdown(m.answerMarkdown);
            if (AssistantMessagePresentation.shouldShowReasoning(m.reasoningMarkdown, md)) {
                reasoningWrap.setVisibility(View.VISIBLE);
                reasoningText.setText(m.reasoningMarkdown);
            } else {
                reasoningWrap.setVisibility(View.GONE);
                reasoningText.setText("");
            }
            if (md.isEmpty() && m.status == Message.MessageStatus.GENERATING) {
                answer.setVisibility(View.GONE);
            } else {
                answer.setVisibility(View.VISIBLE);
                markwon.setMarkdown(answer, md);
            }
            // Status
            switch (m.status) {
                case GENERATING:
                    statusRow.setVisibility(View.VISIBLE);
                    spinner.setVisibility(View.VISIBLE);
                    statusText.setText(R.string.answer_generating);
                    itemView.setOnClickListener(null);
                    break;
                case FAILED:
                    statusRow.setVisibility(View.VISIBLE);
                    spinner.setVisibility(View.GONE);
                    String err = m.errorMessage == null
                            ? itemView.getResources().getString(R.string.answer_failed)
                            : m.errorMessage;
                    statusText.setText(err);
                    itemView.setOnClickListener(v -> {
                        if (retry != null) retry.onRetry(m);
                    });
                    break;
                case SUCCESS:
                case IDLE:
                default:
                    statusRow.setVisibility(View.GONE);
                    itemView.setOnClickListener(null);
                    break;
            }
        }
    }

    private static final DiffUtil.ItemCallback<Message> DIFF = new DiffUtil.ItemCallback<Message>() {
        @Override
        public boolean areItemsTheSame(@NonNull Message oldItem, @NonNull Message newItem) {
            return oldItem.id.equals(newItem.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Message oldItem, @NonNull Message newItem) {
            return oldItem.status == newItem.status
                    && eq(oldItem.answerMarkdown, newItem.answerMarkdown)
                    && eq(oldItem.reasoningMarkdown, newItem.reasoningMarkdown)
                    && eq(oldItem.errorMessage, newItem.errorMessage);
        }

        @androidx.annotation.Nullable
        @Override
        public Object getChangePayload(@NonNull Message oldItem, @NonNull Message newItem) {
            // During streaming, only text content changes — use payload to avoid
            // full item rebind which would interrupt the user's scroll gesture.
            if (oldItem.status == Message.MessageStatus.GENERATING
                    && newItem.status == Message.MessageStatus.GENERATING) {
                return PAYLOAD_CONTENT;
            }
            return null; // full rebind for status transitions
        }

        private boolean eq(@Nullable Object a, @Nullable Object b) {
            return a == null ? b == null : a.equals(b);
        }
    };
}
