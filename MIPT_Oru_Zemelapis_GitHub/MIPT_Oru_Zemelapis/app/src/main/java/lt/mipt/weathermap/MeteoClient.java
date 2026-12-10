package lt.mipt.weathermap;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/** Accessed only by the authenticated repository, on its single I/O executor. */
public final class MeteoClient implements WeatherService {
    private final HttpTransport http;
    private final LongSupplier clock;
    private List<WeatherData.Place> cachedPlaces;
    private long placesLoadedAt;
    private static final int MAX_FORECASTS = 24;
    private static final class Cached {
        final WeatherData.Forecast forecast;
        final long loadedAt;
        Cached(WeatherData.Forecast forecast, long loadedAt) { this.forecast = forecast; this.loadedAt = loadedAt; }
    }
    private final Map<String, Cached> forecasts = new LinkedHashMap<String, Cached>(32, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
            return size() > MAX_FORECASTS;
        }
    };
    public MeteoClient(HttpTransport http, LongSupplier clock) { this.http = http; this.clock = clock; }
    @Override public List<WeatherData.Place> places(boolean force) throws AppError {
        long now = clock.getAsLong();
        if (!force && cachedPlaces != null && now >= placesLoadedAt && now - placesLoadedAt < 86_400_000L)
            return cachedPlaces;
        List<WeatherData.Place> loaded = WeatherData.parsePlaces(http.get("https://api.meteo.lt/v1/places"));
        cachedPlaces = loaded; placesLoadedAt = now;
        return loaded;
    }
    @Override public WeatherData.Forecast forecast(String code) throws AppError {
        if (code == null || !code.matches("[a-z0-9-]+")) throw new AppError(AppError.Kind.DATA);
        long now = clock.getAsLong();
        Cached cached = forecasts.get(code);
        if (cached != null && now >= cached.loadedAt && now - cached.loadedAt < 600_000L) return cached.forecast;
        WeatherData.Forecast forecast = WeatherData.parseForecast(http.get(
                "https://api.meteo.lt/v1/places/" + code + "/forecasts/long-term"), code);
        forecasts.put(code, new Cached(forecast, now));
        return forecast;
    }
    @Override public void clearCache() {
        cachedPlaces = null; forecasts.clear();
    }
}
