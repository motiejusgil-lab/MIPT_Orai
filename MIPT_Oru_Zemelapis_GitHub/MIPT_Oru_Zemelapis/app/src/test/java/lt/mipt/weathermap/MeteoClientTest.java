package lt.mipt.weathermap;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class MeteoClientTest {
    static final class Http extends HttpTransport {
        int calls;
        String forecast;
        @Override public String get(String address) throws AppError {
            calls++;
            return address.endsWith("/places") ? WeatherDataTest.placesJson() : forecast;
        }
    }
    @Test public void placesAreCachedAndForceRefreshBypassesCache() throws Exception {
        Http http = new Http(); AtomicLong now = new AtomicLong(1000);
        MeteoClient client = new MeteoClient(http,now::get);
        assertEquals(2,client.places(false).size()); client.places(false); assertEquals(1,http.calls);
        client.places(true); assertEquals(2,http.calls);
        now.addAndGet(86_400_001); client.places(false); assertEquals(3,http.calls);
    }
    @Test public void forecastCacheExpiresAndClockRollbackDoesNotExtendIt() throws Exception {
        Http http = new Http(); http.forecast=WeatherDataTest.forecastJson();
        AtomicLong now = new AtomicLong(10_000);
        MeteoClient client = new MeteoClient(http,now::get);
        client.forecast("vilnius"); client.forecast("vilnius"); assertEquals(1,http.calls);
        now.set(9000); client.forecast("vilnius"); assertEquals(2,http.calls);
        now.addAndGet(600_001); client.forecast("vilnius"); assertEquals(3,http.calls);
    }
    @Test public void logoutCacheClearForcesNewRequest() throws Exception {
        Http http=new Http(); MeteoClient client=new MeteoClient(http,()->1000L);
        client.places(false); client.clearCache(); client.places(false); assertEquals(2,http.calls);
    }
    @Test public void invalidPlaceCodeCannotBeUsedAsRequestPath() throws Exception {
        Http http=new Http(); MeteoClient client=new MeteoClient(http,()->1000L);
        try { client.forecast("../admin?token=x"); fail(); }
        catch(AppError error) { assertEquals(AppError.Kind.DATA,error.kind); }
        assertEquals(0,http.calls);
    }
    @Test public void forecastCacheIsBoundedWhenBrowsingManyPlaces() throws Exception {
        String fixture = WeatherDataTest.forecastJson();
        HttpTransport http = new HttpTransport() {
            @Override public String get(String address) {
                String code = address.split("/places/")[1].split("/")[0];
                return fixture.replace("\"vilnius\"", "\"" + code + "\"");
            }
        };
        AtomicLong now = new AtomicLong(1000L);
        MeteoClient client = new MeteoClient(http, now::get);
        WeatherData.Forecast first = client.forecast("place-0");
        for (int i = 1; i < 30; i++) client.forecast("place-" + i);
        assertNotSame("The oldest forecast must be evicted instead of growing the cache indefinitely",
                first, client.forecast("place-0"));
    }
}
