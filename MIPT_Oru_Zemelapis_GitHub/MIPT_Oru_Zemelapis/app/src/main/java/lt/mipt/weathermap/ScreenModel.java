package lt.mipt.weathermap;

import java.util.ArrayList;
import java.util.List;

/** Retained across Activity recreation; asynchronous callbacks never retain an Activity. */
public final class ScreenModel {
    public enum Screen { AUTH, RESTORING, MAP }
    public final WeatherRepository repository;
    public Screen screen = Screen.RESTORING;
    public boolean busy, registering;
    public String email = "", password = "", confirmation = "", query = "", region = "";
    public int message;
    public List<WeatherData.Place> places = new ArrayList<>();
    public WeatherData.Place selected;
    public WeatherData.Forecast forecast;
    public Runnable listener;
    public ScreenModel(WeatherRepository repository) { this.repository = repository; }
    public void start() {
        if (repository.currentSession() != null) { screen = Screen.MAP; loadPlaces(false); return; }
        busy = true;
        repository.restore(new WeatherRepository.Callback<Session>() {
            @Override public void success(Session session) {
                busy = false; screen = session == null ? Screen.AUTH : Screen.MAP;
                changed();
                if (session != null) loadPlaces(false);
            }
            @Override public void error(AppError error) { screen = Screen.AUTH; fail(error); }
        });
    }
    public void authenticate() {
        if (busy) return;
        busy = true; message = 0; changed();
        repository.authenticate(email.trim(), password, registering, new WeatherRepository.Callback<Session>() {
            @Override public void success(Session session) {
                password = ""; confirmation = ""; registering = false; screen = Screen.MAP; busy = false;
                changed(); loadPlaces(false);
            }
            @Override public void error(AppError error) { fail(error); }
        });
    }
    public void resetPassword() {
        if (busy) return;
        busy = true; message = 0; changed();
        repository.resetPassword(email.trim(), new WeatherRepository.Callback<Void>() {
            @Override public void success(Void ignored) { busy = false; message = R.string.reset_sent; changed(); }
            @Override public void error(AppError error) { fail(error); }
        });
    }
    public void loadPlaces(boolean force) {
        if (busy) return;
        busy = true; message = 0; changed();
        repository.loadPlaces(force, new WeatherRepository.Callback<List<WeatherData.Place>>() {
            @Override public void success(List<WeatherData.Place> result) {
                places = result; busy = false; changed();
            }
            @Override public void error(AppError error) { fail(error); }
        });
    }
    public void select(WeatherData.Place place) {
        if (busy) return;
        selected = place; forecast = null; busy = true; message = 0; changed();
        repository.loadForecast(place.code, new WeatherRepository.Callback<WeatherData.Forecast>() {
            @Override public void success(WeatherData.Forecast result) {
                forecast = result; busy = false; changed();
            }
            @Override public void error(AppError error) { fail(error); }
        });
    }
    public void signOut() {
        repository.signOut(); screen = Screen.AUTH; busy = false; registering = false; message = 0;
        password = ""; confirmation = ""; places = new ArrayList<>();
        selected = null; forecast = null; query = ""; region = "";
        changed();
    }
    private void fail(AppError error) {
        busy = false; message = error.messageResource();
        if (screen == Screen.RESTORING || error.kind == AppError.Kind.SESSION
                || error.kind == AppError.Kind.DISABLED) {
            screen = Screen.AUTH; password = ""; confirmation = "";
            places = new ArrayList<>(); forecast = null;
        }
        changed();
    }
    public void changed() { if (listener != null) listener.run(); }
}
