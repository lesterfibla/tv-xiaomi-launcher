package cl.lester.launcher;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** Clima actual de Viña del Mar desde Open-Meteo (gratis, sin clave). */
final class Weather {
    static final String URL_VINA = "https://api.open-meteo.com/v1/forecast"
            + "?latitude=-33.0245&longitude=-71.5518"
            + "&current=temperature_2m,weather_code"
            + "&daily=temperature_2m_max,temperature_2m_min"
            + "&forecast_days=1&timezone=America%2FSantiago";

    final int temp, max, min, code;

    private Weather(int temp, int max, int min, int code) {
        this.temp = temp; this.max = max; this.min = min; this.code = code;
    }

    /** Bloqueante: llamar fuera del hilo principal. */
    static Weather fetch() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(URL_VINA).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            JSONObject j = new JSONObject(sb.toString());
            JSONObject cur = j.getJSONObject("current");
            JSONObject d = j.getJSONObject("daily");
            return new Weather(
                    (int) Math.round(cur.getDouble("temperature_2m")),
                    (int) Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)),
                    (int) Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)),
                    cur.getInt("weather_code"));
        } finally {
            c.disconnect();
        }
    }

    String emoji() {
        if (code == 0) return "☀️";
        if (code == 1) return "🌤️";
        if (code == 2) return "⛅";
        if (code == 3) return "☁️";
        if (code == 45 || code == 48) return "🌫️";
        if (code >= 51 && code <= 57) return "🌦️";
        if (code >= 61 && code <= 67) return "🌧️";
        if (code >= 71 && code <= 77) return "❄️";
        if (code >= 80 && code <= 82) return "🌦️";
        if (code >= 85 && code <= 86) return "🌨️";
        if (code >= 95) return "⛈️";
        return "";
    }

    String description() {
        if (code == 0) return "Despejado";
        if (code == 1) return "Mayormente despejado";
        if (code == 2) return "Parcial nublado";
        if (code == 3) return "Nublado";
        if (code == 45 || code == 48) return "Neblina";
        if (code >= 51 && code <= 57) return "Llovizna";
        if (code >= 61 && code <= 67) return "Lluvia";
        if (code >= 71 && code <= 77) return "Nieve";
        if (code >= 80 && code <= 82) return "Chubascos";
        if (code >= 85 && code <= 86) return "Chubascos de nieve";
        if (code >= 95) return "Tormenta";
        return "";
    }
}
