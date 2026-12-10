package lt.mipt.weathermap;

import android.os.Bundle;
import android.os.Looper;
import android.widget.EditText;
import android.widget.ListView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application=MainActivityTest.TestApplication.class)
public class MainActivityTest {
    public static class TestApplication extends WeatherApp {
        final AtomicLong clock=new AtomicLong(System.currentTimeMillis());
        final TestDoubles.Store store=new TestDoubles.Store();
        final TestDoubles.Auth auth=new TestDoubles.Auth(clock);
        final TestDoubles.Weather weather=new TestDoubles.Weather();
        final ExecutorService io=Executors.newSingleThreadExecutor();
        WeatherRepository repository;
        @Override public void onCreate() {
            android.os.Handler handler=new android.os.Handler(Looper.getMainLooper());
            repository=new WeatherRepository(auth,weather,store,io,handler::post,clock::get);
        }
        @Override public WeatherRepository repository() { return repository; }
    }
    TestApplication app;
    @Before public void setup() { app=ApplicationProvider.getApplicationContext(); }
    @After public void close() { app.repository.shutdown(); }
    void idle() throws Exception {
        for(int i=0;i<4;i++){ app.io.submit(()->{}).get(5,TimeUnit.SECONDS); Shadows.shadowOf(Looper.getMainLooper()).idle(); }
    }
    void fill(MainActivity activity) {
        ((EditText)activity.findViewById(R.id.email)).setText("user@example.com");
        ((EditText)activity.findViewById(R.id.password)).setText("test-password");
    }
    @Test public void unauthenticatedLaunchDoesNotRequestWeather() throws Exception {
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            idle(); scenario.onActivity(a->{assertNotNull(a.findViewById(R.id.authenticate));assertNull(a.findViewById(R.id.places_list));});
            assertEquals(0,app.weather.placeCalls); assertEquals(0,app.auth.logins);
        }
    }
    @Test public void invalidEmailIsRejectedBeforeAuthentication() throws Exception {
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            idle(); scenario.onActivity(a->{fill(a);((EditText)a.findViewById(R.id.email)).setText("broken");a.findViewById(R.id.authenticate).performClick();
                assertNotNull(((EditText)a.findViewById(R.id.email)).getError());});
            assertEquals(0,app.auth.logins);
        }
    }
    @Test public void missingConfigurationOpensSetupAndDoesNotFakeLogin() throws Exception {
        app.store.key="";
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            idle(); scenario.onActivity(a->{fill(a);a.findViewById(R.id.authenticate).performClick();});
            assertNotNull(ShadowAlertDialog.getLatestAlertDialog());assertEquals(0,app.auth.logins);assertEquals(0,app.weather.placeCalls);
        }
    }
    @Test public void successfulAuthenticationLoadsPlacesAndLogoutReturnsToLogin() throws Exception {
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            idle();scenario.onActivity(a->{fill(a);a.findViewById(R.id.authenticate).performClick();});idle();
            scenario.onActivity(a->{assertEquals(1,((ListView)a.findViewById(R.id.places_list)).getCount());a.findViewById(R.id.sign_out).performClick();});
            scenario.onActivity(a->{assertNotNull(a.findViewById(R.id.authenticate));assertNull(a.findViewById(R.id.places_list));});
            assertNull(app.repository.currentSession());
        }
    }
    @Test public void rotationDuringAuthenticationPreservesOperationAndDeliversResultOnce() throws Exception {
        app.auth.entered=new CountDownLatch(1);app.auth.release=new CountDownLatch(1);
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            idle();scenario.onActivity(a->{fill(a);a.findViewById(R.id.authenticate).performClick();});
            assertTrue(app.auth.entered.await(5,TimeUnit.SECONDS));scenario.recreate();
            app.auth.release.countDown();idle();
            scenario.onActivity(a->assertNotNull(a.findViewById(R.id.places_list)));
            assertEquals(1,app.auth.logins);assertEquals(1,app.weather.placeCalls);
        }
    }
    @Test public void searchFiltersVisiblePlaces() throws Exception {
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            idle();scenario.onActivity(a->{fill(a);a.findViewById(R.id.authenticate).performClick();});idle();
            scenario.onActivity(a->{((EditText)a.findViewById(R.id.search)).setText("not-a-place");
                assertEquals(0,((ListView)a.findViewById(R.id.places_list)).getCount());
                ((EditText)a.findViewById(R.id.search)).setText("VILNIUS");
                assertEquals(1,((ListView)a.findViewById(R.id.places_list)).getCount());});
        }
    }
    @Test public void passwordsAreNotWrittenToSavedActivityState() throws Exception {
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            idle();scenario.onActivity(a->{fill(a);Bundle state=new Bundle();a.onSaveInstanceState(state);
                assertFalse(state.containsKey("password"));assertFalse(state.toString().contains("test-password"));});
        }
    }
    @Test public void registrationThenLogoutReturnsToSignInInsteadOfSignUp() throws Exception {
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            idle();scenario.onActivity(a->{a.findViewById(R.id.toggle_registration).performClick();fill(a);
                ((EditText)a.findViewById(R.id.confirmation)).setText("test-password");a.findViewById(R.id.authenticate).performClick();});
            idle();scenario.onActivity(a->a.findViewById(R.id.sign_out).performClick());
            scenario.onActivity(a->{assertEquals(a.getString(R.string.sign_in),((android.widget.Button)a.findViewById(R.id.authenticate)).getText().toString());
                assertEquals(android.view.View.GONE,a.findViewById(R.id.confirmation).getVisibility());});
        }
    }
}
