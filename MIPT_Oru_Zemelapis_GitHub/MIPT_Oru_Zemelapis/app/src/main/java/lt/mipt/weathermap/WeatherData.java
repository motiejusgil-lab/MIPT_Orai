package lt.mipt.weathermap;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class WeatherData {
    private WeatherData() { }
    public static final class Place {
        public final String code, name, region;
        public final double latitude, longitude;
        public Place(String code, String name, String region, double latitude, double longitude) {
            this.code = code; this.name = name; this.region = region;
            this.latitude = latitude; this.longitude = longitude;
        }
        public JSONObject toMapJson() throws JSONException {
            return new JSONObject().put("code", code).put("name", name).put("region", region)
                    .put("lat", latitude).put("lon", longitude);
        }
    }
    public static final class Hour {
        public final Instant time;
        public final double temperature, feelsLike, wind, precipitation, pressure;
        public final int humidity;
        public final String condition;
        Hour(JSONObject row) throws JSONException {
            time = utc(row.getString("forecastTimeUtc"));
            temperature = finite(row.getDouble("airTemperature"));
            feelsLike = finite(row.getDouble("feelsLikeTemperature"));
            wind = finite(row.getDouble("windSpeed"));
            precipitation = finite(row.getDouble("totalPrecipitation"));
            pressure = finite(row.getDouble("seaLevelPressure"));
            humidity = row.getInt("relativeHumidity");
            condition = row.optString("conditionCode", "unknown");
        }
    }
    public static final class Forecast {
        public final String placeCode;
        public final Instant issued;
        public final List<Hour> hours;
        Forecast(String placeCode, Instant issued, List<Hour> hours) {
            this.placeCode = placeCode; this.issued = issued;
            this.hours = Collections.unmodifiableList(hours);
        }
        public Hour nearest(Instant now) {
            return hours.stream().min(Comparator.comparingLong(h ->
                    Math.abs(h.time.getEpochSecond() - now.getEpochSecond()))).orElseThrow(IllegalStateException::new);
        }
    }
    public static List<Place> parsePlaces(String raw) throws AppError {
        try {
            JSONArray array = new JSONArray(raw);
            List<Place> places = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                if (!"LT".equals(obj.optString("countryCode"))) continue;
                JSONObject coordinates = obj.getJSONObject("coordinates");
                double lat = finite(coordinates.getDouble("latitude"));
                double lon = finite(coordinates.getDouble("longitude"));
                String code = obj.getString("code"), name = obj.getString("name");
                if (!code.matches("[a-z0-9-]+") || name.trim().isEmpty()
                        || lat < -90 || lat > 90 || lon < -180 || lon > 180) {
                    throw new JSONException("Invalid place");
                }
                places.add(new Place(code, name, obj.getString("administrativeDivision"), lat, lon));
            }
            if (places.isEmpty()) throw new JSONException("No Lithuanian places");
            places.sort(Comparator.comparing(p -> normalized(p.name)));
            return Collections.unmodifiableList(places);
        } catch (JSONException | IllegalArgumentException e) {
            throw new AppError(AppError.Kind.DATA, e);
        }
    }
    public static Forecast parseForecast(String raw, String expectedCode) throws AppError {
        try {
            JSONObject root = new JSONObject(raw);
            String code = root.getJSONObject("place").getString("code");
            if (!expectedCode.equals(code)) throw new JSONException("Place mismatch");
            Instant issued = utc(root.getString("forecastCreationTimeUtc"));
            JSONArray rows = root.getJSONArray("forecastTimestamps");
            List<Hour> hours = new ArrayList<>();
            for (int i = 0; i < rows.length(); i++) hours.add(new Hour(rows.getJSONObject(i)));
            if (hours.isEmpty()) throw new JSONException("Empty forecast");
            hours.sort(Comparator.comparing(h -> h.time));
            return new Forecast(code, issued, hours);
        } catch (JSONException | IllegalArgumentException | java.time.DateTimeException e) {
            throw new AppError(AppError.Kind.DATA, e);
        }
    }
    public static List<Place> filter(List<Place> places, String query, String region) {
        String needle = normalized(query);
        List<Place> result = new ArrayList<>();
        for (Place place : places) {
            if ((region == null || region.isEmpty() || region.equals(place.region))
                    && (normalized(place.name).contains(needle)
                    || normalized(place.region).contains(needle))) result.add(place);
        }
        return result;
    }
    public static String normalized(String text) {
        return Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }
    private static double finite(double value) throws JSONException {
        if (!Double.isFinite(value)) throw new JSONException("Non-finite number");
        return value;
    }
    public static Instant utc(String value) {
        return LocalDateTime.parse(value.replace(' ', 'T')).toInstant(ZoneOffset.UTC);
    }
}
