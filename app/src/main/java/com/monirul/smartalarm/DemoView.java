package com.monirul.smartalarm;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewOutlineProvider;

/** Plays one mission preview. */
final class DemoView extends View {
    private final Demos d = new Demos(Ui.BOLD); private final int kind; private final boolean live; private final long t0 = SystemClock.uptimeMillis();
    DemoView(Context c, int kind, boolean live, int radius) {
        super(c); this.kind = kind; this.live = live && android.animation.ValueAnimator.areAnimatorsEnabled(); setClipToOutline(true); setContentDescription(Kinds.NAME[kind] + " preview");
        setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Ui.dp(v.getContext(), radius)); } });
    }
    @Override protected void onDraw(Canvas c) { d.draw(kind, c, getWidth(), getHeight(), live ? (SystemClock.uptimeMillis() - t0) / 1000f : kind == Kinds.JUMPS ? .36f : kind == Kinds.SIMON ? .3f : kind == Kinds.MEMORY ? .5f : 2.45f); if (live) postInvalidateDelayed(40); }
}
