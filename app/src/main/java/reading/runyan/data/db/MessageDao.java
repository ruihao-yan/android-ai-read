package reading.runyan.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import reading.runyan.data.entity.MessageEntity;

@Dao
public interface MessageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(MessageEntity message);

    @Query("SELECT * FROM messages WHERE id = :id")
    MessageEntity findById(String id);

    @Query("SELECT * FROM messages WHERE session_id = :sessionId ORDER BY created_at ASC")
    List<MessageEntity> findBySession(String sessionId);

    @Query("SELECT * FROM messages WHERE session_id = :sessionId ORDER BY created_at ASC")
    LiveData<List<MessageEntity>> observeBySession(String sessionId);

    /**
     * Append a delta to answer_markdown. SQLite's COALESCE handles the null
     * case so the very first delta works.
     */
    @Query("UPDATE messages SET answer_markdown = COALESCE(answer_markdown, '') || :delta "
            + "WHERE id = :id")
    void appendAnswer(String id, String delta);

    @Query("UPDATE messages SET reasoning_markdown = COALESCE(reasoning_markdown, '') || :delta "
            + "WHERE id = :id")
    void appendReasoning(String id, String delta);

    @Query("UPDATE messages SET status = :status, error_message = :error, "
            + "generating_started_at = :startedAt WHERE id = :id")
    void updateStatus(String id, String status, String error, Long startedAt);

    /** Find all messages still marked 'generating'. Used by orphan cleaner on startup. */
    @Query("SELECT * FROM messages WHERE status = 'generating'")
    List<MessageEntity> findOrphans();

    @Query("UPDATE messages SET status = 'failed', error_message = :error "
            + "WHERE id = :id AND status = 'generating'")
    void markOrphanFailed(String id, String error);
}
