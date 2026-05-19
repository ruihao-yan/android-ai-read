package reading.runyan;

import android.app.Application;

import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;

import reading.runyan.core.concurrent.AppExecutors;
import reading.runyan.di.AppContainer;

public final class App extends Application {

    private static App instance;
    private AppContainer container;

    public static App get() {
        return instance;
    }

    public AppContainer container() {
        return container;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        // Init PdfBox font/resource loader once. Cheap to call, required before
        // any PdfBox usage. Used by PdfTextImporter (Task 7).
        PDFBoxResourceLoader.init(getApplicationContext());
        this.container = new AppContainer(this);
        // Clean up any messages stuck in 'generating' from a previous process death.
        AppExecutors.get().io().execute(() -> container.orphanMessageCleaner().clean());
    }
}
