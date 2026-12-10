package lt.mipt.weathermap;

import android.app.Application;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public class WeatherApp extends Application {
    private WeatherRepository repository;
    @Override public void onCreate() {
        super.onCreate();
        HttpTransport http = new HttpTransport();
        Handler handler = new Handler(Looper.getMainLooper());
        repository = new WeatherRepository(new FirebaseAuthClient(http, identityHeaders(), System::currentTimeMillis),
                new MeteoClient(http, System::currentTimeMillis), new SecureSessionStore(this),
                Executors.newSingleThreadExecutor(), handler::post, System::currentTimeMillis,
                android.os.SystemClock::elapsedRealtime);
    }
    public WeatherRepository repository() { return repository; }
    Map<String, String> identityHeaders() {
        Map<String, String> headers = new HashMap<>();
        headers.put("X-Android-Package", getPackageName());
        try {
            Signature[] signatures;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                signatures = info.signingInfo.getApkContentsSigners();
            } else {
                @SuppressWarnings("deprecation") PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES);
                @SuppressWarnings("deprecation") Signature[] legacy = info.signatures;
                signatures = legacy;
            }
            byte[] fingerprint = MessageDigest.getInstance("SHA-1").digest(signatures[0].toByteArray());
            StringBuilder hex = new StringBuilder();
            for (byte value : fingerprint) hex.append(String.format(java.util.Locale.ROOT, "%02X", value & 0xff));
            headers.put("X-Android-Cert", hex.toString());
        } catch (Exception ignored) {
            // Unrestricted Firebase API keys do not require a certificate header.
        }
        return headers;
    }
}
