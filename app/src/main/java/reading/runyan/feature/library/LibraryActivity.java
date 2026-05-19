package reading.runyan.feature.library;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import reading.runyan.R;
import reading.runyan.databinding.ActivityLibraryBinding;
import reading.runyan.feature.addbook.AddBookActivity;
import reading.runyan.feature.reader.ReaderActivity;

public final class LibraryActivity extends AppCompatActivity {

    private ActivityLibraryBinding binding;
    private LibraryViewModel viewModel;
    private BookListAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLibraryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.topbar.topbarTitle.setText(R.string.library_title);
        binding.topbar.topbarBack.setOnClickListener(v -> finish());
        binding.topbar.topbarAction.setVisibility(View.VISIBLE);
        binding.topbar.topbarAction.setImageResource(R.drawable.ic_add);
        binding.topbar.topbarAction.setOnClickListener(v ->
                startActivity(new Intent(this, AddBookActivity.class)));

        binding.libraryEmptyAction.setOnClickListener(v ->
                startActivity(new Intent(this, AddBookActivity.class)));

        adapter = new BookListAdapter(
                book -> {
                    Intent i = new Intent(this, ReaderActivity.class);
                    i.putExtra(ReaderActivity.EXTRA_BOOK_ID, book.id);
                    startActivity(i);
                },
                book -> viewModel.deleteBook(book.id));
        binding.libraryList.setLayoutManager(new LinearLayoutManager(this));
        binding.libraryList.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(LibraryViewModel.class);
        viewModel.books().observe(this, list -> {
            boolean empty = list == null || list.isEmpty();
            binding.libraryList.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.libraryEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            adapter.submitList(list);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        viewModel.refresh();
    }
}
