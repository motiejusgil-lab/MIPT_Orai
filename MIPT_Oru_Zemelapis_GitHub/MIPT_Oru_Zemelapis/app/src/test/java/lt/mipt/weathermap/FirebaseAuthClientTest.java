package lt.mipt.weathermap;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import java.util.Collections;
import java.util.Map;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class FirebaseAuthClientTest {
    static final class Http extends HttpTransport {
        int calls, status = 200;
        String response = "{\"localId\":\"uid\",\"email\":\"user@example.com\",\"idToken\":\"id\",\"refreshToken\":\"refresh\",\"expiresIn\":\"3600\"}";
        String address, payload;
        @Override public Response request(String method, String address, String payload, String contentType, Map<String,String> headers) {
            assertEquals("POST", method); calls++; this.address = address; this.payload = payload;
            return new Response(status, response);
        }
    }
    private FirebaseAuthClient client(Http http) { return new FirebaseAuthClient(http, Collections.emptyMap(), () -> 1000L); }
    @Test public void signsInUsingFirebaseEndpointAndParsesServerTokens() throws Exception {
        Http http = new Http();
        Session session = client(http).authenticate(TestDoubles.KEY, "user@example.com", "p\"\\ass", false);
        assertTrue(http.address.startsWith("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="));
        JSONObject sent = new JSONObject(http.payload); assertEquals("p\"\\ass", sent.getString("password"));
        assertTrue(sent.getBoolean("returnSecureToken")); assertEquals(3_601_000L, session.expiresAt);
        assertEquals("uid", session.uid); assertEquals("refresh", session.refreshToken);
    }
    @Test public void registrationUsesSignUpEndpoint() throws Exception {
        Http http = new Http(); client(http).authenticate(TestDoubles.KEY, "user@example.com", "password", true);
        assertTrue(http.address.contains("accounts:signUp?key="));
    }
    @Test public void invalidKeyMakesNoNetworkRequest() throws Exception {
        Http http = new Http();
        try { client(http).authenticate("not-configured", "a@b.lt", "password", false); fail(); }
        catch (AppError error) { assertEquals(AppError.Kind.CONFIG, error.kind); }
        assertEquals(0, http.calls);
    }
    @Test public void mapsInvalidCredentialsWithoutExposingRawServerMessage() throws Exception {
        Http http = new Http(); http.status = 400;
        http.response = "{\"error\":{\"message\":\"INVALID_LOGIN_CREDENTIALS\"}}";
        try { client(http).authenticate(TestDoubles.KEY,"a@b.lt","password",false); fail(); }
        catch (AppError error) { assertEquals(AppError.Kind.CREDENTIALS,error.kind); }
    }
    @Test public void refreshUsesEncodedTokenAndChecksUserIdentity() throws Exception {
        Http http = new Http(); http.response = "{\"user_id\":\"uid\",\"id_token\":\"new-id\",\"refresh_token\":\"new-refresh\",\"expires_in\":\"3600\"}";
        Session old = new Session("uid","a@b.lt","old","a+b&c",0);
        Session refreshed = client(http).refresh(TestDoubles.KEY,old);
        assertTrue(http.address.startsWith("https://securetoken.googleapis.com/v1/token"));
        assertEquals("grant_type=refresh_token&refresh_token=a%2Bb%26c",http.payload);
        assertEquals("new-id",refreshed.idToken); assertEquals("a@b.lt",refreshed.email);
        http.response = http.response.replace("uid","different-user");
        try { client(http).refresh(TestDoubles.KEY,old); fail(); }
        catch(AppError error) { assertEquals(AppError.Kind.SESSION,error.kind); }
    }
    @Test public void malformedTokenResponseIsRecoverableDataError() throws Exception {
        Http http = new Http(); http.response = "{}";
        try { client(http).authenticate(TestDoubles.KEY,"a@b.lt","password",false); fail(); }
        catch(AppError error) { assertEquals(AppError.Kind.DATA,error.kind); }
    }
    @Test public void rateLimitsAreReportedClearly() throws Exception {
        Http http = new Http(); http.status = 429; http.response = "";
        try { client(http).authenticate(TestDoubles.KEY,"a@b.lt","password",false); fail(); }
        catch(AppError error) { assertEquals(AppError.Kind.RATE_LIMIT,error.kind); }
    }
}
