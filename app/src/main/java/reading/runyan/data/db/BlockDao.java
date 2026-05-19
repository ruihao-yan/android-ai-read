package reading.runyan.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import reading.runyan.data.entity.BlockEntity;

@Dao
public interface BlockDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<BlockEntity> blocks);

    @Query("SELECT * FROM blocks WHERE chapter_id = :chapterId ORDER BY ordinal ASC")
    List<BlockEntity> findByChapter(String chapterId);

    @Query("SELECT COUNT(*) FROM blocks WHERE chapter_id = :chapterId")
    int countByChapter(String chapterId);

    @Query("DELETE FROM blocks WHERE chapter_id IN (SELECT id FROM chapters WHERE book_id = :bookId)")
    void deleteByBook(String bookId);
}
