package cl.lester.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/**
 * Convierte el logo de una app en una "silueta" de un solo color:
 * detecta el fondo del banner por sus bordes, deja solo la forma del logo
 * y la pinta con el color principal de la app aclarado (o gris claro).
 */
final class Glyph {

    static final class Result {
        final Bitmap bitmap;
        final int accent;
        Result(Bitmap b, int a) { bitmap = b; accent = a; }
    }

    private static final Map<String, Result> cache = new HashMap<>();
    private static final int NEUTRAL = 0xFFE6ECF2;

    static Result of(String key, Drawable d, boolean isBanner) {
        Result r = cache.get(key);
        if (r != null) return r;
        r = make(d, isBanner ? 320 : 128, isBanner ? 180 : 128);
        cache.put(key, r);
        return r;
    }

    static void clear() { cache.clear(); }

    private static Result make(Drawable d, int W, int H) {
        Bitmap src = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(src);
        android.graphics.Rect old = new android.graphics.Rect(d.getBounds());
        d.setBounds(0, 0, W, H);
        d.draw(cv);
        d.setBounds(old);
        int[] px = new int[W * H];
        src.getPixels(px, 0, W, 0, 0, W, H);
        src.recycle();

        // Color de fondo: promedio de los bordes (ignorando transparentes).
        long sr = 0, sg = 0, sb = 0, n = 0;
        for (int x = 0; x < W; x++) for (int y : new int[]{0, 1, H - 2, H - 1}) {
            int p = px[y * W + x]; if (Color.alpha(p) < 128) continue;
            sr += Color.red(p); sg += Color.green(p); sb += Color.blue(p); n++;
        }
        for (int y = 0; y < H; y++) for (int x : new int[]{0, 1, W - 2, W - 1}) {
            int p = px[y * W + x]; if (Color.alpha(p) < 128) continue;
            sr += Color.red(p); sg += Color.green(p); sb += Color.blue(p); n++;
        }
        boolean transparentBg = n < (2L * (W + H));
        int br = n > 0 ? (int) (sr / n) : 0, bgc = n > 0 ? (int) (sg / n) : 0, bb = n > 0 ? (int) (sb / n) : 0;

        // Fondo local por fila y por columna (sirve para fondos degradados).
        int[] rowBg = new int[H], colBg = new int[W];
        for (int y = 0; y < H; y++) rowBg[y] = avg(px[y * W], px[y * W + 1], px[y * W + W - 2], px[y * W + W - 1]);
        for (int x = 0; x < W; x++) colBg[x] = avg(px[x], px[W + x], px[(H - 2) * W + x], px[(H - 1) * W + x]);

        // Máscara: cuánto se aleja cada píxel del fondo.
        float[] alpha = new float[W * H];
        float[] weight = new float[12], hueSum = new float[12];
        float[] hsv = new float[3];
        int covered = 0;
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            float a;
            if (Color.alpha(p) < 40) a = 0;
            else if (transparentBg) a = Color.alpha(p) / 255f;
            else {
                int dist = Math.min(dist(p, Color.rgb(br, bgc, bb)),
                        Math.min(dist(p, rowBg[i / W]), dist(p, colBg[i % W])));
                a = Math.max(0f, Math.min(1f, (dist - 45) / 70f));
            }
            alpha[i] = a;
            if (a > 0.5f) {
                covered++;
                Color.colorToHSV(p, hsv);
                if (hsv[1] > 0.35f && hsv[2] > 0.3f) {
                    int b = (int) (hsv[0] / 30f) % 12;
                    float w = hsv[1] * hsv[2] * a;
                    weight[b] += w; hueSum[b] += hsv[0] * w;
                }
            }
        }
        // Si "el logo" cubre casi todo, la detección falló: invertir la máscara.
        if (covered > px.length * 0.6f) for (int i = 0; i < alpha.length; i++) alpha[i] = 1f - alpha[i];

        int best = -1; float total = 0;
        for (int i = 0; i < 12; i++) { total += weight[i]; if (best < 0 || weight[i] > weight[best]) best = i; }
        int accent = (best >= 0 && weight[best] > 8f && weight[best] > total * 0.25f)
                ? Color.HSVToColor(new float[]{hueSum[best] / weight[best], 0.38f, 1f}) : NEUTRAL;

        int rgb = accent & 0x00FFFFFF;
        int[] out = new int[W * H];
        // Recorte automático: solo el área que ocupa el logo (+ un margen mínimo).
        int minX = W, minY = H, maxX = -1, maxY = -1;
        for (int i = 0; i < out.length; i++) {
            out[i] = ((int) (alpha[i] * 255) << 24) | rgb;
            if (alpha[i] > 0.25f) {
                int x = i % W, y = i / W;
                if (x < minX) minX = x; if (x > maxX) maxX = x;
                if (y < minY) minY = y; if (y > maxY) maxY = y;
            }
        }
        Bitmap full = Bitmap.createBitmap(out, W, H, Bitmap.Config.ARGB_8888);
        if (maxX < 0) return new Result(full, accent);
        int m = 2;
        minX = Math.max(0, minX - m); minY = Math.max(0, minY - m);
        maxX = Math.min(W - 1, maxX + m); maxY = Math.min(H - 1, maxY + m);
        Bitmap res = Bitmap.createBitmap(full, minX, minY, maxX - minX + 1, maxY - minY + 1);
        return new Result(res, accent);
    }

    private static int dist(int a, int b) {
        return Math.max(Math.abs(Color.red(a) - Color.red(b)),
                Math.max(Math.abs(Color.green(a) - Color.green(b)), Math.abs(Color.blue(a) - Color.blue(b))));
    }

    private static int avg(int... c) {
        int r = 0, g = 0, b = 0;
        for (int p : c) { r += Color.red(p); g += Color.green(p); b += Color.blue(p); }
        return Color.rgb(r / c.length, g / c.length, b / c.length);
    }
}
