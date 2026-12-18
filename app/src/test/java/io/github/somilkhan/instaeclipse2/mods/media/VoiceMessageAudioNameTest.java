package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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

    @Test
    public void recognisesAudioSourceFieldNames() {
        assertTrue(VoiceMessageDownloadHook.isAudioSrcName("audioSrc_"));
        assertTrue(VoiceMessageDownloadHook.isAudioSrcName("audio_src"));
        assertTrue(VoiceMessageDownloadHook.isAudioSrcName("audioUrl"));
        assertFalse(VoiceMessageDownloadHook.isAudioSrcName("imageSrc_"));
        assertFalse(VoiceMessageDownloadHook.isAudioSrcName("audioDurationMs"));
    }
}
