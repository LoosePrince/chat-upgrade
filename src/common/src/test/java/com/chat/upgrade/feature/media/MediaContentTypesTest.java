package com.chat.upgrade.feature.media;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.chat.upgrade.feature.media.model.InlineResourceType;

class MediaContentTypesTest {
    @Test
    void detectsImageFormatsByMagicBytes() {
        assertEquals("image/png", MediaContentTypes.detect(
                new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A }, "a.bin", InlineResourceType.IMAGE));
        assertEquals("image/jpeg", MediaContentTypes.detect(
                new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00 }, "a.bin", InlineResourceType.IMAGE));
        assertEquals("image/gif", MediaContentTypes.detect(
                "GIF89a".getBytes(), "a.bin", InlineResourceType.IMAGE));
        assertEquals("image/webp", MediaContentTypes.detect(
                "RIFF0000WEBP".getBytes(), "a.bin", InlineResourceType.IMAGE));
    }

    @Test
    void detectsAudioAndVideoFormatsByMagicBytes() {
        assertEquals("audio/ogg", MediaContentTypes.detect("OggS0000".getBytes(), "a.bin", InlineResourceType.AUDIO));
        assertEquals("video/ogg", MediaContentTypes.detect("OggS0000".getBytes(), "a.bin", InlineResourceType.VIDEO));
        assertEquals("audio/flac", MediaContentTypes.detect("fLaC0000".getBytes(), "a.bin", InlineResourceType.AUDIO));
        assertEquals("audio/wav", MediaContentTypes.detect("RIFF0000WAVE".getBytes(), "a.bin", InlineResourceType.AUDIO));
        assertEquals("audio/mpeg", MediaContentTypes.detect("ID3".getBytes(), "a.bin", InlineResourceType.AUDIO));
        assertEquals("video/mp4", MediaContentTypes.detect("0000ftypisom".getBytes(), "a.bin", InlineResourceType.VIDEO));
        assertEquals("video/webm", MediaContentTypes.detect(
                new byte[] { 0x1A, 0x45, (byte) 0xDF, (byte) 0xA3 }, "a.bin", InlineResourceType.VIDEO));
    }

    @Test
    void fallsBackToExtensionWhenMagicIsUnknown() {
        assertEquals("image/jpeg", MediaContentTypes.detect(new byte[] { 1, 2, 3, 4 }, "photo.JPG", InlineResourceType.IMAGE));
        assertEquals("audio/mpeg", MediaContentTypes.detect(new byte[] { 1, 2, 3, 4 }, "voice.mp3", InlineResourceType.AUDIO));
        assertEquals("video/quicktime", MediaContentTypes.detect(new byte[] { 1, 2, 3, 4 }, "clip.mov", InlineResourceType.VIDEO));
    }
}
