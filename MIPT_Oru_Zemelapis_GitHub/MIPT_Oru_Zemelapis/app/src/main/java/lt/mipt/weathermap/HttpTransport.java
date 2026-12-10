package lt.mipt.weathermap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

public class HttpTransport {
    public static final class Response {
        public final int status;
        public final String body;
        public Response(int status, String body) { this.status = status; this.body = body; }
    }
    public Response request(String method, String address, String payload, String contentType,
                            Map<String, String> headers) throws AppError {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(address);
            if (!"https".equals(url.getProtocol())) throw new IOException("HTTPS required");
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(20_000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod(method);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "MIPTWeatherMap/1.0 (Android; lt.mipt.weathermap)");
            for (Map.Entry<String, String> header : headers.entrySet())
                connection.setRequestProperty(header.getKey(), header.getValue());
            if (payload != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", contentType);
                byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (java.io.OutputStream stream = connection.getOutputStream()) { stream.write(bytes); }
            }
            int status = connection.getResponseCode();
            InputStream responseStream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            if (responseStream == null) return new Response(status, "");
            try (InputStream stream = responseStream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = stream.read(buffer)) != -1) {
                    if (output.size() + count > 4_000_000) throw new AppError(AppError.Kind.DATA);
                    output.write(buffer, 0, count);
                }
                return new Response(status, output.toString(StandardCharsets.UTF_8.name()));
            }
        } catch (IOException e) {
            throw new AppError(AppError.Kind.NETWORK, e);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
    public String get(String address) throws AppError {
        Response response = request("GET", address, null, null, Collections.emptyMap());
        if (response.status == 429) throw new AppError(AppError.Kind.RATE_LIMIT);
        if (response.status < 200 || response.status >= 300) throw new AppError(AppError.Kind.SERVER);
        return response.body;
    }
}
