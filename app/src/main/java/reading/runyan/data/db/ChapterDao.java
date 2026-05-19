package reading.runyan.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import reading.runyan.data.entity.ChapterEntity;

@Dao
public interface ChapterDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<ChapterEntity> chapters);

    @Query("SELECT * FROM chapters WHERE id = :id")
    ChapterEntity findById(String id);

    @Query("SELECT * FROM chapters WHERE book_id = :bookId ORDER BY ordinal ASC")
    List<ChapterEntity> findByBook(String bookId);

    @Query("SELECT COUNT(*) FROM chapters WHERE book_id = :bookId")
    int countByBook(String bookId);

    @Query("DELETE FROM chapters WHERE book_id = :bookId")
    void deleteByBook(String bookId);
}
