package reading.runyan.core.result;

import androidx.annotation.Nullable;

/**
 * A simple sealed-like Result wrapper used by ViewModel <-> UI.
 * Use the static factories success / loading / error.
 */
public final class Result<T> {

    public enum Kind { LOADING, SUCCESS, ERROR }

    private final Kind kind;
    @Nullable private final T data;
    @Nullable private final Throwable error;

    private Result(Kind kind, @Nullable T data, @Nullable Throwable error) {
        this.kind = kind;
        this.data = data;
        this.error = error;
    }

    public static <T> Result<T> loading() {
        return new Result<>(Kind.LOADING, null, null);
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(Kind.SUCCESS, data, null);
    }

    public static <T> Result<T> error(Throwable error) {
        return new Result<>(Kind.ERROR, null, error);
    }

    public Kind kind() {
        return kind;
    }

    public boolean isSuccess() {
        return kind == Kind.SUCCESS;
    }

    public boolean isError() {
        return kind == Kind.ERROR;
    }

    public boolean isLoading() {
        return kind == Kind.LOADING;
    }

    @Nullable
    public T data() {
        return data;
    }

    @Nullable
    public Throwable error() {
        return error;
    }
}
