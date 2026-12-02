package cl.lester.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements AppAdapter.Listener {

    static final int COLS = 5;
    static final long WEATHER_EVERY = 30 * 60 * 1000L;
    static final long[] BG_OPTIONS_MIN = {1, 5, 15, 30, 60};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;

    private RecyclerView grid;
    private AppAdapter adapter;
    private ImageView bgA, bgB, logo;
    private View logoBand;
    private TextView netText;
    private ImageView netIcon;
    private android.net.ConnectivityManager.NetworkCallback netCallback;
    private android.media.tv.TvInputManager.TvInputCallback inputCallback;
    private TextView logoText, weatherTemp, weatherDesc, hint;
    private TextView dateView;
    private boolean showingA = false;
    private final java.text.SimpleDateFormat dateFmt =
            new java.text.SimpleDateFormat("EEEE d 'de' MMMM", new Locale("es", "CL"));

    private final Runnable dateTick = new Runnable() {
        @Override public void run() {
            String d = dateFmt.format(new java.util.Date());
            dateView.setText(Character.toUpperCase(d.charAt(0)) + d.substring(1));
            ui.postDelayed(this, 60_000L - (System.currentTimeMillis() % 60_000L));
        }
    };
    private int bgIndex = 0;
    private int logoIndex = 0;

    private final Runnable logoTick = new Runnable() {
        @Override public void run() {
            nextLogo();
            ui.postDelayed(this, logoIntervalMs());
        }
    };

    /** Al apagar anota si se veía una entrada; al encender vuelve a ella (ver PowerResume). */
    private final BroadcastReceiver powerReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                PowerResume.onScreenOff(MainActivity.this, prefs);
            } else if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) {
                // Pequeña espera: al despertar, el sistema trae el inicio al frente.
                ui.postDelayed(() -> PowerResume.onScreenOn(MainActivity.this, prefs), 1500);
            }
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { Glyph.clear(); loadApps(); }
    };

    private final Runnable bgTick = new Runnable() {
        @Override public void run() {
            nextBackground();
            ui.postDelayed(this, bgIntervalMs());
        }
    };

    private final Runnable weatherTick = new Runnable() {
        @Override public void run() {
            refreshWeather();
            ui.postDelayed(this, WEATHER_EVERY);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);

        bgA = findViewById(R.id.bgA);
        bgB = findViewById(R.id.bgB);
        logo = findViewById(R.id.logo);
        logoBand = findViewById(R.id.logoBand);
        findViewById(R.id.btnTvSettings).setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_SETTINGS)));
        findViewById(R.id.btnLauncherSettings).setOnClickListener(v -> showSettings());
        findViewById(R.id.btnScreensaver).setOnClickListener(v -> startScreensaver());
        logoText = findViewById(R.id.logoText);
        weatherTemp = findViewById(R.id.weatherTemp);
        weatherDesc = findViewById(R.id.weatherDesc);
        hint = findViewById(R.id.hint);
        dateView = findViewById(R.id.date);

        grid = findViewById(R.id.grid);
        GridLayoutManager glm = new GridLayoutManager(this, AppAdapter.SPANS);
        grid.setItemAnimator(null);
        adapter = new AppAdapter(this);
        glm.setSpanSizeLookup(adapter.spanLookup());
        grid.setLayoutManager(glm);
        float dp = getResources().getDisplayMetrics().density;
        int usable = getResources().getDisplayMetrics().widthPixels - Math.round(48 * dp);
        adapter.bigMargin = Math.round(15 * dp);
        adapter.smallMargin = Math.round(9 * dp);
        adapter.bigW = usable / AppAdapter.COLS_MAIN - 2 * adapter.bigMargin;
        adapter.bigH = adapter.bigW * 9 / 16;
        adapter.smallW = usable / AppAdapter.COLS_SMALL - 2 * adapter.smallMargin;
        adapter.smallH = adapter.smallW * 9 / 16;
        int tintMode = Tint.clamp(prefs.getInt("tint", 0));
        adapter.tint = Tint.filter(tintMode);
        adapter.minimal = tintMode == Tint.MINIMAL;
        adapter.glyph = tintMode == Tint.GLYPH || tintMode == Tint.GLYPH_MONO;
        adapter.glyphMono = tintMode == Tint.GLYPH_MONO;
        netText = findViewById(R.id.netText);
        netIcon = findViewById(R.id.netIcon);
        grid.setAdapter(adapter);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(pkgReceiver, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(pkgReceiver, f);

        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_SCREEN_OFF);
        pf.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(powerReceiver, pf);

        loadApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        silenceBackground();
        ui.removeCallbacks(logoTick);
        ui.post(logoTick);
        ui.removeCallbacks(bgTick);
        ui.removeCallbacks(weatherTick);
        ui.post(bgTick);
        ui.post(weatherTick);
        ui.removeCallbacks(dateTick);
        ui.post(dateTick);
        startWatchers();
        loadApps();
        if (grid.getFocusedChild() == null) ui.postDelayed(this::focusFirst, 150);
    }

    @Override
    protected void onPause() {
        super.onPause();
        releaseAudio();
        ui.removeCallbacks(bgTick);
        ui.removeCallbacks(logoTick);
        ui.removeCallbacks(weatherTick);
        ui.removeCallbacks(dateTick);
        stopWatchers();
        if (adapter.movingPos >= 0) endMove();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(pkgReceiver);
        unregisterReceiver(powerReceiver);
        io.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Botón Home estando ya en el launcher: volver arriba.
        if (adapter.movingPos >= 0) endMove();
        grid.scrollToPosition(0);
        ui.postDelayed(this::focusFirst, 100);
    }

    @Override
    public void onBackPressed() {
        if (adapter.movingPos >= 0) endMove();
        // En el home, "Atrás" no hace nada.
    }

    private void focusFirst() {
        RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition(0);
        if (vh != null) vh.itemView.requestFocus();
    }

    // ---------- Apps ----------

    void loadApps() {
        PackageManager pm = getPackageManager();
        Map<String, AppItem> found = new LinkedHashMap<>();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            ActivityInfo ai = ri.activityInfo;
            if (ai.packageName.equals(getPackageName())) continue;
            if (found.containsKey(ai.packageName)) continue;
            Drawable banner = ai.loadBanner(pm);
            if (banner == null) banner = ai.applicationInfo.loadBanner(pm);
            found.put(ai.packageName, new AppItem(ai.packageName,
                    new ComponentName(ai.packageName, ai.name),
                    ri.loadLabel(pm).toString(), banner, ri.loadIcon(pm)));
        }

        Set<String> hidden = hiddenSet();
        List<AppItem> main = new ArrayList<>(), small = new ArrayList<>();
        for (String p : prefs.getString("order", "").split(",")) {
            AppItem it = found.remove(p);
            if (it != null && !hidden.contains(p)) main.add(it);
        }
        for (String p : prefs.getString("order2", "").split(",")) {
            AppItem it = found.remove(p);
            if (it != null && !hidden.contains(p)) small.add(it);
        }
        List<AppItem> rest = new ArrayList<>();
        for (AppItem it : found.values()) if (!hidden.contains(it.pkg)) rest.add(it);
        Collator col = Collator.getInstance(new Locale("es"));
        rest.sort((a, b2) -> col.compare(a.label, b2.label));
        main.addAll(rest);   // las apps nuevas entran a la zona principal
        List<AppItem> result = new ArrayList<>(main);
        result.add(AppItem.divider());
        adapter.inputCount = 0;
        renderInputs(Inputs.connectedHdmi(this));
        result.addAll(small);
        result.add(AppItem.footer());
        adapter.setItems(result);
    }

    private Set<String> hiddenSet() {
        return new HashSet<>(prefs.getStringSet("hidden", new HashSet<>()));
    }

    private void saveOrder() {
        StringBuilder main = new StringBuilder(), small = new StringBuilder();
        StringBuilder cur = main;
        for (AppItem it : adapter.items) {
            if (it.isDivider()) { cur = small; continue; }
            if (!it.isApp()) continue;
            if (cur.length() > 0) cur.append(',');
            cur.append(it.pkg);
        }
        prefs.edit().putString("order", main.toString()).putString("order2", small.toString()).apply();
    }

    @Override
    public void onOpen(AppItem item) {
        if (adapter.movingPos >= 0) { endMove(); return; }
        if (item.isInput()) {
            try { startActivity(Inputs.intentFor(item.inputId)); } catch (Exception ignored) { }
            return;
        }
        if (!item.isApp()) return;
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                    .setComponent(item.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(item.pkg);
            if (i != null) startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    @Override
    public void onOptions(AppItem item, int position) {
        if (!item.isApp()) return;
        boolean small = adapter.isSmall(position);
        String[] opts = {"Mover", small ? "Pasar a apps principales" : "Pasar a apps poco usadas",
                "Ocultar", "Información de la app"};
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle(item.label)
                .setItems(opts, (d, w) -> {
                    if (w == 0) startMove(position);
                    else if (w == 1) {
                        // Al final de la zona principal, o al inicio de la zona chica.
                        int div = adapter.dividerPos();
                        moveTo(position, small ? div : div + adapter.inputCount);
                        saveOrder();
                    } else if (w == 2) {
                        Set<String> h = hiddenSet();
                        h.add(item.pkg);
                        prefs.edit().putStringSet("hidden", h).apply();
                        saveOrder();
                        loadApps();
                        ui.postDelayed(this::focusFirst, 100);
                    } else {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", item.pkg, null)));
                    }
                }).show();
    }

    // ---------- Mover apps con el control ----------

    private void startMove(int pos) {
        adapter.movingPos = pos;
        adapter.notifyItemChanged(pos);
        hint.setVisibility(View.VISIBLE);
    }

    private void endMove() {
        int p = adapter.movingPos;
        adapter.movingPos = -1;
        if (p >= 0) adapter.notifyItemChanged(p);
        hint.setVisibility(View.INVISIBLE);
        saveOrder();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int from = adapter.movingPos;
        if (from >= 0 && e.getAction() == KeyEvent.ACTION_DOWN) {
            int last = adapter.getItemCount() - 2;   // el pie queda siempre al final
            int div = adapter.dividerPos();
            int n = adapter.inputCount;        // entradas HDMI fijas al inicio de la zona chica
            boolean small = from > div;
            int to;
            switch (e.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_LEFT: to = from - 1; break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: to = from + 1; break;
                case KeyEvent.KEYCODE_DPAD_UP:
                    to = from - (small ? AppAdapter.COLS_SMALL : AppAdapter.COLS_MAIN); break;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    to = Math.min(from + (small ? AppAdapter.COLS_SMALL : AppAdapter.COLS_MAIN), last); break;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    endMove(); return true;
                default: return super.dispatchKeyEvent(e);
            }
            if (!small && to >= div) to = div + n;         // pasa al inicio de la zona chica (tras las HDMI)
            else if (small && to <= div + n) to = div;     // pasa al final de la zona principal
            if (to >= 0 && to <= last && to != from) moveTo(from, to);
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getKeyCode() == KeyEvent.KEYCODE_MENU) {
            View f = getCurrentFocus();
            if (f != null) {
                int p = grid.getChildAdapterPosition(f);
                if (p != RecyclerView.NO_POSITION) { onOptions(adapter.items.get(p), p); return true; }
            }
        }
        return super.dispatchKeyEvent(e);
    }

    /** Mueve una app paso a paso (cruzar el separador la cambia de zona) y mantiene el foco en ella. */
    private void moveTo(int from, int to) {
        int step = to > from ? 1 : -1;
        for (int i = from; i != to; i += step) adapter.swap(i, i + step);
        if (adapter.movingPos >= 0) adapter.movingPos = to;
        adapter.notifyItemRangeChanged(Math.min(from, to), Math.abs(to - from) + 1);
        grid.scrollToPosition(to);
        final int target = to;
        ui.post(() -> {
            RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition(target);
            if (vh != null) vh.itemView.requestFocus();
        });
    }

    // ---------- Silenciar lo que quedó sonando detrás (p. ej. una entrada HDMI) ----------

    private android.media.AudioFocusRequest focusReq;

    /** Pide el foco de audio: Live TV y otras apps lo pierden y dejan de sonar detrás del inicio. */
    private void silenceBackground() {
        android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
        if (am == null) return;
        if (focusReq == null) {
            focusReq = new android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_UNKNOWN).build())
                    .setOnAudioFocusChangeListener(change -> { })
                    .build();
        }
        am.requestAudioFocus(focusReq);
    }

    private void releaseAudio() {
        android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
        if (am != null && focusReq != null) am.abandonAudioFocusRequest(focusReq);
    }

    // ---------- Red y entradas ----------

    private void updateNet() {
        NetStatus st = NetStatus.read(this);
        netText.setText(st.text);
        netIcon.setImageResource(st.kind == NetStatus.ETHERNET ? R.drawable.ic_ethernet
                : st.kind == NetStatus.WIFI ? R.drawable.ic_wifi : R.drawable.ic_wifi_off);
    }

    private void startWatchers() {
        android.net.ConnectivityManager cm = getSystemService(android.net.ConnectivityManager.class);
        if (cm != null && netCallback == null) {
            netCallback = new android.net.ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(android.net.Network n) { ui.post(MainActivity.this::updateNet); }
                @Override public void onLost(android.net.Network n) { ui.post(MainActivity.this::updateNet); }
                @Override public void onCapabilitiesChanged(android.net.Network n, android.net.NetworkCapabilities c) {
                    ui.post(MainActivity.this::updateNet);
                }
            };
            try { cm.registerDefaultNetworkCallback(netCallback); } catch (Exception ignored) { netCallback = null; }
        }
        android.media.tv.TvInputManager tim = getSystemService(android.media.tv.TvInputManager.class);
        if (tim != null && inputCallback == null) {
            inputCallback = new android.media.tv.TvInputManager.TvInputCallback() {
                @Override public void onInputStateChanged(String id, int state) { refreshIfIdle(); }
                @Override public void onInputAdded(String id) { refreshIfIdle(); }
                @Override public void onInputRemoved(String id) { refreshIfIdle(); }
            };
            tim.registerCallback(inputCallback, ui);
        }
        updateNet();
    }

    private void stopWatchers() {
        android.net.ConnectivityManager cm = getSystemService(android.net.ConnectivityManager.class);
        if (cm != null && netCallback != null) {
            try { cm.unregisterNetworkCallback(netCallback); } catch (Exception ignored) { }
        }
        netCallback = null;
        android.media.tv.TvInputManager tim = getSystemService(android.media.tv.TvInputManager.class);
        if (tim != null && inputCallback != null) tim.unregisterCallback(inputCallback);
        inputCallback = null;
    }

    /** Botones de entradas HDMI conectadas, a la derecha de los íconos de ajustes. */
    private void renderInputs(List<AppItem> inputs) {
        android.widget.LinearLayout box = findViewById(R.id.inputsBox);
        box.removeAllViews();
        findViewById(R.id.inputsSep).setVisibility(inputs.isEmpty() ? View.GONE : View.VISIBLE);
        float dp = getResources().getDisplayMetrics().density;
        android.content.res.ColorStateList tintList = getColorStateList(R.color.top_icon_tint);
        for (int i = 0; i < inputs.size(); i++) {
            AppItem it = inputs.get(i);
            TextView b = new TextView(this);
            b.setText(it.label);
            b.setTextSize(11);
            b.setTextColor(tintList);
            b.setSingleLine(true);
            b.setGravity(android.view.Gravity.CENTER_VERTICAL);
            b.setBackgroundResource(R.drawable.input_pill_bg);
            Drawable ic = getDrawable(R.drawable.ic_input).mutate();
            int sz = Math.round(15 * dp);
            ic.setBounds(0, 0, sz, sz);
            b.setCompoundDrawablesRelative(ic, null, null, null);
            b.setCompoundDrawableTintList(tintList);
            b.setCompoundDrawablePadding(Math.round(6 * dp));
            b.setPadding(Math.round(11 * dp), 0, Math.round(12 * dp), 0);
            b.setFocusable(true);
            b.setClickable(true);
            b.setAlpha(it.standby ? 0.6f : 1f);
            b.setContentDescription("Entrada " + it.label);
            final String id = it.inputId;
            b.setOnClickListener(v -> { try { startActivity(Inputs.intentFor(id)); } catch (Exception ignored) { } });
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(30 * dp));
            if (i > 0) lp.setMarginStart(Math.round(8 * dp));
            box.addView(b, lp);
        }
    }

    private void refreshIfIdle() {
        if (adapter.movingPos < 0) loadApps();
    }

    private void chooseTint() {
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Estilo de las tarjetas")
                .setItems(Tint.NAMES, (d, w) -> {
                    prefs.edit().putInt("tint", w).apply();
                    adapter.tint = Tint.filter(w);
                    adapter.minimal = w == Tint.MINIMAL;
                    adapter.glyph = w == Tint.GLYPH || w == Tint.GLYPH_MONO;
                    adapter.glyphMono = w == Tint.GLYPH_MONO;
                    adapter.notifyDataSetChanged();
                }).show();
    }

    private void startScreensaver() {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN)
                    .setClassName("com.android.systemui", "com.android.systemui.Somnambulator"));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));
        }
    }

    // ---------- Ajustes del launcher ----------

    private void showSettings() {
        String[] opts = {
                "Mostrar apps ocultas",
                "Cambiar fondo cada… (ahora " + prefs.getLong("bgMin", 5) + " min)",
                "Siguiente fondo ahora",
                "Estilo de las tarjetas (ahora: " + Tint.NAMES[Tint.clamp(prefs.getInt("tint", 0))] + ")",
                "Ajustes del TV",
                "Dónde poner logos y fondos"
        };
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Ajustes del launcher")
                .setItems(opts, (d, w) -> {
                    switch (w) {
                        case 0: showHidden(); break;
                        case 1: chooseInterval(); break;
                        case 2: nextBackground(); break;
                        case 3: chooseTint(); break;
                        case 4: startActivity(new Intent(Settings.ACTION_SETTINGS)); break;
                        case 5: showPaths(); break;
                    }
                }).show();
    }

    private void showHidden() {
        Set<String> h = hiddenSet();
        if (h.isEmpty()) {
            new AlertDialog.Builder(this, R.style.DialogTheme).setMessage("No hay apps ocultas.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        PackageManager pm = getPackageManager();
        List<String> pkgs = new ArrayList<>(h);
        String[] names = new String[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) {
            try { names[i] = pm.getApplicationInfo(pkgs.get(i), 0).loadLabel(pm).toString(); }
            catch (Exception e) { names[i] = pkgs.get(i); }
        }
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Elige una app para volver a mostrarla")
                .setItems(names, (d, w) -> {
                    h.remove(pkgs.get(w));
                    prefs.edit().putStringSet("hidden", h).apply();
                    loadApps();
                }).show();
    }

    private void chooseInterval() {
        String[] labels = new String[BG_OPTIONS_MIN.length];
        for (int i = 0; i < labels.length; i++) labels[i] = BG_OPTIONS_MIN[i] + " min";
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Cambiar fondo cada")
                .setItems(labels, (d, w) -> {
                    prefs.edit().putLong("bgMin", BG_OPTIONS_MIN[w]).apply();
                    ui.removeCallbacks(bgTick);
                    ui.postDelayed(bgTick, bgIntervalMs());
                }).show();
    }

    private void chooseLogoInterval() {
        String[] labels = new String[BG_OPTIONS_MIN.length];
        for (int i = 0; i < labels.length; i++) labels[i] = BG_OPTIONS_MIN[i] + " min";
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Cambiar logo cada")
                .setItems(labels, (d, w) -> {
                    prefs.edit().putLong("logoMin", BG_OPTIONS_MIN[w]).apply();
                    ui.removeCallbacks(logoTick);
                    ui.postDelayed(logoTick, logoIntervalMs());
                }).show();
    }

    private void showPaths() {
        File base = getExternalFilesDir(null);
        new AlertDialog.Builder(this, R.style.DialogTheme)
                .setTitle("Logos y fondos")
                .setMessage("Logos (png): " + new File(base, "logos") + "\n\nFondos (jpg/png/webp): "
                        + new File(base, "fondos") + "\n\nSe cargan solos al volver al inicio.")
                .setPositiveButton("OK", null).show();
    }

    // ---------- Logos rotativos ----------

    private long logoIntervalMs() { return prefs.getLong("logoMin", 1) * 60 * 1000L; }

    /** Logos en files/logos/ (png/webp/jpg). Compatibilidad: files/logo.png. */
    private List<File> logos() {
        List<File> out = new ArrayList<>();
        File dir = getExternalFilesDir("logos");
        File[] files = dir == null ? null : dir.listFiles();
        if (files != null) {
            Arrays.sort(files);
            for (File f : files) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (n.endsWith(".png") || n.endsWith(".webp") || n.endsWith(".jpg") || n.endsWith(".jpeg")) out.add(f);
            }
        }
        File base = getExternalFilesDir(null);
        if (out.isEmpty() && base != null && new File(base, "logo.png").isFile()) out.add(new File(base, "logo.png"));
        return out;
    }

    private void nextLogo() {
        io.execute(() -> {
            List<File> list = logos();
            if (list.isEmpty()) {
                ui.post(() -> { logoBand.setVisibility(View.GONE); logoText.setVisibility(View.VISIBLE); });
                return;
            }
            File f = list.get(logoIndex % list.size());
            logoIndex++;
            boolean single = list.size() == 1;
            Bitmap bm = decode(f, 640, 128);
            if (bm == null) return;
            ui.post(() -> {
                logoText.setVisibility(View.GONE);
                if (logoBand.getVisibility() != View.VISIBLE || logo.getDrawable() == null) {
                    logo.setImageBitmap(bm);
                    logo.setAlpha(0f);
                    logoBand.setVisibility(View.VISIBLE);
                    logo.animate().alpha(1f).setDuration(800).start();
                } else if (!single) {
                    logo.animate().alpha(0f).setDuration(700).withEndAction(() -> {
                        logo.setImageBitmap(bm);
                        logo.animate().alpha(1f).setDuration(700).start();
                    }).start();
                } else {
                    logo.setImageBitmap(bm);
                }
            });
        });
    }

    // ---------- Fondos rotativos ----------

    private long bgIntervalMs() { return prefs.getLong("bgMin", 5) * 60 * 1000L; }

    private List<File> backgrounds() {
        List<File> out = new ArrayList<>();
        File dir = getExternalFilesDir("fondos");
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) return out;
        Arrays.sort(files);
        for (File f : files) {
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp")) out.add(f);
        }
        return out;
    }

    private void nextBackground() {
        io.execute(() -> {
            List<File> list = backgrounds();
            if (list.isEmpty()) {
                ui.post(() -> { bgA.setAlpha(0f); bgB.setAlpha(0f); });
                return;
            }
            if (list.size() == 1 && (bgA.getDrawable() != null || bgB.getDrawable() != null)) return;
            File f = list.get(bgIndex % list.size());
            bgIndex++;
            Bitmap bm = decode(f, 1920, 1080);
            if (bm == null) return;
            ui.post(() -> {
                ImageView in = showingA ? bgB : bgA;
                ImageView out = showingA ? bgA : bgB;
                in.setImageBitmap(bm);
                in.animate().alpha(1f).setDuration(1500).start();
                out.animate().alpha(0f).setDuration(1500).withEndAction(() -> out.setImageDrawable(null)).start();
                showingA = !showingA;
            });
        });
    }

    /** Decodifica reduciendo la imagen al tamaño de pantalla para no gastar RAM. */
    private static Bitmap decode(File f, int maxW, int maxH) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        if (o.outWidth <= 0) return null;
        int s = 1;
        while (o.outWidth / (s * 2) >= maxW && o.outHeight / (s * 2) >= maxH) s *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = s;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    }

    // ---------- Clima ----------

    private void refreshWeather() {
        io.execute(() -> {
            try {
                Weather w = Weather.fetch();
                ui.post(() -> {
                    weatherTemp.setText(w.emoji() + " " + w.temp + "°");
                    weatherDesc.setText("Viña del Mar · " + w.description() + " · " + w.max + "°/" + w.min + "°");
                });
            } catch (Exception e) {
                ui.post(() -> { if (weatherTemp.getText().toString().startsWith("--")) weatherDesc.setText("Viña del Mar · sin conexión"); });
                ui.postDelayed(this::refreshWeather, 5 * 60 * 1000L);
            }
        });
    }
}
