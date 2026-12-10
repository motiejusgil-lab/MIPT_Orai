package lt.mipt.weathermap;

import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DeviceChecksTest {
    @Test public void keystoreEncryptsPersistsAndClearsTokens() throws Exception {
        WeatherApp app=ApplicationProvider.getApplicationContext();
        SecureSessionStore store=new SecureSessionStore(app);
        Session session=new Session("device-test-user","test@example.com","unique-test-id-token",
                "unique-test-refresh-token",System.currentTimeMillis()+3_600_000L);
        try {
            store.save(session);
            Session loaded=new SecureSessionStore(app).load();
            assertNotNull(loaded);assertEquals(session.idToken,loaded.idToken);assertEquals(session.refreshToken,loaded.refreshToken);
            String stored=app.getSharedPreferences("authentication",0).getAll().toString();
            assertFalse(stored.contains(session.idToken));assertFalse(stored.contains(session.refreshToken));
            store.clear();assertNull(new SecureSessionStore(app).load());
        } finally { store.clear(); }
    }
    @Test public void realMeteoApiProvidesPlacesCoordinatesAndForecast() throws Exception {
        // Explicit live-service smoke check, independent of the app's sign-in UI flow.
        MeteoClient client=new MeteoClient(new HttpTransport(),System::currentTimeMillis);
        List<WeatherData.Place> places=client.places(true);
        assertTrue(places.size()>100);
        WeatherData.Place vilnius=places.stream().filter(p->p.code.equals("vilnius")).findFirst().orElseThrow(AssertionError::new);
        assertTrue(vilnius.latitude>54&&vilnius.latitude<56);
        assertTrue(vilnius.longitude>24&&vilnius.longitude<26);
        WeatherData.Forecast forecast=client.forecast("vilnius");
        assertFalse(forecast.hours.isEmpty());assertEquals("vilnius",forecast.placeCode);
    }
    @Test public void completeUiFlowAndLeafletRenderingWithExplicitTestServices() throws Exception {
        // Dependency substitution exists only in this test APK. The production APK has no bypass.
        WeatherApp app=ApplicationProvider.getApplicationContext();
        WeatherRepository original=app.repository();
        ExecutorService io=Executors.newSingleThreadExecutor();
        android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
        SessionStore store=new SessionStore() {
            Session stored;
            public String apiKey(){return "AIza"+new String(new char[35]).replace('\0','A');}
            public void setApiKey(String key){}
            public Session load(){return stored;}
            public void save(Session session){stored=session;}
            public void clear(){stored=null;}
        };
        AuthService auth=new AuthService() {
            Session session(){return new Session("test-only","test@example.com","test-id","test-refresh",System.currentTimeMillis()+3_600_000L);}
            public Session authenticate(String key,String email,String password,boolean register){return session();}
            public Session refresh(String key,Session previous){return session();}
            public void resetPassword(String key,String email){}
        };
        WeatherService weather=new WeatherService() {
            public List<WeatherData.Place> places(boolean force){return List.of(
                    new WeatherData.Place("vilnius","Vilnius","Vilniaus miesto savivaldybė",54.69,25.28),
                    new WeatherData.Place("kaunas","Kaunas","Kauno miesto savivaldybė",54.90,23.90),
                    new WeatherData.Place("klaipeda","Klaipėda","Klaipėdos miesto savivaldybė",55.71,21.13));}
            public WeatherData.Forecast forecast(String code) throws AppError {
                try {
                    DateTimeFormatter format=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC);
                    JSONArray hours=new JSONArray();
                    for(int i=0;i<18;i++)hours.put(new JSONObject().put("forecastTimeUtc",format.format(Instant.now().plusSeconds(i*3600L)))
                            .put("airTemperature",2.5+i*.1).put("feelsLikeTemperature",-.5).put("windSpeed",3)
                            .put("totalPrecipitation",0).put("seaLevelPressure",1005).put("relativeHumidity",84)
                            .put("conditionCode","cloudy-with-clear-spells"));
                    return WeatherData.parseForecast(new JSONObject().put("place",new JSONObject().put("code",code))
                            .put("forecastCreationTimeUtc",format.format(Instant.now())).put("forecastTimestamps",hours).toString(),code);
                } catch(org.json.JSONException e){throw new AppError(AppError.Kind.DATA,e);}
            }
            public void clearCache(){}
        };
        WeatherRepository testRepository=new WeatherRepository(auth,weather,store,io,handler::post,System::currentTimeMillis);
        Field field=WeatherApp.class.getDeclaredField("repository");field.setAccessible(true);field.set(app,testRepository);
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            drain(io);screenshot("01-login.png");
            onView(withId(R.id.email)).perform(typeText("test@example.com"));
            onView(withId(R.id.password)).perform(typeText("test-password"),closeSoftKeyboard());
            onView(withId(R.id.authenticate)).perform(click());drain(io);
            onView(withId(R.id.places_list)).check(matches(isDisplayed()));
            String markerCount="";
            for(int i=0;i<60;i++) {
                markerCount=evaluate(scenario,"typeof points === 'undefined' ? -1 : points.getLayers().length");
                if("3".equals(markerCount))break;
                SystemClock.sleep(100);
            }
            assertEquals("Bundled Leaflet must render all three test markers","3",markerCount);
            SystemClock.sleep(1500);screenshot("02-map-test-data.png");
            onView(withId(R.id.search)).perform(replaceText("Vilnius"),closeSoftKeyboard());
            onData(anything()).inAdapterView(withId(R.id.places_list)).atPosition(0).perform(click());drain(io);
            onView(withText(R.string.close)).check(matches(isDisplayed()));screenshot("03-forecast-test-data.png");
            onView(withText(R.string.close)).perform(click());
            scenario.recreate();drain(io);
            onView(withId(R.id.search)).check(matches(withText("Vilnius")));
            onView(withId(R.id.sign_out)).perform(click());
            onView(withId(R.id.authenticate)).check(matches(isDisplayed()));assertNull(testRepository.currentSession());
        } finally { field.set(app,original);testRepository.shutdown(); }
    }
    private static void drain(ExecutorService io) throws Exception {
        for(int i=0;i<4;i++){io.submit(()->{}).get(5,TimeUnit.SECONDS);InstrumentationRegistry.getInstrumentation().waitForIdleSync();}
    }
    private static WebView webview(View view){
        if(view instanceof WebView)return (WebView)view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){WebView found=webview(group.getChildAt(i));if(found!=null)return found;}}
        return null;
    }
    private static String evaluate(ActivityScenario<MainActivity> scenario,String script) throws Exception {
        CountDownLatch done=new CountDownLatch(1);AtomicReference<String> result=new AtomicReference<>();
        scenario.onActivity(activity->{WebView map=webview(activity.getWindow().getDecorView());assertNotNull(map);
            map.evaluateJavascript(script,value->{result.set(value);done.countDown();});});
        assertTrue(done.await(5,TimeUnit.SECONDS));return result.get();
    }
    private static void screenshot(String name) throws Exception {
        String output=InstrumentationRegistry.getArguments().getString("additionalTestOutputDir");
        File parent=output==null?ApplicationProvider.getApplicationContext().getExternalFilesDir(null):new File(output);
        File directory=new File(parent,"verification");
        assertTrue(directory.isDirectory()||directory.mkdirs());
        Bitmap bitmap=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        assertNotNull(bitmap);
        try(FileOutputStream stream=new FileOutputStream(new File(directory,name))){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,stream));}
    }
}
