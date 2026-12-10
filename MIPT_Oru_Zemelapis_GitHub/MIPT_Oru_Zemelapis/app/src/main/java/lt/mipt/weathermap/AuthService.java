package lt.mipt.weathermap;

public interface AuthService {
    Session authenticate(String apiKey, String email, String password, boolean register) throws AppError;
    Session refresh(String apiKey, Session previous) throws AppError;
    void resetPassword(String apiKey, String email) throws AppError;
}
