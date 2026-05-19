package reading.runyan.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import reading.runyan.data.entity.BookEntity;

@Dao
public interface BookDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(BookEntity book);

    @Query("DELETE FROM books WHERE id = :id")
    void deleteById(String id);

    @Query("SELECT * FROM books WHERE id = :id")
    BookEntity findById(String id);

    @Query("SELECT * FROM books ORDER BY last_read_at DESC")
    List<BookEntity> findAllByLastRead();

    @Query("SELECT * FROM books ORDER BY last_read_at DESC LIMIT :limit")
    List<BookEntity> findRecent(int limit);

    @Query("UPDATE books SET last_read_at = :timestamp WHERE id = :id")
    void touchLastReadAt(String id, long timestamp);

    @Query("UPDATE books SET last_chapter_id = :chapterId, "
            + "last_block_ordinal = :blockOrdinal, "
            + "last_block_offset_px = :offsetPx "
            + "WHERE id = :id")
    void updatePosition(String id, String chapterId, int blockOrdinal, int offsetPx);

    @Query("UPDATE books SET current_provider_id = :providerId, "
            + "current_model_id = :modelId, "
            + "current_thinking_level = :thinkingLevel "
            + "WHERE id = :id")
    void updateChatState(String id, String providerId, String modelId, String thinkingLevel);
}
