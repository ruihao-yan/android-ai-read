package reading.runyan.data.importer;

public interface ProgressCallback {
    /** @param percent 0-100 */
    void onProgress(int percent);
}
