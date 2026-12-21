package com.radolyn.ayugram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.LoginActivity;

/**
 * NeiroTg's first screen before logging in, in place of Telegram's intro pages: what this
 * client adds, in a few lines, and a button to log in.
 */
public class NeiroWelcomeActivity extends BaseFragment {

    private boolean started;

    @Override
    public View createView(Context context) {
        actionBar.setAddToContainer(false);

        final FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));

        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(28), AndroidUtilities.statusBarHeight + dp(48), dp(28), dp(24));

        content.addView(NeiroLogo.create(context, 96), LayoutHelper.createLinear(96, 96, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 20));

        final TextView title = new TextView(context);
        title.setText("NeiroTg");
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 28);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        title.setGravity(Gravity.CENTER);
        content.addView(title, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 6));

        final TextView subtitle = new TextView(context);
        subtitle.setText(LocaleController.getString(R.string.NeiroWelcomeSubtitle));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        subtitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        subtitle.setGravity(Gravity.CENTER);
        content.addView(subtitle, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 28));

        final int[] features = {R.string.NeiroWelcomeGhost, R.string.NeiroWelcomeArchive,
                R.string.NeiroWelcomeAi, R.string.NeiroWelcomeCamera, R.string.NeiroWelcomeOpen};
        for (int feature : features) {
            content.addView(bullet(context, LocaleController.getString(feature)),
                    LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 14));
        }

        final ScrollView scroll = new ScrollView(context);
        scroll.addView(content);
        root.addView(scroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP, 0, 0, 0, 96));

        final TextView start = NeiroApiKeysActivity.button(context, LocaleController.getString(R.string.NeiroWelcomeStart), true, v -> {
            if (started) {
                return;
            }
            started = true;
            presentFragment(new LoginActivity(), true);
        });
        root.addView(start, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 50, Gravity.BOTTOM, 24, 0, 24, 32));

        fragmentView = root;
        return fragmentView;
    }

    private static View bullet(Context context, String text) {
        final LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final View dot = new View(context);
        final android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        shape.setColor(0xff8a3ffc);
        dot.setBackground(shape);
        row.addView(dot, LayoutHelper.createLinear(8, 8, 0, 8, 12, 0));
        final TextView label = new TextView(context);
        label.setText(text);
        label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        label.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        label.setLineSpacing(dp(2), 1f);
        row.addView(label, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        return row;
    }

    @Override
    public boolean isSwipeBackEnabled(android.view.MotionEvent event) {
        return false;
    }
}
