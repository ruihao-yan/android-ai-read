package reading.runyan.feature.home;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;

import reading.runyan.App;
import reading.runyan.core.concurrent.AppExecutors;
import reading.runyan.data.repo.BookRepository;
import reading.runyan.domain.model.Book;

public final class HomeViewModel extends ViewModel {

    private static final int RECENT_LIMIT = 3;

    private final BookRepository bookRepository;
    private final AppExecutors executors;
    private final MutableLiveData<List<Book>> recentBooks = new MutableLiveData<>();

    public HomeViewModel() {
        this.bookRepository = App.get().container().bookRepository();
        this.executors = App.get().container().executors();
    }

    public LiveData<List<Book>> recentBooks() {
        return recentBooks;
    }

    public void refresh() {
        executors.io().execute(() -> {
            final List<Book> data = bookRepository.recent(RECENT_LIMIT);
            executors.main().execute(() -> recentBooks.setValue(data));
        });
    }

    public void deleteBook(@NonNull String bookId) {
        executors.io().execute(() -> {
            bookRepository.deleteBook(bookId);
            refresh();
        });
    }
}
