package reading.runyan.feature.main;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import reading.runyan.R;
import reading.runyan.databinding.ActivityMainBinding;
import reading.runyan.feature.home.HomeFragment;
import reading.runyan.feature.settings.SettingsFragment;

public final class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState == null) {
            showFragment(new HomeFragment(), false);
        }

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                showFragment(new HomeFragment(), false);
                return true;
            } else if (id == R.id.nav_settings) {
                showFragment(new SettingsFragment(), false);
                return true;
            }
            return false;
        });
    }

    private void showFragment(Fragment fragment, boolean addToBack) {
        var tx = getSupportFragmentManager().beginTransaction()
                .replace(R.id.main_container, fragment);
        if (addToBack) tx.addToBackStack(null);
        tx.commit();
    }
}
