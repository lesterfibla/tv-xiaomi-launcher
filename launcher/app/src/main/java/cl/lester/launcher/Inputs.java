package cl.lester.launcher;

import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;

import java.util.ArrayList;
import java.util.List;

/** Entradas HDMI del TV con algo conectado (encendido o en espera). */
final class Inputs {

    static List<AppItem> connectedHdmi(Context c) {
        List<AppItem> out = new ArrayList<>();
        TvInputManager tim = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
        if (tim == null) return out;
        List<TvInputInfo> list;
        try { list = tim.getTvInputList(); } catch (Exception e) { return out; }
        List<TvInputInfo> hdmi = new ArrayList<>();
        for (TvInputInfo i : list) {
            if (i.getType() == TvInputInfo.TYPE_HDMI && !i.isHidden(c) && i.getParentId() == null) hdmi.add(i);
        }
        // Orden por nombre (HDMI 1, HDMI 2, HDMI 3...).
        hdmi.sort((a, b) -> String.valueOf(a.loadLabel(c)).compareTo(String.valueOf(b.loadLabel(c))));
        for (TvInputInfo i : hdmi) {
            int state;
            try { state = tim.getInputState(i.getId()); } catch (Exception e) { continue; }
            if (state == TvInputManager.INPUT_STATE_DISCONNECTED) continue;
            CharSequence custom = i.loadCustomLabel(c);
            String label = (custom != null && custom.length() > 0) ? custom.toString() : String.valueOf(i.loadLabel(c));
            out.add(AppItem.input(i.getId(), label, c.getDrawable(R.drawable.ic_input),
                    state == TvInputManager.INPUT_STATE_CONNECTED_STANDBY));
        }
        return out;
    }

    static Intent intentFor(String inputId) {
        return new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(inputId))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
}
