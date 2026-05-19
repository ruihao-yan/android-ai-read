package reading.runyan.feature.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import reading.runyan.R;
import reading.runyan.databinding.FragmentSettingsBinding;

public final class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.settingsRowProvider.setOnClickListener(v ->
                startActivity(new android.content.Intent(requireContext(),
                        reading.runyan.feature.providers.ProvidersActivity.class)));

        View.OnClickListener comingSoon = v ->
                Toast.makeText(requireContext(), R.string.settings_coming_soon, Toast.LENGTH_SHORT).show();
        binding.settingsRowReading.setOnClickListener(comingSoon);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
