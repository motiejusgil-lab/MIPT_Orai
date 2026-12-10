package lt.mipt.weathermap;

import android.graphics.Bitmap;
import android.os.SystemClock;
import android.widget.ListView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;

/** Uses the configured real Firebase project. Creates and deletes its own temporary user. */
@RunWith(AndroidJUnit4.class)
public class LiveFirebaseFlowTest {
    @Test public void realFirebaseRegistrationLoginRefreshAndWeatherUi() throws Exception {
        org.junit.Assume.assumeTrue("A Firebase project must be configured",FirebaseAuthClient.validApiKey(BuildConfig.FIREBASE_API_KEY));
        WeatherApp app=ApplicationProvider.getApplicationContext();
        app.repository().signOut();
        String suffix=UUID.randomUUID().toString().replace("-","");
        String email="mipt-check-"+suffix.substring(0,16)+"@example.com";
        String password="Mipt-"+suffix+"!8a";
        HttpTransport http=new HttpTransport();
        FirebaseAuthClient auth=new FirebaseAuthClient(http,app.identityHeaders(),System::currentTimeMillis);
        Session cleanup=null;
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
            await(()->visible(scenario,R.id.authenticate),"login form");
            onView(withId(R.id.toggle_registration)).perform(scrollTo(),click());
            onView(withId(R.id.email)).perform(scrollTo(),replaceText(email));
            onView(withId(R.id.password)).perform(scrollTo(),replaceText(password));
            onView(withId(R.id.confirmation)).perform(scrollTo(),replaceText(password),closeSoftKeyboard());
            onView(withId(R.id.authenticate)).perform(scrollTo(),click());
            await(()->app.repository().currentSession()!=null,"real Firebase registration");
            cleanup=app.repository().currentSession();
            assertEquals(email,cleanup.email);
            await(()->hasPlaces(scenario),"real Meteo.lt places after Firebase registration");
            SystemClock.sleep(1200);screenshot("10-map-live.png");
            onView(withId(R.id.search)).perform(replaceText("Vilnius"),closeSoftKeyboard());
            onData(anything()).inAdapterView(withId(R.id.places_list)).atPosition(0).perform(click());
            await(()->visibleText(scenario,app.getString(R.string.close)),"real forecast dialog");
            screenshot("11-forecast-live.png");
            onView(withText(R.string.close)).perform(click());
            onView(withId(R.id.sign_out)).perform(click());
            onView(withId(R.id.authenticate)).check(matches(withText(R.string.sign_in)));
            assertNull(app.repository().currentSession());
            onView(withId(R.id.password)).perform(scrollTo(),replaceText(password),closeSoftKeyboard());
            onView(withId(R.id.authenticate)).perform(scrollTo(),click());
            await(()->app.repository().currentSession()!=null,"real Firebase sign-in");
            assertEquals(cleanup.uid,app.repository().currentSession().uid);
            Session refreshed=auth.refresh(BuildConfig.FIREBASE_API_KEY,app.repository().currentSession());
            assertEquals(cleanup.uid,refreshed.uid);assertFalse(refreshed.idToken.isEmpty());
            cleanup=refreshed;
            await(()->hasPlaces(scenario),"places after signing in again");
        } finally {
            app.repository().signOut();
            // If UI work failed after the account was created, recover only this test account for cleanup.
            if(cleanup==null){try{cleanup=auth.authenticate(BuildConfig.FIREBASE_API_KEY,email,password,false);}catch(AppError ignored){}}
            if(cleanup!=null){
                HttpTransport.Response deleted=http.request("POST",
                        "https://identitytoolkit.googleapis.com/v1/accounts:delete?key="+BuildConfig.FIREBASE_API_KEY,
                        new JSONObject().put("idToken",cleanup.idToken).toString(),"application/json; charset=UTF-8",app.identityHeaders());
                assertEquals("Temporary Firebase test user must be deleted",200,deleted.status);
            }
        }
    }
    private static void await(BooleanSupplier condition,String label) {
        long deadline=SystemClock.elapsedRealtime()+50_000;
        while(!condition.getAsBoolean()){
            if(SystemClock.elapsedRealtime()>deadline)fail("Timed out waiting for "+label);
            SystemClock.sleep(100);
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }
    private static boolean visible(ActivityScenario<MainActivity> scenario,int id){
        AtomicBoolean result=new AtomicBoolean();
        scenario.onActivity(a->{android.view.View v=a.findViewById(id);result.set(v!=null&&v.getVisibility()==android.view.View.VISIBLE&&v.isEnabled());});
        return result.get();
    }
    private static boolean hasPlaces(ActivityScenario<MainActivity> scenario){
        AtomicBoolean result=new AtomicBoolean();
        scenario.onActivity(a->{ListView list=a.findViewById(R.id.places_list);result.set(list!=null&&list.getAdapter()!=null&&list.getCount()>0);});
        return result.get();
    }
    private static boolean visibleText(ActivityScenario<MainActivity> scenario,String label){
        // Dialog windows are separate from the Activity decor; query the UI automation tree.
        try{onView(withText(label)).check(matches(isDisplayed()));return true;}catch(androidx.test.espresso.NoMatchingViewException|AssertionError ignored){return false;}
    }
    private static void screenshot(String name)throws Exception{
        String output=InstrumentationRegistry.getArguments().getString("additionalTestOutputDir");
        File parent=output==null?ApplicationProvider.getApplicationContext().getExternalFilesDir(null):new File(output);
        File directory=new File(parent,"verification");assertTrue(directory.isDirectory()||directory.mkdirs());
        Bitmap bitmap=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(bitmap);
        try(FileOutputStream stream=new FileOutputStream(new File(directory,name))){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,stream));}
    }
}
