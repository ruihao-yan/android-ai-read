package reading.runyan.data.provider;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import java.io.IOException;
import java.security.GeneralSecurityException;

import reading.runyan.domain.model.ProviderId;

/**
 * Persists per-provider API keys in EncryptedSharedPreferences.
 *
 * Keys never appear in logs and are read only when constructing a request.
 * Falls back to plain SharedPreferences if Keystore initialization fails on
 * a particular device, with a warning logged (the whole app shouldn't crash
 * because of one ROM bug).
 */
public final class ProviderConfigStore {

    private static final String PREFS_NAME = "provider_config_secure";
    private static final String KEY_API_KEY_PREFIX = "apikey.";
    private static final String KEY_CONFIGURED_PREFIX = "configured.";

    private final SharedPreferences prefs;

    public ProviderConfigStore(@NonNull Context context) {
        SharedPreferences resolved;
        try {
            MasterKey masterKey = new MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            resolved = EncryptedSharedPreferences.create(
                    context,
                    PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
        } catch (GeneralSecurityException | IOException e) {
            // Fallback: plain prefs. Logged but not fatal.
            android.util.Log.w("ProviderConfigStore",
                    "Failed to init EncryptedSharedPreferences, falling back to plain", e);
            resolved = context.getSharedPreferences(
                    PREFS_NAME + "_plain", Context.MODE_PRIVATE);
        }
        this.prefs = resolved;
    }

    public void setApiKey(@NonNull ProviderId provider, @NonNull String apiKey) {
        prefs.edit()
                .putString(KEY_API_KEY_PREFIX + provider.id, apiKey)
                .putBoolean(KEY_CONFIGURED_PREFIX + provider.id, !apiKey.isEmpty())
                .apply();
    }

    @Nullable
    public String getApiKey(@NonNull ProviderId provider) {
        return prefs.getString(KEY_API_KEY_PREFIX + provider.id, null);
    }

    public boolean isConfigured(@NonNull ProviderId provider) {
        return prefs.getBoolean(KEY_CONFIGURED_PREFIX + provider.id, false);
    }

    public void clear(@NonNull ProviderId provider) {
        prefs.edit()
                .remove(KEY_API_KEY_PREFIX + provider.id)
                .remove(KEY_CONFIGURED_PREFIX + provider.id)
                .apply();
    }
}
