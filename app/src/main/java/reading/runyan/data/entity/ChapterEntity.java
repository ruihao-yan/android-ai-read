package reading.runyan.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "chapters",
        foreignKeys = @ForeignKey(
                entity = BookEntity.class,
                parentColumns = "id",
                childColumns = "book_id",
                onDelete = ForeignKey.CASCADE),
        indices = {
                @Index(value = {"book_id", "ordinal"}, unique = true),
                @Index("book_id")
        })
public class ChapterEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "book_id")
    public String bookId = "";

    @ColumnInfo(name = "ordinal")
    public int ordinal;

    @NonNull
    @ColumnInfo(name = "title")
    public String title = "";

    @ColumnInfo(name = "block_count")
    public int blockCount;

    /** PDF only: relative path under app files dir to chapter cache JSON. Null for MD/TXT. */
    @Nullable
    @ColumnInfo(name = "pdf_cache_rel_path")
    public String pdfCacheRelPath;
}
