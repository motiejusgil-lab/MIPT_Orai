package lt.mipt.weathermap;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.Assert.*;

public class WeatherRepositoryTest {
    AtomicLong clock;
    TestDoubles.Store store;
    TestDoubles.Auth auth;
    TestDoubles.Weather weather;
    ExecutorService io;
    WeatherRepository repository;
    @Before public void setup() {
        clock = new AtomicLong(1_000_000L); store = new TestDoubles.Store();
        auth = new TestDoubles.Auth(clock); weather = new TestDoubles.Weather();
        io = Executors.newSingleThreadExecutor();
        repository = new WeatherRepository(auth, weather, store, io, Runnable::run, clock::get);
    }
    @After public void close() { repository.shutdown(); }
    private void login() throws Exception {
        TestDoubles.Result<Session> result = new TestDoubles.Result<>();
        repository.authenticate("user@example.com", "password", false, result);
        assertNull(result.await().error); assertNotNull(repository.currentSession());
    }
    @Test public void loggedOutUserCannotCallPlacesApi() throws Exception {
        TestDoubles.Result<List<WeatherData.Place>> result = new TestDoubles.Result<>();
        repository.loadPlaces(false, result);
        assertEquals(AppError.Kind.SESSION, result.await().error.kind); assertEquals(0, weather.placeCalls);
    }
    @Test public void loggedOutUserCannotCallForecastApi() throws Exception {
        TestDoubles.Result<WeatherData.Forecast> result = new TestDoubles.Result<>();
        repository.loadForecast("vilnius", result);
        assertEquals(AppError.Kind.SESSION, result.await().error.kind); assertEquals(0, weather.forecastCalls);
    }
    @Test public void loginEnablesApiAndLogoutBlocksItAgain() throws Exception {
        login();
        TestDoubles.Result<List<WeatherData.Place>> first = new TestDoubles.Result<>();
        repository.loadPlaces(false, first); assertEquals(1, first.await().value.size());
        repository.signOut();
        TestDoubles.Result<List<WeatherData.Place>> second = new TestDoubles.Result<>();
        repository.loadPlaces(false, second); assertEquals(AppError.Kind.SESSION, second.await().error.kind);
        assertEquals(1, weather.placeCalls); assertNull(store.session);
    }
    @Test public void savedSessionIsVerifiedWithFirebaseBeforeApiAccess() throws Exception {
        store.session = auth.session();
        TestDoubles.Result<Session> result = new TestDoubles.Result<>();
        repository.restore(result); assertNotNull(result.await().value); assertEquals(1, auth.refreshes);
    }
    @Test public void revokedSavedSessionNeverEnablesApi() throws Exception {
        store.session = auth.session(); auth.refreshFailure = AppError.Kind.SESSION;
        TestDoubles.Result<Session> restored = new TestDoubles.Result<>();
        repository.restore(restored); assertEquals(AppError.Kind.SESSION, restored.await().error.kind);
        TestDoubles.Result<List<WeatherData.Place>> places = new TestDoubles.Result<>();
        repository.loadPlaces(false, places); places.await(); assertEquals(0, weather.placeCalls);
        assertNull(store.session); assertNull(repository.currentSession());
    }
    @Test public void expiredTokenIsRefreshedBeforeWeatherRequest() throws Exception {
        login(); clock.addAndGet(3_600_001L);
        TestDoubles.Result<List<WeatherData.Place>> result = new TestDoubles.Result<>();
        repository.loadPlaces(false, result); assertNull(result.await().error);
        assertEquals(1, auth.refreshes); assertEquals(1, weather.placeCalls);
    }
    @Test public void failedRefreshDoesNotSendWeatherRequest() throws Exception {
        login(); clock.addAndGet(3_600_001L); auth.refreshFailure = AppError.Kind.NETWORK;
        TestDoubles.Result<List<WeatherData.Place>> result = new TestDoubles.Result<>();
        repository.loadPlaces(false, result); assertEquals(AppError.Kind.NETWORK, result.await().error.kind);
        assertEquals(0, weather.placeCalls);
    }
    @Test public void logoutDuringLoginCannotResurrectSessionOrDeliverStaleResult() throws Exception {
        auth.entered = new CountDownLatch(1); auth.release = new CountDownLatch(1);
        TestDoubles.Result<Session> result = new TestDoubles.Result<>();
        repository.authenticate("user@example.com", "password", false, result);
        assertTrue(auth.entered.await(5, TimeUnit.SECONDS));
        repository.signOut(); auth.release.countDown(); io.submit(() -> {}).get(5, TimeUnit.SECONDS);
        assertNull(repository.currentSession()); assertNull(store.session); assertEquals(1L, result.done.getCount());
    }
    @Test public void storageFailureDoesNotAuthorizeSession() throws Exception {
        store.failSave = true;
        TestDoubles.Result<Session> result = new TestDoubles.Result<>();
        repository.authenticate("user@example.com", "password", false, result);
        assertEquals(AppError.Kind.STORAGE, result.await().error.kind); assertNull(repository.currentSession());
    }
    @Test public void clockRollbackCannotKeepAnActuallyExpiredTokenAuthorized() throws Exception {
        AtomicLong elapsed = new AtomicLong(1000L);
        repository.shutdown(); io = Executors.newSingleThreadExecutor();
        repository = new WeatherRepository(auth, weather, store, io, Runnable::run, clock::get, elapsed::get);
        login();
        elapsed.addAndGet(3_600_001L);
        clock.addAndGet(-100_000L);
        auth.refreshFailure = AppError.Kind.SESSION;
        TestDoubles.Result<List<WeatherData.Place>> result = new TestDoubles.Result<>();
        repository.loadPlaces(false, result);
        assertNotNull("Expired token must be refreshed even if the wall clock moved backwards", result.await().error);
        assertEquals(AppError.Kind.SESSION, result.error.kind);
        assertEquals(0, weather.placeCalls);
    }
}
