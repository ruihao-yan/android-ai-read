package reading.runyan.feature.settings;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import reading.runyan.R;
import reading.runyan.databinding.ActivitySettingsBinding;

public final class SettingsActivity extends AppCompatActivity {

    private ActivitySettingsBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.topbar.topbarTitle.setText(R.string.settings_title);
        binding.topbar.topbarBack.setOnClickListener(v -> finish());
        binding.topbar.topbarAction.setVisibility(View.INVISIBLE);

        View.OnClickListener comingSoon = v ->
                Toast.makeText(this, R.string.settings_coming_soon, Toast.LENGTH_SHORT).show();
        binding.settingsRowProvider.setOnClickListener(comingSoon);
        binding.settingsRowReading.setOnClickListener(comingSoon);
    }
}
