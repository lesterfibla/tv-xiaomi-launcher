package cl.lester.launcher;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;

/**
 * "Volver a la última entrada" al encender el TV.
 *
 * En este TV Xiaomi, al despertar, el sistema le delega al launcher de Google TV
 * la decisión de volver a la entrada que se estaba viendo. Como ese launcher está
 * desactivado, lo hacemos aquí:
 *  - Al apagar (SCREEN_OFF) se anota si la app en primer plano era Live TV
 *    (es decir, se estaba viendo una entrada HDMI o la antena).
 *  - Al encender (SCREEN_ON), si era así, se abre Live TV, que retoma su última entrada.
 */
final class PowerResume {

    static final String LIVE_TV = "com.mitv.livetv";
    private static final String PREF = "resumeInputOnWake";

    /** Llamar al apagarse la pantalla. */
    static void onScreenOff(Context c, SharedPreferences prefs) {
        String last = lastForegroundPackage(c);
        boolean wasLiveTv = LIVE_TV.equals(last);
        if (last == null) {
            // Sin acceso al historial de uso: usar la pista que deja el sistema de Xiaomi.
            wasLiveTv = LIVE_TV.equals(resumePkgHint(c));
        }
        prefs.edit().putBoolean(PREF, wasLiveTv).apply();
    }

    /** Llamar al encenderse la pantalla. Devuelve true si abrió la entrada. */
    static boolean onScreenOn(Context c, SharedPreferences prefs) {
        if (!prefs.getBoolean(PREF, false)) return false;
        prefs.edit().putBoolean(PREF, false).apply();
        return openLiveTv(c);
    }

    static boolean openLiveTv(Context c) {
        String act = null;
        try { act = Settings.Secure.getString(c.getContentResolver(), "mitv_resume_activity"); } catch (Exception ignored) { }
        Intent i = new Intent(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (act != null && act.startsWith(LIVE_TV)) i.setComponent(new ComponentName(LIVE_TV, act));
        else i.setComponent(new ComponentName(LIVE_TV, LIVE_TV + ".tv.MainActivity"));
        try { c.startActivity(i); return true; } catch (Exception e) {
            Intent alt = c.getPackageManager().getLeanbackLaunchIntentForPackage(LIVE_TV);
            if (alt == null) return false;
            try { c.startActivity(alt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e2) { return false; }
        }
    }

    private static String resumePkgHint(Context c) {
        try { return Settings.Secure.getString(c.getContentResolver(), "mitv_resume_pkg"); } catch (Exception e) { return null; }
    }

    /** Última app que pasó a primer plano (requiere el permiso de historial de uso). */
    @SuppressWarnings("deprecation")
    private static String lastForegroundPackage(Context c) {
        try {
            UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return null;
            long now = System.currentTimeMillis();
            UsageEvents ev = usm.queryEvents(now - 6 * 60 * 60 * 1000L, now);
            if (ev == null || !ev.hasNextEvent()) return null;
            String last = null;
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) last = e.getPackageName();
            }
            return last;
        } catch (Exception e) {
            return null;
        }
    }
}
