package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** A voice clip downloads as .m4a audio: only the extension changes, dots in the id survive. */
public class VoiceMessageAudioNameTest {

    @Test
    public void namesTheVoiceClipAsM4a() {
        assertEquals("alice_voice_42.m4a", VoiceMessageDownloadHook.toAudioName("alice_voice_42.mp4"));
    }

    @Test
    public void keepsADotInsideTheId() {
        assertEquals("alice_voice_1.2.m4a", VoiceMessageDownloadHook.toAudioName("alice_voice_1.2.mp4"));
    }

    @Test
    public void addsAnExtensionWhenThereIsNone() {
        assertEquals("alice_voice_42.m4a", VoiceMessageDownloadHook.toAudioName("alice_voice_42"));
    }

    @Test
    public void doesNotTreatALeadingDotAsAnExtension() {
        assertEquals(".hidden.m4a", VoiceMessageDownloadHook.toAudioName(".hidden"));
    }
}
