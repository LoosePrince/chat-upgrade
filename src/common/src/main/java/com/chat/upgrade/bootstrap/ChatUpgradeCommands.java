package com.chat.upgrade.bootstrap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.ChatUpgrade;
import com.chat.upgrade.feature.media.MediaContentTypes;
import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.net.servermedia.ServerMediaClient;
import com.chat.upgrade.feature.media.plugin.ExternalImageIoPluginLoader;
import com.chat.upgrade.feature.media.plugin.FfmpegNativeBootstrap;
import com.chat.upgrade.feature.media.plugin.PluginDownloadProgress;
import com.chat.upgrade.feature.chat.UpgradeBracketCodec;
import com.chat.upgrade.feature.chat.interaction.ChatMessageVisibilityStore;
import com.chat.upgrade.feature.upload.LocalImageSources;
import com.chat.upgrade.feature.upload.UploadRouter;
import com.chat.upgrade.api.platform.command.CommandAdapter;
import com.chat.upgrade.api.platform.command.CommandSink;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.client.McClient;
import com.chat.upgrade.api.mc.client.McClientPlayer;
import com.chat.upgrade.api.mc.text.McFormatting;
import com.chat.upgrade.api.mc.text.McHoverEvent;
import com.chat.upgrade.api.mc.text.McStyle;
import com.chat.upgrade.api.mc.text.McText;

/**
 * Loader-agnostic {@code /chatupgrade} command tree. The tree is built generically over the
 * brigadier source type {@code S}; each loader supplies a {@link CommandAdapter} that turns its
 * native command source into a {@link CommandSink}. Player access uses {@link McClient} directly
 * since these are client commands.
 */
public final class ChatUpgradeCommands {
    private ChatUpgradeCommands() {
    }

    public static <S> LiteralArgumentBuilder<S> build(CommandAdapter<S> adapter) {
        return new Tree<>(adapter).root();
    }

    /** Holds the type variable {@code S} so the brigadier builders compose without explicit witnesses. */
    private static final class Tree<S> {
        private final CommandAdapter<S> adapter;

        Tree(CommandAdapter<S> adapter) {
            this.adapter = adapter;
        }

        private LiteralArgumentBuilder<S> lit(String name) {
            return LiteralArgumentBuilder.literal(name);
        }

        private <T> RequiredArgumentBuilder<S, T> arg(String name, ArgumentType<T> type) {
            return RequiredArgumentBuilder.argument(name, type);
        }

        private CommandSink sink(com.mojang.brigadier.context.CommandContext<S> ctx) {
            return adapter.sink(ctx.getSource());
        }

        LiteralArgumentBuilder<S> root() {
            return lit("chatupgrade")
                    .then(lit("send")
                            .then(arg("url", StringArgumentType.string())
                                    .executes(ctx -> sendImageUrl(sink(ctx),
                                            StringArgumentType.getString(ctx, "url"),
                                            McText.translatable("chatupgrade.type.image").getString()))
                                    .then(arg("name", StringArgumentType.greedyString())
                                            .executes(ctx -> sendImageUrl(sink(ctx),
                                                    StringArgumentType.getString(ctx, "url"),
                                                    StringArgumentType.getString(ctx, "name"))))))
                    .then(lit("sendaudio")
                            .then(arg("url", StringArgumentType.string())
                                    .executes(ctx -> sendAudioUrl(sink(ctx),
                                            StringArgumentType.getString(ctx, "url"),
                                            McText.translatable("chatupgrade.type.audio").getString()))
                                    .then(arg("name", StringArgumentType.greedyString())
                                            .executes(ctx -> sendAudioUrl(sink(ctx),
                                                    StringArgumentType.getString(ctx, "url"),
                                                    StringArgumentType.getString(ctx, "name"))))))
                    .then(lit("sendvideo")
                            .then(arg("url", StringArgumentType.string())
                                    .executes(ctx -> sendVideoUrl(sink(ctx),
                                            StringArgumentType.getString(ctx, "url"),
                                            McText.translatable("chatupgrade.type.video").getString()))
                                    .then(arg("name", StringArgumentType.greedyString())
                                            .executes(ctx -> sendVideoUrl(sink(ctx),
                                                    StringArgumentType.getString(ctx, "url"),
                                                    StringArgumentType.getString(ctx, "name"))))))
                    .then(lit("upload")
                            .then(lit("folder")
                                    .then(arg("path", StringArgumentType.string())
                                            .executes(ctx -> uploadFromFolderPath(sink(ctx),
                                                    StringArgumentType.getString(ctx, "path"),
                                                    Optional.empty()))
                                            .then(arg("name", StringArgumentType.greedyString())
                                                    .executes(ctx -> uploadFromFolderPath(sink(ctx),
                                                            StringArgumentType.getString(ctx, "path"),
                                                            Optional.of(StringArgumentType.getString(ctx, "name")))))))
                            .then(lit("pick")
                                    .executes(ctx -> uploadViaFilePicker(sink(ctx), Optional.empty()))
                                    .then(arg("name", StringArgumentType.greedyString())
                                            .executes(ctx -> uploadViaFilePicker(sink(ctx),
                                                    Optional.of(StringArgumentType.getString(ctx, "name"))))))
                            .then(lit("paste")
                                    .executes(ctx -> uploadFromClipboard(sink(ctx), Optional.empty()))
                                    .then(arg("name", StringArgumentType.greedyString())
                                            .executes(ctx -> uploadFromClipboard(sink(ctx),
                                                    Optional.of(StringArgumentType.getString(ctx, "name")))))))
                    .then(lit("uploadaudio")
                            .then(lit("folder")
                                    .then(arg("path", StringArgumentType.string())
                                            .executes(ctx -> uploadAudioFromFolderPath(sink(ctx),
                                                    StringArgumentType.getString(ctx, "path"),
                                                    Optional.empty()))
                                            .then(arg("name", StringArgumentType.greedyString())
                                                    .executes(ctx -> uploadAudioFromFolderPath(sink(ctx),
                                                            StringArgumentType.getString(ctx, "path"),
                                                            Optional.of(StringArgumentType.getString(ctx, "name")))))))
                            .then(lit("pick")
                                    .executes(ctx -> uploadAudioViaFilePicker(sink(ctx), Optional.empty()))
                                    .then(arg("name", StringArgumentType.greedyString())
                                            .executes(ctx -> uploadAudioViaFilePicker(sink(ctx),
                                                    Optional.of(StringArgumentType.getString(ctx, "name")))))))
                    .then(lit("uploadvideo")
                            .then(lit("folder")
                                    .then(arg("path", StringArgumentType.string())
                                            .executes(ctx -> uploadVideoFromFolderPath(sink(ctx),
                                                    StringArgumentType.getString(ctx, "path"),
                                                    Optional.empty()))
                                            .then(arg("name", StringArgumentType.greedyString())
                                                    .executes(ctx -> uploadVideoFromFolderPath(sink(ctx),
                                                            StringArgumentType.getString(ctx, "path"),
                                                            Optional.of(StringArgumentType.getString(ctx, "name")))))))
                            .then(lit("pick")
                                    .executes(ctx -> uploadVideoViaFilePicker(sink(ctx), Optional.empty()))
                                    .then(arg("name", StringArgumentType.greedyString())
                                            .executes(ctx -> uploadVideoViaFilePicker(sink(ctx),
                                                    Optional.of(StringArgumentType.getString(ctx, "name")))))))
                    .then(lit("visibility")
                            .then(lit("unblock")
                                    .then(arg("author", StringArgumentType.greedyString())
                                            .executes(ctx -> unblockAuthor(
                                                    sink(ctx),
                                                    StringArgumentType.getString(ctx, "author"))))))
                    .then(lit("config")
                            .then(lit("uploadmode")
                                    .then(arg("mode", StringArgumentType.word())
                                            .executes(ctx -> setUploadMode(sink(ctx),
                                                    StringArgumentType.getString(ctx, "mode")))))
                            .then(lit("inputmode")
                                    .then(lit("takeover")
                                            .executes(ctx -> setChatInputMode(sink(ctx),
                                                    ChatUpgradeConfig.ChatInputMode.TAKEOVER)))
                                    .then(lit("compat")
                                            .executes(ctx -> setChatInputMode(sink(ctx),
                                                    ChatUpgradeConfig.ChatInputMode.COMPAT_TEXT_VANILLA))))
                            .then(lit("ci")
                                    .then(arg("enabled", BoolArgumentType.bool())
                                            .executes(ctx -> setCiCompatibility(sink(ctx),
                                                    BoolArgumentType.getBool(ctx, "enabled")))))
                            .then(lit("manual")
                                    .then(arg("enabled", BoolArgumentType.bool())
                                            .executes(ctx -> setManualImageReveal(sink(ctx),
                                                    BoolArgumentType.getBool(ctx, "enabled")))))
                            .then(lit("manualaudio")
                                    .then(arg("enabled", BoolArgumentType.bool())
                                            .executes(ctx -> setManualAudioReveal(sink(ctx),
                                                    BoolArgumentType.getBool(ctx, "enabled")))))
                            .then(lit("manualvideo")
                                    .then(arg("enabled", BoolArgumentType.bool())
                                            .executes(ctx -> setManualVideoReveal(sink(ctx),
                                                    BoolArgumentType.getBool(ctx, "enabled")))))
                            .then(lit("smoothscroll")
                                    .then(arg("enabled", BoolArgumentType.bool())
                                            .executes(ctx -> setSmoothScrollEnabled(sink(ctx),
                                                    BoolArgumentType.getBool(ctx, "enabled")))))
                            .then(lit("debugactions")
                                    .then(arg("enabled", BoolArgumentType.bool())
                                            .executes(ctx -> setDebugChatActions(sink(ctx),
                                                    BoolArgumentType.getBool(ctx, "enabled")))))
                            .then(lit("reload")
                                    .executes(ctx -> reloadConfig(sink(ctx))))
                            .then(lit("audiovolume")
                                    .then(arg("percent", IntegerArgumentType.integer(1, 100))
                                            .executes(ctx -> setAudioVolumePercent(sink(ctx),
                                                    IntegerArgumentType.getInteger(ctx, "percent")))))
                            .then(lit("videovolume")
                                    .then(arg("percent", IntegerArgumentType.integer(1, 100))
                                            .executes(ctx -> setVideoVolumePercent(sink(ctx),
                                                    IntegerArgumentType.getInteger(ctx, "percent")))))
                            .then(lit("maxreceive")
                                    .then(arg("mebibytes", IntegerArgumentType.integer(
                                            1, ChatUpgradeConfig.ABSOLUTE_MAX_UPLOAD_BYTES / (1024 * 1024)))
                                            .executes(ctx -> setMaxReceiveMebibytes(sink(ctx),
                                                    IntegerArgumentType.getInteger(ctx, "mebibytes")))))
                            .then(lit("maxupload")
                                    .then(arg("mebibytes", IntegerArgumentType.integer(
                                            1, ChatUpgradeConfig.ABSOLUTE_MAX_UPLOAD_BYTES / (1024 * 1024)))
                                            .executes(ctx -> setMaxUploadMebibytes(sink(ctx),
                                                    IntegerArgumentType.getInteger(ctx, "mebibytes")))))
                            .then(lit("plugin")
                                    .then(lit("status")
                                            .executes(ctx -> pluginStatus(sink(ctx))))
                                    .then(lit("load")
                                            .then(lit("ffmpeg")
                                                    .executes(ctx -> pluginLoadFfmpeg(sink(ctx), false)))
                                            .then(lit("apng")
                                                    .executes(ctx -> pluginLoadApng(sink(ctx), false)))
                                            .then(lit("all")
                                                    .executes(ctx -> pluginLoadAll(sink(ctx), false))))
                                    .then(lit("download")
                                            .then(lit("ffmpeg")
                                                    .executes(ctx -> pluginLoadFfmpeg(sink(ctx), true)))
                                            .then(lit("apng")
                                                    .executes(ctx -> pluginLoadApng(sink(ctx), true)))
                                            .then(lit("all")
                                                    .executes(ctx -> pluginLoadAll(sink(ctx), true))))));
        }
    }

    private static @Nullable McClientPlayer player() {
        McClient mc = McClient.getInstance();
        return mc == null ? null : mc.player();
    }

    private static boolean notConnected(CommandSink sink) {
        if (player() == null) {
            sink.error(McText.translatable("chatupgrade.error.not_connected").withStyle(McFormatting.RED));
            return true;
        }
        return false;
    }

    private static int unblockAuthor(CommandSink sink, String authorKey) {
        if (!ChatMessageVisibilityStore.unblockAuthor(authorKey)) {
            sink.error(McText.translatable("chatupgrade.visibility.author_not_blocked")
                    .withStyle(McFormatting.YELLOW));
            return 0;
        }
        sink.feedback(McText.translatable("chatupgrade.action.unblock.done")
                .withStyle(McFormatting.GREEN));
        return 1;
    }

    private static int pluginStatus(CommandSink sink) {
        FfmpegNativeBootstrap.Status ff = FfmpegNativeBootstrap.status();
        String ffState = ff.ready()
                ? McText.translatable("chatupgrade.plugin.status.ready").getString()
                : (ff.attempted()
                        ? McText.translatable("chatupgrade.plugin.status.attempted_not_ready").getString()
                        : McText.translatable("chatupgrade.plugin.status.not_attempted").getString());
        String ffJars = McText.translatable("chatupgrade.plugin.status.ffmpeg.jars",
                ff.javacppPresent()
                        ? McText.translatable("chatupgrade.common.present")
                        : McText.translatable("chatupgrade.common.missing"),
                ff.ffmpegPresent()
                        ? McText.translatable("chatupgrade.common.present")
                        : McText.translatable("chatupgrade.common.missing")).getString();
        boolean apngLoaded = ExternalImageIoPluginLoader.isLoaded();
        boolean apngJar = ExternalImageIoPluginLoader.hasApngJar();
        sink.feedback(McText.translatable(
                "chatupgrade.plugin.status.ffmpeg",
                ffState,
                ff.platform(),
                ffJars)
                .withStyle(McFormatting.AQUA));
        sink.feedback(McText.translatable(
                "chatupgrade.plugin.status.apng",
                apngLoaded
                        ? McText.translatable("chatupgrade.common.loaded")
                        : McText.translatable("chatupgrade.common.not_loaded"),
                apngJar
                        ? McText.translatable("chatupgrade.common.present")
                        : McText.translatable("chatupgrade.common.missing"))
                .withStyle(McFormatting.AQUA));
        return 1;
    }

    private static PluginDownloadProgress pluginDownloadProgress(CommandSink sink) {
        AtomicReference<String> lastArtifact = new AtomicReference<>("");
        AtomicInteger lastPercent = new AtomicInteger(-1);
        return (artifact, downloadedBytes, totalBytes) -> {
            if (artifact == null || artifact.isBlank() || totalBytes <= 0L) {
                return;
            }
            int percent = (int) Math.clamp((downloadedBytes * 100L) / totalBytes, 0L, 100L);
            boolean artifactChanged = !artifact.equals(lastArtifact.getAndSet(artifact));
            int previousPercent = artifactChanged ? -1 : lastPercent.get();
            if (!artifactChanged && percent < 100 && percent / 10 == Math.max(previousPercent, 0) / 10) {
                return;
            }
            lastPercent.set(percent);
            McClient minecraft = McClient.getInstance();
            if (minecraft != null) {
                minecraft.execute(() -> sink.feedback(McText.translatable(
                        "chatupgrade.plugin.download.progress",
                        artifact,
                        ChatUpgradeConfig.formatBytesHuman(downloadedBytes),
                        ChatUpgradeConfig.formatBytesHuman(totalBytes),
                        percent).withStyle(McFormatting.GRAY)));
            }
        };
    }

    private static int pluginLoadFfmpeg(CommandSink sink, boolean forceDownload) {
        sink.feedback(McText.translatable(
                forceDownload ? "chatupgrade.plugin.ffmpeg.loading_force" : "chatupgrade.plugin.ffmpeg.loading")
                .withStyle(McFormatting.GRAY));
        CompletableFuture.runAsync(() -> {
            boolean ok = FfmpegNativeBootstrap.reload(forceDownload, pluginDownloadProgress(sink));
            McClient mc = McClient.getInstance();
            if (mc != null) {
                mc.execute(() -> {
                    if (ok) {
                        sink.feedback(McText.translatable("chatupgrade.plugin.ffmpeg.ready").withStyle(McFormatting.GREEN));
                    } else {
                        sink.error(McText.translatable("chatupgrade.plugin.ffmpeg.not_ready").withStyle(McFormatting.RED));
                    }
                });
            }
        });
        return 1;
    }

    private static int pluginLoadApng(CommandSink sink, boolean forceDownload) {
        sink.feedback(McText.translatable(
                forceDownload ? "chatupgrade.plugin.apng.loading_force" : "chatupgrade.plugin.apng.loading")
                .withStyle(McFormatting.GRAY));
        CompletableFuture.runAsync(() -> {
            ExternalImageIoPluginLoader.reload(forceDownload, pluginDownloadProgress(sink));
            boolean ok = ExternalImageIoPluginLoader.isLoaded();
            McClient mc = McClient.getInstance();
            if (mc != null) {
                mc.execute(() -> {
                    if (ok) {
                        sink.feedback(McText.translatable("chatupgrade.plugin.apng.done").withStyle(McFormatting.GREEN));
                    } else {
                        sink.error(McText.translatable("chatupgrade.plugin.apng.failed").withStyle(McFormatting.RED));
                    }
                });
            }
        });
        return 1;
    }

    private static int pluginLoadAll(CommandSink sink, boolean forceDownload) {
        sink.feedback(McText.translatable(
                forceDownload ? "chatupgrade.plugin.all.loading_force" : "chatupgrade.plugin.all.loading")
                .withStyle(McFormatting.GRAY));
        CompletableFuture.runAsync(() -> {
            PluginDownloadProgress progress = pluginDownloadProgress(sink);
            boolean ffOk = FfmpegNativeBootstrap.reload(forceDownload, progress);
            ExternalImageIoPluginLoader.reload(forceDownload, progress);
            boolean apngOk = ExternalImageIoPluginLoader.isLoaded();
            McClient mc = McClient.getInstance();
            if (mc != null) {
                mc.execute(() -> sink.feedback(McText.translatable(
                        "chatupgrade.plugin.all.result",
                        ffOk
                                ? McText.translatable("chatupgrade.plugin.status.ready")
                                : McText.translatable("chatupgrade.plugin.status.not_ready"),
                        apngOk
                                ? McText.translatable("chatupgrade.common.done")
                                : McText.translatable("chatupgrade.common.failed"))
                        .withStyle((ffOk && apngOk) ? McFormatting.GREEN : McFormatting.YELLOW)));
            }
        });
        return 1;
    }

    private static int setCiCompatibility(CommandSink sink, boolean enabled) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.ciCompatibility = enabled);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.ci.updated",
                    enabled ? McText.literal(UpgradeBracketCodec.WIRE_TAG_CI_COMPAT)
                            : McText.literal(UpgradeBracketCodec.WIRE_TAG_NATIVE))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setUploadMode(CommandSink sink, String modeRaw) {
        ChatUpgradeConfig.UploadMode mode = parseUploadMode(modeRaw);
        if (mode == null) {
            sink.error(McText.translatable("chatupgrade.config.upload_mode.invalid", modeRaw).withStyle(McFormatting.RED));
            return 0;
        }
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.uploadMode = mode);
            sink.feedback(McText.translatable("chatupgrade.config.upload_mode.updated", mode.name())
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setChatInputMode(CommandSink sink, ChatUpgradeConfig.ChatInputMode mode) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.chatInputMode = mode);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.input_mode.updated",
                    chatInputModeLabel(mode))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static McText chatInputModeLabel(ChatUpgradeConfig.ChatInputMode mode) {
        return switch (mode) {
            case TAKEOVER -> McText.translatable("chatupgrade.config.input_mode.takeover");
            case COMPAT_TEXT_VANILLA -> McText.translatable("chatupgrade.config.input_mode.compat");
        };
    }

    private static @Nullable ChatUpgradeConfig.UploadMode parseUploadMode(String raw) {
        if (raw == null) {
            return null;
        }
        String v = raw.trim().toLowerCase();
        return switch (v) {
            case "auto" -> ChatUpgradeConfig.UploadMode.AUTO;
            case "server" -> ChatUpgradeConfig.UploadMode.SERVER;
            case "third", "third_party", "thirdparty", "litterbox", "catbox" -> ChatUpgradeConfig.UploadMode.THIRD_PARTY;
            default -> null;
        };
    }

    private static int reloadConfig(CommandSink sink) {
        ChatClientConfigRuntime.reload();
        ChatUpgradeConfig cfg = ChatUpgradeConfig.get();
        sink.feedback(McText.translatable(
                "chatupgrade.config.reload.done",
                cfg.ciCompatibility ? McText.literal(UpgradeBracketCodec.WIRE_TAG_CI_COMPAT)
                        : McText.literal(UpgradeBracketCodec.WIRE_TAG_NATIVE),
                cfg.manualImageReveal ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off"),
                cfg.manualAudioReveal ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off"),
                cfg.manualVideoReveal ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off"),
                cfg.audioVolumePercent,
                cfg.videoVolumePercent,
                ChatUpgradeConfig.formatBytesHuman(cfg.maxReceiveBytes),
                ChatUpgradeConfig.formatBytesHuman(cfg.maxUploadBytes),
                chatInputModeLabel(cfg.chatInputMode))
                .withStyle(McFormatting.GREEN));
        return 1;
    }

    private static int setMaxReceiveMebibytes(CommandSink sink, int mebibytes) {
        try {
            int bytes = Math.multiplyExact(mebibytes, 1024 * 1024);
            ChatClientConfigRuntime.updateAndSave(config -> config.maxReceiveBytes = bytes);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.max_receive.updated",
                    mebibytes,
                    ChatUpgradeConfig.formatBytesHuman(bytes))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (ArithmeticException e) {
            sink.error(McText.translatable("chatupgrade.error.value_too_large").withStyle(McFormatting.RED));
            return 0;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setMaxUploadMebibytes(CommandSink sink, int mebibytes) {
        try {
            int bytes = Math.multiplyExact(mebibytes, 1024 * 1024);
            ChatClientConfigRuntime.updateAndSave(config -> config.maxUploadBytes = bytes);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.max_upload.updated",
                    mebibytes,
                    ChatUpgradeConfig.formatBytesHuman(bytes))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (ArithmeticException e) {
            sink.error(McText.translatable("chatupgrade.error.value_too_large").withStyle(McFormatting.RED));
            return 0;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setManualImageReveal(CommandSink sink, boolean enabled) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.manualImageReveal = enabled);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.manual_image.updated",
                    enabled ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off"))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setManualAudioReveal(CommandSink sink, boolean enabled) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.manualAudioReveal = enabled);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.manual_audio.updated",
                    enabled ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off"))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setManualVideoReveal(CommandSink sink, boolean enabled) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.manualVideoReveal = enabled);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.manual_video.updated",
                    enabled ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off"))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setSmoothScrollEnabled(CommandSink sink, boolean enabled) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.smoothScrollEnabled = enabled);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.smooth_scroll.updated",
                    enabled ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off"))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setDebugChatActions(CommandSink sink, boolean enabled) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.debugChatActions = enabled);
            sink.feedback(McText.translatable(
                    "chatupgrade.config.debug_actions.updated",
                    enabled ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off"))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setAudioVolumePercent(CommandSink sink, int percent) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.audioVolumePercent = percent);
            sink.feedback(McText.translatable("chatupgrade.config.audio_volume.updated", Math.clamp(percent, 1, 100))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int setVideoVolumePercent(CommandSink sink, int percent) {
        try {
            ChatClientConfigRuntime.updateAndSave(config -> config.videoVolumePercent = percent);
            sink.feedback(McText.translatable("chatupgrade.config.video_volume.updated", Math.clamp(percent, 1, 100))
                    .withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static int sendImageUrl(CommandSink sink, String url, String name) {
        if (notConnected(sink)) {
            return 0;
        }
        player().sendChat(UpgradeBracketCodec.buildSendPayload(url, name));
        return 1;
    }

    private static int sendAudioUrl(CommandSink sink, String url, String name) {
        if (notConnected(sink)) {
            return 0;
        }
        player().sendChat(UpgradeBracketCodec.buildSendPayload(url, name, InlineResourceType.AUDIO));
        return 1;
    }

    private static int sendVideoUrl(CommandSink sink, String url, String name) {
        if (notConnected(sink)) {
            return 0;
        }
        player().sendChat(UpgradeBracketCodec.buildSendPayload(url, name, InlineResourceType.VIDEO));
        return 1;
    }

    private static int uploadFromFolderPath(CommandSink sink, String path, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        String innerPath = path.trim();
        if (innerPath.isEmpty()) {
            sink.error(McText.translatable("chatupgrade.error.empty_path").withStyle(McFormatting.RED));
            return 0;
        }
        Optional<Path> image = LocalImageSources.resolveFolderOrFile(Path.of(innerPath));
        if (image.isEmpty()) {
            sink.error(McText.literal(McText.translatable("chatupgrade.error.image_not_found").getString())
                    .withStyle(McFormatting.RED));
            return 0;
        }
        Path file = image.get();
        try {
            if (rejectIfUploadTooLarge(sink, Files.size(file))) {
                return 0;
            }
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.read_file_size", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
        String displayName = displayNameArg.filter(s -> !s.isBlank()).orElseGet(() -> displayNameFromPath(file));
        byte[] bytes = readFileBytesQuiet(file);
        if (bytes == null) {
            sink.error(McText.translatable("chatupgrade.error.read_file_content").withStyle(McFormatting.RED));
            return 0;
        }
        sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
        finishUploadAndSend(sink, UploadRouter.uploadBytes(
                InlineResourceType.IMAGE, bytes, file.getFileName().toString(), MediaContentTypes.detect(bytes, file.getFileName().toString(), InlineResourceType.IMAGE)), displayName);
        return 1;
    }

    private static int uploadViaFilePicker(CommandSink sink, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        sink.feedback(McText.translatable("chatupgrade.upload.open_image_picker").withStyle(McFormatting.GRAY));
        CompletableFuture.supplyAsync(LocalImageSources::pickImageWithFileChooser)
                .thenAccept(picked -> McClient.getInstance().execute(() -> {
                    if (player() == null) {
                        return;
                    }
                    if (picked.isEmpty()) {
                        sink.feedback(McText.translatable("chatupgrade.upload.no_file_picked").withStyle(McFormatting.GRAY));
                        return;
                    }
                    Path file = picked.get();
                    try {
                        if (rejectIfUploadTooLarge(sink, Files.size(file))) {
                            return;
                        }
                    } catch (IOException e) {
                        sink.error(McText.translatable("chatupgrade.error.read_file_size", e.getMessage()).withStyle(McFormatting.RED));
                        return;
                    }
                    String displayName = displayNameArg.orElseGet(() -> displayNameFromPath(file));
                    byte[] bytes = readFileBytesQuiet(file);
                    if (bytes == null) {
                        sink.error(McText.translatable("chatupgrade.error.read_file_content").withStyle(McFormatting.RED));
                        return;
                    }
                    sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
                    finishUploadAndSend(sink, UploadRouter.uploadBytes(
                            InlineResourceType.IMAGE, bytes, file.getFileName().toString(), MediaContentTypes.detect(bytes, file.getFileName().toString(), InlineResourceType.IMAGE)), displayName);
                }));
        return 1;
    }

    private static int uploadAudioFromFolderPath(CommandSink sink, String path, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        String innerPath = path.trim();
        if (innerPath.isEmpty()) {
            sink.error(McText.translatable("chatupgrade.error.empty_path").withStyle(McFormatting.RED));
            return 0;
        }
        Optional<Path> audio = LocalImageSources.resolveAudioFolderOrFile(Path.of(innerPath));
        if (audio.isEmpty()) {
            sink.error(McText.translatable("chatupgrade.error.audio_not_found").withStyle(McFormatting.RED));
            return 0;
        }
        Path file = audio.get();
        try {
            if (rejectIfUploadTooLarge(sink, Files.size(file))) {
                return 0;
            }
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.read_file_size", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
        String displayName = displayNameArg.filter(s -> !s.isBlank()).orElseGet(() -> displayNameFromPath(file));
        byte[] bytes = readFileBytesQuiet(file);
        if (bytes == null) {
            sink.error(McText.translatable("chatupgrade.error.read_file_content").withStyle(McFormatting.RED));
            return 0;
        }
        sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
        finishUploadAndSendAudio(sink, UploadRouter.uploadBytes(
                InlineResourceType.AUDIO, bytes, file.getFileName().toString(), MediaContentTypes.detect(bytes, file.getFileName().toString(), InlineResourceType.AUDIO)), displayName);
        return 1;
    }

    private static int uploadAudioViaFilePicker(CommandSink sink, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        sink.feedback(McText.translatable("chatupgrade.upload.open_audio_picker").withStyle(McFormatting.GRAY));
        CompletableFuture.supplyAsync(LocalImageSources::pickAudioWithFileChooser)
                .thenAccept(picked -> McClient.getInstance().execute(() -> {
                    if (player() == null) {
                        return;
                    }
                    if (picked.isEmpty()) {
                        sink.feedback(McText.translatable("chatupgrade.upload.no_file_picked").withStyle(McFormatting.GRAY));
                        return;
                    }
                    Path file = picked.get();
                    try {
                        if (rejectIfUploadTooLarge(sink, Files.size(file))) {
                            return;
                        }
                    } catch (IOException e) {
                        sink.error(McText.translatable("chatupgrade.error.read_file_size", e.getMessage()).withStyle(McFormatting.RED));
                        return;
                    }
                    String displayName = displayNameArg.orElseGet(() -> displayNameFromPath(file));
                    byte[] bytes = readFileBytesQuiet(file);
                    if (bytes == null) {
                        sink.error(McText.translatable("chatupgrade.error.read_file_content").withStyle(McFormatting.RED));
                        return;
                    }
                    sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
                    finishUploadAndSendAudio(sink, UploadRouter.uploadBytes(
                            InlineResourceType.AUDIO, bytes, file.getFileName().toString(), MediaContentTypes.detect(bytes, file.getFileName().toString(), InlineResourceType.AUDIO)), displayName);
                }));
        return 1;
    }

    private static int uploadVideoFromFolderPath(CommandSink sink, String path, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        String innerPath = path.trim();
        if (innerPath.isEmpty()) {
            sink.error(McText.translatable("chatupgrade.error.empty_path").withStyle(McFormatting.RED));
            return 0;
        }
        Optional<Path> video = LocalImageSources.resolveVideoFolderOrFile(Path.of(innerPath));
        if (video.isEmpty()) {
            sink.error(McText.translatable("chatupgrade.error.video_not_found").withStyle(McFormatting.RED));
            return 0;
        }
        Path file = video.get();
        try {
            if (rejectIfUploadTooLarge(sink, Files.size(file))) {
                return 0;
            }
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.read_file_size", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
        String displayName = displayNameArg.filter(s -> !s.isBlank()).orElseGet(() -> displayNameFromPath(file));
        byte[] bytes = readFileBytesQuiet(file);
        if (bytes == null) {
            sink.error(McText.translatable("chatupgrade.error.read_file_content").withStyle(McFormatting.RED));
            return 0;
        }
        sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
        finishUploadAndSendVideo(sink, UploadRouter.uploadBytes(
                InlineResourceType.VIDEO, bytes, file.getFileName().toString(), MediaContentTypes.detect(bytes, file.getFileName().toString(), InlineResourceType.VIDEO)), displayName);
        return 1;
    }

    private static int uploadVideoViaFilePicker(CommandSink sink, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        sink.feedback(McText.translatable("chatupgrade.upload.open_video_picker").withStyle(McFormatting.GRAY));
        CompletableFuture.supplyAsync(LocalImageSources::pickVideoWithFileChooser)
                .thenAccept(picked -> McClient.getInstance().execute(() -> {
                    if (player() == null) {
                        return;
                    }
                    if (picked.isEmpty()) {
                        sink.feedback(McText.translatable("chatupgrade.upload.no_file_picked").withStyle(McFormatting.GRAY));
                        return;
                    }
                    Path file = picked.get();
                    try {
                        if (rejectIfUploadTooLarge(sink, Files.size(file))) {
                            return;
                        }
                    } catch (IOException e) {
                        sink.error(McText.translatable("chatupgrade.error.read_file_size", e.getMessage()).withStyle(McFormatting.RED));
                        return;
                    }
                    String displayName = displayNameArg.orElseGet(() -> displayNameFromPath(file));
                    byte[] bytes = readFileBytesQuiet(file);
                    if (bytes == null) {
                        sink.error(McText.translatable("chatupgrade.error.read_file_content").withStyle(McFormatting.RED));
                        return;
                    }
                    sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
                    finishUploadAndSendVideo(sink, UploadRouter.uploadBytes(
                            InlineResourceType.VIDEO, bytes, file.getFileName().toString(), MediaContentTypes.detect(bytes, file.getFileName().toString(), InlineResourceType.VIDEO)), displayName);
                }));
        return 1;
    }

    private static int uploadFromClipboard(CommandSink sink, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        Optional<byte[]> png = LocalImageSources.readClipboardImagePngBytes();
        if (png.isEmpty()) {
            sink.error(McText.translatable("chatupgrade.error.clipboard_no_image").withStyle(McFormatting.RED));
            return 0;
        }
        if (rejectIfUploadTooLarge(sink, png.get().length)) {
            return 0;
        }
        String displayName = displayNameArg.filter(s -> !s.isBlank())
                .orElse(McText.translatable("chatupgrade.upload.default_name.paste").getString());
        sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
        finishUploadAndSend(sink, UploadRouter.uploadBytes(InlineResourceType.IMAGE, png.get(), "paste.png", "image/png"), displayName);
        return 1;
    }

    private static void finishUploadAndSend(CommandSink sink, CompletableFuture<Optional<String>> uploadFuture, String displayName) {
        uploadFuture.thenAccept(urlOpt -> McClient.getInstance().execute(() -> {
            if (player() == null) {
                return;
            }
            if (urlOpt.isEmpty()) {
                sink.error(uploadFailedMessage(McText.translatable("chatupgrade.upload.action.upload").getString()));
                return;
            }
            String url = urlOpt.get();
            player().sendChat(UpgradeBracketCodec.buildSendPayload(url, displayName));
            sink.feedback(McText.translatable("chatupgrade.upload.sent", url).withStyle(McFormatting.GREEN));
        }));
    }

    private static void finishUploadAndSendAudio(CommandSink sink, CompletableFuture<Optional<String>> uploadFuture, String displayName) {
        uploadFuture.thenAccept(urlOpt -> McClient.getInstance().execute(() -> {
            if (player() == null) {
                return;
            }
            if (urlOpt.isEmpty()) {
                sink.error(uploadFailedMessage(McText.translatable("chatupgrade.upload.action.audio_upload").getString()));
                return;
            }
            String url = urlOpt.get();
            player().sendChat(UpgradeBracketCodec.buildSendPayload(url, displayName, InlineResourceType.AUDIO));
            sink.feedback(McText.translatable("chatupgrade.upload.audio_sent", url).withStyle(McFormatting.GREEN));
        }));
    }

    private static void finishUploadAndSendVideo(CommandSink sink, CompletableFuture<Optional<String>> uploadFuture, String displayName) {
        uploadFuture.thenAccept(urlOpt -> McClient.getInstance().execute(() -> {
            if (player() == null) {
                return;
            }
            if (urlOpt.isEmpty()) {
                sink.error(uploadFailedMessage(McText.translatable("chatupgrade.upload.action.video_upload").getString()));
                return;
            }
            String url = urlOpt.get();
            player().sendChat(UpgradeBracketCodec.buildSendPayload(url, displayName, InlineResourceType.VIDEO));
            sink.feedback(McText.translatable("chatupgrade.upload.video_sent", url).withStyle(McFormatting.GREEN));
        }));
    }

    private static String displayNameFromPath(Path file) {
        String fn = file.getFileName().toString();
        int dot = fn.lastIndexOf('.');
        return dot > 0 ? fn.substring(0, dot) : fn;
    }

    private static boolean rejectIfUploadTooLarge(CommandSink sink, long sizeBytes) {
        int max = ChatUpgradeConfig.get().maxUploadBytes;
        if (sizeBytes <= max) {
            return false;
        }
        sink.error(McText.translatable(
                "chatupgrade.upload.too_large",
                ChatUpgradeConfig.formatBytesHuman(max),
                ChatUpgradeConfig.formatBytesHuman(sizeBytes))
                .withStyle(McFormatting.RED));
        return true;
    }

    private static String uploadHint() {
        ChatUpgradeConfig.UploadMode mode = ChatUpgradeConfig.get().uploadMode;
        boolean serverCap = ServerMediaClient.capability().enabled();
        return switch (mode) {
            case THIRD_PARTY -> McText.translatable("chatupgrade.upload.hint.third_party").getString();
            case SERVER -> McText.translatable("chatupgrade.upload.hint.server").getString();
            case AUTO -> serverCap
                    ? McText.translatable("chatupgrade.upload.hint.server").getString()
                    : McText.translatable("chatupgrade.upload.hint.third_party").getString();
        };
    }

    private static McText uploadFailedMessage(String actionLabel) {
        ChatUpgradeConfig.UploadMode mode = ChatUpgradeConfig.get().uploadMode;
        boolean serverAttempted = switch (mode) {
            case SERVER -> true;
            case AUTO -> ServerMediaClient.capability().enabled();
            case THIRD_PARTY -> false;
        };
        if (!serverAttempted) {
            return McText.translatable("chatupgrade.upload.failed.third_party", actionLabel).withStyle(McFormatting.RED);
        }
        McText tail = McText.translatable("chatupgrade.upload.switch_to_third")
                .withStyle(McStyle.EMPTY
                        .withColor(McFormatting.YELLOW)
                        .withUnderlined(true)
                        .withClickEvent(McClickEvent.suggestCommand("/chatupgrade config uploadmode third"))
                        .withHoverEvent(McHoverEvent.showText(McText.translatable("chatupgrade.upload.switch_to_third.hover"))));
        return McText.translatable("chatupgrade.upload.failed.server", actionLabel)
                .withStyle(McFormatting.RED)
                .append(tail);
    }

    private static @Nullable byte[] readFileBytesQuiet(Path file) {
        try {
            return Files.readAllBytes(file);
        } catch (Exception e) {
            return null;
        }
    }
}
