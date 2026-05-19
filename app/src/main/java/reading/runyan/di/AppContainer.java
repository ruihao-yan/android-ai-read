package reading.runyan.di;

import android.content.Context;

import reading.runyan.core.concurrent.AppExecutors;
import reading.runyan.data.cache.PdfChapterCache;
import reading.runyan.data.cleanup.OrphanMessageCleaner;
import reading.runyan.data.compaction.CompactionService;
import reading.runyan.data.db.AppDatabase;
import reading.runyan.data.importer.MdImporter;
import reading.runyan.data.importer.PdfTextImporter;
import reading.runyan.data.importer.TxtImporter;
import reading.runyan.data.llm.GoModelCatalogFetcher;
import reading.runyan.data.llm.GoModelCatalogRepository;
import reading.runyan.data.llm.GoModelCatalogSharedPrefsCache;
import reading.runyan.data.llm.LlmClient;
import reading.runyan.data.provider.ProviderConfigStore;
import reading.runyan.data.repo.BookRepository;
import reading.runyan.data.repo.ChapterRepository;
import reading.runyan.data.repo.MessageRepository;
import reading.runyan.data.repo.SessionRepository;

public final class AppContainer {

    private final Context appContext;
    private final AppExecutors executors;
    private final AppDatabase database;
    private final PdfChapterCache pdfChapterCache;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;
    private final MdImporter mdImporter;
    private final TxtImporter txtImporter;
    private final PdfTextImporter pdfTextImporter;
    private final ProviderConfigStore providerConfigStore;
    private final SessionRepository sessionRepository;
    private final MessageRepository messageRepository;
    private final LlmClient llmClient;
    private final GoModelCatalogRepository goModelCatalogRepository;
    private final CompactionService compactionService;
    private final OrphanMessageCleaner orphanMessageCleaner;

    public AppContainer(Context appContext) {
        this.appContext = appContext.getApplicationContext();
        this.executors = AppExecutors.get();
        this.database = AppDatabase.create(this.appContext);
        this.pdfChapterCache = new PdfChapterCache(this.appContext);
        this.bookRepository = new BookRepository(database);
        this.chapterRepository = new ChapterRepository(
                database.chapterDao(), database.blockDao(), pdfChapterCache);
        this.mdImporter = new MdImporter();
        this.txtImporter = new TxtImporter();
        this.pdfTextImporter = new PdfTextImporter();
        this.providerConfigStore = new ProviderConfigStore(this.appContext);
        this.sessionRepository = new SessionRepository(database.sessionDao());
        this.messageRepository = new MessageRepository(database.messageDao());
        this.llmClient = new LlmClient();
        this.goModelCatalogRepository = new GoModelCatalogRepository(
                new GoModelCatalogSharedPrefsCache(this.appContext),
                new GoModelCatalogFetcher());
        this.compactionService = new CompactionService(
                messageRepository, providerConfigStore, llmClient);
        this.orphanMessageCleaner = new OrphanMessageCleaner(messageRepository);
    }

    public Context appContext() { return appContext; }
    public AppExecutors executors() { return executors; }
    public AppDatabase database() { return database; }
    public PdfChapterCache pdfChapterCache() { return pdfChapterCache; }
    public BookRepository bookRepository() { return bookRepository; }
    public ChapterRepository chapterRepository() { return chapterRepository; }
    public MdImporter mdImporter() { return mdImporter; }
    public TxtImporter txtImporter() { return txtImporter; }
    public PdfTextImporter pdfTextImporter() { return pdfTextImporter; }
    public ProviderConfigStore providerConfigStore() { return providerConfigStore; }
    public SessionRepository sessionRepository() { return sessionRepository; }
    public MessageRepository messageRepository() { return messageRepository; }
    public LlmClient llmClient() { return llmClient; }
    public GoModelCatalogRepository goModelCatalogRepository() { return goModelCatalogRepository; }
    public CompactionService compactionService() { return compactionService; }
    public OrphanMessageCleaner orphanMessageCleaner() { return orphanMessageCleaner; }
}
