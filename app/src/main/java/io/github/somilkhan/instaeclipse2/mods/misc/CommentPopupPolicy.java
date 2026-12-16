package io.github.somilkhan.instaeclipse2.mods.misc;

import java.util.List;

/** Which comment popup to show. Media downloads are independent of the copy-comment switch;
 *  text actions stay behind it. Pure so it is unit-testable without Android. */
final class CommentPopupPolicy {

    private CommentPopupPolicy() {}

    /** Show for any comment media, or for text only while copy-comment is enabled. */
    static boolean shouldShow(boolean copyEnabled, String text, List<String> media) {
        return (media != null && !media.isEmpty()) || (copyEnabled && hasText(text));
    }

    /** Text handed to the popup; empty when copy-comment is off so only media actions remain. */
    static String popupText(boolean copyEnabled, String text) {
        return copyEnabled && hasText(text) ? text.trim() : "";
    }

    private static boolean hasText(String text) {
        return text != null && !text.trim().isEmpty();
    }
}
