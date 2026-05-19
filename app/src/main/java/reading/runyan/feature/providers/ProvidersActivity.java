package reading.runyan.feature.providers;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import reading.runyan.App;
import reading.runyan.R;
import reading.runyan.data.provider.ProviderConfigStore;
import reading.runyan.databinding.ActivityProvidersBinding;
import reading.runyan.domain.model.ProviderId;

public final class ProvidersActivity extends AppCompatActivity {

    public static final String EXTRA_RETURN_TO_READER = "return_to_reader";

    private ActivityProvidersBinding binding;
    private ProviderConfigStore store;
    private ProviderId selected = ProviderId.DEEPSEEK;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProvidersBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        store = new ProviderConfigStore(this);

        binding.topbar.topbarTitle.setText(R.string.providers_title);
        binding.topbar.topbarBack.setOnClickListener(v -> finish());
        binding.topbar.topbarAction.setVisibility(View.INVISIBLE);

        renderProviderList();
        loadCurrentKey();

        binding.providersConfirm.setOnClickListener(v -> save());
    }

    private void renderProviderList() {
        binding.providersList.removeAllViews();
        for (ProviderId p : ProviderId.values()) {
            binding.providersList.addView(makeProviderRow(p));
        }
    }

    private View makeProviderRow(ProviderId p) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int dp10 = dp(10);
        int dp9 = dp(9);
        row.setPadding(dp10, dp10, dp10, dp10);

        boolean isSelected = p == selected;
        if (isSelected) {
            row.setBackgroundResource(R.drawable.bg_row_selected);
        } else {
            row.setBackground(null);
        }

        // Logo box
        TextView logo = new TextView(this);
        logo.setText(p.id.equals("deepseek") ? "DS" : "GO");
        logo.setBackgroundResource(R.drawable.bg_file_icon);
        logo.setGravity(Gravity.CENTER);
        logo.setTextColor(Color.parseColor("#514B43"));
        logo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        logo.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        row.addView(logo, logoLp);

        // Text column
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMarginStart(dp(11));
        TextView name = new TextView(this);
        name.setText(p.displayName);
        name.setTextColor(Color.parseColor("#24211D"));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView status = new TextView(this);
        status.setText(store.isConfigured(p)
                ? getString(R.string.providers_status_configured)
                : getString(R.string.providers_status_pending));
        status.setTextColor(Color.parseColor("#6F6A61"));
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        col.addView(name);
        col.addView(status);
        row.addView(col, colLp);

        // Selected hint
        TextView hint = new TextView(this);
        hint.setText("选择");
        hint.setTextColor(Color.parseColor("#2563EB"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(hint);

        // Add bottom margin
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.setMargins(0, 0, 0, dp9);
        row.setLayoutParams(rowLp);

        row.setOnClickListener(v -> {
            selected = p;
            renderProviderList();
            loadCurrentKey();
        });
        return row;
    }

    private void loadCurrentKey() {
        String key = store.getApiKey(selected);
        binding.apiKeyInput.setText(key == null ? "" : key);
        binding.apiKeyInput.setHint(getString(R.string.providers_apikey_hint));
    }

    private void save() {
        String key = binding.apiKeyInput.getText() == null
                ? "" : binding.apiKeyInput.getText().toString().trim();
        if (TextUtils.isEmpty(key)) {
            Toast.makeText(this, R.string.providers_apikey_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        store.setApiKey(selected, key);
        Toast.makeText(this, getString(R.string.providers_saved), Toast.LENGTH_SHORT).show();
        boolean returnToReader = getIntent().getBooleanExtra(EXTRA_RETURN_TO_READER, false);
        if (returnToReader) {
            // Caller is the reader; just finish so reader resumes.
            finish();
        } else {
            finish();
        }
    }

    private int dp(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
