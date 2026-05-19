package reading.runyan.feature.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import reading.runyan.databinding.ActivityHomeBinding;
import reading.runyan.feature.addbook.AddBookActivity;
import reading.runyan.feature.library.BookListAdapter;
import reading.runyan.feature.library.LibraryActivity;
import reading.runyan.feature.reader.ReaderActivity;
import reading.runyan.feature.settings.SettingsActivity;

public final class HomeActivity extends AppCompatActivity {

    private ActivityHomeBinding binding;
    private HomeViewModel viewModel;
    private BookListAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.homeActionAdd.setOnClickListener(v ->
                startActivity(new Intent(this, AddBookActivity.class)));
        binding.homeActionLibrary.setOnClickListener(v ->
                startActivity(new Intent(this, LibraryActivity.class)));
        binding.homeRecentAll.setOnClickListener(v ->
                startActivity(new Intent(this, LibraryActivity.class)));
        binding.homeTabSettings.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        binding.homeTabHome.setOnClickListener(v -> { /* already here */ });

        adapter = new BookListAdapter(
                book -> {
                    Intent i = new Intent(this, ReaderActivity.class);
                    i.putExtra(ReaderActivity.EXTRA_BOOK_ID, book.id);
                    startActivity(i);
                },
                book -> viewModel.deleteBook(book.id));
        binding.homeRecentList.setLayoutManager(new LinearLayoutManager(this));
        binding.homeRecentList.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        viewModel.recentBooks().observe(this, list -> {
            boolean empty = list == null || list.isEmpty();
            binding.homeRecentList.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.homeRecentEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            adapter.submitList(list);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        viewModel.refresh();
    }
}
