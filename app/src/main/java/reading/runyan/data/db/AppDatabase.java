package reading.runyan.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import reading.runyan.data.entity.BlockEntity;
import reading.runyan.data.entity.BookEntity;
import reading.runyan.data.entity.ChapterEntity;
import reading.runyan.data.entity.MessageEntity;
import reading.runyan.data.entity.SessionEntity;

@Database(
        entities = {
                BookEntity.class,
                ChapterEntity.class,
                BlockEntity.class,
                SessionEntity.class,
                MessageEntity.class
        },
        version = 3,
        exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

    public abstract BookDao bookDao();

    public abstract ChapterDao chapterDao();

    public abstract BlockDao blockDao();

    public abstract SessionDao sessionDao();

    public abstract MessageDao messageDao();

    @NonNull
    public static AppDatabase create(@NonNull Context context) {
        return Room.databaseBuilder(
                        context.getApplicationContext(),
                        AppDatabase.class,
                        "reading_runyan.db")
                .fallbackToDestructiveMigration()
                .build();
    }
}
