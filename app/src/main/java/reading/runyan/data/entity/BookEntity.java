package reading.runyan.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import reading.runyan.domain.model.Book;

@Entity(tableName = "books")
public class BookEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "title")
    public String title = "";

    /** {@link Book.BookFormat#name()} */
    @NonNull
    @ColumnInfo(name = "format")
    public String format = "";

    @NonNull
    @ColumnInfo(name = "source_uri")
    public String sourceUri = "";

    @ColumnInfo(name = "imported_at")
    public long importedAt;

    @ColumnInfo(name = "last_read_at")
    public long lastReadAt;

    @Nullable
    @ColumnInfo(name = "last_chapter_id")
    public String lastChapterId;

    @ColumnInfo(name = "last_block_ordinal")
    public int lastBlockOrdinal;

    @ColumnInfo(name = "last_block_offset_px")
    public int lastBlockOffsetPx;

    @Nullable
    @ColumnInfo(name = "current_provider_id")
    public String currentProviderId;

    @Nullable
    @ColumnInfo(name = "current_model_id")
    public String currentModelId;

    @Nullable
    @ColumnInfo(name = "current_thinking_level")
    public String currentThinkingLevel;
}
