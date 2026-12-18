package com.instagram.clips.intf;

/**
 * Test stand-in for Instagram's viewer-source enum: the hook only knows it by class name, so a
 * fake with the same fully-qualified name exercises {@code viewerSourceName} on the JVM.
 */
public enum ClipsViewerSource {
    CLIPS_TAB,
    CLIPS_TAB_HOMECOMING,
    UNKNOWN,
    FEED,
    DIRECT
}
