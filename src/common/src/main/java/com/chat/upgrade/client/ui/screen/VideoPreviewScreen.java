package com.chat.upgrade.client.ui.screen;

import com.chat.upgrade.mc.McInput;
import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.client.ChatUpgradeFormatters;
import com.chat.upgrade.client.MinecraftGuiBridge;
import com.chat.upgrade.client.media.video.VideoEntry;
import com.chat.upgrade.client.media.video.VideoLoader;
import com.chat.upgrade.client.media.video.VideoPlayerService;
import com.chat.upgrade.client.ui.chat.surface.ChatAppearanceRuntime;
import com.chat.upgrade.client.ui.chat.surface.ChatAppearanceSnapshot;
import com.chat.upgrade.client.ui.animation.UiMotion;
import com.chat.upgrade.client.ui.chat.viewport.RichChatBounds;
import com.chat.upgrade.client.ui.chat.viewport.RichChatMediaLayout;
import com.chat.upgrade.client.ui.render.UiTextureAtlas;

import com.chat.upgrade.mc.McClient;
import com.chat.upgrade.mc.McFont;
import com.chat.upgrade.mc.McGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import com.chat.upgrade.mc.McPipelines;
import com.chat.upgrade.mc.McI18n;
import com.chat.upgrade.mc.McText;
import com.chat.upgrade.mc.McResourceId;
import com.chat.upgrade.mc.McColor;
import com.chat.upgrade.mc.McUtil;

public final class VideoPreviewScreen extends Screen {

    private final String url;
    private final @Nullable String nameHint;
    private final @Nullable Screen parent;

    public VideoPreviewScreen(String url, @Nullable String nameHint) {
        super(McText.translatable("chatupgrade.screen.video_preview.title").unwrap());
        this.url = url;
        this.nameHint = nameHint;
        this.parent = MinecraftGuiBridge.currentScreen(McClient.getInstance());
        UiMotion.begin(UiMotion.VIDEO_PREVIEW);
    }

    //? if >=26.4 {
    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics) {
        McGraphics.of(guiGraphics).fill(0, 0, width, height, ChatAppearanceRuntime.current().media().scrim());
    }
    //? } else {
     /* @Override */
    /* public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) { */
        /* McGraphics.of(guiGraphics).fill(0, 0, width, height, ChatAppearanceRuntime.current().media().scrim()); */
    /* } */
    //? }

    //? if >=26.4 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        super.extractRenderState(guiGraphics);
        chatupgrade$extractRenderState(McGraphics.of(guiGraphics), guiGraphics.mouseX(), guiGraphics.mouseY(), guiGraphics.partialTicks());
    }
    //? } else {
     /* @Override */
    /* public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) { */
        /* super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick); */
        /* chatupgrade$extractRenderState(McGraphics.of(guiGraphics), mouseX, mouseY, partialTick); */
    /* } */
    //? }

    private void chatupgrade$extractRenderState(McGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        VideoEntry entry = VideoLoader.getOrLoad(url);
        ChatAppearanceSnapshot appearance = ChatAppearanceRuntime.current();
        ChatAppearanceSnapshot.Media tokens = appearance.media();
        int cornerRadius = Math.max(2, appearance.cornerRadius());
        MediaPreviewLayout.Frame frame = MediaPreviewLayout.frame(width, height);
        String name = RichChatMediaLayout.displayName(nameHint, url);
        String metadata = McI18n.get(
                "chatupgrade.screen.preview.metadata",
                ChatUpgradeFormatters.formatBytes(entry.getFetchedByteLength()),
                url);
        var motionPose = guiGraphics.pose();
        motionPose.pushMatrix();
        motionPose.translate(0, UiMotion.enterFromBottom(UiMotion.VIDEO_PREVIEW, 16));
        MediaPreviewChrome.paintFrame(guiGraphics, mcFont(), frame, name, metadata, tokens, cornerRadius);

        if (entry.getState() == VideoEntry.State.LOADING) {
            MediaPreviewChrome.paintCenteredState(
                    guiGraphics,
                    mcFont(),
                    frame.media(),
                    McI18n.get("chatupgrade.screen.video_preview.loading"),
                    tokens.muted());
            renderControls(guiGraphics, frame, tokens, cornerRadius, entry);
            motionPose.popMatrix();
            return;
        }
        if (entry.getState() == VideoEntry.State.FAILED) {
            MediaPreviewChrome.paintCenteredState(
                    guiGraphics,
                    mcFont(),
                    frame.media(),
                    McI18n.get("chatupgrade.screen.video_preview.failed"),
                    tokens.failureText());
            renderControls(guiGraphics, frame, tokens, cornerRadius, entry);
            motionPose.popMatrix();
            return;
        }

        @Nullable McResourceId textureId = VideoPlayerService.textureIdAtMillis(url, McUtil.millis());
        if (textureId != null) {
            RichChatBounds videoBounds = MediaPreviewLayout.fitMedia(
                    frame.media(),
                    entry.getRawWidth(),
                    entry.getRawHeight());
            guiGraphics.blit(
                    McPipelines.TEXTURED,
                    textureId,
                    videoBounds.left(),
                    videoBounds.top(),
                    0.0f,
                    0.0f,
                    videoBounds.width(),
                    videoBounds.height(),
                    entry.getRawWidth() > 0 ? entry.getRawWidth() : videoBounds.width(),
                    entry.getRawHeight() > 0 ? entry.getRawHeight() : videoBounds.height(),
                    entry.getRawWidth() > 0 ? entry.getRawWidth() : videoBounds.width(),
                    entry.getRawHeight() > 0 ? entry.getRawHeight() : videoBounds.height(),
                    McColor.white(1.0f));
        } else {
            MediaPreviewChrome.paintCenteredState(
                    guiGraphics,
                    mcFont(),
                    frame.media(),
                    McI18n.get("chatupgrade.screen.video_preview.no_frame"),
                    tokens.failureText());
        }

        renderControls(guiGraphics, frame, tokens, cornerRadius, entry);
        motionPose.popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != McInput.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        VideoEntry entry = VideoLoader.getOrLoad(url);
        MediaPreviewLayout.Frame frame = MediaPreviewLayout.frame(width, height);
        MediaPreviewLayout.VideoControls controls = controls(frame, entry);
        if (contains(frame.close(), event.x(), event.y())) {
            onClose();
            return true;
        }
        if (contains(controls.play(), event.x(), event.y())) {
            VideoPlayerService.toggle(url);
            return true;
        }
        RichChatBounds progressHitBounds = new RichChatBounds(
                controls.progress().left(),
                controls.progress().top() - 4,
                controls.progress().right(),
                controls.progress().bottom() + 4);
        if (contains(progressHitBounds, event.x(), event.y())) {
            double ratio = Math.clamp(
                    (event.x() - controls.progress().left()) / Math.max(1.0D, controls.progress().width()),
                    0.0D,
                    1.0D);
            VideoPlayerService.seek(url, ratio);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        UiMotion.end(UiMotion.VIDEO_PREVIEW);
        MinecraftGuiBridge.setScreen(McClient.getInstance(), parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public static void open(String url, @Nullable String nameHint) {
        McClient mc = McClient.getInstance();
        if (mc == null) {
            return;
        }
        VideoLoader.getOrLoad(url);
        MinecraftGuiBridge.setScreen(mc, new VideoPreviewScreen(url, nameHint));
    }

    private void renderControls(
            McGraphics guiGraphics,
            MediaPreviewLayout.Frame frame,
            ChatAppearanceSnapshot.Media tokens,
            int cornerRadius,
            VideoEntry entry) {
        long positionMs = Math.max(0L, VideoPlayerService.positionMs(url));
        long durationMs = durationMs(entry);
        MediaPreviewLayout.VideoControls controls = MediaPreviewLayout.videoControls(
                frame,
                mcFont(),
                positionMs,
                durationMs);
        MediaPreviewChrome.paintIconButton(
                guiGraphics,
                controls.play(),
                VideoPlayerService.isPlaying(url) ? UiTextureAtlas.Icon.PAUSE : UiTextureAtlas.Icon.PLAY,
                tokens,
                cornerRadius);
        guiGraphics.text(
                mcFont(),
                ChatUpgradeFormatters.formatMs(positionMs),
                controls.leftTime().left(),
                controls.leftTime().top(),
                tokens.muted(),
                false);
        guiGraphics.text(
                mcFont(),
                ChatUpgradeFormatters.formatMs(durationMs),
                controls.rightTime().left(),
                controls.rightTime().top(),
                tokens.muted(),
                false);
        MediaPreviewChrome.paintProgress(guiGraphics, controls.progress(), positionMs, durationMs, tokens);
    }

    private MediaPreviewLayout.VideoControls controls(MediaPreviewLayout.Frame frame, VideoEntry entry) {
        return MediaPreviewLayout.videoControls(
                frame,
                mcFont(),
                Math.max(0L, VideoPlayerService.positionMs(url)),
                durationMs(entry));
    }

    private long durationMs(VideoEntry entry) {
        long durationMs = VideoPlayerService.durationMs(url);
        if (durationMs <= 0L && entry != null) {
            durationMs = entry.getDurationMs();
        }
        return Math.max(0L, durationMs);
    }

    private static boolean contains(RichChatBounds bounds, double x, double y) {
        return bounds != null
                && x >= bounds.left()
                && x < bounds.right()
                && y >= bounds.top()
                && y < bounds.bottom();
    }

    private McFont mcFont() {
        return McFont.of(font);
    }
}
