package reading.runyan.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import reading.runyan.domain.model.Block;

@Entity(
        tableName = "blocks",
        foreignKeys = @ForeignKey(
                entity = ChapterEntity.class,
                parentColumns = "id",
                childColumns = "chapter_id",
                onDelete = ForeignKey.CASCADE),
        indices = {
                @Index(value = {"chapter_id", "ordinal"}, unique = true),
                @Index("chapter_id")
        })
public class BlockEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "chapter_id")
    public String chapterId = "";

    @ColumnInfo(name = "ordinal")
    public int ordinal;

    /** {@link Block.BlockType#name()} */
    @NonNull
    @ColumnInfo(name = "type")
    public String type = "";

    @NonNull
    @ColumnInfo(name = "text")
    public String text = "";

    /** Optional JSON of {@code List<Mark>}; null for blocks without inline marks. */
    @Nullable
    @ColumnInfo(name = "inline_marks_json")
    public String inlineMarksJson;
}
