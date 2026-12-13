package com.vortis.os;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Parcelable;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class IslandNotificationListenerService extends NotificationListenerService {
    static final String ACTION_UPDATED = "com.vortis.os.ISLAND_STATUS_UPDATED";
    private static volatile IslandState latestState = IslandState.empty();
    private static volatile MediaController activeMediaController;
    private MediaSession.Token activeToken;
    private final MediaController.Callback mediaCallback =
            new MediaController.Callback() {
                @Override
                public void onPlaybackStateChanged(PlaybackState state) {
                    publishState();
                }

                @Override
                public void onMetadataChanged(MediaMetadata metadata) {
                    publishState();
                }
            };

    static IslandState getState() {
        return latestState;
    }

    static boolean isAccessEnabled(Context context) {
        String enabledListeners = Settings.Secure.getString(
                context.getContentResolver(), "enabled_notification_listeners");
        String component = new ComponentName(context,
                IslandNotificationListenerService.class).flattenToString();
        return enabledListeners != null && enabledListeners.contains(component);
    }

    static void togglePlayback() {
        MediaController controller = activeMediaController;
        if (controller == null) return;
        PlaybackState playback = controller.getPlaybackState();
        if (playback != null
                && playback.getState() == PlaybackState.STATE_PLAYING) {
            controller.getTransportControls().pause();
        } else {
            controller.getTransportControls().play();
        }
    }

    static void previousTrack() {
        MediaController controller = activeMediaController;
        if (controller != null) controller.getTransportControls().skipToPrevious();
    }

    static void nextTrack() {
        MediaController controller = activeMediaController;
        if (controller != null) controller.getTransportControls().skipToNext();
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        publishState();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification notification) {
        publishState();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification notification) {
        publishState();
    }

    @Override
    public void onListenerDisconnected() {
        releaseMediaController();
        latestState = IslandState.empty();
        sendUpdate();
        super.onListenerDisconnected();
    }

    @Override
    public void onDestroy() {
        releaseMediaController();
        latestState = IslandState.empty();
        sendUpdate();
        super.onDestroy();
    }

    private void publishState() {
        StatusBarNotification[] active = getActiveNotifications();
        String mediaTitle = null;
        String mediaSubtitle = null;
        String timerLabel = null;
        String timerText = null;
        boolean playing = false;
        boolean mediaControllable = false;
        MediaSession.Token mediaToken = null;
        List<String> visibleNotifications = new ArrayList<>();

        if (active != null) {
            for (StatusBarNotification item : active) {
                Notification notification = item.getNotification();
                if (notification == null || notification.extras == null) continue;
                CharSequence title = notification.extras.getCharSequence(
                        Notification.EXTRA_TITLE);
                CharSequence text = notification.extras.getCharSequence(
                        Notification.EXTRA_TEXT);
                CharSequence bigText = notification.extras.getCharSequence(
                        Notification.EXTRA_BIG_TEXT);
                String titleValue = clean(title);
                String textValue = clean(bigText != null ? bigText : text);
                String packageName = item.getPackageName();
                boolean media = Notification.CATEGORY_TRANSPORT.equals(
                        notification.category) || notification.extras.containsKey(
                        Notification.EXTRA_MEDIA_SESSION);
                String detectedTimerLabel = getLiveAlertLabel(notification,
                        titleValue, textValue);
                boolean timer = detectedTimerLabel != null;

                if (media && mediaTitle == null) {
                    mediaTitle = titleValue;
                    mediaSubtitle = textValue;
                    Parcelable token = notification.extras.getParcelable(
                            Notification.EXTRA_MEDIA_SESSION);
                    if (token instanceof MediaSession.Token) {
                        mediaToken = (MediaSession.Token) token;
                    }
                }
                if (timer && timerText == null) {
                    timerLabel = detectedTimerLabel;
                    timerText = join(titleValue, textValue);
                } else if (!media && !timer && !titleValue.isEmpty()
                        && (notification.flags & Notification.FLAG_GROUP_SUMMARY) == 0
                        && visibleNotifications.size() < 3) {
                    visibleNotifications.add(join(titleValue, textValue));
                }
            }
        }

        updateMediaController(mediaToken);
        MediaController controller = activeMediaController;
        if (controller != null) {
            mediaControllable = true;
            MediaMetadata metadata = controller.getMetadata();
            if (metadata != null) {
                String metadataTitle = clean(metadata.getText(MediaMetadata.METADATA_KEY_TITLE));
                String metadataArtist = clean(metadata.getText(MediaMetadata.METADATA_KEY_ARTIST));
                if (!metadataTitle.isEmpty()) mediaTitle = metadataTitle;
                if (!metadataArtist.isEmpty()) mediaSubtitle = metadataArtist;
            }
            PlaybackState state = controller.getPlaybackState();
            playing = state != null && state.getState() == PlaybackState.STATE_PLAYING;
        }

        latestState = new IslandState(mediaTitle, mediaSubtitle, timerLabel,
                timerText, playing, mediaControllable, visibleNotifications);
        sendUpdate();
    }

    private void updateMediaController(MediaSession.Token token) {
        if (token == null) {
            releaseMediaController();
            return;
        }
        if (token.equals(activeToken) && activeMediaController != null) return;
        releaseMediaController();
        activeToken = token;
        activeMediaController = new MediaController(this, token);
        activeMediaController.registerCallback(mediaCallback);
    }

    private void releaseMediaController() {
        MediaController controller = activeMediaController;
        if (controller != null) controller.unregisterCallback(mediaCallback);
        activeMediaController = null;
        activeToken = null;
    }

    private void sendUpdate() {
        sendBroadcast(new Intent(ACTION_UPDATED).setPackage(getPackageName()));
    }

    private String getLiveAlertLabel(Notification notification, String title,
                                     String text) {
        String lowerTitle = title.toLowerCase(Locale.ROOT);
        String lowerText = text.toLowerCase(Locale.ROOT);
        boolean mentionsTimer = lowerTitle.contains("timer")
                || lowerText.contains("timer");
        if (mentionsTimer) return "TIMER";
        if (Notification.CATEGORY_ALARM.equals(notification.category)) return "ALARM";
        return null;
    }

    private static String clean(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }

    private static String join(String first, String second) {
        if (first.isEmpty()) return second;
        if (second.isEmpty()) return first;
        return first + " · " + second;
    }

    static final class IslandState {
        final String mediaTitle;
        final String mediaSubtitle;
        final String timerLabel;
        final String timerText;
        final boolean playing;
        final boolean mediaControllable;
        final List<String> notifications;

        IslandState(String mediaTitle, String mediaSubtitle, String timerLabel,
                    String timerText, boolean playing, boolean mediaControllable,
                    List<String> notifications) {
            this.mediaTitle = mediaTitle == null || mediaTitle.isEmpty()
                    ? null : mediaTitle;
            this.mediaSubtitle = mediaSubtitle == null || mediaSubtitle.isEmpty()
                    ? null : mediaSubtitle;
            this.timerLabel = timerLabel == null || timerLabel.isEmpty()
                    ? "TIMER" : timerLabel;
            this.timerText = timerText == null || timerText.isEmpty()
                    ? null : timerText;
            this.playing = playing;
            this.mediaControllable = mediaControllable;
            this.notifications = new ArrayList<>(notifications);
        }

        static IslandState empty() {
            return new IslandState(null, null, null, null,
                    false, false, new ArrayList<>());
        }
    }
}
