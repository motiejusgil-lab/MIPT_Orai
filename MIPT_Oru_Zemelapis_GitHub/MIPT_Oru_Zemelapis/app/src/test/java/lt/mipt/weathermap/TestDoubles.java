package lt.mipt.weathermap;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.*;

final class TestDoubles {
    static final String KEY = "AIza" + "A".repeat(35);
    static final class Store implements SessionStore {
        String key = KEY;
        Session session;
        boolean failSave;
        public String apiKey() { return key; }
        public void setApiKey(String key) { this.key = key; session = null; }
        public Session load() { return session; }
        public void save(Session session) throws AppError {
            if (failSave) throw new AppError(AppError.Kind.STORAGE);
            this.session = session;
        }
        public void clear() { session = null; }
    }
    static final class Auth implements AuthService {
        final AtomicLong clock;
        int logins, refreshes;
        AppError.Kind refreshFailure;
        CountDownLatch entered, release;
        Auth(AtomicLong clock) { this.clock = clock; }
        Session session() { return new Session("uid", "user@example.com", "server-id-token", "server-refresh-token", clock.get() + 3_600_000L); }
        public Session authenticate(String key, String email, String password, boolean register) throws AppError {
            logins++;
            if (entered != null) {
                entered.countDown();
                try { if (!release.await(5, TimeUnit.SECONDS)) throw new AppError(AppError.Kind.NETWORK); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new AppError(AppError.Kind.NETWORK); }
            }
            return session();
        }
        public Session refresh(String key, Session previous) throws AppError {
            refreshes++;
            if (refreshFailure != null) throw new AppError(refreshFailure);
            return session();
        }
        public void resetPassword(String key, String email) { }
    }
    static final class Weather implements WeatherService {
        int placeCalls, forecastCalls, clears;
        public List<WeatherData.Place> places(boolean force) {
            placeCalls++;
            return List.of(new WeatherData.Place("vilnius", "Vilnius", "Vilniaus miesto savivaldybė",54.69,25.28));
        }
        public WeatherData.Forecast forecast(String code) { forecastCalls++; return null; }
        public void clearCache() { clears++; }
    }
    static final class Result<T> implements WeatherRepository.Callback<T> {
        final CountDownLatch done = new CountDownLatch(1);
        T value; AppError error;
        public void success(T value) { this.value = value; done.countDown(); }
        public void error(AppError error) { this.error = error; done.countDown(); }
        Result<T> await() throws InterruptedException { assertTrue("Callback timed out", done.await(5, TimeUnit.SECONDS)); return this; }
    }
}
