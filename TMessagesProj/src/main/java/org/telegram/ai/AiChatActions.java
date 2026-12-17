package org.telegram.ai;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The AI module inside a chat: a summary of the latest messages and a translation of one
 * message, through the provider and key the user set up. Text leaves the phone only for that
 * provider, and only after the user agreed to it once.
 */
public final class AiChatActions {

    private static final String PREFS = "ai_chat_actions";
    private static final String CONSENT = "consent";
    /** Messages a summary reads, newest back. */
    private static final int SUMMARY_MESSAGES = 80;
    /** Characters of transcript sent for a summary. */
    private static final int SUMMARY_CHARS = 12_000;

    private AiChatActions() {
    }

    /** True when the chat menus should offer the AI actions. */
    public static boolean available() {
        try {
            return AiSettings.hasApiKey(AiSettings.provider());
        } catch (Exception e) {
            return false;
        }
    }

    /** Summarizes the latest messages shown in a chat; {@code messages} is newest first. */
    public static void summarize(BaseFragment fragment, List<MessageObject> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        final String transcript = AiChatText.transcript(lines(fragment, messages), SUMMARY_CHARS);
        if (transcript.isEmpty()) {
            return;
        }
        final String system = "You summarize a Telegram chat for its reader. Answer in " + language()
                + ". Give 3 to 8 short bullet points: the topics, what was decided or agreed, and any "
                + "question or request addressed to the reader (marked \"Me\"). Keep names as written. "
                + "No preamble and no closing remark.";
        run(fragment, R.string.AiChatSummaryTitle, system, transcript);
    }

    /** Translates one message into the app's language. */
    public static void translate(BaseFragment fragment, MessageObject message) {
        if (message == null || message.messageOwner == null) {
            return;
        }
        final String text = message.messageOwner.message;
        if (TextUtils.isEmpty(text)) {
            return;
        }
        final String system = "Translate the user's message into " + language()
                + ". Keep its meaning, tone, line breaks, emoji and links. Output only the translation.";
        run(fragment, R.string.AiChatTranslateTitle, system, text);
    }

    private static List<AiChatText.Line> lines(BaseFragment fragment, List<MessageObject> messages) {
        final MessagesController controller = fragment.getMessagesController();
        final List<AiChatText.Line> lines = new ArrayList<>();
        final int count = Math.min(messages.size(), SUMMARY_MESSAGES);
        // The list is newest first: read it back so the transcript runs in time order.
        for (int i = count - 1; i >= 0; i--) {
            final MessageObject m = messages.get(i);
            if (m == null || m.messageOwner == null || TextUtils.isEmpty(m.messageOwner.message) || m.getId() == 0) {
                continue;
            }
            String author;
            if (m.isOut()) {
                author = "Me";
            } else {
                final long from = m.getFromChatId();
                if (from > 0) {
                    final TLRPC.User user = controller.getUser(from);
                    author = user != null ? UserObject.getUserName(user) : "User";
                } else {
                    final TLRPC.Chat chat = controller.getChat(-from);
                    author = chat != null ? chat.title : "Channel";
                }
            }
            lines.add(new AiChatText.Line(author, m.messageOwner.date, m.messageOwner.message));
        }
        return lines;
    }

    private static String language() {
        final Locale locale = LocaleController.getInstance().getCurrentLocale();
        return locale != null ? locale.getDisplayLanguage(Locale.ENGLISH) : "English";
    }

    /** Asks once before any message text goes to the provider, then runs and shows the answer. */
    private static void run(BaseFragment fragment, int titleRes, String system, String prompt) {
        if (fragment.getParentActivity() == null) {
            return;
        }
        final SharedPreferences prefs = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(CONSENT, false)) {
            final AiProvider provider = AiSettings.provider();
            new AlertDialog.Builder(fragment.getParentActivity())
                    .setTitle(LocaleController.getString(R.string.AiChatConsentTitle))
                    .setMessage(LocaleController.formatString(R.string.AiChatConsentText, provider.displayName))
                    .setPositiveButton(LocaleController.getString(R.string.AiChatConsentAgree), (d, w) -> {
                        prefs.edit().putBoolean(CONSENT, true).apply();
                        request(fragment, titleRes, system, prompt);
                    })
                    .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                    .show();
            return;
        }
        request(fragment, titleRes, system, prompt);
    }

    private static void request(BaseFragment fragment, int titleRes, String system, String prompt) {
        final AlertDialog progress = new AlertDialog(fragment.getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(true);
        progress.show();
        Utilities.globalQueue.postRunnable(() -> {
            String answer = null;
            String error = null;
            try {
                answer = AiClient.complete(AiSettings.provider(), system, prompt);
            } catch (AiClient.AiException e) {
                error = e.getMessage();
            } catch (Exception e) {
                FileLog.e("AI chat action", e);
                error = String.valueOf(e.getMessage());
            }
            final String result = answer;
            final String failure = error;
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    progress.dismiss();
                } catch (Exception ignore) {
                }
                if (fragment.getParentActivity() == null) {
                    return;
                }
                if (result == null || result.trim().isEmpty()) {
                    BulletinFactory.of(fragment).createErrorBulletin(LocaleController.formatString(
                            R.string.AiChatFailed, failure != null ? failure : "—")).show();
                    return;
                }
                final String text = result.trim();
                new AlertDialog.Builder(fragment.getParentActivity())
                        .setTitle(LocaleController.getString(titleRes))
                        .setMessage(text)
                        .setPositiveButton(LocaleController.getString(R.string.Close), null)
                        .setNeutralButton(LocaleController.getString(R.string.Copy), (d, w) -> {
                            AndroidUtilities.addToClipboard(text);
                            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.copy,
                                    LocaleController.getString(R.string.TextCopied)).show();
                        })
                        .show();
            });
        });
    }
}
