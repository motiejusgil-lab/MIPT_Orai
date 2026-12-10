package lt.mipt.weathermap;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.function.LongSupplier;

/** Serial background I/O with a session gate and generation-based result cancellation. */
public final class WeatherRepository {
    public interface Callback<T> {
        void success(T value);
        void error(AppError error);
    }
    private interface Work<T> { T run() throws AppError; }
    private final AuthService auth;
    private final WeatherService weather;
    private final SessionStore store;
    private final ExecutorService io;
    private final Executor main;
    private final LongSupplier clock;
    private final LongSupplier monotonic;
    private final Object lock = new Object();
    private Session session;
    private long sessionExpiresElapsedAt, verifiedWallAt;
    private long generation;

    public WeatherRepository(AuthService auth, WeatherService weather, SessionStore store,
                             ExecutorService io, Executor main, LongSupplier clock) {
        this(auth, weather, store, io, main, clock, () -> System.nanoTime() / 1_000_000L);
    }
    public WeatherRepository(AuthService auth, WeatherService weather, SessionStore store,
                             ExecutorService io, Executor main, LongSupplier clock, LongSupplier monotonic) {
        this.auth = auth; this.weather = weather; this.store = store;
        this.io = io; this.main = main; this.clock = clock; this.monotonic = monotonic;
    }
    public Session currentSession() { synchronized (lock) { return session; } }
    public String apiKey() { return store.apiKey(); }
    public boolean configured() { return FirebaseAuthClient.validApiKey(apiKey()); }
    public void setApiKey(String key) throws AppError {
        if (!FirebaseAuthClient.validApiKey(key)) throw new AppError(AppError.Kind.CONFIG);
        synchronized (lock) { generation++; session = null; store.setApiKey(key); }
    }
    public void restore(Callback<Session> callback) {
        long request = generation();
        execute(request, () -> {
            Session previous = store.load();
            if (previous == null || !configured()) return null;
            // A saved local token alone never authorizes weather access: Firebase is contacted first.
            Session refreshed = auth.refresh(apiKey(), previous);
            install(request, refreshed);
            return refreshed;
        }, callback);
    }
    public void authenticate(String email, String password, boolean register, Callback<Session> callback) {
        final long request;
        synchronized (lock) { generation++; request = generation; session = null; store.clear(); }
        execute(request, () -> {
            Session authenticated = auth.authenticate(apiKey(), email, password, register);
            install(request, authenticated);
            return authenticated;
        }, callback);
    }
    public void resetPassword(String email, Callback<Void> callback) {
        execute(generation(), () -> { auth.resetPassword(apiKey(), email); return null; }, callback);
    }
    public void loadPlaces(boolean force, Callback<List<WeatherData.Place>> callback) {
        long request = generation();
        execute(request, () -> {
            requireSession(request);
            return weather.places(force);
        }, callback);
    }
    public void loadForecast(String code, Callback<WeatherData.Forecast> callback) {
        long request = generation();
        execute(request, () -> {
            requireSession(request);
            return weather.forecast(code);
        }, callback);
    }
    public void signOut() {
        synchronized (lock) { generation++; session = null; store.clear(); }
        // Runs after any currently executing request, so the cache has a single owner thread.
        io.execute(weather::clearCache);
    }
    public void shutdown() { io.shutdownNow(); }
    private long generation() { synchronized (lock) { return generation; } }
    private boolean current(long request) { synchronized (lock) { return request == generation; } }
    private void install(long request, Session value) throws AppError {
        synchronized (lock) {
            if (request != generation) throw new AppError(AppError.Kind.SESSION);
            long now = clock.getAsLong();
            if (!value.usableAt(now)) throw new AppError(AppError.Kind.SESSION);
            store.save(value);
            session = value;
            verifiedWallAt = now;
            sessionExpiresElapsedAt = monotonic.getAsLong() + (value.expiresAt - now);
        }
    }
    private void requireSession(long request) throws AppError {
        Session snapshot;
        long elapsedDeadline, verifiedWall;
        synchronized (lock) {
            if (request != generation || session == null) throw new AppError(AppError.Kind.SESSION);
            snapshot = session;
            elapsedDeadline = sessionExpiresElapsedAt;
            verifiedWall = verifiedWallAt;
        }
        long now = clock.getAsLong();
        if (!snapshot.usableAt(now) || now < verifiedWall
                || monotonic.getAsLong() >= elapsedDeadline - 60_000L) {
            Session refreshed = auth.refresh(apiKey(), snapshot);
            install(request, refreshed);
        }
        synchronized (lock) {
            if (request != generation || session == null) throw new AppError(AppError.Kind.SESSION);
        }
    }
    private <T> void execute(long request, Work<T> work, Callback<T> callback) {
        io.execute(() -> {
            if (!current(request)) return;
            try {
                T value = work.run();
                main.execute(() -> { if (current(request)) callback.success(value); });
            } catch (AppError error) {
                if (error.kind == AppError.Kind.SESSION || error.kind == AppError.Kind.DISABLED
                        || error.kind == AppError.Kind.CREDENTIALS) {
                    synchronized (lock) {
                        if (request == generation) { session = null; store.clear(); }
                    }
                }
                main.execute(() -> { if (current(request)) callback.error(error); });
            } catch (RuntimeException unexpected) {
                // Invalid external data must produce a recoverable UI error, never a stuck spinner.
                main.execute(() -> { if (current(request)) callback.error(new AppError(AppError.Kind.DATA)); });
            }
        });
    }
}
