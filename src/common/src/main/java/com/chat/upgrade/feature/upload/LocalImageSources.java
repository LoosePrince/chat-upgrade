package com.chat.upgrade.feature.upload;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.feature.chat.input.NativeFileDialogModal;
import com.chat.upgrade.feature.media.MediaContentTypes;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McI18n;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * Resolves local media from folders, native file dialogs, and the AWT clipboard.
 */
public final class LocalImageSources {
    private LocalImageSources() {}

    public static Optional<Path> resolveFolderOrFile(Path path) {
        return resolveFolderOrFileWithExtensions(path, MediaContentTypes.IMAGE_EXTENSIONS);
    }

    public static Optional<Path> resolveAudioFolderOrFile(Path path) {
        return resolveFolderOrFileWithExtensions(path, MediaContentTypes.AUDIO_EXTENSIONS);
    }

    public static Optional<Path> resolveVideoFolderOrFile(Path path) {
        return resolveFolderOrFileWithExtensions(path, MediaContentTypes.VIDEO_EXTENSIONS);
    }

    private static Optional<Path> resolveFolderOrFileWithExtensions(Path path, Set<String> extensions) {
        try {
            if (Files.isRegularFile(path)) {
                return MediaContentTypes.hasExtension(path, extensions) ? Optional.of(path) : Optional.empty();
            }
            if (Files.isDirectory(path)) {
                try (Stream<Path> stream = Files.list(path)) {
                    return stream
                            .filter(Files::isRegularFile)
                            .filter(p -> MediaContentTypes.hasExtension(p, extensions))
                            .max(Comparator.comparingLong(LocalImageSources::lastModifiedSafe));
                }
            }
        } catch (Exception e) {
            ChatUpgrade.LOGGER.warn("ChatUpgrade: path resolve failed: {}", e.getMessage());
        }
        return Optional.empty();
    }

    private static long lastModifiedSafe(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (Exception e) {
            return 0L;
        }
    }

    public static Optional<Path> pickAttachmentWithFileChooser() {
        return pickWithFileDialog(
                McI18n.get("chatupgrade.file_chooser.attachment.title"),
                MediaContentTypes.ATTACHMENT_EXTENSIONS);
    }

    public static Optional<Path> pickAttachmentWithFileChooser(NativeFileDialogModal.Session session) {
        return pickWithFileDialog(
                session,
                McI18n.get("chatupgrade.file_chooser.attachment.title"),
                MediaContentTypes.ATTACHMENT_EXTENSIONS);
    }

    public static Optional<Path> pickImageWithFileChooser() {
        return pickWithFileDialog(McI18n.get("chatupgrade.file_chooser.image.title"), MediaContentTypes.IMAGE_EXTENSIONS);
    }

    public static Optional<Path> pickAudioWithFileChooser() {
        return pickWithFileDialog(McI18n.get("chatupgrade.file_chooser.audio.title"), MediaContentTypes.AUDIO_EXTENSIONS);
    }

    public static Optional<Path> pickVideoWithFileChooser() {
        return pickWithFileDialog(McI18n.get("chatupgrade.file_chooser.video.title"), MediaContentTypes.VIDEO_EXTENSIONS);
    }

    private static Optional<Path> pickWithFileDialog(String title, Set<String> extensions) {
        if (!ensureAwtAvailable()) {
            return Optional.empty();
        }
        McClient minecraft = McClient.getInstance();
        if (minecraft == null || minecraft.window() == null) {
            return Optional.empty();
        }
        Optional<NativeFileDialogModal.Session> session = NativeFileDialogModal.tryOpen(
                minecraft.window().handle());
        if (session.isEmpty()) {
            return Optional.empty();
        }
        try (NativeFileDialogModal.Session currentSession = session.get()) {
            return pickWithFileDialog(currentSession, title, extensions);
        }
    }

    private static Optional<Path> pickWithFileDialog(
            NativeFileDialogModal.Session session,
            String title,
            Set<String> extensions) {
        return NativeFileDialogModal.pickFile(session, title, extensions);
    }

    private static boolean ensureAwtAvailable() {
        if (GraphicsEnvironment.isHeadless()) {
            ChatUpgrade.LOGGER.warn(McI18n.get("chatupgrade.log.awt_headless_with_hint"));
            return false;
        }
        try {
            Toolkit.getDefaultToolkit();
            return true;
        } catch (Throwable t) {
            ChatUpgrade.LOGGER.warn("ChatUpgrade: AWT toolkit unavailable: {}", t.getMessage());
            return false;
        }
    }

    /**
     * Reads image data from the clipboard and returns PNG bytes for upload (AWT; same headless requirements as file chooser).
     */
    public static Optional<byte[]> readClipboardImagePngBytes() {
        if (GraphicsEnvironment.isHeadless()) {
            return Optional.empty();
        }
        final AtomicReference<Optional<byte[]>> ref = new AtomicReference<>(Optional.empty());
        try {
            if (SwingUtilities.isEventDispatchThread()) {
                ref.set(readClipboardOnEdt());
            } else {
                SwingUtilities.invokeAndWait(() -> ref.set(readClipboardOnEdt()));
            }
        } catch (Exception e) {
            ChatUpgrade.LOGGER.warn("ChatUpgrade: clipboard read failed: {}", e.getMessage());
        }
        return ref.get();
    }

    private static Optional<byte[]> readClipboardOnEdt() {
        try {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            Transferable t = clipboard.getContents(null);
            if (t == null) {
                return Optional.empty();
            }
            for (DataFlavor flavor : t.getTransferDataFlavors()) {
                if (flavor == null || flavor.isFlavorTextType()) {
                    continue;
                }
                try {
                    if (DataFlavor.imageFlavor.equals(flavor) || Image.class.isAssignableFrom(flavor.getRepresentationClass())) {
                        Object data = t.getTransferData(flavor);
                        Optional<byte[]> png = bufferedImageToPng(toBufferedImage(data));
                        if (png.isPresent()) {
                            return png;
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            for (DataFlavor flavor : t.getTransferDataFlavors()) {
                if (flavor == null) {
                    continue;
                }
                String mime = flavor.getMimeType();
                if (mime != null && mime.startsWith("image/")) {
                    try {
                        Object data = t.getTransferData(flavor);
                        if (data instanceof byte[] bytes) {
                            Optional<byte[]> png = toPngBytes(bytes);
                            if (png.isPresent()) {
                                return png;
                            }
                        }
                        if (data instanceof InputStream is) {
                            Optional<byte[]> png = toPngBytes(is.readAllBytes());
                            if (png.isPresent()) {
                                return png;
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        } catch (Exception e) {
            ChatUpgrade.LOGGER.warn("ChatUpgrade: clipboard: {}", e.getMessage());
        }
        return Optional.empty();
    }

    private static Optional<byte[]> toPngBytes(byte[] bytes) {
        if (looksLikePng(bytes)) {
            return Optional.of(bytes);
        }
        try {
            BufferedImage bi = ImageIO.read(new ByteArrayInputStream(bytes));
            return bi == null ? Optional.empty() : bufferedImageToPng(bi);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static boolean looksLikePng(byte[] bytes) {
        return bytes.length >= 8
                && bytes[0] == (byte) 0x89
                && bytes[1] == 'P'
                && bytes[2] == 'N'
                && bytes[3] == 'G';
    }

    private static Optional<byte[]> bufferedImageToPng(BufferedImage buffered) {
        if (buffered == null) {
            return Optional.empty();
        }
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(buffered, "png", baos);
            return Optional.of(baos.toByteArray());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static BufferedImage toBufferedImage(Object data) {
        if (data instanceof BufferedImage bi) {
            return bi;
        }
        if (data instanceof Image img) {
            waitForImage(img);
            int w = img.getWidth(null);
            int h = img.getHeight(null);
            if (w <= 0 || h <= 0) {
                return null;
            }
            BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = bi.createGraphics();
            try {
                g.drawImage(img, 0, 0, null);
            } finally {
                g.dispose();
            }
            return bi;
        }
        return null;
    }

    private static void waitForImage(Image img) {
        Toolkit.getDefaultToolkit().prepareImage(img, -1, -1, null);
        // Do not Thread.sleep here: clipboard path runs on the AWT EDT.
    }
}
