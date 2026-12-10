package lt.mipt.weathermap;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceError;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/** Bundled Leaflet assets served over a confined HTTPS origin; no JavaScript bridge. */
public final class MapPanel {
    public final WebView view;
    private boolean ready;
    private String pending = "[]";
    private final Consumer<String> onSelect;
    private final Runnable onTileError;

    @SuppressLint("SetJavaScriptEnabled")
    public MapPanel(Context context, Consumer<String> onSelect, Runnable onTileError, Runnable onMapError) {
        this.onSelect = onSelect; this.onTileError = onTileError;
        view = new WebView(context);
        view.setBackgroundColor(0xFFE2EDF0);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setDomStorageEnabled(false);
        settings.setGeolocationEnabled(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setUserAgentString(settings.getUserAgentString() + " MIPTWeatherMap/1.0 (lt.mipt.weathermap)");
        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView webView, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("https".equals(uri.getScheme()) && "www.openstreetmap.org".equals(uri.getHost())
                        && "/copyright".equals(uri.getPath())) {
                    try { context.startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                    catch (android.content.ActivityNotFoundException ignored) { }
                    return true;
                }
                if ("app.mipt.local".equals(uri.getHost())) {
                    if ("/select".equals(uri.getPath())) {
                        String code = uri.getQueryParameter("code");
                        if (code != null && code.matches("[a-z0-9-]+")) MapPanel.this.onSelect.accept(code);
                    } else if ("/tile-error".equals(uri.getPath())) MapPanel.this.onTileError.run();
                }
                return true; // map links never navigate the WebView to an untrusted origin
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView webView, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String path = uri.getPath();
                if ("https".equals(uri.getScheme()) && "tile.openstreetmap.org".equals(uri.getHost())
                        && path != null && path.matches("/\\d+/\\d+/\\d+\\.png")) return null;
                if ("https".equals(uri.getScheme()) && "app.mipt.local".equals(uri.getHost())
                        && path != null && path.matches("/assets/(map\\.html|map\\.js|map\\.css|vendor/leaflet\\.(js|css))")) {
                    try {
                        String mime = path.endsWith(".html") ? "text/html" : path.endsWith(".css") ? "text/css" : "text/javascript";
                        return new WebResourceResponse(mime, "UTF-8", context.getAssets().open(path.substring(8)));
                    } catch (IOException ignored) { return blocked(); }
                }
                return blocked();
            }
            @Override public void onPageFinished(WebView webView, String url) {
                if (!url.equals("https://app.mipt.local/assets/map.html")) return;
                ready = true; send();
            }
            @Override public void onReceivedError(WebView webView, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) onMapError.run();
            }
        });
        view.loadUrl("https://app.mipt.local/assets/map.html");
    }
    private static WebResourceResponse blocked() {
        return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", java.util.Collections.emptyMap(),
                new ByteArrayInputStream(new byte[0]));
    }
    public void setPlaces(List<WeatherData.Place> places) {
        JSONArray json = new JSONArray();
        try { for (WeatherData.Place place : places) json.put(place.toMapJson()); }
        catch (JSONException ignored) { return; }
        pending = json.toString();
        send();
    }
    private void send() {
        if (ready) view.evaluateJavascript("window.showPlaces(" + pending + ");", null);
    }
    public void destroy() {
        ready = false; view.stopLoading(); view.loadUrl("about:blank"); view.destroy();
    }
}
