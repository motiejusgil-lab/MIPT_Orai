package lt.mipt.weathermap;

import org.json.JSONException;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.LongSupplier;

/** Real Firebase Authentication REST API; no local/demo sign-in implementation. */
public final class FirebaseAuthClient implements AuthService {
    private final HttpTransport http;
    private final Map<String, String> headers;
    private final LongSupplier clock;
    public FirebaseAuthClient(HttpTransport http, Map<String, String> headers, LongSupplier clock) {
        this.http = http; this.headers = headers; this.clock = clock;
    }
    public static boolean validApiKey(String key) { return key != null && key.matches("AIza[A-Za-z0-9_-]{35}"); }
    private static void requireKey(String key) throws AppError {
        if (!validApiKey(key)) throw new AppError(AppError.Kind.CONFIG);
    }
    @Override public Session authenticate(String key, String email, String password, boolean register) throws AppError {
        requireKey(key);
        try {
            JSONObject body = new JSONObject().put("email", email).put("password", password)
                    .put("returnSecureToken", true);
            String action = register ? "signUp" : "signInWithPassword";
            JSONObject result = post("https://identitytoolkit.googleapis.com/v1/accounts:" + action + "?key=" + key,
                    body.toString(), "application/json; charset=UTF-8");
            return parseSession(result.getString("localId"), result.getString("email"),
                    result.getString("idToken"), result.getString("refreshToken"), result.getString("expiresIn"));
        } catch (JSONException | NumberFormatException e) { throw new AppError(AppError.Kind.DATA, e); }
    }
    @Override public Session refresh(String key, Session previous) throws AppError {
        requireKey(key);
        try {
            String body = "grant_type=refresh_token&refresh_token="
                    + URLEncoder.encode(previous.refreshToken, StandardCharsets.UTF_8.name());
            JSONObject result = post("https://securetoken.googleapis.com/v1/token?key=" + key, body,
                    "application/x-www-form-urlencoded; charset=UTF-8");
            String uid = result.getString("user_id");
            if (!uid.equals(previous.uid)) throw new AppError(AppError.Kind.SESSION);
            return parseSession(uid, previous.email, result.getString("id_token"),
                    result.getString("refresh_token"), result.getString("expires_in"));
        } catch (java.io.UnsupportedEncodingException | JSONException | NumberFormatException e) {
            throw new AppError(AppError.Kind.DATA, e);
        }
    }
    @Override public void resetPassword(String key, String email) throws AppError {
        requireKey(key);
        try {
            post("https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=" + key,
                    new JSONObject().put("requestType", "PASSWORD_RESET").put("email", email).toString(),
                    "application/json; charset=UTF-8");
        } catch (JSONException e) { throw new AppError(AppError.Kind.DATA, e); }
    }
    private Session parseSession(String uid, String email, String id, String refresh, String duration) throws AppError {
        long seconds = Long.parseLong(duration);
        if (uid.isEmpty() || email.isEmpty() || id.isEmpty() || refresh.isEmpty() || seconds <= 0 || seconds > 86_400)
            throw new AppError(AppError.Kind.DATA);
        return new Session(uid, email, id, refresh, clock.getAsLong() + seconds * 1000L);
    }
    private JSONObject post(String address, String payload, String contentType) throws AppError {
        HttpTransport.Response response = http.request("POST", address, payload, contentType, headers);
        if (response.status == 429) throw new AppError(AppError.Kind.RATE_LIMIT);
        if (response.status >= 500) throw new AppError(AppError.Kind.SERVER);
        try {
            JSONObject result = new JSONObject(response.body);
            if (response.status >= 200 && response.status < 300) return result;
            String message = result.optJSONObject("error") == null ? "" :
                    result.getJSONObject("error").optString("message");
            throw new AppError(errorKind(message));
        } catch (JSONException e) { throw new AppError(AppError.Kind.DATA, e); }
    }
    static AppError.Kind errorKind(String message) {
        if (message.startsWith("EMAIL_EXISTS")) return AppError.Kind.EMAIL_EXISTS;
        if (message.startsWith("INVALID_LOGIN_CREDENTIALS") || message.startsWith("INVALID_PASSWORD")
                || message.startsWith("EMAIL_NOT_FOUND")) return AppError.Kind.CREDENTIALS;
        if (message.startsWith("TOO_MANY_ATTEMPTS") || message.startsWith("QUOTA_EXCEEDED")) return AppError.Kind.RATE_LIMIT;
        if (message.startsWith("USER_DISABLED") || message.startsWith("USER_NOT_FOUND")) return AppError.Kind.DISABLED;
        if (message.contains("TOKEN_EXPIRED") || message.contains("INVALID_REFRESH_TOKEN")
                || message.contains("INVALID_ID_TOKEN")) return AppError.Kind.SESSION;
        if (message.startsWith("WEAK_PASSWORD")) return AppError.Kind.CREDENTIALS;
        return AppError.Kind.CONFIG;
    }
}
