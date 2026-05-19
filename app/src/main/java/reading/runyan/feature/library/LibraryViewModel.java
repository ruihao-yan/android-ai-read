package reading.runyan.feature.library;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;

import reading.runyan.App;
import reading.runyan.core.concurrent.AppExecutors;
import reading.runyan.data.repo.BookRepository;
import reading.runyan.domain.model.Book;

public final class LibraryViewModel extends ViewModel {

    private final BookRepository bookRepository;
    private final AppExecutors executors;
    private final MutableLiveData<List<Book>> books = new MutableLiveData<>();

    public LibraryViewModel() {
        this.bookRepository = App.get().container().bookRepository();
        this.executors = App.get().container().executors();
    }

    public LiveData<List<Book>> books() {
        return books;
    }

    public void refresh() {
        executors.io().execute(() -> {
            final List<Book> data = bookRepository.all();
            executors.main().execute(() -> books.setValue(data));
        });
    }

    public void deleteBook(@NonNull String bookId) {
        executors.io().execute(() -> {
            bookRepository.deleteBook(bookId);
            refresh();
        });
    }
}
