package reading.runyan.data.repo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import reading.runyan.data.db.SessionDao;
import reading.runyan.data.entity.SessionEntity;
import reading.runyan.domain.model.Session;

public final class SessionRepository {

    private final SessionDao sessionDao;

    public SessionRepository(SessionDao sessionDao) {
        this.sessionDao = sessionDao;
    }

    @WorkerThread
    @NonNull
    public Session createSession(@NonNull String bookId,
                                 @Nullable String providerId,
                                 @Nullable String modelId,
                                 @Nullable String thinkingLevel) {
        SessionEntity e = new SessionEntity();
        e.id = UUID.randomUUID().toString();
        e.bookId = bookId;
        e.title = "新对话";
        long now = System.currentTimeMillis();
        e.createdAt = now;
        e.updatedAt = now;
        e.providerId = providerId;
        e.modelId = modelId;
        e.thinkingLevel = thinkingLevel;
        sessionDao.insert(e);
        return toDomain(e);
    }

    @WorkerThread
    @Nullable
    public Session findById(String id) {
        SessionEntity e = sessionDao.findById(id);
        return e == null ? null : toDomain(e);
    }

    @WorkerThread
    @NonNull
    public List<Session> findByBook(@NonNull String bookId) {
        List<SessionEntity> rows = sessionDao.findByBook(bookId);
        List<Session> out = new ArrayList<>(rows.size());
        for (SessionEntity e : rows) out.add(toDomain(e));
        return out;
    }

    public LiveData<List<Session>> observeByBook(@NonNull String bookId) {
        return Transformations.map(sessionDao.observeByBook(bookId), rows -> {
            List<Session> out = new ArrayList<>(rows.size());
            for (SessionEntity e : rows) out.add(toDomain(e));
            return out;
        });
    }

    @WorkerThread
    public void rename(@NonNull String id, @NonNull String title) {
        sessionDao.rename(id, title, System.currentTimeMillis());
    }

    @WorkerThread
    public void updateModelState(@NonNull String id,
                                 @Nullable String providerId,
                                 @Nullable String modelId,
                                 @Nullable String thinkingLevel) {
        sessionDao.updateModelState(id, providerId, modelId, thinkingLevel,
                System.currentTimeMillis());
    }

    @WorkerThread
    public void touch(@NonNull String id) {
        sessionDao.touch(id, System.currentTimeMillis());
    }

    @WorkerThread
    public void deleteById(@NonNull String id) {
        sessionDao.deleteById(id);
    }

    private static Session toDomain(SessionEntity e) {
        return new Session(e.id, e.bookId, e.title, e.createdAt, e.updatedAt,
                e.providerId, e.modelId, e.thinkingLevel);
    }
}
