package lt.mipt.weathermap;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import java.time.Instant;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class WeatherDataTest {
    static String placesJson() {
        return "[{\"code\":\"siauliai\",\"name\":\"Šiauliai\",\"administrativeDivision\":\"Šiaulių miesto savivaldybė\",\"countryCode\":\"LT\",\"coordinates\":{\"latitude\":55.93,\"longitude\":23.31}},"
                +"{\"code\":\"vilnius\",\"name\":\"Vilnius\",\"administrativeDivision\":\"Vilniaus miesto savivaldybė\",\"countryCode\":\"LT\",\"coordinates\":{\"latitude\":54.69,\"longitude\":25.28}}]";
    }
    static String forecastJson() throws Exception {
        JSONObject root = new JSONObject().put("place",new JSONObject().put("code","vilnius"))
                .put("forecastCreationTimeUtc","2026-12-10 10:00:00");
        JSONArray rows = new JSONArray();
        for (int hour : new int[]{13,11,12}) rows.put(new JSONObject().put("forecastTimeUtc","2026-12-10 "+hour+":00:00")
                .put("airTemperature",1.5).put("feelsLikeTemperature",-2).put("windSpeed",4)
                .put("totalPrecipitation",0.1).put("seaLevelPressure",1000)
                .put("relativeHumidity",90).put("conditionCode","light-snow"));
        return root.put("forecastTimestamps",rows).toString();
    }
    @Test public void parsesCoordinatesAndLithuanianNames() throws Exception {
        List<WeatherData.Place> places = WeatherData.parsePlaces(placesJson());
        assertEquals(2,places.size()); assertEquals("Šiauliai",places.get(0).name);
        assertEquals(55.93,places.get(0).latitude,0.001);
    }
    @Test public void searchIgnoresLithuanianDiacriticsAndCase() throws Exception {
        List<WeatherData.Place> places = WeatherData.parsePlaces(placesJson());
        assertEquals("siauliai",WeatherData.filter(places," SIAULIAI ","").get(0).code);
        assertEquals(1,WeatherData.filter(places,"siauliu","").size());
    }
    @Test public void municipalityAndSearchFiltersAreCombined() throws Exception {
        List<WeatherData.Place> places = WeatherData.parsePlaces(placesJson());
        assertEquals(0,WeatherData.filter(places,"Vilnius","Šiaulių miesto savivaldybė").size());
        assertEquals(1,WeatherData.filter(places,"","Vilniaus miesto savivaldybė").size());
    }
    @Test public void rejectsBrokenCoordinatesAndEmptyResults() throws Exception {
        for(String invalid : new String[]{"[]",placesJson().replace("55.93","555.93"),"not-json"}) {
            try { WeatherData.parsePlaces(invalid); fail(); }
            catch(AppError error) { assertEquals(AppError.Kind.DATA,error.kind); }
        }
    }
    @Test public void sortsForecastAndTreatsApiTimeAsUtc() throws Exception {
        WeatherData.Forecast forecast=WeatherData.parseForecast(forecastJson(),"vilnius");
        assertEquals(Instant.parse("2026-12-10T11:00:00Z"),forecast.hours.get(0).time);
        assertEquals(Instant.parse("2026-12-10T12:00:00Z"),forecast.nearest(Instant.parse("2026-12-10T11:50:00Z")).time);
    }
    @Test public void rejectsForecastForDifferentPlaceAndMalformedTime() throws Exception {
        try { WeatherData.parseForecast(forecastJson(),"kaunas"); fail(); }
        catch(AppError error) { assertEquals(AppError.Kind.DATA,error.kind); }
        try { WeatherData.parseForecast(forecastJson().replace("2026-12-10 13:00:00","not-a-date"),"vilnius"); fail(); }
        catch(AppError error) { assertEquals(AppError.Kind.DATA,error.kind); }
    }
    @Test public void mapPayloadKeepsNamesAsJsonData() throws Exception {
        WeatherData.Place place=new WeatherData.Place("x","<script>\"test\"</script>","Region",54,25);
        assertEquals(place.name,new JSONObject(place.toMapJson().toString()).getString("name"));
    }
}
