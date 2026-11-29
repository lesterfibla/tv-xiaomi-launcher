package cl.lester.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/** Color principal de una app (tomado de su banner o ícono), aclarado para fondos oscuros. */
final class Accent {

    private static final Map<String, Integer> cache = new HashMap<>();
    static final int NEUTRAL = 0xFFDCE3EA;

    static int of(String key, Drawable d) {
        Integer c = cache.get(key);
        if (c != null) return c;
        int out = compute(d);
        cache.put(key, out);
        return out;
    }

    private static int compute(Drawable d) {
        if (d == null) return NEUTRAL;
        final int W = 40, H = 24;
        Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        android.graphics.Rect old = new android.graphics.Rect(d.getBounds());
        d.setBounds(0, 0, W, H);
        d.draw(cv);
        d.setBounds(old);
        // Histograma de tonos de los píxeles con color (12 grupos de 30°).
        float[] weight = new float[12];
        float[] hueSum = new float[12];
        float[] hsv = new float[3];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int p = bm.getPixel(x, y);
            if (Color.alpha(p) < 128) continue;
            Color.colorToHSV(p, hsv);
            if (hsv[1] < 0.35f || hsv[2] < 0.3f) continue;
            int b = (int) (hsv[0] / 30f) % 12;
            float w = hsv[1] * hsv[2];
            weight[b] += w;
            hueSum[b] += hsv[0] * w;
        }
        bm.recycle();
        int best = -1;
        float total = 0;
        for (int i = 0; i < 12; i++) { total += weight[i]; if (best < 0 || weight[i] > weight[best]) best = i; }
        if (best < 0 || weight[best] < 15f || weight[best] < total * 0.2f) return NEUTRAL;
        float hue = hueSum[best] / weight[best];
        return Color.HSVToColor(new float[]{hue, 0.42f, 1f});
    }
}
