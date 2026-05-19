package reading.runyan.data.repo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import reading.runyan.data.db.MessageDao;
import reading.runyan.data.entity.MessageEntity;
import reading.runyan.domain.model.Message;

public final class MessageRepository {

    private final MessageDao messageDao;

    public MessageRepository(MessageDao messageDao) {
        this.messageDao = messageDao;
    }

    /**
     * Insert a user message with quote + question. Returns the new message id.
     */
    @WorkerThread
    @NonNull
    public String insertUserMessage(@NonNull String sessionId,
                                    @Nullable String quoteText,
                                    @Nullable String quoteChapterId,
                                    @NonNull String userQuestion,
                                    @NonNull String providerId,
                                    @NonNull String modelId,
                                    @Nullable String thinkingLevel) {
        MessageEntity e = new MessageEntity();
        e.id = UUID.randomUUID().toString();
        e.sessionId = sessionId;
        e.role = "user";
        e.createdAt = System.currentTimeMillis();
        e.quoteText = quoteText;
        e.quoteChapterId = quoteChapterId;
        e.userQuestion = userQuestion;
        e.status = "success"; // user messages are always 'success'
        e.providerId = providerId;
        e.modelId = modelId;
        e.thinkingLevel = thinkingLevel;
        messageDao.insert(e);
        return e.id;
    }

    /**
     * Insert an assistant placeholder message in 'generating' state. The
     * stream service will append delta and update status.
     */
    @WorkerThread
    @NonNull
    public String insertAssistantPlaceholder(@NonNull String sessionId,
                                             @NonNull String providerId,
                                             @NonNull String modelId,
                                             @Nullable String thinkingLevel) {
        MessageEntity e = new MessageEntity();
        e.id = UUID.randomUUID().toString();
        e.sessionId = sessionId;
        e.role = "assistant";
        e.createdAt = System.currentTimeMillis();
        e.status = "generating";
        e.providerId = providerId;
        e.modelId = modelId;
        e.thinkingLevel = thinkingLevel;
        e.generatingStartedAt = e.createdAt;
        messageDao.insert(e);
        return e.id;
    }

    @WorkerThread
    public void appendAnswerDelta(@NonNull String id, @NonNull String delta) {
        messageDao.appendAnswer(id, delta);
    }

    @WorkerThread
    public void appendReasoningDelta(@NonNull String id, @NonNull String delta) {
        messageDao.appendReasoning(id, delta);
    }

    @WorkerThread
    public void markSuccess(@NonNull String id) {
        messageDao.updateStatus(id, "success", null, null);
    }

    @WorkerThread
    public void markFailed(@NonNull String id, @NonNull String error) {
        messageDao.updateStatus(id, "failed", error, null);
    }

    @WorkerThread
    @NonNull
    public List<Message> findBySession(@NonNull String sessionId) {
        List<MessageEntity> rows = messageDao.findBySession(sessionId);
        List<Message> out = new ArrayList<>(rows.size());
        for (MessageEntity e : rows) out.add(toDomain(e));
        return out;
    }

    public LiveData<List<Message>> observeBySession(@NonNull String sessionId) {
        return Transformations.map(messageDao.observeBySession(sessionId), rows -> {
            List<Message> out = new ArrayList<>(rows.size());
            for (MessageEntity e : rows) out.add(toDomain(e));
            return out;
        });
    }

    @WorkerThread
    @NonNull
    public List<Message> findOrphans() {
        List<MessageEntity> rows = messageDao.findOrphans();
        List<Message> out = new ArrayList<>(rows.size());
        for (MessageEntity e : rows) out.add(toDomain(e));
        return out;
    }

    @WorkerThread
    public void markOrphanFailed(@NonNull String id, @NonNull String error) {
        messageDao.markOrphanFailed(id, error);
    }

    /**
     * Insert a compaction summary message. UI hides messages with isCompaction=true.
     */
    @WorkerThread
    @NonNull
    public String insertCompactionSummary(@NonNull String sessionId,
                                          @NonNull String summary,
                                          @NonNull String providerId,
                                          @NonNull String modelId) {
        MessageEntity e = new MessageEntity();
        e.id = UUID.randomUUID().toString();
        e.sessionId = sessionId;
        e.role = "assistant";
        e.createdAt = System.currentTimeMillis();
        e.status = "success";
        e.isCompaction = true;
        e.compactionSummary = summary;
        e.providerId = providerId;
        e.modelId = modelId;
        messageDao.insert(e);
        return e.id;
    }

    private static Message toDomain(MessageEntity e) {
        return new Message(
                e.id, e.sessionId,
                Message.MessageRole.fromWire(e.role),
                e.createdAt,
                e.quoteText, e.quoteChapterId, e.userQuestion,
                e.answerMarkdown, e.reasoningMarkdown,
                Message.MessageStatus.fromWire(e.status),
                e.errorMessage,
                e.providerId, e.modelId, e.thinkingLevel,
                e.generatingStartedAt,
                e.isCompaction, e.compactionSummary);
    }
}
