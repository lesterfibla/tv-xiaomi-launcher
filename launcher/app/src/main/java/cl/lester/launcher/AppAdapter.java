package cl.lester.launcher;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cuadrícula en dos zonas dentro de una sola lista:
 * [apps principales (5 por fila)] [separador] [apps poco usadas (8 por fila)].
 * La posición del separador define a qué zona pertenece cada app.
 */
final class AppAdapter extends RecyclerView.Adapter<AppAdapter.VH> {

    static final int SPANS = 40;          // mcm(5, 8)
    static final int COLS_MAIN = 5, COLS_SMALL = 8;
    static final int TYPE_BIG = 0, TYPE_SMALL = 1, TYPE_DIVIDER = 2, TYPE_FOOTER = 3;

    interface Listener {
        void onOpen(AppItem item);
        void onOptions(AppItem item, int position);
    }

    final List<AppItem> items = new ArrayList<>();
    private final Listener listener;
    int movingPos = -1;
    int bigW, bigH, smallW, smallH, bigMargin, smallMargin;
    int inputCount = 0;
    /** Filtro de color de las tarjetas (null = colores originales). */
    android.graphics.ColorFilter tint = null;
    /** Modo "tarjetas minimalistas": fondo oscuro, nombre en el color de la app aclarado. */
    boolean minimal = false;
    /** Modo "logos sobre fondo oscuro": la forma del logo en un solo color. */
    boolean glyph = false;
    /** Variante grafito: logos en gris claro; al enfocar recuperan su color. */
    boolean glyphMono = false;

    AppAdapter(Listener listener) {
        this.listener = listener;
        setHasStableIds(true);
    }

    void setItems(List<AppItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    int dividerPos() {
        for (int i = 0; i < items.size(); i++) if (items.get(i).isDivider()) return i;
        return items.size();
    }

    boolean isSmall(int pos) { return pos > dividerPos(); }

    int colsAt(int pos) { return isSmall(pos) ? COLS_SMALL : COLS_MAIN; }

    void swap(int from, int to) {
        Collections.swap(items, from, to);
        notifyItemMoved(from, to);
    }

    GridLayoutManager.SpanSizeLookup spanLookup() {
        return new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) {
                switch (getItemViewType(position)) {
                    case TYPE_DIVIDER:
                    case TYPE_FOOTER: return SPANS;
                    case TYPE_SMALL: return SPANS / COLS_SMALL;
                    default: return SPANS / COLS_MAIN;
                }
            }
        };
    }

    @Override public int getItemViewType(int position) {
        if (items.get(position).isDivider()) return TYPE_DIVIDER;
        if (items.get(position).isFooter()) return TYPE_FOOTER;
        return isSmall(position) ? TYPE_SMALL : TYPE_BIG;
    }

    @Override public long getItemId(int position) {
        AppItem it = items.get(position);
        return it.isApp() ? it.component.flattenToString().hashCode() : it.pkg.hashCode();
    }

    @Override public int getItemCount() { return items.size(); }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_DIVIDER) return new VH(inf.inflate(R.layout.divider, parent, false));
        if (viewType == TYPE_FOOTER) return new VH(inf.inflate(R.layout.footer, parent, false));
        View v = inf.inflate(R.layout.tile, parent, false);
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
        if (viewType == TYPE_SMALL) {
            lp.width = smallW; lp.height = smallH;
            float d = parent.getResources().getDisplayMetrics().density;
            lp.setMargins(smallMargin, smallMargin, smallMargin, smallMargin);
            v.setPadding(Math.round(2 * d), Math.round(2 * d), Math.round(2 * d), Math.round(2 * d));
        } else {
            lp.width = bigW; lp.height = bigH;
            lp.setMargins(bigMargin, bigMargin, bigMargin, bigMargin);
        }
        v.setLayoutParams(lp);
        VH vh = new VH(v);
        float rad = parent.getResources().getDisplayMetrics().density * (viewType == TYPE_SMALL ? 10 : 15);
        android.view.ViewOutlineProvider round = new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), rad);
            }
        };
        vh.banner.setOutlineProvider(round);
        vh.banner.setClipToOutline(true);
        vh.iconBox.setOutlineProvider(round);
        vh.iconBox.setClipToOutline(true);
        return vh;
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        AppItem it = items.get(position);
        if (it.isDivider() || it.isFooter()) return;
        boolean small = getItemViewType(position) == TYPE_SMALL;
        h.itemView.setContentDescription(it.label);
        float d = h.itemView.getResources().getDisplayMetrics().density;
        resetBanner(h);
        if (minimal && it.isApp()) {
            bindMinimal(h, it, small, d);
        } else if (glyph && it.isApp()) {
            bindGlyph(h, it, small, d);
        } else if (it.banner != null) {
            h.accentLine.setVisibility(View.GONE);
            h.banner.setVisibility(View.VISIBLE);
            h.iconBox.setVisibility(View.GONE);
            h.banner.setImageDrawable(it.banner);
        } else {
            h.banner.setVisibility(View.GONE);
            h.accentLine.setVisibility(View.GONE);
            h.iconBox.setVisibility(View.VISIBLE);
            h.iconBox.setBackgroundResource(R.drawable.icon_tile_bg);
            h.icon.setVisibility(View.VISIBLE);
            h.icon.setImageDrawable(it.icon);
            h.label.setText(it.label);
            h.label.setTextColor(0xFFFFFFFF);
            h.label.setTypeface(android.graphics.Typeface.DEFAULT);
            h.label.setLetterSpacing(0f);
            h.label.setAllCaps(false);
            h.label.setMaxLines(1);
            h.label.setVisibility(small && !it.isInput() ? View.GONE : View.VISIBLE);
            int px = Math.round((small ? 26 : 44) * d);
            ViewGroup.LayoutParams ilp = h.icon.getLayoutParams();
            if (ilp.width != px) { ilp.width = px; ilp.height = px; h.icon.setLayoutParams(ilp); }
            h.label.setTextSize(small ? 11 : 12);
        }
        h.itemView.setAlpha(it.isInput() && it.standby ? 0.6f : 1f);
        applyTint(h, false);
        h.itemView.setActivated(position == movingPos);
        h.itemView.setOnClickListener(v -> {
            int p = h.getBindingAdapterPosition();
            if (p != RecyclerView.NO_POSITION) listener.onOpen(items.get(p));
        });
        h.itemView.setOnLongClickListener(v -> {
            int p = h.getBindingAdapterPosition();
            if (p != RecyclerView.NO_POSITION) listener.onOptions(items.get(p), p);
            return true;
        });
        final float scale = small ? 1.12f : 1.1f;
        h.itemView.setOnFocusChangeListener((v, has) -> {
            applyTint(h, has);
            float s = has ? scale : 1f;
            v.animate().scaleX(s).scaleY(s).translationZ(has ? 8f : 0f).setDuration(120).start();
        });
    }

    private void resetBanner(VH h) {
        h.banner.setBackground(null);
        h.banner.setPadding(0, 0, 0, 0);
        h.banner.setScaleType(ImageView.ScaleType.FIT_XY);
    }

    private void bindGlyph(VH h, AppItem it, boolean small, float d) {
        boolean isBanner = it.banner != null;
        Glyph.Result g = Glyph.of(it.pkg, isBanner ? it.banner : it.icon, isBanner);
        h.iconBox.setVisibility(View.GONE);
        h.accentLine.setVisibility(View.GONE);
        h.banner.setVisibility(View.VISIBLE);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0xF2161C25, 0xF20B0F14});
        bg.setCornerRadius(d * (small ? 10 : 15));
        int stroke = glyphMono ? 0x40D3D9E0 : (g.accent & 0x00FFFFFF) | 0x50000000;
        bg.setStroke(Math.max(1, Math.round(d)), stroke);
        h.banner.setBackground(bg);
        int padH = Math.round(d * (small ? 6 : 16)), padV = Math.round(d * (small ? 5 : 14));
        h.banner.setPadding(padH, padV, padH, padV);
        h.banner.setScaleType(ImageView.ScaleType.FIT_CENTER);
        h.banner.setImageBitmap(g.bitmap);
    }

    private void bindMinimal(VH h, AppItem it, boolean small, float d) {
        int accent = Accent.of(it.pkg, it.banner != null ? it.banner : it.icon);
        h.banner.setVisibility(View.GONE);
        h.icon.setVisibility(View.GONE);
        h.iconBox.setVisibility(View.VISIBLE);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0xF2141A22, 0xF20B0F14});
        bg.setCornerRadius(d * (small ? 10 : 15));
        bg.setStroke(Math.max(1, Math.round(d)), (accent & 0x00FFFFFF) | 0x55000000);
        h.iconBox.setBackground(bg);
        h.label.setVisibility(View.VISIBLE);
        h.label.setText(it.label);
        h.label.setTextColor(accent);
        h.label.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        h.label.setAllCaps(true);
        h.label.setLetterSpacing(small ? 0.06f : 0.12f);
        h.label.setTextSize(small ? 9 : 14);
        h.label.setMaxLines(2);
        h.label.setGravity(android.view.Gravity.CENTER);
        h.accentLine.setVisibility(small ? View.GONE : View.VISIBLE);
        h.accentLine.setBackgroundColor(accent);
    }

    /** Las tarjetas muestran el filtro y recuperan su color al tener el foco. */
    private void applyTint(VH h, boolean focused) {
        android.graphics.ColorFilter f = focused ? null : tint;
        if (h.banner != null) h.banner.setColorFilter(f);
        if (h.icon != null) h.icon.setColorFilter(f);
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView banner, icon;
        final View iconBox;
        final TextView label;
        final View accentLine;
        VH(View v) {
            super(v);
            banner = v.findViewById(R.id.banner);
            icon = v.findViewById(R.id.icon);
            iconBox = v.findViewById(R.id.iconBox);
            label = v.findViewById(R.id.label);
            accentLine = v.findViewById(R.id.accentLine);
        }
    }
}
