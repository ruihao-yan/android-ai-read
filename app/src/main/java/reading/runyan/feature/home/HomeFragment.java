package reading.runyan.feature.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import reading.runyan.databinding.FragmentHomeBinding;
import reading.runyan.feature.addbook.AddBookActivity;
import reading.runyan.feature.library.BookListAdapter;
import reading.runyan.feature.library.LibraryActivity;
import reading.runyan.feature.reader.ReaderActivity;

public final class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private BookListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.homeActionAdd.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AddBookActivity.class)));
        binding.homeActionLibrary.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LibraryActivity.class)));
        binding.homeRecentAll.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LibraryActivity.class)));

        adapter = new BookListAdapter(
                book -> {
                    Intent i = new Intent(requireContext(), ReaderActivity.class);
                    i.putExtra(ReaderActivity.EXTRA_BOOK_ID, book.id);
                    startActivity(i);
                },
                book -> viewModel.deleteBook(book.id));

        binding.homeRecentList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.homeRecentList.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        viewModel.recentBooks().observe(getViewLifecycleOwner(), list -> {
            boolean empty = list == null || list.isEmpty();
            binding.homeRecentList.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.homeRecentEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            adapter.submitList(list);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) viewModel.refresh();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
