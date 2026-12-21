/*
 * Ghost mode, after AyuGram for Android's request hook (Copyright @Radolyn, 2023).
 * Ported to Telegram 13.4.6 for NeiroTg, with replies of the right type.
 */
package com.radolyn.ayugram.utils;

import com.radolyn.ayugram.AyuConfig;

import org.telegram.messenger.FileLog;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.RequestDelegateTimestamp;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;

/**
 * Filters outgoing requests for ghost mode, at the one place every request goes
 * through. What it holds back is answered locally with a reply of the type the
 * caller expects, so the rest of the app carries on as if the server agreed.
 */
public final class AyuGhost {

    private AyuGhost() {
    }

    /** @return true when the request must not be sent. */
    public static boolean intercept(int account, TLObject object, RequestDelegate onComplete, RequestDelegateTimestamp onCompleteTimestamp) {
        AyuConfig.load();

        // Sending is never held back, but in ghost mode it is followed up, as AyuGram does.
        final TLRPC.InputPeer sentTo = sentPeer(object);
        if (sentTo != null) {
            onSend(account, sentTo, scheduleDate(object) != 0);
        }

        // Typing and upload progress: dropped; nobody waits on a reply.
        if (!AyuConfig.sendUploadProgress
                && (object instanceof TLRPC.TL_messages_setTyping || object instanceof TLRPC.TL_messages_setEncryptedTyping)) {
            // Optionally kept in groups and channels, where many people type at once.
            final boolean group = object instanceof TLRPC.TL_messages_setTyping
                    && !(((TLRPC.TL_messages_setTyping) object).peer instanceof TLRPC.TL_inputPeerUser);
            if (!(AyuConfig.typingInGroups && group)) {
                return true;
            }
        }

        // Online status: still sent, but always as offline, so the session stays alive.
        if (object instanceof TL_account.updateStatus) {
            final TL_account.updateStatus status = (TL_account.updateStatus) object;
            if (!AyuConfig.sendOnlinePackets) {
                status.offline = true;
            }
            AyuPresenceLog.onStatusSent(account, status.offline);
            return false;
        }

        // Stories: their own switch, so stories can be watched unseen while messages are read.
        if (!AyuConfig.sendStoryViews) {
            if (object instanceof TL_stories.TL_stories_incrementStoryViews) {
                reply(new TLRPC.TL_boolTrue(), onComplete, onCompleteTimestamp);
                return true;
            }
            // Marking stories seen returns a vector of ids nobody reads back: hold it back silently.
            if (object instanceof TL_stories.TL_stories_readStories) {
                return true;
            }
        }

        if (AyuConfig.sendReadPackets) {
            return false;
        }
        // A read the app sends on purpose, after the account replied in that chat.
        if (consumeReadPermit(object)) {
            return false;
        }

        // Read receipts. readHistory and readMessageContents return affected
        // messages; pts -1 is Telegram's own "no pts", which processNewDifferenceParams skips.
        if (object instanceof TLRPC.TL_messages_readHistory || object instanceof TLRPC.TL_messages_readMessageContents) {
            final TLRPC.TL_messages_affectedMessages fake = new TLRPC.TL_messages_affectedMessages();
            fake.pts = -1;
            fake.pts_count = 0;
            reply(fake, onComplete, onCompleteTimestamp);
            return true;
        }
        // These return Bool.
        if (object instanceof TLRPC.TL_channels_readHistory || object instanceof TLRPC.TL_channels_readMessageContents
                || object instanceof TLRPC.TL_messages_readDiscussion || object instanceof TLRPC.TL_messages_readEncryptedHistory) {
            reply(new TLRPC.TL_boolTrue(), onComplete, onCompleteTimestamp);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------ after sending

    /** Read requests the app built itself, let through once each. */
    private static final java.util.Set<TLObject> readPermits =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private static final android.util.SparseArray<Runnable> pendingOffline = new android.util.SparseArray<>();

    private static boolean consumeReadPermit(TLObject object) {
        synchronized (readPermits) {
            return readPermits.remove(object);
        }
    }

    /** The chat a message, album, media or forward is being sent to; null for anything else. */
    private static TLRPC.InputPeer sentPeer(TLObject object) {
        if (object instanceof TLRPC.TL_messages_sendMessage) {
            return ((TLRPC.TL_messages_sendMessage) object).peer;
        } else if (object instanceof TLRPC.TL_messages_sendMedia) {
            return ((TLRPC.TL_messages_sendMedia) object).peer;
        } else if (object instanceof TLRPC.TL_messages_sendMultiMedia) {
            return ((TLRPC.TL_messages_sendMultiMedia) object).peer;
        } else if (object instanceof TLRPC.TL_messages_forwardMessages) {
            return ((TLRPC.TL_messages_forwardMessages) object).to_peer;
        }
        return null;
    }

    private static int scheduleDate(TLObject object) {
        if (object instanceof TLRPC.TL_messages_sendMessage) {
            return ((TLRPC.TL_messages_sendMessage) object).schedule_date;
        } else if (object instanceof TLRPC.TL_messages_sendMedia) {
            return ((TLRPC.TL_messages_sendMedia) object).schedule_date;
        } else if (object instanceof TLRPC.TL_messages_sendMultiMedia) {
            return ((TLRPC.TL_messages_sendMultiMedia) object).schedule_date;
        } else if (object instanceof TLRPC.TL_messages_forwardMessages) {
            return ((TLRPC.TL_messages_forwardMessages) object).schedule_date;
        }
        return 0;
    }

    /**
     * In ghost mode, after a send: the server shows a sender online, so an offline status
     * follows; and the chat is marked read, since answering an "unread" message would give
     * ghost mode away anyway.
     */
    private static void onSend(int account, TLRPC.InputPeer peer, boolean scheduled) {
        if (!AyuConfig.sendOnlinePackets) {
            if (!scheduled) {
                AyuPresenceLog.onVisibleSend(account);
            }
            if (AyuConfig.sendOfflineAfterOnline) {
                scheduleOffline(account);
            }
        }
        if (!AyuConfig.sendReadPackets && AyuConfig.readAfterReply) {
            final long dialogId = org.telegram.messenger.DialogObject.getPeerDialogId(peer);
            if (dialogId != 0 && !(peer instanceof TLRPC.TL_inputPeerSelf)) {
                org.telegram.messenger.Utilities.stageQueue.postRunnable(() ->
                        org.telegram.messenger.MessagesStorage.getInstance(account).getDialogMaxMessageId(dialogId,
                                maxId -> sendRead(account, peer, maxId)), 1500);
            }
        }
    }

    /** One offline status shortly after a burst of sends, not one per message. */
    private static void scheduleOffline(int account) {
        org.telegram.messenger.Utilities.stageQueue.postRunnable(() -> {
            final Runnable previous = pendingOffline.get(account);
            if (previous != null) {
                org.telegram.messenger.Utilities.stageQueue.cancelRunnable(previous);
            }
            final Runnable offline = () -> {
                pendingOffline.remove(account);
                final TL_account.updateStatus status = new TL_account.updateStatus();
                status.offline = true;
                org.telegram.tgnet.ConnectionsManager.getInstance(account).sendRequest(status, (response, error) -> { });
            };
            pendingOffline.put(account, offline);
            org.telegram.messenger.Utilities.stageQueue.postRunnable(offline, 1500);
        });
    }

    private static void sendRead(int account, TLRPC.InputPeer peer, int maxId) {
        if (maxId <= 0) {
            return;
        }
        try {
            final TLObject request;
            if (peer instanceof TLRPC.TL_inputPeerChannel) {
                final TLRPC.TL_channels_readHistory read = new TLRPC.TL_channels_readHistory();
                read.channel = org.telegram.messenger.MessagesController.getInputChannel(peer);
                read.max_id = maxId;
                request = read;
            } else {
                final TLRPC.TL_messages_readHistory read = new TLRPC.TL_messages_readHistory();
                read.peer = peer;
                read.max_id = maxId;
                request = read;
            }
            synchronized (readPermits) {
                readPermits.add(request);
            }
            org.telegram.tgnet.ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> {
                if (error != null) {
                    FileLog.e("AyuGram: read after reply: " + error.text);
                } else if (response instanceof TLRPC.TL_messages_affectedMessages) {
                    final TLRPC.TL_messages_affectedMessages res = (TLRPC.TL_messages_affectedMessages) response;
                    org.telegram.messenger.MessagesController.getInstance(account)
                            .processNewDifferenceParams(-1, res.pts, -1, res.pts_count);
                }
            });
        } catch (Exception e) {
            FileLog.e("AyuGram: read after reply", e);
        }
    }

    /**
     * The date a message goes out at. In ghost mode with "send as scheduled" on, a message that
     * would go out now is scheduled a few seconds ahead instead: a scheduled message the server
     * delivers does not show its sender online. Secret chats, bots and Saved Messages are left
     * alone (they cannot be scheduled, or need not be).
     */
    public static int scheduleDate(int account, long dialogId, int scheduleDate) {
        AyuConfig.load();
        if (scheduleDate != 0 || !AyuConfig.useScheduledMessages || AyuConfig.sendOnlinePackets
                || dialogId == 0 || org.telegram.messenger.DialogObject.isEncryptedDialog(dialogId)
                || AyuConfig.isGhostInstant(dialogId)) {
            return scheduleDate;
        }
        if (dialogId == org.telegram.messenger.UserConfig.getInstance(account).getClientUserId()) {
            return scheduleDate;
        }
        if (dialogId > 0) {
            final TLRPC.User user = org.telegram.messenger.MessagesController.getInstance(account).getUser(dialogId);
            if (user != null && user.bot) {
                return scheduleDate;
            }
        }
        // The server sends a message scheduled less than 10 seconds ahead at once, as a normal one.
        return org.telegram.tgnet.ConnectionsManager.getInstance(account).getCurrentTime()
                + AyuGhostPlan.clampDelay(AyuConfig.scheduleDelaySec);
    }

    /**
     * True when the other side must not be told about a screenshot. Telegram
     * sends that notice for a secret chat and for one-time media in a private
     * chat; ghost mode, which already holds back read receipts, holds this back
     * too. {@link org.telegram.messenger.MediaController} asks before sending.
     */
    public static boolean suppressScreenshotNotice() {
        AyuConfig.load();
        return !AyuConfig.sendReadPackets;
    }

    private static void reply(TLObject response, RequestDelegate onComplete, RequestDelegateTimestamp onCompleteTimestamp) {
        try {
            if (onComplete != null) {
                onComplete.run(response, null);
            }
            if (onCompleteTimestamp != null) {
                onCompleteTimestamp.run(response, null, 0);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}
