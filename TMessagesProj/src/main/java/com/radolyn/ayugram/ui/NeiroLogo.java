package com.radolyn.ayugram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.R;

/** The NeiroTg icon as a view: the launcher layers in a rounded square. */
public final class NeiroLogo {

    private NeiroLogo() {
    }

    public static ImageView create(Context context, int sizeDp) {
        final ImageView view = new ImageView(context);
        final Drawable back = ContextCompat.getDrawable(context, R.drawable.neirotg_icon_background);
        final Drawable front = ContextCompat.getDrawable(context, R.drawable.neirotg_icon_foreground);
        view.setImageDrawable(new LayerDrawable(new Drawable[]{back, front}));
        view.setScaleType(ImageView.ScaleType.FIT_XY);
        final int radius = dp(sizeDp * 0.28f);
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
            }
        });
        view.setClipToOutline(true);
        return view;
    }
}
