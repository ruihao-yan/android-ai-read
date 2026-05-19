package reading.runyan.core.concurrent;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Centralized executors for the app.
 * io     : single-thread serial executor for DB writes / file IO / parsing
 * single : single-thread executor reserved for short main-driven background work
 * main   : posts to the Android main thread
 */
public final class AppExecutors {

    private static final AppExecutors INSTANCE = new AppExecutors();

    public static AppExecutors get() {
        return INSTANCE;
    }

    private final Executor io;
    private final Executor single;
    private final Executor main;

    private AppExecutors() {
        this.io = Executors.newSingleThreadExecutor();
        this.single = Executors.newSingleThreadExecutor();
        this.main = new MainThreadExecutor();
    }

    public Executor io() {
        return io;
    }

    public Executor single() {
        return single;
    }

    public Executor main() {
        return main;
    }

    private static final class MainThreadExecutor implements Executor {
        private final Handler handler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(Runnable command) {
            handler.post(command);
        }
    }
}
