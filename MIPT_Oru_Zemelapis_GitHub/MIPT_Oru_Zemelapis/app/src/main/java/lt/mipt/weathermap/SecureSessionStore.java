package lt.mipt.weathermap;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Refresh and ID tokens are encrypted with an Android Keystore AES-GCM key. */
public final class SecureSessionStore implements SessionStore {
    private static final String ALIAS = "lt.mipt.weathermap.session.v1";
    private final SharedPreferences preferences;
    public SecureSessionStore(Context context) {
        preferences = context.getSharedPreferences("authentication", Context.MODE_PRIVATE);
    }
    @Override public String apiKey() { return preferences.getString("apiKey", BuildConfig.FIREBASE_API_KEY); }
    @Override public void setApiKey(String key) throws AppError {
        if (!preferences.edit().putString("apiKey", key).remove("session").commit())
            throw new AppError(AppError.Kind.STORAGE);
    }
    @Override public Session load() throws AppError {
        String encoded = preferences.getString("session", null);
        if (encoded == null) return null;
        try {
            String[] parts = encoded.split(":", -1);
            if (parts.length != 2) throw new IllegalArgumentException("Invalid encrypted session");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            String raw = new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
            return Session.fromJson(new JSONObject(raw));
        } catch (Exception e) {
            clear();
            throw new AppError(AppError.Kind.STORAGE, e);
        }
    }
    @Override public void save(Session session) throws AppError {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key());
            String iv = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP);
            String encrypted = Base64.encodeToString(cipher.doFinal(
                    session.toJson().toString().getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
            if (!preferences.edit().putString("session", iv + ":" + encrypted).commit())
                throw new AppError(AppError.Kind.STORAGE);
        } catch (AppError e) { throw e; }
        catch (Exception e) { throw new AppError(AppError.Kind.STORAGE, e); }
    }
    @Override public void clear() { preferences.edit().remove("session").apply(); }
    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) return (SecretKey) store.getKey(ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }
}
