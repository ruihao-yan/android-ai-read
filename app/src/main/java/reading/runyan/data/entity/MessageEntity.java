package reading.runyan.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "messages",
        foreignKeys = @ForeignKey(
                entity = SessionEntity.class,
                parentColumns = "id",
                childColumns = "session_id",
                onDelete = ForeignKey.CASCADE),
        indices = {
                @Index("session_id"),
                @Index("created_at")
        })
public class MessageEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "session_id")
    public String sessionId = "";

    /** "user" | "assistant" */
    @NonNull
    @ColumnInfo(name = "role")
    public String role = "user";

    @ColumnInfo(name = "created_at")
    public long createdAt;

    // ---- user message fields ----
    /** Quoted source text (null = no quote) */
    @Nullable
    @ColumnInfo(name = "quote_text")
    public String quoteText;

    /** Optional chapter id where the quote originated */
    @Nullable
    @ColumnInfo(name = "quote_chapter_id")
    public String quoteChapterId;

    /** User's actual question, separate from quote */
    @Nullable
    @ColumnInfo(name = "user_question")
    public String userQuestion;

    // ---- assistant message fields ----
    /** Final answer markdown, accumulated during streaming */
    @Nullable
    @ColumnInfo(name = "answer_markdown")
    public String answerMarkdown;

    /** DeepSeek reasoning content (separate from final answer) */
    @Nullable
    @ColumnInfo(name = "reasoning_markdown")
    public String reasoningMarkdown;

    /** "idle" | "generating" | "success" | "failed" */
    @NonNull
    @ColumnInfo(name = "status")
    public String status = "idle";

    @Nullable
    @ColumnInfo(name = "error_message")
    public String errorMessage;

    /** Provider id used when this message was sent (may differ from session current) */
    @Nullable
    @ColumnInfo(name = "provider_id")
    public String providerId;

    @Nullable
    @ColumnInfo(name = "model_id")
    public String modelId;

    @Nullable
    @ColumnInfo(name = "thinking_level")
    public String thinkingLevel;

    /** Timestamp when status was last set to 'generating'; used by orphan cleaner */
    @Nullable
    @ColumnInfo(name = "generating_started_at")
    public Long generatingStartedAt;

    // ---- compaction fields ----
    /** True = this assistant message is a compaction summary (hidden from UI) */
    @ColumnInfo(name = "is_compaction")
    public boolean isCompaction;

    /** The compaction summary markdown (if isCompaction) */
    @Nullable
    @ColumnInfo(name = "compaction_summary")
    public String compactionSummary;
}
