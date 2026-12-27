package com.chat.upgrade.feature.media;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.feature.media.model.InlineResourceType;

/**
 * Detects media MIME types from file signatures, falling back to the file extension.
 * The server validates the declared content type against the detected format.
 */
public final class MediaContentTypes {
    private MediaContentTypes() {
    }

    public static String detect(byte[] body, @Nullable String fileName, InlineResourceType type) {
        String byMagic = detectByMagic(body, type);
        if (byMagic != null) {
            return byMagic;
        }
        return detectByExtension(fileName, type);
    }

    @Nullable
    public static String detectByMagic(byte[] body, InlineResourceType type) {
        if (body == null || body.length < 4) {
            return null;
        }
        if (startsWith(body, new int[] { 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A })) {
            return "image/png";
        }
        if (startsWith(body, new int[] { 0xFF, 0xD8, 0xFF })) {
            return "image/jpeg";
        }
        if (matches(body, 0, "GIF87a") || matches(body, 0, "GIF89a")) {
            return "image/gif";
        }
        if (matches(body, 0, "RIFF") && matches(body, 8, "WEBP")) {
            return "image/webp";
        }
        if (matches(body, 0, "fLaC")) {
            return "audio/flac";
        }
        if (matches(body, 0, "RIFF") && matches(body, 8, "WAVE")) {
            return "audio/wav";
        }
        if (matches(body, 0, "ID3") || ((body[0] & 0xFF) == 0xFF && (body[1] & 0xE0) == 0xE0)) {
            return "audio/mpeg";
        }
        if (matches(body, 0, "OggS")) {
            return type == InlineResourceType.VIDEO ? "video/ogg" : "audio/ogg";
        }
        if (body.length >= 12 && matches(body, 4, "ftyp")) {
            return type == InlineResourceType.AUDIO ? "audio/mp4" : "video/mp4";
        }
        if (startsWith(body, new int[] { 0x1A, 0x45, 0xDF, 0xA3 })) {
            return "video/webm";
        }
        return null;
    }

    public static String detectByExtension(@Nullable String fileName, InlineResourceType type) {
        String ext = extension(fileName);
        return switch (type) {
            case IMAGE -> switch (ext) {
                case "jpg", "jpeg", "jfif" -> "image/jpeg";
                case "gif" -> "image/gif";
                case "webp" -> "image/webp";
                default -> "image/png";
            };
            case AUDIO -> switch (ext) {
                case "ogg", "oga", "opus" -> "audio/ogg";
                case "flac" -> "audio/flac";
                case "wav", "wave" -> "audio/wav";
                case "mp3" -> "audio/mpeg";
                case "m4a", "aac" -> "audio/mp4";
                default -> "audio/ogg";
            };
            case VIDEO -> switch (ext) {
                case "webm", "mkv" -> "video/webm";
                case "ogv", "ogg" -> "video/ogg";
                case "mov" -> "video/quicktime";
                case "m4v" -> "video/x-m4v";
                default -> "video/mp4";
            };
        };
    }

    private static String extension(@Nullable String fileName) {
        if (fileName == null) {
            return "";
        }
        int slash = Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\'));
        String name = slash >= 0 ? fileName.substring(slash + 1) : fileName;
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean startsWith(byte[] body, int[] prefix) {
        if (body.length < prefix.length) {
            return false;
        }
        for (int index = 0; index < prefix.length; index++) {
            if ((body[index] & 0xFF) != prefix[index]) {
                return false;
            }
        }
        return true;
    }

    private static boolean matches(byte[] body, int offset, String value) {
        if (offset < 0 || offset + value.length() > body.length) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            if ((body[offset + index] & 0xFF) != value.charAt(index)) {
                return false;
            }
        }
        return true;
    }
}
