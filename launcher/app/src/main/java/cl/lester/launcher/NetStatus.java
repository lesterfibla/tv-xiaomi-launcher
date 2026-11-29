package cl.lester.launcher;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

/** Texto corto con el estado de red: nombre del Wi-Fi, Ethernet o sin conexión. */
final class NetStatus {

    static final int NONE = 0, WIFI = 1, ETHERNET = 2;

    final int kind;
    final String text;

    private NetStatus(int kind, String text) { this.kind = kind; this.text = text; }

    @SuppressWarnings("deprecation")
    static NetStatus read(Context c) {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network n = cm == null ? null : cm.getActiveNetwork();
        NetworkCapabilities caps = n == null ? null : cm.getNetworkCapabilities(n);
        if (caps == null) return new NetStatus(NONE, "Sin conexión");
        boolean internet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
            return new NetStatus(ETHERNET, internet ? "Ethernet" : "Ethernet · sin internet");
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            String ssid = null;
            try {
                WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo wi = wm == null ? null : wm.getConnectionInfo();
                if (wi != null) ssid = wi.getSSID();
            } catch (Exception ignored) { }
            if (ssid == null || ssid.isEmpty() || ssid.contains("unknown ssid")) ssid = "Wi-Fi";
            else ssid = ssid.replace("\"", "");
            return new NetStatus(WIFI, internet ? ssid : ssid + " · sin internet");
        }
        return new NetStatus(WIFI, internet ? "Conectado" : "Sin internet");
    }
}
