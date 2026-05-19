package reading.runyan.feature.addbook;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.io.InputStream;
import java.util.UUID;

import reading.runyan.App;
import reading.runyan.core.concurrent.AppExecutors;
import reading.runyan.data.cache.PdfChapterCache;
import reading.runyan.data.importer.BookImporter;
import reading.runyan.data.importer.MdImporter;
import reading.runyan.data.importer.NoTextLayerException;
import reading.runyan.data.importer.ParseResult;
import reading.runyan.data.importer.PdfTextImporter;
import reading.runyan.data.importer.TxtImporter;
import reading.runyan.data.repo.BookRepository;
import reading.runyan.domain.model.Book;

public final class AddBookViewModel extends ViewModel {

    public static final class ImportState {
        public enum Kind { IDLE, PARSING, PREVIEW, ERROR, IMPORTED }
        @NonNull public final Kind kind;
        /** 0-100, only meaningful when kind == PARSING */
        public final int progress;
        @Nullable public final ParseResult preview;
        @Nullable public final Uri sourceUri;
        @Nullable public final String filename;
        @Nullable public final String errorMessage;
        @Nullable public final String importedBookId;

        private ImportState(@NonNull Kind kind, int progress,
                            @Nullable ParseResult preview,
                            @Nullable Uri sourceUri,
                            @Nullable String filename,
                            @Nullable String errorMessage,
                            @Nullable String importedBookId) {
            this.kind = kind;
            this.progress = progress;
            this.preview = preview;
            this.sourceUri = sourceUri;
            this.filename = filename;
            this.errorMessage = errorMessage;
            this.importedBookId = importedBookId;
        }

        public static ImportState idle() {
            return new ImportState(Kind.IDLE, 0, null, null, null, null, null);
        }
        public static ImportState parsing(Uri uri, String filename, int percent) {
            return new ImportState(Kind.PARSING, percent, null, uri, filename, null, null);
        }
        public static ImportState preview(ParseResult r, Uri uri, String filename) {
            return new ImportState(Kind.PREVIEW, 100, r, uri, filename, null, null);
        }
        public static ImportState error(String msg) {
            return new ImportState(Kind.ERROR, 0, null, null, null, msg, null);
        }
        public static ImportState imported(String bookId) {
            return new ImportState(Kind.IMPORTED, 100, null, null, null, null, bookId);
        }
    }

    private final BookRepository bookRepository;
    private final MdImporter mdImporter;
    private final TxtImporter txtImporter;
    private final PdfTextImporter pdfImporter;
    private final PdfChapterCache pdfCache;
    private final AppExecutors executors;
    private final Context appContext;

    private final MutableLiveData<ImportState> state = new MutableLiveData<>(ImportState.idle());

    public AddBookViewModel() {
        this.bookRepository = App.get().container().bookRepository();
        this.mdImporter = App.get().container().mdImporter();
        this.txtImporter = App.get().container().txtImporter();
        this.pdfImporter = App.get().container().pdfTextImporter();
        this.pdfCache = App.get().container().pdfChapterCache();
        this.executors = App.get().container().executors();
        this.appContext = App.get().container().appContext();
    }

    public LiveData<ImportState> state() {
        return state;
    }

    public void onFilePicked(@NonNull Uri uri, @NonNull String filename) {
        Book.BookFormat fmt = Book.BookFormat.fromExtension(filename);
        if (fmt == null) {
            state.setValue(ImportState.error("仅支持 .md / .pdf / .txt"));
            return;
        }
        final BookImporter importer = pickImporter(fmt);
        state.setValue(ImportState.parsing(uri, filename, 0));
        executors.io().execute(() -> {
            String bookId = UUID.randomUUID().toString();
            try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IllegalStateException("无法读取文件");
                ParseResult r = importer.parse(in, filename, bookId, percent ->
                        executors.main().execute(() ->
                                state.setValue(ImportState.parsing(uri, filename, percent))));
                executors.main().execute(() -> state.setValue(ImportState.preview(r, uri, filename)));
            } catch (NoTextLayerException e) {
                executors.main().execute(() -> state.setValue(ImportState.error("该 PDF 无文本层，暂不支持扫描版")));
            } catch (Throwable t) {
                executors.main().execute(() -> state.setValue(
                        ImportState.error("导入失败：" + t.getClass().getSimpleName())));
            }
        });
    }

    public void confirmImport() {
        ImportState s = state.getValue();
        if (s == null || s.kind != ImportState.Kind.PREVIEW || s.preview == null
                || s.sourceUri == null) return;
        final ParseResult r = s.preview;
        final Uri uri = s.sourceUri;
        executors.io().execute(() -> {
            try {
                try {
                    appContext.getContentResolver().takePersistableUriPermission(
                            uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (SecurityException ignored) {}
                if (r.format == Book.BookFormat.PDF) {
                    bookRepository.persistPdf(r, uri.toString(), pdfCache);
                } else {
                    bookRepository.persist(r, uri.toString());
                }
                executors.main().execute(() -> state.setValue(ImportState.imported(r.bookId)));
            } catch (Throwable t) {
                executors.main().execute(() -> state.setValue(
                        ImportState.error("写入失败：" + t.getClass().getSimpleName())));
            }
        });
    }

    private BookImporter pickImporter(Book.BookFormat fmt) {
        switch (fmt) {
            case MD: return mdImporter;
            case PDF: return pdfImporter;
            default: return txtImporter;
        }
    }
}
