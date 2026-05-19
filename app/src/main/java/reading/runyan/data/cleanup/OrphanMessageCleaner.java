package reading.runyan.data.cleanup;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;

import java.util.List;

import reading.runyan.data.repo.MessageRepository;
import reading.runyan.domain.model.Message;
import reading.runyan.feature.chat.ChatStreamService;

/**
 * Marks any message stuck in 'generating' state as 'failed' if it is not
 * currently being streamed by {@link ChatStreamService}.
 *
 * Called on App.onCreate (catches messages orphaned by process death) and
 * optionally on ReaderActivity.onCreate (catches messages orphaned by
 * Service crash while Activity was in background).
 */
public final class OrphanMessageCleaner {

    private static final String TAG = "OrphanCleaner";
    private static final String ORPHAN_ERROR = "应用重启，生成中断";

    private final MessageRepository messageRepository;

    public OrphanMessageCleaner(@NonNull MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    @WorkerThread
    public void clean() {
        List<Message> orphans = messageRepository.findOrphans();
        for (Message m : orphans) {
            if (!ChatStreamService.runningMessageIds.contains(m.id)) {
                Log.d(TAG, "Marking orphan failed: " + m.id);
                messageRepository.markOrphanFailed(m.id, ORPHAN_ERROR);
            }
        }
    }
}
