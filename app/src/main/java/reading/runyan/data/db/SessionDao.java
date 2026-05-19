package reading.runyan.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import reading.runyan.data.entity.SessionEntity;

@Dao
public interface SessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(SessionEntity session);

    @Query("SELECT * FROM sessions WHERE id = :id")
    SessionEntity findById(String id);

    @Query("SELECT * FROM sessions WHERE book_id = :bookId ORDER BY updated_at DESC")
    List<SessionEntity> findByBook(String bookId);

    @Query("SELECT * FROM sessions WHERE book_id = :bookId ORDER BY updated_at DESC")
    LiveData<List<SessionEntity>> observeByBook(String bookId);

    @Query("UPDATE sessions SET title = :title, updated_at = :now WHERE id = :id")
    void rename(String id, String title, long now);

    @Query("UPDATE sessions SET provider_id = :providerId, model_id = :modelId, "
            + "thinking_level = :thinkingLevel, updated_at = :now WHERE id = :id")
    void updateModelState(String id, String providerId, String modelId,
                          String thinkingLevel, long now);

    @Query("UPDATE sessions SET updated_at = :now WHERE id = :id")
    void touch(String id, long now);

    @Query("DELETE FROM sessions WHERE id = :id")
    void deleteById(String id);
}
