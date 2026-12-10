package lt.mipt.weathermap;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

public class MainActivity extends Activity {
    private static final int INK = 0xFF163344, MUTED = 0xFF607681, TEAL = 0xFF087E8B;
    private static final int BACKGROUND = 0xFFF3F7FA, BORDER = 0xFFDAE4E9;
    private ScreenModel model;
    private ScreenModel.Screen rendered;
    private LinearLayout root;
    private EditText email, password, confirmation, search;
    private Button submit, toggle, reset, settings, refresh;
    private ProgressBar progress;
    private TextView message, count, preview;
    private Spinner regions;
    private ListView placesList;
    private MapPanel mapPanel;
    private List<WeatherData.Place> visiblePlaces = new ArrayList<>();
    private List<WeatherData.Place> lastPlaces;
    private String lastFilter = "";
    private AlertDialog dialog;
    private boolean preservingDialog, updatingRegions;
    private boolean shownRegistering;
    private int tileWarning;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        boolean fresh = getLastNonConfigurationInstance() == null;
        model = fresh ? new ScreenModel(((WeatherApp) getApplication()).repository())
                : (ScreenModel) getLastNonConfigurationInstance();
        if (fresh && state != null) {
            model.email = state.getString("email", "");
            model.query = state.getString("query", "");
            model.region = state.getString("region", "");
            model.registering = state.getBoolean("registering", false);
        }
        root = column(); root.setBackgroundColor(BACKGROUND);
        setContentView(root);
        applyInsets();
        model.listener = this::render;
        render();
        if (fresh) model.start();
    }
    @Override public Object onRetainNonConfigurationInstance() { return model; }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("email", model.email); state.putString("query", model.query);
        state.putString("region", model.region); state.putBoolean("registering", model.registering);
        // Passwords and authentication tokens are deliberately absent from Activity state.
    }
    @Override protected void onDestroy() {
        model.listener = null;
        preservingDialog = true;
        if (dialog != null) dialog.dismiss();
        destroyMap();
        super.onDestroy();
    }
    private void applyInsets() {
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 35) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                root.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            }
            return insets;
        });
        root.requestApplyInsets();
    }
    private void render() {
        if (isFinishing() || isDestroyed()) return;
        boolean map = model.screen == ScreenModel.Screen.MAP;
        if (rendered != model.screen || (!map && shownRegistering != model.registering)) {
            destroyMap(); root.removeAllViews();
            rendered = model.screen; shownRegistering = model.registering;
            lastPlaces = null; lastFilter = "";
            if (map) buildMap(); else buildAuth();
        }
        progress.setVisibility(model.busy ? View.VISIBLE : View.GONE);
        int displayedMessage = model.message != 0 ? model.message : tileWarning;
        if (displayedMessage == 0 && model.busy) displayedMessage = R.string.loading;
        if (model.screen == ScreenModel.Screen.RESTORING) displayedMessage = R.string.restoring_session;
        message.setVisibility(displayedMessage == 0 ? View.GONE : View.VISIBLE);
        if (displayedMessage != 0) message.setText(displayedMessage);
        if (map) {
            refresh.setEnabled(!model.busy);
            placesList.setEnabled(!model.busy);
            updatePlaces();
            if (model.forecast != null && dialog == null) showForecast();
        } else {
            submit.setEnabled(!model.busy); toggle.setEnabled(!model.busy);
            reset.setEnabled(!model.busy); settings.setEnabled(!model.busy);
            email.setEnabled(!model.busy); password.setEnabled(!model.busy);
            confirmation.setEnabled(!model.busy);
        }
    }
    private void buildAuth() {
        tileWarning = 0;
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        LinearLayout content = column(); content.setPadding(dp(24), dp(28), dp(24), dp(24));
        scroll.addView(content);

        ImageView icon = new ImageView(this); icon.setImageResource(R.drawable.ic_weather);
        content.addView(icon, new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView eyebrow = text(getString(R.string.tagline), 11, TEAL, true);
        marginAdd(content, eyebrow, 20);
        TextView heading = text(getString(R.string.welcome), 31, INK, true);
        heading.setLineSpacing(dp(2), 1f); marginAdd(content, heading, 12);
        marginAdd(content, text(getString(R.string.welcome_body), 15, MUTED, false), 12);

        LinearLayout card = column(); card.setPadding(dp(18), dp(18), dp(18), dp(14));
        card.setBackground(background(Color.WHITE, 20, BORDER)); marginAdd(content, card, 24);
        marginAdd(card, text(getString(model.registering ? R.string.sign_up : R.string.sign_in), 21, INK, true), 0);
        email = input(R.id.email, R.string.email, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.setText(model.email); email.setSaveEnabled(false);
        watch(email, value -> model.email = value); marginAdd(card, email, 16);
        password = input(R.id.password, R.string.password, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setText(model.password); password.setSaveEnabled(false);
        watch(password, value -> model.password = value); marginAdd(card, password, 12);
        confirmation = input(R.id.confirmation, R.string.confirm_password,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        confirmation.setText(model.confirmation); confirmation.setSaveEnabled(false);
        watch(confirmation, value -> model.confirmation = value);
        marginAdd(card, confirmation, 12); confirmation.setVisibility(model.registering ? View.VISIBLE : View.GONE);

        submit = button(model.registering ? R.string.sign_up : R.string.sign_in, true);
        submit.setId(R.id.authenticate); submit.setOnClickListener(v -> authenticate()); marginAdd(card, submit, 18);
        reset = button(R.string.forgot_password, false);
        reset.setOnClickListener(v -> {
            if (validEmail() && configured()) model.resetPassword();
        });
        marginAdd(card, reset, 2);
        reset.setVisibility(model.registering ? View.GONE : View.VISIBLE);
        toggle = button(model.registering ? R.string.have_account : R.string.no_account, false);
        toggle.setId(R.id.toggle_registration);
        toggle.setOnClickListener(v -> { model.registering = !model.registering; model.message = 0; model.changed(); });
        marginAdd(content, toggle, 10);
        settings = button(R.string.settings, false); settings.setId(R.id.auth_settings);
        settings.setOnClickListener(v -> showSettings()); marginAdd(content, settings, 0);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true); marginAdd(content, progress, 8);
        message = text("", 14, INK, false); message.setId(R.id.status_message); marginAdd(content, message, 8);
        if (!model.repository.configured() && model.message == 0) model.message = R.string.setup_required;
    }
    private boolean validEmail() {
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(model.email.trim()).matches()) {
            email.setError(getString(R.string.invalid_email)); email.requestFocus(); return false;
        }
        return true;
    }
    private boolean configured() {
        if (model.repository.configured()) return true;
        model.message = R.string.setup_required; render(); showSettings(); return false;
    }
    private void authenticate() {
        if (!validEmail()) return;
        if (model.password.length() < 6) { password.setError(getString(R.string.invalid_password)); return; }
        if (model.registering && !model.password.equals(model.confirmation)) {
            confirmation.setError(getString(R.string.password_mismatch)); return;
        }
        if (configured()) model.authenticate();
    }
    private void showSettings() {
        if (dialog != null) return;
        LinearLayout body = column(); body.setPadding(dp(24), dp(6), dp(24), dp(8));
        body.addView(text(getString(R.string.setup_body), 14, MUTED, false));
        EditText key = input(View.NO_ID, R.string.api_key_hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        key.setText(model.repository.apiKey()); key.setSaveEnabled(false); marginAdd(body, key, 18);
        ScrollView scroll = new ScrollView(this); scroll.addView(body);
        dialog = new AlertDialog.Builder(this).setTitle(R.string.setup_title).setView(scroll)
                .setPositiveButton(R.string.save, null).setNegativeButton(R.string.cancel, null).create();
        dialog.setOnDismissListener(d -> dialog = null);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = key.getText().toString().trim();
            if (!FirebaseAuthClient.validApiKey(value)) { key.setError(getString(R.string.invalid_key)); return; }
            try {
                model.repository.setApiKey(value); model.message = R.string.setup_ready;
                dialog.dismiss(); render();
            } catch (AppError error) { key.setError(getString(error.messageResource())); }
        });
    }
    private void buildMap() {
        LinearLayout header = row(); header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(10), dp(12), dp(6));
        ImageView icon = new ImageView(this); icon.setImageResource(R.drawable.ic_weather);
        header.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout titles = column(); titles.setPadding(dp(12), 0, 0, 0);
        titles.addView(text(getString(R.string.app_name), 21, INK, true));
        Session session = model.repository.currentSession();
        TextView account = text(session == null ? "" : session.email, 12, MUTED, false);
        account.setSingleLine(true); account.setEllipsize(TextUtils.TruncateAt.END); titles.addView(account);
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        Button logout = button(R.string.sign_out, false); logout.setTextSize(12); logout.setId(R.id.sign_out);
        logout.setMinWidth(0); logout.setPadding(dp(10), 0, dp(10), 0);
        logout.setOnClickListener(v -> { if (dialog != null) dialog.dismiss(); model.signOut(); });
        header.addView(logout); root.addView(header);

        LinearLayout filters = column(); filters.setPadding(dp(16), dp(5), dp(16), 0); root.addView(filters);
        search = input(R.id.search, R.string.search_hint, InputType.TYPE_CLASS_TEXT);
        search.setText(model.query); search.setSaveEnabled(false); filters.addView(search);
        watch(search, value -> { model.query = value; updatePlaces(); });
        LinearLayout controls = row(); controls.setGravity(Gravity.CENTER_VERTICAL);
        regions = new Spinner(this); regions.setId(R.id.region);
        controls.addView(regions, new LinearLayout.LayoutParams(0, dp(48), 1));
        refresh = button(R.string.refresh, false); refresh.setId(R.id.refresh);
        refresh.setTextSize(12); refresh.setPadding(dp(10), 0, dp(10), 0);
        refresh.setOnClickListener(v -> model.loadPlaces(true)); controls.addView(refresh); filters.addView(controls);
        regions.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (updatingRegions) return;
                String value = position == 0 ? "" : (String) parent.getItemAtPosition(position);
                if (!value.equals(model.region)) { model.region = value; updatePlaces(); }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true); root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));
        message = text("", 13, INK, false); message.setId(R.id.status_message);
        message.setPadding(dp(16), dp(5), dp(16), dp(5)); root.addView(message);

        mapPanel = new MapPanel(this, code -> {
            for (WeatherData.Place place : model.places) if (place.code.equals(code)) { model.select(place); break; }
        }, () -> { tileWarning = R.string.tiles_failed; render(); },
                () -> { tileWarning = R.string.map_failed; render(); });
        root.addView(mapPanel.view, new LinearLayout.LayoutParams(-1, 0, 1.15f));
        LinearLayout info = column(); info.setPadding(dp(16), dp(8), dp(16), dp(4));
        count = text("", 15, INK, true); info.addView(count);
        TextView hint = text(getString(R.string.select_place), 12, MUTED, false); marginAdd(info, hint, 4);
        preview = text("", 11, MUTED, false); marginAdd(info, preview, 4); root.addView(info);
        placesList = new ListView(this); placesList.setId(R.id.places_list);
        placesList.setDividerHeight(dp(1)); placesList.setBackgroundColor(Color.WHITE);
        placesList.setOnItemClickListener((parent, view, position, id) -> model.select(visiblePlaces.get(position)));
        root.addView(placesList, new LinearLayout.LayoutParams(-1, 0, .6f));
        TextView source = text(getString(R.string.source), 10, MUTED, false);
        source.setGravity(Gravity.CENTER); source.setPadding(dp(8), dp(6), dp(8), dp(6)); root.addView(source);
    }
    private void updatePlaces() {
        if (rendered != ScreenModel.Screen.MAP || placesList == null) return;
        boolean changedPlaces = lastPlaces != model.places;
        if (changedPlaces) updateRegions();
        String filter = model.query + "\n" + model.region;
        if (!changedPlaces && filter.equals(lastFilter)) return;
        lastPlaces = model.places; lastFilter = filter;
        List<WeatherData.Place> filtered = WeatherData.filter(model.places, model.query, model.region);
        count.setText(getString(R.string.places_count, filtered.size()));
        visiblePlaces = new ArrayList<>(filtered.subList(0, Math.min(60, filtered.size())));
        preview.setVisibility(filtered.size() > 60 || filtered.isEmpty() ? View.VISIBLE : View.GONE);
        preview.setText(filtered.isEmpty() ? getString(R.string.no_places) : getString(R.string.places_preview, 60));
        List<String> rows = new ArrayList<>();
        for (WeatherData.Place place : visiblePlaces) rows.add(place.name + "\n" + place.region);
        placesList.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, rows) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                TextView view = (TextView) super.getView(position, recycled, parent);
                view.setTextSize(14); view.setTextColor(INK); view.setMinHeight(dp(58));
                view.setPadding(dp(16), dp(10), dp(16), dp(10)); return view;
            }
        });
        mapPanel.setPlaces(filtered);
    }
    private void updateRegions() {
        TreeSet<String> unique = new TreeSet<>();
        for (WeatherData.Place place : model.places) unique.add(place.region);
        List<String> names = new ArrayList<>(); names.add(getString(R.string.all_regions)); names.addAll(unique);
        if (!model.region.isEmpty() && !unique.contains(model.region)) model.region = "";
        updatingRegions = true;
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        regions.setAdapter(adapter); regions.setSelection(model.region.isEmpty() ? 0 : names.indexOf(model.region), false);
        updatingRegions = false;
    }
    private void showForecast() {
        if (model.forecast == null || model.selected == null) return;
        WeatherData.Forecast forecast = model.forecast;
        WeatherData.Hour now = forecast.nearest(Instant.now());
        LinearLayout content = column(); content.setPadding(dp(24), dp(6), dp(24), dp(18));
        TextView temp = text(number(now.temperature) + " °C", 42, TEAL, true); content.addView(temp);
        marginAdd(content, text(condition(now.condition), 17, INK, true), 4);
        marginAdd(content, text(getString(R.string.feels_like, number(now.feelsLike)), 14, MUTED, false), 5);
        marginAdd(content, text(time(now.time, "EEE, MM-dd HH:mm"), 13, MUTED, false), 6);
        marginAdd(content, text(getString(R.string.weather_metrics, number(now.wind), now.humidity,
                number(now.precipitation), number(now.pressure)), 14, INK, false), 16);
        marginAdd(content, text(getString(R.string.next_hours), 16, INK, true), 22);
        int shown = 0;
        for (WeatherData.Hour hour : forecast.hours) {
            if (hour.time.isBefore(now.time)) continue;
            marginAdd(content, text(getString(R.string.forecast_row, time(hour.time, "MM-dd HH:mm"),
                    number(hour.temperature), condition(hour.condition), number(hour.wind)), 14, INK, false), 14);
            if (++shown >= 18) break;
        }
        marginAdd(content, text(getString(R.string.forecast_issued, time(forecast.issued, "MM-dd HH:mm")), 11, MUTED, false), 18);
        marginAdd(content, text(getString(R.string.source), 11, MUTED, false), 6);
        ScrollView scroll = new ScrollView(this); scroll.addView(content);
        dialog = new AlertDialog.Builder(this).setTitle(getString(R.string.forecast_title, model.selected.name))
                .setView(scroll).setPositiveButton(R.string.close, null).create();
        dialog.setOnDismissListener(d -> { dialog = null; if (!preservingDialog) model.forecast = null; });
        dialog.show();
    }
    private String condition(String code) {
        int resource;
        switch (code) {
            case "clear": resource = R.string.condition_clear; break;
            case "partly-cloudy": resource = R.string.condition_partly_cloudy; break;
            case "cloudy-with-clear-spells": resource = R.string.condition_cloudy_clear; break;
            case "cloudy": resource = R.string.condition_cloudy; break;
            case "light-rain": resource = R.string.condition_light_rain; break;
            case "rain": resource = R.string.condition_rain; break;
            case "heavy-rain": resource = R.string.condition_heavy_rain; break;
            case "thunder": case "isolated-thunderstorms": case "thunderstorms":
            case "heavy-rain-with-thunderstorms": resource = R.string.condition_thunder; break;
            case "sleet": case "light-sleet": resource = R.string.condition_sleet; break;
            case "light-snow": resource = R.string.condition_light_snow; break;
            case "snow": resource = R.string.condition_snow; break;
            case "heavy-snow": resource = R.string.condition_heavy_snow; break;
            case "fog": resource = R.string.condition_fog; break;
            default: resource = R.string.condition_unknown;
        }
        return getString(resource);
    }
    private String number(double value) { return String.format(Locale.getDefault(), "%.1f", value); }
    private String time(Instant instant, String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).withZone(ZoneId.of("Europe/Vilnius")).format(instant);
    }
    private void destroyMap() {
        if (mapPanel == null) return;
        if (mapPanel.view.getParent() instanceof ViewGroup) ((ViewGroup) mapPanel.view.getParent()).removeView(mapPanel.view);
        mapPanel.destroy(); mapPanel = null;
    }
    private LinearLayout column() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); return layout; }
    private LinearLayout row() { LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.HORIZONTAL); return layout; }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this); text.setText(value); text.setTextSize(size); text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.setLineSpacing(dp(2), 1f); return text;
    }
    private EditText input(int id, int hint, int inputType) {
        EditText edit = new EditText(this); edit.setId(id); edit.setHint(hint); edit.setInputType(inputType);
        edit.setTextSize(15); edit.setTextColor(INK); edit.setHintTextColor(MUTED);
        edit.setSingleLine(true); edit.setMinHeight(dp(52)); edit.setPadding(dp(14), dp(10), dp(14), dp(10));
        edit.setBackground(background(Color.WHITE, 12, BORDER));
        return edit;
    }
    private Button button(int title, boolean primary) {
        Button button = new Button(this); button.setText(title); button.setTextSize(14); button.setAllCaps(false);
        button.setMinHeight(dp(48)); button.setTextColor(primary ? Color.WHITE : TEAL);
        button.setBackground(background(primary ? TEAL : Color.TRANSPARENT, 12, primary ? TEAL : Color.TRANSPARENT));
        return button;
    }
    private GradientDrawable background(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable(); drawable.setColor(color);
        drawable.setCornerRadius(dp(radius)); drawable.setStroke(dp(1), stroke); return drawable;
    }
    private void marginAdd(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.topMargin = dp(top);
        parent.addView(child, params);
    }
    private static void watch(EditText input, java.util.function.Consumer<String> consumer) {
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                input.setError(null); consumer.accept(s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }
}
