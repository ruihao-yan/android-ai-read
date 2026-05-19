package reading.runyan.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class Message {

    @NonNull public final String id;
    @NonNull public final String sessionId;
    @NonNull public final MessageRole role;
    public final long createdAt;

    @Nullable public final String quoteText;
    @Nullable public final String quoteChapterId;
    @Nullable public final String userQuestion;

    @Nullable public final String answerMarkdown;
    @Nullable public final String reasoningMarkdown;

    @NonNull public final MessageStatus status;
    @Nullable public final String errorMessage;

    @Nullable public final String providerId;
    @Nullable public final String modelId;
    @Nullable public final String thinkingLevel;

    @Nullable public final Long generatingStartedAt;

    public final boolean isCompaction;
    @Nullable public final String compactionSummary;

    public Message(@NonNull String id,
                   @NonNull String sessionId,
                   @NonNull MessageRole role,
                   long createdAt,
                   @Nullable String quoteText,
                   @Nullable String quoteChapterId,
                   @Nullable String userQuestion,
                   @Nullable String answerMarkdown,
                   @Nullable String reasoningMarkdown,
                   @NonNull MessageStatus status,
                   @Nullable String errorMessage,
                   @Nullable String providerId,
                   @Nullable String modelId,
                   @Nullable String thinkingLevel,
                   @Nullable Long generatingStartedAt,
                   boolean isCompaction,
                   @Nullable String compactionSummary) {
        this.id = id;
        this.sessionId = sessionId;
        this.role = role;
        this.createdAt = createdAt;
        this.quoteText = quoteText;
        this.quoteChapterId = quoteChapterId;
        this.userQuestion = userQuestion;
        this.answerMarkdown = answerMarkdown;
        this.reasoningMarkdown = reasoningMarkdown;
        this.status = status;
        this.errorMessage = errorMessage;
        this.providerId = providerId;
        this.modelId = modelId;
        this.thinkingLevel = thinkingLevel;
        this.generatingStartedAt = generatingStartedAt;
        this.isCompaction = isCompaction;
        this.compactionSummary = compactionSummary;
    }

    public enum MessageRole {
        USER("user"),
        ASSISTANT("assistant"),
        SYSTEM("system");

        public final String wire;

        MessageRole(String wire) {
            this.wire = wire;
        }

        public static MessageRole fromWire(String wire) {
            for (MessageRole r : values()) {
                if (r.wire.equals(wire)) return r;
            }
            return USER;
        }
    }

    public enum MessageStatus {
        IDLE("idle"),
        GENERATING("generating"),
        SUCCESS("success"),
        FAILED("failed");

        public final String wire;

        MessageStatus(String wire) {
            this.wire = wire;
        }

        public static MessageStatus fromWire(String wire) {
            for (MessageStatus s : values()) {
                if (s.wire.equals(wire)) return s;
            }
            return IDLE;
        }
    }
}
