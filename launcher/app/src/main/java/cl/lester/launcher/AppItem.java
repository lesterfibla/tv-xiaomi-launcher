package cl.lester.launcher;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

/** Elemento de la cuadrícula: una app, una entrada HDMI o el separador entre zonas. */
final class AppItem {
    static final String DIVIDER = "__divider__";
    static final String FOOTER = "__footer__";

    final String pkg;
    final ComponentName component; // solo apps
    final String label;
    final Drawable banner;
    final Drawable icon;
    final String inputId;          // solo entradas HDMI
    final boolean standby;         // entrada con equipo conectado pero apagado

    AppItem(String pkg, ComponentName component, String label, Drawable banner, Drawable icon) {
        this(pkg, component, label, banner, icon, null, false);
    }

    private AppItem(String pkg, ComponentName component, String label, Drawable banner, Drawable icon,
                    String inputId, boolean standby) {
        this.pkg = pkg;
        this.component = component;
        this.label = label;
        this.banner = banner;
        this.icon = icon;
        this.inputId = inputId;
        this.standby = standby;
    }

    static AppItem footer() { return new AppItem(FOOTER, null, "", null, null); }

    static AppItem divider() { return new AppItem(DIVIDER, null, "", null, null); }

    static AppItem input(String id, String label, Drawable icon, boolean standby) {
        return new AppItem("__input__" + id, null, label, null, icon, id, standby);
    }

    boolean isDivider() { return DIVIDER.equals(pkg); }
    boolean isFooter() { return FOOTER.equals(pkg); }
    boolean isInput() { return inputId != null; }
    boolean isApp() { return component != null; }
}
