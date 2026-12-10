package lt.mipt.weathermap;

public interface SessionStore {
    String apiKey();
    void setApiKey(String key) throws AppError;
    Session load() throws AppError;
    void save(Session session) throws AppError;
    void clear();
}
