package lt.mipt.weathermap;

import java.util.List;

public interface WeatherService {
    List<WeatherData.Place> places(boolean force) throws AppError;
    WeatherData.Forecast forecast(String code) throws AppError;
    void clearCache();
}
