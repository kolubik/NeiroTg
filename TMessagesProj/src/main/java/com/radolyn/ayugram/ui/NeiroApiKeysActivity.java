package com.radolyn.ayugram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.radolyn.ayugram.utils.NeiroApiKeys;
import com.radolyn.ayugram.utils.NeiroApiKeysPlan;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;

/**
 * Where a user enters their own Telegram API keys. A public NeiroTg build carries none, so this
 * is the first screen until keys are set; it is also reachable from the settings to change them.
 */
public class NeiroApiKeysActivity extends BaseFragment {

    /** Shown before login, as the app's first screen: no way back, nothing behind it. */
    private final boolean firstRun;
    private EditText idField;
    private EditText hashField;

    public NeiroApiKeysActivity(boolean firstRun) {
        this.firstRun = firstRun;
    }

    @Override
    public View createView(Context context) {
        actionBar.setTitle(LocaleController.getString(R.string.NeiroKeysTitle));
        if (!firstRun) {
            actionBar.setBackButtonImage(R.drawable.ic_ab_back);
            actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
                @Override
                public void onItemClick(int id) {
                    if (id == -1) {
                        finishFragment();
                    }
                }
            });
        }

        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(16), dp(20), dp(24));

        if (firstRun) {
            content.addView(NeiroLogo.create(context, 72), LayoutHelper.createLinear(72, 72, Gravity.CENTER_HORIZONTAL, 0, 8, 0, 16));
        }
        final TextView intro = text(context, LocaleController.getString(R.string.NeiroKeysIntro), 15);
        content.addView(intro, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 12));

        final TextView steps = text(context, LocaleController.getString(R.string.NeiroKeysSteps), 15);
        content.addView(steps, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 16));

        content.addView(button(context, LocaleController.getString(R.string.NeiroKeysOpenSite), false,
                v -> Browser.openUrl(getParentActivity(), "https://my.telegram.org/apps")),
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 0, 0, 20));

        idField = field(context, "api_id", InputType.TYPE_CLASS_NUMBER);
        if (NeiroApiKeys.hasOwn()) {
            idField.setText(String.valueOf(NeiroApiKeys.ownId()));
        }
        content.addView(idField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52, 0, 0, 0, 10));

        hashField = field(context, "api_hash", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        content.addView(hashField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 52, 0, 0, 0, 16));

        content.addView(button(context, LocaleController.getString(R.string.NeiroKeysSave), true, v -> save()),
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 0, 0, 12));

        if (!firstRun && NeiroApiKeys.hasOwn() && NeiroApiKeys.builtIn()) {
            content.addView(button(context, LocaleController.getString(R.string.NeiroKeysReset), false, v -> reset()),
                    LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 0, 0, 12));
        }

        final TextView privacy = text(context, LocaleController.getString(R.string.NeiroKeysPrivacy), 13);
        privacy.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        content.addView(privacy, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));

        final ScrollView scroll = new ScrollView(context);
        scroll.addView(content);
        final FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        root.addView(scroll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        fragmentView = root;
        return fragmentView;
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        // The first screen has nothing to go back to: leaving it would leave the app unusable.
        return !firstRun && super.onBackPressed(invoked);
    }

    private void save() {
        final int id = NeiroApiKeysPlan.parseId(idField.getText().toString());
        final String hash = NeiroApiKeysPlan.parseHash(hashField.getText().toString());
        if (!NeiroApiKeysPlan.validId(id) || hash == null) {
            BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(
                    !NeiroApiKeysPlan.validId(id) ? R.string.NeiroKeysBadId : R.string.NeiroKeysBadHash)).show();
            return;
        }
        NeiroApiKeys.saveOwn(id, hash);
        restart();
    }

    private void reset() {
        if (getParentActivity() == null) {
            return;
        }
        new AlertDialog.Builder(getParentActivity())
                .setMessage(LocaleController.getString(R.string.NeiroKeysResetInfo))
                .setPositiveButton(LocaleController.getString(R.string.NeiroKeysReset), (d, w) -> {
                    NeiroApiKeys.clearOwn();
                    restart();
                })
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .show();
    }

    /** The connection takes the keys when it starts, so the app starts again with them. */
    private void restart() {
        if (getParentActivity() != null) {
            AndroidUtilities.hideKeyboard(hashField);
            NeiroApiKeys.restart(getParentActivity());
        }
    }

    private static TextView text(Context context, String value, int sizeDp) {
        final TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeDp);
        view.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        view.setLineSpacing(dp(2), 1f);
        return view;
    }

    private static EditText field(Context context, String hint, int inputType) {
        final EditText field = new EditText(context);
        field.setHint(hint);
        field.setSingleLine(true);
        field.setInputType(inputType);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        field.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        field.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        field.setPadding(dp(14), 0, dp(14), 0);
        final GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(10));
        background.setStroke(dp(1), Theme.getColor(Theme.key_windowBackgroundWhiteInputField));
        field.setBackground(background);
        return field;
    }

    static TextView button(Context context, String label, boolean primary, View.OnClickListener onClick) {
        final TextView button = new TextView(context);
        button.setText(label);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        button.setTypeface(AndroidUtilities.bold());
        final GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(10));
        if (primary) {
            background.setColor(Theme.getColor(Theme.key_featuredStickers_addButton));
            button.setTextColor(Theme.getColor(Theme.key_featuredStickers_buttonText));
        } else {
            background.setStroke(dp(1), Theme.getColor(Theme.key_featuredStickers_addButton));
            button.setTextColor(Theme.getColor(Theme.key_featuredStickers_addButton));
        }
        button.setBackground(background);
        button.setOnClickListener(onClick);
        return button;
    }
}
