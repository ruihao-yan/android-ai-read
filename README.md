# Reading Runyan

An Android AI-assisted reading application that imports books and provides an interactive AI chat experience while reading.

## Features

- **Book Import** — Import books in Markdown and PDF formats
- **Reader** — Clean reading interface with chapter navigation
- **AI Chat** — Real-time streaming AI responses via Server-Sent Events
- **Library** — Manage your book collection
- **Session History** — Persistent reading sessions and message history
- **Secure Storage** — API keys stored with EncryptedSharedPreferences
- **Provider Settings** — Configurable LLM backend providers

## Tech Stack

| Layer | Library |
|---|---|
| Architecture | MVVM · AndroidX Lifecycle · LiveData · ViewModel |
| Database | Room 2.6.1 |
| UI | Material Design 3 · ViewBinding · RecyclerView · ConstraintLayout |
| Networking | OkHttp 4.12.0 · Server-Sent Events (streaming) |
| Content | Markwon (Markdown) · PdfBox-Android (PDF extraction) |
| Security | EncryptedSharedPreferences |
| Language | Java 11 |
| Min SDK | 26 (Android 8.0) |

## Project Structure

```
app/src/main/java/reading/runyan/
├── data/
│   ├── db/          # Room database, DAOs, entities
│   └── repository/  # Repository layer
├── ui/
│   ├── home/        # HomeActivity, HomeFragment, HomeViewModel
│   ├── library/     # LibraryActivity, LibraryViewModel
│   ├── reader/      # ReaderActivity, ReaderViewModel
│   ├── addbook/     # AddBookActivity, AddBookViewModel
│   └── settings/    # SettingsActivity, SettingsFragment, ProvidersActivity
└── MainActivity.java
```

## Getting Started

1. Clone the repository
2. Open in Android Studio
3. Build and run on a device or emulator (API 26+)
4. In Settings, configure your LLM provider and API key
5. Import a book from the Library screen and start reading

## License

MIT
