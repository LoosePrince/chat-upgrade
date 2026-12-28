package com.chat.upgrade.feature.media;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.feature.media.model.InlineResourceType;

/**
 * Detects media MIME types from file signatures, falling back to the file extension.
 * The server validates the declared content type against the detected format.
 */
public final class MediaContentTypes {
    public static final Set<String> IMAGE_EXTENSIONS = Set.of(
            "png", "apng", "jpg", "jpeg", "gif", "webp", "bmp", "tif", "tiff", "jfif", "ico");
    public static final Set<String> AUDIO_EXTENSIONS = Set.of(
            "ogg", "wav", "mp3", "flac", "m4a", "aac", "opus", "webm");
    public static final Set<String> VIDEO_EXTENSIONS = Set.of(
            "mp4", "webm", "mov", "mkv", "m4v", "avi");
    public static final Set<String> ATTACHMENT_EXTENSIONS = Set.of(
            "png", "apng", "jpg", "jpeg", "gif", "webp", "bmp", "tif", "tiff", "jfif", "ico",
            "ogg", "wav", "mp3", "flac", "m4a", "aac", "opus", "webm",
            "mp4", "mov", "mkv", "m4v", "avi");

    private MediaContentTypes() {
    }

    public static String extension(Path file) {
        Path name = file == null ? null : file.getFileName();
        return name == null ? "" : extension(name.toString());
    }

    public static boolean hasExtension(Path file, Set<String> extensions) {
        return extensions.contains(extension(file));
    }

    public static Optional<InlineResourceType> inferType(Path file) {
        String ext = extension(file);
        if (IMAGE_EXTENSIONS.contains(ext)) {
            return Optional.of(InlineResourceType.IMAGE);
        }
        boolean audio = AUDIO_EXTENSIONS.contains(ext);
        boolean video = VIDEO_EXTENSIONS.contains(ext);
        if (audio && video) {
            Optional<InlineResourceType> probed = inferAmbiguousMediaType(file);
            return probed.isPresent() ? probed : Optional.of(InlineResourceType.VIDEO);
        }
        if (video) {
            return Optional.of(InlineResourceType.VIDEO);
        }
        if (audio) {
            return Optional.of(InlineResourceType.AUDIO);
        }
        return Optional.empty();
    }

    public static boolean hasSupportedExtension(Path file, InlineResourceType type) {
        return switch (type) {
            case IMAGE -> hasExtension(file, IMAGE_EXTENSIONS);
            case AUDIO -> hasExtension(file, AUDIO_EXTENSIONS);
            case VIDEO -> hasExtension(file, VIDEO_EXTENSIONS);
        };
    }

    private static Optional<InlineResourceType> inferAmbiguousMediaType(Path file) {
        try {
            String probed = Files.probeContentType(file);
            if (probed == null || probed.isBlank()) {
                return Optional.empty();
            }
            String lower = probed.toLowerCase(Locale.ROOT);
            if (lower.startsWith("video/")) {
                return Optional.of(InlineResourceType.VIDEO);
            }
            if (lower.startsWith("audio/")) {
                return Optional.of(InlineResourceType.AUDIO);
            }
        } catch (IOException ignored) {
        }
        return Optional.empty();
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
