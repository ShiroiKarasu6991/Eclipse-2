package io.github.somilkhan.instaeclipse2.mods.extras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import android.app.Notification;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Notification Groups decision logic: which notifications are regrouped, which group they join,
 * when a summary appears or goes, and how a group is counted. The hook installation itself needs
 * a device and is verified with hook-verify, not here.
 */
public class NotificationGroupsHookTest {

    @Test public void theFeatureStaysOffUntilTheSettingsTaskWiresIt() {
        assertFalse(NotificationGroupsHook.featureFlagValue());
        assertFalse(NotificationGroupsHook.groupByTypeFlagValue());
    }

    @Test public void groupsOnlyWhileOnAndOnlyOrdinaryNotifications() {
        assertEquals(NotificationGroupsHook.Action.PASS, NotificationGroupsHook.actionFor(false, 0));
        assertEquals(NotificationGroupsHook.Action.PASS,
                NotificationGroupsHook.actionFor(false, Notification.FLAG_GROUP_SUMMARY));
        assertEquals(NotificationGroupsHook.Action.GROUP, NotificationGroupsHook.actionFor(true, 0));
        assertEquals(NotificationGroupsHook.Action.GROUP,
                NotificationGroupsHook.actionFor(true, Notification.FLAG_AUTO_CANCEL));
        assertEquals("Instagram's own summary would stand alone", NotificationGroupsHook.Action.DROP,
                NotificationGroupsHook.actionFor(true, Notification.FLAG_GROUP_SUMMARY));
        assertEquals("an upload keeps its own notification", NotificationGroupsHook.Action.PASS,
                NotificationGroupsHook.actionFor(true, Notification.FLAG_ONGOING_EVENT));
        assertEquals(NotificationGroupsHook.Action.PASS,
                NotificationGroupsHook.actionFor(true, Notification.FLAG_FOREGROUND_SERVICE));
    }

    @Test public void oneGroupUnlessGroupingByType() {
        assertEquals(NotificationGroupsHook.ONE_GROUP, NotificationGroupsHook.groupFor("likes", false));
        assertEquals(NotificationGroupsHook.ONE_GROUP, NotificationGroupsHook.groupFor(null, false));
        assertEquals(NotificationGroupsHook.TYPE_GROUP + "likes",
                NotificationGroupsHook.groupFor("likes", true));
        assertEquals(NotificationGroupsHook.TYPE_GROUP + NotificationGroupsHook.NO_CHANNEL,
                NotificationGroupsHook.groupFor(null, true));
        assertEquals("a blank channel is the same as none",
                NotificationGroupsHook.TYPE_GROUP + NotificationGroupsHook.NO_CHANNEL,
                NotificationGroupsHook.groupFor("", true));
    }

    @Test public void summaryTextIsSingularOnlyForOne() {
        assertEquals("1 notification", NotificationGroupsHook.summaryText(1));
        assertEquals("2 notifications", NotificationGroupsHook.summaryText(2));
        assertEquals("0 notifications", NotificationGroupsHook.summaryText(0));
    }

    @Test public void aSummaryAppearsFromTwoAndFollowsTheCount() {
        assertEquals(NotificationGroupsHook.SummaryAction.NONE,
                NotificationGroupsHook.summaryAction(1, -1, false));
        assertEquals(NotificationGroupsHook.SummaryAction.POST,
                NotificationGroupsHook.summaryAction(2, -1, false));
        assertEquals(NotificationGroupsHook.SummaryAction.NONE,
                NotificationGroupsHook.summaryAction(3, 3, false));
        assertEquals(NotificationGroupsHook.SummaryAction.UPDATE,
                NotificationGroupsHook.summaryAction(3, 2, false));
        assertEquals("the last child keeps its summary", NotificationGroupsHook.SummaryAction.UPDATE,
                NotificationGroupsHook.summaryAction(1, 2, false));
    }

    @Test public void anEmptySummaryIsOnlyRemovedWhenNothingCanStillShow() {
        assertEquals("no summary, nothing to remove", NotificationGroupsHook.SummaryAction.NONE,
                NotificationGroupsHook.summaryAction(0, -1, false));
        assertEquals(NotificationGroupsHook.SummaryAction.CANCEL,
                NotificationGroupsHook.summaryAction(0, 2, false));
        assertEquals("cancelling it would cancel its children", NotificationGroupsHook.SummaryAction.NONE,
                NotificationGroupsHook.summaryAction(0, 2, true));
    }

    @Test public void countsOnlyItsOwnOrdinaryChildrenOnce() {
        NotificationGroupsHook.Name first = new NotificationGroupsHook.Name("first", 1);
        NotificationGroupsHook.Name pendingOnly = new NotificationGroupsHook.Name("pending", 4);
        List<NotificationGroupsHook.Shown> active = Arrays.asList(
                new NotificationGroupsHook.Shown(first, NotificationGroupsHook.ONE_GROUP, false),
                new NotificationGroupsHook.Shown(new NotificationGroupsHook.Name("summary", 2),
                        NotificationGroupsHook.ONE_GROUP, true),
                new NotificationGroupsHook.Shown(new NotificationGroupsHook.Name("elsewhere", 3),
                        "instagram_direct", false));
        Map<NotificationGroupsHook.Name, String> pending = new LinkedHashMap<>();
        pending.put(pendingOnly, NotificationGroupsHook.ONE_GROUP);
        pending.put(first, "a group it really left"); // already visible: not counted twice

        assertEquals(2, NotificationGroupsHook.countChildren(active, pending,
                NotificationGroupsHook.ONE_GROUP, null));
        assertEquals(0, NotificationGroupsHook.countChildren(active, pending, "empty_group", null));
    }

    @Test public void theChangedNotificationIsLeftOutOfTheSnapshot() {
        NotificationGroupsHook.Name changed = new NotificationGroupsHook.Name("changed", 1);
        List<NotificationGroupsHook.Shown> active = Arrays.asList(
                new NotificationGroupsHook.Shown(changed, NotificationGroupsHook.ONE_GROUP, false),
                new NotificationGroupsHook.Shown(new NotificationGroupsHook.Name("other", 2),
                        NotificationGroupsHook.ONE_GROUP, false));
        Map<NotificationGroupsHook.Name, String> pending = new LinkedHashMap<>();
        pending.put(changed, NotificationGroupsHook.ONE_GROUP);

        assertEquals("just cancelled: excluded from both", 1,
                NotificationGroupsHook.countChildren(active, pending, NotificationGroupsHook.ONE_GROUP, changed));
        assertEquals("just posted: excluded, then the caller adds it back", 2,
                NotificationGroupsHook.countChildren(active, pending, NotificationGroupsHook.ONE_GROUP, changed) + 1);
    }

    @Test public void nothingPendingOrShownCountsZero() {
        assertEquals(0, NotificationGroupsHook.countChildren(
                Collections.emptyList(), null, NotificationGroupsHook.ONE_GROUP, null));
        assertEquals(0, NotificationGroupsHook.countChildren(
                Collections.emptyList(), Collections.emptyMap(), NotificationGroupsHook.ONE_GROUP, null));
    }
}
