package reading.runyan.data.llm;

import androidx.annotation.NonNull;

/**
 * Stream callbacks invoked on the OkHttp dispatcher thread. The implementer
 * is responsible for forwarding work to the appropriate executor / main thread.
 */
public interface LlmStreamCallback {

    /** Final answer delta. May be called many times. */
    void onDelta(@NonNull String delta);

    /** Reasoning content delta (DeepSeek-Reasoner only). May be empty. */
    default void onReasoningDelta(@NonNull String delta) {}

    /** Stream finished successfully. */
    void onFinish();

    /** Network or parse error; stream is closed when this is called. */
    void onError(@NonNull Throwable t);
}
