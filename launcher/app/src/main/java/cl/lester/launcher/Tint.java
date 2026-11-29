package cl.lester.launcher;

import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;

/**
 * Estilos de las tarjetas. Los filtros apagan el color, bajan el contraste y
 * aplican un tono frío y sobrio para combinar con la estética gris/tech.
 */
final class Tint {

    static final int ORIGINAL = 0, GRAY = 1, BLUE = 2, VIOLET = 3, MINIMAL = 4, GLYPH = 5, GLYPH_MONO = 6;

    static final String[] NAMES = {
            "Colores originales", "Grafito", "Azul acero", "Violeta humo",
            "Tarjetas minimalistas (solo texto)", "Logos sobre fondo oscuro",
            "Logos grafito sobre fondo oscuro"
    };

    static int clamp(int mode) { return mode < 0 || mode >= NAMES.length ? ORIGINAL : mode; }

    static ColorFilter filter(int mode) {
        switch (clamp(mode)) {
            case GRAY:   return tone(0f,    0.95f, 0.97f, 1.00f, 0.60f, 26f);
            case BLUE:   return tone(0.10f, 0.72f, 0.86f, 1.00f, 0.66f, 24f);
            case VIOLET: return tone(0.10f, 0.84f, 0.77f, 1.00f, 0.66f, 24f);
            case GLYPH_MONO: return new android.graphics.PorterDuffColorFilter(0xFFD3D9E0, android.graphics.PorterDuff.Mode.SRC_IN);
            default:     return null;
        }
    }

    /**
     * sat: saturación que se conserva; r/g/b: tinte (1 = sin cambio);
     * scale: compresión del contraste; offset: levanta los negros.
     */
    private static ColorFilter tone(float sat, float r, float g, float b, float scale, float offset) {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(sat);
        m.postConcat(new ColorMatrix(new float[]{
                scale * r, 0, 0, 0, offset * r,
                0, scale * g, 0, 0, offset * g,
                0, 0, scale * b, 0, offset * b,
                0, 0, 0, 1, 0}));
        return new ColorMatrixColorFilter(m);
    }
}
