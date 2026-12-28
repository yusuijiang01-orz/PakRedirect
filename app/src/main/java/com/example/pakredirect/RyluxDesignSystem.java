package com.example.pakredirect;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;
import android.view.View;

/** Shared colors and surfaces for the RYLUX navigation screens. */
final class RyluxDesignSystem {
    static final int BACKGROUND = 0xff0e0f11;
    static final int CARD = 0xff191a1d;
    static final int SOFT = 0xff242528;
    static final int TEXT = 0xfff6f4ee;
    static final int MUTED = 0xffacadb3;
    static final int ACCENT = 0xffe6c591;
    static final int BORDER = 0xff303033;

    private RyluxDesignSystem() {}

    static GradientDrawable card(Context context, float radiusDp) {
        return surface(context, radiusDp, new int[]{0xff1d1e21, CARD}, BORDER);
    }

    static GradientDrawable goldButton(Context context) {
        return surface(context, 15, new int[]{0xfff7e1b9, 0xffe2bd87}, 0xfff3d9ac);
    }

    // Controls shared with the installer have light labels.
    static GradientDrawable primaryButton(Context context, float radiusDp) {
        return surface(context, radiusDp, new int[]{0xff795934, 0xff584026}, 0xff95754f);
    }

    static GradientDrawable secondaryButton(Context context, float radiusDp) {
        return surface(context, radiusDp, new int[]{SOFT, 0xff202123}, 0xff393a3d);
    }

    static GradientDrawable emphasizedButton(Context context, float radiusDp) {
        return surface(context, radiusDp, new int[]{0xff4d402e, 0xff322a20}, ACCENT, 1.4f);
    }

    static void installHomeBackdrop(Context context, FrameLayout host) {
        host.setBackgroundColor(BACKGROUND);
    }

    static FrameLayout landscape(Context context, View content) {
        FrameLayout frame = new FrameLayout(context);
        android.graphics.drawable.BitmapDrawable art =
                (android.graphics.drawable.BitmapDrawable) context.getDrawable(R.drawable.rylux_ink_land);
        frame.addView(new View(context) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
            private final android.graphics.Rect crop = new android.graphics.Rect();
            private final android.graphics.Rect bounds = new android.graphics.Rect();
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                android.graphics.Bitmap bitmap = art.getBitmap();
                int w = getWidth(), h = getHeight();
                if (w == 0 || h == 0) return;
                float scale = Math.max((float) w / bitmap.getWidth(), (float) h / bitmap.getHeight());
                int dx = Math.round((bitmap.getWidth() - w / scale) / 2);
                int dy = Math.round((bitmap.getHeight() - h / scale) / 2);
                crop.set(dx, dy, bitmap.getWidth() - dx, bitmap.getHeight() - dy);
                bounds.set(0, 0, w, h);
                canvas.drawBitmap(bitmap, crop, bounds, paint);
            }
        }, new FrameLayout.LayoutParams(-1, -1));
        content.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xf7121417, 0x9e121417, 0x16121417}));
        frame.addView(content, new FrameLayout.LayoutParams(-1, -2));
        return frame;
    }

    private static GradientDrawable surface(Context context, float radiusDp, int[] colors, int stroke) {
        return surface(context, radiusDp, colors, stroke, 1f);
    }

    private static GradientDrawable surface(Context context, float radiusDp, int[] colors,
                                             int stroke, float strokeDp) {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        float density = context.getResources().getDisplayMetrics().density;
        drawable.setCornerRadius(radiusDp * density);
        drawable.setStroke(Math.max(1, Math.round(strokeDp * density)), stroke);
        return drawable;
    }
}
