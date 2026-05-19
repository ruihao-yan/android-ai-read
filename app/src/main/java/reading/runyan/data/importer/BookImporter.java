package reading.runyan.data.importer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.io.IOException;
import java.io.InputStream;

public interface BookImporter {

    @NonNull
    @WorkerThread
    ParseResult parse(@NonNull InputStream in,
                      @NonNull String filename,
                      @NonNull String bookId,
                      @Nullable ProgressCallback progress) throws IOException;
}
