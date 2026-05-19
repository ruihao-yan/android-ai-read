package reading.runyan.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "sessions",
        foreignKeys = @ForeignKey(
                entity = BookEntity.class,
                parentColumns = "id",
                childColumns = "book_id",
                onDelete = ForeignKey.CASCADE),
        indices = {
                @Index("book_id"),
                @Index("updated_at")
        })
public class SessionEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "book_id")
    public String bookId = "";

    @NonNull
    @ColumnInfo(name = "title")
    public String title = "";

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    /** Provider id snapshot at session creation. May be null if not chosen yet. */
    @Nullable
    @ColumnInfo(name = "provider_id")
    public String providerId;

    @Nullable
    @ColumnInfo(name = "model_id")
    public String modelId;

    @Nullable
    @ColumnInfo(name = "thinking_level")
    public String thinkingLevel;
}
