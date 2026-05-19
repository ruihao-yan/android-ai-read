package reading.runyan.feature.addbook;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import reading.runyan.R;
import reading.runyan.databinding.ActivityAddBookBinding;
import reading.runyan.feature.reader.ReaderActivity;

public final class AddBookActivity extends AppCompatActivity {

    private ActivityAddBookBinding binding;
    private AddBookViewModel viewModel;

    private final ActivityResultLauncher<String[]> picker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                String filename = queryDisplayName(uri);
                viewModel.onFilePicked(uri, filename);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddBookBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.topbar.topbarTitle.setText(R.string.add_title);
        binding.topbar.topbarBack.setOnClickListener(v -> finish());
        binding.topbar.topbarAction.setVisibility(View.INVISIBLE);

        viewModel = new ViewModelProvider(this).get(AddBookViewModel.class);

        binding.addUploadCard.setOnClickListener(v -> picker.launch(new String[]{
                "text/markdown",
                "text/plain",
                "application/pdf",
                "application/octet-stream" // some pickers report .md as octet-stream
        }));

        binding.addConfirm.setOnClickListener(v -> viewModel.confirmImport());

        viewModel.state().observe(this, this::renderState);
    }

    private void renderState(AddBookViewModel.ImportState s) {
        // Reset visibility blocks.
        binding.addPreviewEmpty.setVisibility(View.GONE);
        binding.addProgressWrap.setVisibility(View.GONE);
        binding.addPreviewCard.setVisibility(View.GONE);
        binding.addErrorText.setVisibility(View.GONE);

        switch (s.kind) {
            case IDLE:
                binding.addPreviewEmpty.setVisibility(View.VISIBLE);
                binding.addConfirm.setEnabled(false);
                break;
            case PARSING:
                binding.addProgressWrap.setVisibility(View.VISIBLE);
                binding.addPreviewProgress.setProgress(s.progress);
                binding.addProgressLabel.setText(
                        getString(R.string.add_parsing) + " " + s.progress + "%");
                binding.addConfirm.setEnabled(false);
                break;
            case PREVIEW:
                binding.addPreviewCard.setVisibility(View.VISIBLE);
                if (s.preview != null) {
                    int chapterCount = s.preview.chapters.size();
                    int blockCount = 0;
                    for (java.util.List<reading.runyan.domain.model.Block> v : s.preview.blocksByChapter.values()) {
                        blockCount += v.size();
                    }
                    binding.addPreviewName.setText(s.filename);
                    binding.addPreviewMeta.setText(getString(R.string.add_chapter_count, chapterCount, blockCount));
                    binding.addPreviewIcon.setText(s.preview.format.name());
                }
                binding.addConfirm.setEnabled(true);
                break;
            case ERROR:
                binding.addErrorText.setVisibility(View.VISIBLE);
                binding.addErrorText.setText(s.errorMessage == null ? "" : s.errorMessage);
                binding.addConfirm.setEnabled(false);
                break;
            case IMPORTED:
                if (s.importedBookId != null) {
                    Intent i = new Intent(this, ReaderActivity.class);
                    i.putExtra(ReaderActivity.EXTRA_BOOK_ID, s.importedBookId);
                    startActivity(i);
                    finish();
                }
                break;
        }
    }

    private String queryDisplayName(Uri uri) {
        String fallback = uri.getLastPathSegment();
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String n = c.getString(idx);
                    if (n != null) return n;
                }
            }
        } catch (Throwable ignored) {}
        return fallback == null ? "unknown" : fallback;
    }
}
