package io.github.somilkhan.instaeclipse2.mods.extras;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import io.github.somilkhan.instaeclipse2.compat.AndroidAppHelper;
import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedHelpers;
import io.github.somilkhan.instaeclipse2.utils.core.JitGuard;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Groups Instagram's notifications, so they do not fill the shade one by one.
 *
 * <p>Every notification Instagram posts through {@code NotificationManager.notify} is posted in
 * one group instead, and a quiet summary showing the count is posted once the group holds two.
 * Instagram's own group summaries are left out while this is on, since every child has moved to
 * this group. The manager's cancel calls are hooked the same way, so the summary is counted again
 * each time a notification comes or goes. Ongoing notifications (an upload's progress) stay as
 * Instagram built them, and tapping a notification still opens what it did, since only its group
 * changes.
 *
 * <p>Android accepts a notify before it shows it, so a small ledger remembers posts that are not
 * in the manager's snapshot yet; a summary is never cancelled while a child may still be visible,
 * because cancelling a summary also cancels its children.
 *
 * <p>With the switch off, a notification is posted exactly as Instagram built it. Any summary left
 * from when it was on is removed only once its group is empty, on a later post or cancel.
 *
 * <p>Enabled at runtime (hot toggle): the hooks are always installed and the callbacks read
 * {@link #enabled()}. This class is self-contained; the settings wiring is a separate task
 * (see {@link #featureFlagValue()}).
 */
public final class NotificationGroupsHook {

    private static final String TAG = "(Eclipse2 | NotificationGroups): ";
    private static final String FEATURE = "notificationGroups";
    private static final AtomicBoolean RUNTIME_LOGGED = new AtomicBoolean();

    /** The group every notification joins when grouping by type is off. */
    static final String ONE_GROUP = "eclipse2_notifications";

    /** The start of each channel's group key when grouping by type. */
    static final String TYPE_GROUP = "eclipse2_notifications_";

    /** The group of a notification with no channel when grouping by type. */
    static final String NO_CHANNEL = "other";

    /** The tag of the summaries posted here, so they never meet Instagram's own ids. */
    static final String SUMMARY_TAG = "eclipse2_notification_group";

    /** The extra that names the accepted post a snapshot entry came from. */
    static final String POST_GENERATION = "eclipse2_notification_generation";

    /** A group gets its summary once it holds this many notifications. */
    static final int SUMMARY_FROM = 2;

    /** Maximum accepted posts not returned by the manager's snapshot yet. */
    static final int MAX_PENDING_POSTS = 64;

    // --- Settings wiring point -------------------------------------------------
    /** Current value of the Notification Groups setting. */
    static boolean featureFlagValue() {
        return FeatureFlags.notificationGroups;
    }

    /** Second switch: a group per notification channel instead of one group. */
    static boolean groupByTypeFlagValue() {
        return FeatureFlags.notificationGroupsByType;
    }

    /** Whether the user turned notification grouping on. */
    static boolean enabled() {
        return featureFlagValue();
    }

    // --- Pure decision logic (unit-tested) -------------------------------------

    /** What to do with a notification Instagram is posting. */
    enum Action { PASS, DROP, GROUP }

    /**
     * Group ordinary notifications while on; leave ongoing ones (uploads, calls) as built; leave
     * Instagram's own summaries out, since their children moved to this group.
     */
    static Action actionFor(boolean enabled, int flags) {
        if (!enabled) return Action.PASS;
        if (isSummary(flags)) return Action.DROP;
        if (isOngoing(flags)) return Action.PASS;
        return Action.GROUP;
    }

    static boolean isSummary(int flags) {
        return (flags & Notification.FLAG_GROUP_SUMMARY) != 0;
    }

    static boolean isOngoing(int flags) {
        return (flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0;
    }

    /** The group a notification joins: the one group, or the one for its channel. */
    static String groupFor(String channel, boolean byType) {
        if (!byType) return ONE_GROUP;
        return TYPE_GROUP + (channel == null || channel.isEmpty() ? NO_CHANNEL : channel);
    }

    /** The summary's text for [count] children. */
    static String summaryText(int count) {
        return count + (count == 1 ? " notification" : " notifications");
    }

    /** What to do with a group's summary. */
    enum SummaryAction { NONE, POST, UPDATE, CANCEL }

    /**
     * What to do with a group's summary: [count] children, [summaryNumber] the count it shows
     * (or -1 when no summary is up), [occupied] whether any child of the group may still be
     * visible even if the manager has not taken it down yet. A summary is never cancelled on an
     * empty count alone while [occupied], since cancelling it also cancels its children.
     */
    static SummaryAction summaryAction(int count, int summaryNumber, boolean occupied) {
        if (count == 0) {
            if (summaryNumber < 0 || occupied) return SummaryAction.NONE;
            return SummaryAction.CANCEL;
        }
        if (summaryNumber < 0) return count >= SUMMARY_FROM ? SummaryAction.POST : SummaryAction.NONE;
        return summaryNumber == count ? SummaryAction.NONE : SummaryAction.UPDATE;
    }

    /** A notification identity: its tag (null when untagged) and id. */
    static final class Name {
        final String tag;
        final int id;

        Name(String tag, int id) {
            this.tag = tag;
            this.id = id;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Name)) return false;
            Name name = (Name) other;
            return id == name.id && Objects.equals(tag, name.tag);
        }

        @Override public int hashCode() {
            return 31 * Objects.hashCode(tag) + id;
        }
    }

    /** One notification the manager shows, reduced to what counting needs. */
    static final class Shown {
        final Name name;
        final String group;
        final boolean summary;

        Shown(Name name, String group, boolean summary) {
            this.name = name;
            this.group = group;
            this.summary = summary;
        }
    }

    /**
     * How many children [group] holds: its non-summary notifications in the manager's snapshot
     * plus accepted posts it has not shown yet ([pendingGroups]), each identity once.
     * [exclude] is the notification just posted or cancelled, whose snapshot entry may be stale;
     * a just-posted one is added back by the caller.
     */
    static int countChildren(List<Shown> active, Map<Name, String> pendingGroups, String group, Name exclude) {
        Set<Name> seen = new HashSet<>();
        int count = 0;
        for (Shown shown : active) {
            if (shown.summary || !group.equals(shown.group)) continue;
            if (shown.name.equals(exclude)) continue;
            seen.add(shown.name);
            count++;
        }
        if (pendingGroups != null) {
            for (Map.Entry<Name, String> entry : pendingGroups.entrySet()) {
                if (!group.equals(entry.getValue()) || seen.contains(entry.getKey())) continue;
                if (entry.getKey().equals(exclude)) continue;
                count++;
            }
        }
        return count;
    }

    // --- Hook state ------------------------------------------------------------

    private static final Object LOCK = new Object();

    /** Accepted posts not in the manager's snapshot yet, by identity. */
    private static final Map<Name, Pending> pending = new LinkedHashMap<>();

    private static final String PROCESS = UUID.randomUUID().toString();
    private static final AtomicLong NEXT_GENERATION = new AtomicLong();

    /** Overflow or an unmarked owned post leaves summaries in place for the rest of this process. */
    private static boolean uncertain;

    private static boolean failureLogged;
    private static boolean summaryLogged;

    /** True while this hook itself calls the manager, so its own calls are not handled again. */
    private static final ThreadLocal<Boolean> IN_HOOK = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /** The post being handled on this thread, from the before callback to the after one. */
    private static final ThreadLocal<Post> CURRENT_POST = new ThreadLocal<>();

    private static final class Pending {
        final String group;
        final String generation;

        Pending(String group, String generation) {
            this.group = group;
            this.generation = generation;
        }
    }

    private static final class Post {
        final Name name;
        final String group;
        final Notification posted;
        final String generation;

        Post(Name name, String group, Notification posted, String generation) {
            this.name = name;
            this.group = group;
            this.posted = posted;
            this.generation = generation;
        }
    }

    // --- Hook installation -----------------------------------------------------

    public void install() {
        try {
            // notify(int, Notification) and cancel(int) delegate to these full methods on every
            // Android version this module supports, so only the full ones are hooked: hooking
            // both would handle the same call twice.
            XposedHelpers.findAndHookMethod(NotificationManager.class, "notify",
                    String.class, int.class, Notification.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            JitGuard.tick(param.method);
                            beforeNotify(param);
                        }

                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            afterNotify(param);
                        }
                    });
            XposedHelpers.findAndHookMethod(NotificationManager.class, "cancel",
                    String.class, int.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            JitGuard.tick(param.method);
                        }

                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            afterCancel(param);
                        }
                    });
            XposedHelpers.findAndHookMethod(NotificationManager.class, "cancelAll", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    JitGuard.tick(param.method);
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (IN_HOOK.get() || param.hasThrowable()) return;
                    synchronized (LOCK) {
                        pending.clear();
                    }
                }
            });
            FeatureStatusTracker.setHooked(FEATURE);
            ModuleLog.line(TAG + "✅ hooked NotificationManager");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ " + t);
            FeatureStatusTracker.setBroken(FEATURE, String.valueOf(t));
        }
    }

    private static void beforeNotify(XC_MethodHook.MethodHookParam param) {
        if (IN_HOOK.get()) return;
        try {
            Object[] args = param.args;
            Notification notification = (Notification) args[args.length - 1];
            if (notification == null) return;
            Action action = actionFor(enabled(), notification.flags);
            if (action == Action.DROP) {
                // Every child is in this hook's group now; Instagram's summary would stand alone.
                param.setResult(null);
                return;
            }
            if (action != Action.GROUP) return;
            Context context = AndroidAppHelper.currentApplication();
            if (context == null) return;
            String group = groupFor(notification.getChannelId(), groupByTypeFlagValue());
            String generation = PROCESS + ":" + NEXT_GENERATION.incrementAndGet();
            Notification posted = regroup(context, notification, group, generation);
            if (posted == null) return; // fail open: Instagram's notification is posted as built
            args[args.length - 1] = posted;
            CURRENT_POST.set(new Post(new Name((String) args[0], (Integer) args[1]), group, posted, generation));
        } catch (Throwable t) {
            CURRENT_POST.remove();
            warnOnce("regroup failed", t);
        }
    }

    private static void afterNotify(XC_MethodHook.MethodHookParam param) {
        if (IN_HOOK.get()) return;
        Post post = CURRENT_POST.get();
        CURRENT_POST.remove();
        if (param.hasThrowable()) return;
        NotificationManager manager = param.thisObject instanceof NotificationManager
                ? (NotificationManager) param.thisObject : null;
        if (manager == null) return;
        Name changed = post != null ? post.name : new Name((String) param.args[0], (Integer) param.args[1]);
        try {
            synchronized (LOCK) {
                // Any notify for this identity supersedes an older accepted post, even one that
                // was posted outside the group (an ongoing notification replacing a grouped one).
                pending.remove(changed);
                if (post != null) {
                    if (pending.size() >= MAX_PENDING_POSTS) {
                        uncertain = true;
                    } else {
                        pending.put(post.name, new Pending(post.group, post.generation));
                    }
                }
                recount(manager, changed, post == null ? null : post.group, post == null ? null : post.posted);
            }
        } catch (Throwable t) {
            warnOnce("summary update failed", t);
        }
    }

    private static void afterCancel(XC_MethodHook.MethodHookParam param) {
        if (IN_HOOK.get() || param.hasThrowable()) return;
        NotificationManager manager = param.thisObject instanceof NotificationManager
                ? (NotificationManager) param.thisObject : null;
        if (manager == null) return;
        Name cancelled = new Name((String) param.args[0], (Integer) param.args[1]);
        try {
            synchronized (LOCK) {
                pending.remove(cancelled);
                recount(manager, cancelled, null, null);
            }
        } catch (Throwable t) {
            warnOnce("summary recount failed", t);
        }
    }

    /**
     * Counts every group with a summary up (and [changedGroup]) from the manager's snapshot plus
     * accepted posts not shown yet, then posts, updates or removes each summary. Never throws
     * past its caller.
     */
    private static void recount(NotificationManager manager, Name changed, String changedGroup, Notification sample) {
        StatusBarNotification[] active;
        try {
            active = manager.getActiveNotifications();
        } catch (Throwable t) {
            return; // no snapshot: leave summaries alone rather than guess
        }
        if (active == null) active = new StatusBarNotification[0];
        List<Shown> shown = new ArrayList<>(active.length);
        Map<String, Notification> summaries = new HashMap<>();
        Set<String> occupied = new HashSet<>();
        for (StatusBarNotification each : active) {
            Notification notification = each.getNotification();
            if (notification == null) continue;
            Name name = new Name(each.getTag(), each.getId());
            String generation = notification.extras == null
                    ? null : notification.extras.getString(POST_GENERATION);
            Pending accepted = pending.get(name);
            if (accepted != null && accepted.generation.equals(generation)
                    && accepted.group.equals(notification.getGroup())) {
                pending.remove(name);
            }
            boolean summary = isSummary(notification.flags);
            shown.add(new Shown(name, notification.getGroup(), summary));
            if (summary && SUMMARY_TAG.equals(each.getTag()) && notification.getGroup() != null) {
                summaries.put(notification.getGroup(), notification);
            } else if (!summary && notification.getGroup() != null) {
                occupied.add(notification.getGroup());
            }
        }
        Map<Name, String> pendingGroups = new HashMap<>();
        for (Map.Entry<Name, Pending> entry : pending.entrySet()) {
            pendingGroups.put(entry.getKey(), entry.getValue().group);
        }
        Set<String> groups = new HashSet<>(summaries.keySet());
        if (changedGroup != null) groups.add(changedGroup);
        for (String group : groups) {
            int count = countChildren(shown, pendingGroups, group, changed);
            if (group.equals(changedGroup)) count++; // the post just accepted
            final int total = count;
            Notification summary = summaries.get(group);
            int number = summary == null ? -1 : summary.number;
            SummaryAction action = summaryAction(total, number, occupied.contains(group) || uncertain);
            if (action == SummaryAction.CANCEL) {
                guarded(() -> manager.cancel(SUMMARY_TAG, group.hashCode()));
            } else if (action == SummaryAction.UPDATE && summary != null) {
                guarded(() -> update(manager, summary, group, total));
            } else if (action == SummaryAction.POST && sample != null) {
                guarded(() -> summarize(manager, group, sample, total));
            }
        }
    }

    /** A copy of [notification] in [group], made through the platform's own builder so nothing else changes. */
    private static Notification regroup(Context context, Notification notification, String group, String generation) {
        Notification owned = notification.clone();
        owned.extras = notification.extras == null ? new Bundle() : new Bundle(notification.extras);
        owned.extras.putString(POST_GENERATION, generation);
        return Notification.Builder.recoverBuilder(context, owned).setGroup(group).build();
    }

    /** Posts or updates [group]'s summary from the newest child's channel and icon. */
    private static void summarize(NotificationManager manager, String group, Notification sample, int count) {
        Context context = AndroidAppHelper.currentApplication();
        String channel = sample.getChannelId();
        if (context == null || channel == null) return;
        Icon icon = sample.getSmallIcon();
        Notification.Builder builder = new Notification.Builder(context, channel)
                .setContentTitle(context.getApplicationInfo().loadLabel(context.getPackageManager()))
                .setContentText(summaryText(count))
                .setNumber(count)
                .setGroup(group)
                .setGroupSummary(true)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setGroupAlertBehavior(Notification.GROUP_ALERT_CHILDREN);
        if (icon != null) builder.setSmallIcon(icon);
        else builder.setSmallIcon(context.getApplicationInfo().icon);
        manager.notify(SUMMARY_TAG, group.hashCode(), builder.build());
        if (RUNTIME_LOGGED.compareAndSet(false, true)) {
            FeatureStatusTracker.setRuntimeObserved(FEATURE);
            ModuleLog.line(TAG + "✅ grouping Instagram's notifications");
            FeatureStatusTracker.setHooked("notificationGroups");
        }
    }

    /** Updates [summary]'s count in place, keeping its channel, icon and tap target. */
    private static void update(NotificationManager manager, Notification summary, String group, int count) {
        Context context = AndroidAppHelper.currentApplication();
        if (context == null) return;
        Notification updated = Notification.Builder.recoverBuilder(context, summary)
                .setGroup(group)
                .setContentText(summaryText(count))
                .setNumber(count)
                .setOnlyAlertOnce(true)
                .build();
        manager.notify(SUMMARY_TAG, group.hashCode(), updated);
        if (!summaryLogged) {
            summaryLogged = true;
            ModuleLog.line(TAG + "counted a group again after a change");
        }
    }

    /** Calls the manager without this hook handling the call it makes. */
    private static void guarded(Runnable call) {
        boolean was = IN_HOOK.get();
        IN_HOOK.set(Boolean.TRUE);
        try {
            call.run();
        } finally {
            IN_HOOK.set(was);
        }
    }

    private static void warnOnce(String what, Throwable t) {
        if (failureLogged) return;
        failureLogged = true;
        ModuleLog.line(TAG + "⚠️ " + what + ": " + t);
    }
}
