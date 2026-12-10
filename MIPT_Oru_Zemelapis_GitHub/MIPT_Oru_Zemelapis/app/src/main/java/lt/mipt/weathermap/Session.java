package lt.mipt.weathermap;

import org.json.JSONException;
import org.json.JSONObject;

/** Firebase-issued credentials. Passwords are never stored. */
public final class Session {
    public final String uid, email, idToken, refreshToken;
    public final long expiresAt;
    public Session(String uid, String email, String idToken, String refreshToken, long expiresAt) {
        this.uid = uid; this.email = email; this.idToken = idToken;
        this.refreshToken = refreshToken; this.expiresAt = expiresAt;
    }
    public boolean usableAt(long now) {
        return !uid.isEmpty() && !idToken.isEmpty() && !refreshToken.isEmpty()
                && expiresAt > now + 60_000L;
    }
    public JSONObject toJson() throws JSONException {
        return new JSONObject().put("uid", uid).put("email", email).put("idToken", idToken)
                .put("refreshToken", refreshToken).put("expiresAt", expiresAt);
    }
    public static Session fromJson(JSONObject json) throws JSONException {
        return new Session(json.getString("uid"), json.getString("email"),
                json.getString("idToken"), json.getString("refreshToken"), json.getLong("expiresAt"));
    }
}
