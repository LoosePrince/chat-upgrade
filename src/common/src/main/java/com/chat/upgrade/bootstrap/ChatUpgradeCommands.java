package com.chat.upgrade.bootstrap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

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

        private LiteralArgumentBuilder<S> sendCommand(String name, InlineResourceType type) {
            return lit(name).then(arg("url", StringArgumentType.string())
                    .executes(ctx -> sendUrl(sink(ctx), type,
                            StringArgumentType.getString(ctx, "url"),
                            McText.translatable(typeKey(type)).getString()))
                    .then(arg("name", StringArgumentType.greedyString())
                            .executes(ctx -> sendUrl(sink(ctx), type,
                                    StringArgumentType.getString(ctx, "url"),
                                    StringArgumentType.getString(ctx, "name")))));
        }

        private LiteralArgumentBuilder<S> boolConfigCommand(String name, BoolConfigHandler handler) {
            return lit(name).then(arg("enabled", BoolArgumentType.bool())
                    .executes(ctx -> handler.run(sink(ctx), BoolArgumentType.getBool(ctx, "enabled"))));
        }

        private LiteralArgumentBuilder<S> volumeConfigCommand(String name, VolumeConfigHandler handler) {
            return lit(name).then(arg("percent", IntegerArgumentType.integer(1, 100))
                    .executes(ctx -> handler.run(sink(ctx), IntegerArgumentType.getInteger(ctx, "percent"))));
        }

        private LiteralArgumentBuilder<S> uploadCommand(String name, InlineResourceType type, boolean allowPaste) {
            LiteralArgumentBuilder<S> command = lit(name)
                    .then(lit("folder")
                            .then(arg("path", StringArgumentType.string())
                                    .executes(ctx -> uploadFromFolderPath(sink(ctx), type,
                                            StringArgumentType.getString(ctx, "path"),
                                            Optional.empty()))
                                    .then(arg("name", StringArgumentType.greedyString())
                                            .executes(ctx -> uploadFromFolderPath(sink(ctx), type,
                                                    StringArgumentType.getString(ctx, "path"),
                                                    Optional.of(StringArgumentType.getString(ctx, "name")))))))
                    .then(lit("pick")
                            .executes(ctx -> uploadViaFilePicker(sink(ctx), type, Optional.empty()))
                            .then(arg("name", StringArgumentType.greedyString())
                                    .executes(ctx -> uploadViaFilePicker(sink(ctx), type,
                                            Optional.of(StringArgumentType.getString(ctx, "name"))))));
            if (allowPaste) {
                command = command.then(lit("paste")
                        .executes(ctx -> uploadFromClipboard(sink(ctx), Optional.empty()))
                        .then(arg("name", StringArgumentType.greedyString())
                                .executes(ctx -> uploadFromClipboard(sink(ctx),
                                        Optional.of(StringArgumentType.getString(ctx, "name"))))));
            }
            return command;
        }

        LiteralArgumentBuilder<S> root() {
            return lit("chatupgrade")
                    .then(sendCommand("send", InlineResourceType.IMAGE))
                    .then(sendCommand("sendaudio", InlineResourceType.AUDIO))
                    .then(sendCommand("sendvideo", InlineResourceType.VIDEO))
                    .then(uploadCommand("upload", InlineResourceType.IMAGE, true))
                    .then(uploadCommand("uploadaudio", InlineResourceType.AUDIO, false))
                    .then(uploadCommand("uploadvideo", InlineResourceType.VIDEO, false))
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
                            .then(boolConfigCommand("ci", ChatUpgradeCommands::setCiCompatibility))
                            .then(boolConfigCommand("manual", ChatUpgradeCommands::setManualImageReveal))
                            .then(boolConfigCommand("manualaudio", ChatUpgradeCommands::setManualAudioReveal))
                            .then(boolConfigCommand("manualvideo", ChatUpgradeCommands::setManualVideoReveal))
                            .then(boolConfigCommand("smoothscroll", ChatUpgradeCommands::setSmoothScrollEnabled))
                            .then(boolConfigCommand("debugactions", ChatUpgradeCommands::setDebugChatActions))
                            .then(lit("reload")
                                    .executes(ctx -> reloadConfig(sink(ctx))))
                            .then(volumeConfigCommand("audiovolume", ChatUpgradeCommands::setAudioVolumePercent))
                            .then(volumeConfigCommand("videovolume", ChatUpgradeCommands::setVideoVolumePercent))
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
        return saveConfig(sink, config -> config.ciCompatibility = enabled,
                McText.translatable(
                        "chatupgrade.config.ci.updated",
                        enabled ? McText.literal(UpgradeBracketCodec.WIRE_TAG_CI_COMPAT)
                                : McText.literal(UpgradeBracketCodec.WIRE_TAG_NATIVE)));
    }

    private static int setUploadMode(CommandSink sink, String modeRaw) {
        ChatUpgradeConfig.UploadMode mode = parseUploadMode(modeRaw);
        if (mode == null) {
            sink.error(McText.translatable("chatupgrade.config.upload_mode.invalid", modeRaw).withStyle(McFormatting.RED));
            return 0;
        }
        return saveConfig(sink, config -> config.uploadMode = mode,
                McText.translatable("chatupgrade.config.upload_mode.updated", mode.name()));
    }

    private static int setChatInputMode(CommandSink sink, ChatUpgradeConfig.ChatInputMode mode) {
        return saveConfig(sink, config -> config.chatInputMode = mode,
                McText.translatable("chatupgrade.config.input_mode.updated", chatInputModeLabel(mode)));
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
                onOff(cfg.manualImageReveal),
                onOff(cfg.manualAudioReveal),
                onOff(cfg.manualVideoReveal),
                cfg.audioVolumePercent,
                cfg.videoVolumePercent,
                ChatUpgradeConfig.formatBytesHuman(cfg.maxReceiveBytes),
                ChatUpgradeConfig.formatBytesHuman(cfg.maxUploadBytes),
                chatInputModeLabel(cfg.chatInputMode))
                .withStyle(McFormatting.GREEN));
        return 1;
    }

    private static int setMaxReceiveMebibytes(CommandSink sink, int mebibytes) {
        return setMaxTransferMebibytes(sink, mebibytes, "chatupgrade.config.max_receive.updated",
                (config, bytes) -> config.maxReceiveBytes = bytes);
    }

    private static int setMaxUploadMebibytes(CommandSink sink, int mebibytes) {
        return setMaxTransferMebibytes(sink, mebibytes, "chatupgrade.config.max_upload.updated",
                (config, bytes) -> config.maxUploadBytes = bytes);
    }

    private static int setMaxTransferMebibytes(
            CommandSink sink,
            int mebibytes,
            String feedbackKey,
            BiConsumer<ChatUpgradeConfig, Integer> setter) {
        int bytes;
        try {
            bytes = Math.multiplyExact(mebibytes, 1024 * 1024);
        } catch (ArithmeticException e) {
            sink.error(McText.translatable("chatupgrade.error.value_too_large").withStyle(McFormatting.RED));
            return 0;
        }
        return saveConfig(sink, config -> setter.accept(config, bytes),
                McText.translatable(feedbackKey, mebibytes, ChatUpgradeConfig.formatBytesHuman(bytes)));
    }

    private static int setManualImageReveal(CommandSink sink, boolean enabled) {
        return saveConfig(sink, config -> config.manualImageReveal = enabled,
                McText.translatable("chatupgrade.config.manual_image.updated", onOff(enabled)));
    }

    private static int setManualAudioReveal(CommandSink sink, boolean enabled) {
        return saveConfig(sink, config -> config.manualAudioReveal = enabled,
                McText.translatable("chatupgrade.config.manual_audio.updated", onOff(enabled)));
    }

    private static int setManualVideoReveal(CommandSink sink, boolean enabled) {
        return saveConfig(sink, config -> config.manualVideoReveal = enabled,
                McText.translatable("chatupgrade.config.manual_video.updated", onOff(enabled)));
    }

    private static int setSmoothScrollEnabled(CommandSink sink, boolean enabled) {
        return saveConfig(sink, config -> config.smoothScrollEnabled = enabled,
                McText.translatable("chatupgrade.config.smooth_scroll.updated", onOff(enabled)));
    }

    private static int setDebugChatActions(CommandSink sink, boolean enabled) {
        return saveConfig(sink, config -> config.debugChatActions = enabled,
                McText.translatable("chatupgrade.config.debug_actions.updated", onOff(enabled)));
    }

    private static int setAudioVolumePercent(CommandSink sink, int percent) {
        int clamped = Math.clamp(percent, 1, 100);
        return saveConfig(sink, config -> config.audioVolumePercent = clamped,
                McText.translatable("chatupgrade.config.audio_volume.updated", clamped));
    }

    private static int setVideoVolumePercent(CommandSink sink, int percent) {
        int clamped = Math.clamp(percent, 1, 100);
        return saveConfig(sink, config -> config.videoVolumePercent = clamped,
                McText.translatable("chatupgrade.config.video_volume.updated", clamped));
    }

    private static int saveConfig(CommandSink sink, Consumer<ChatUpgradeConfig> mutation, McText feedback) {
        try {
            ChatClientConfigRuntime.updateAndSave(mutation);
            sink.feedback(feedback.withStyle(McFormatting.GREEN));
            return 1;
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.write_config", e.getMessage()).withStyle(McFormatting.RED));
            return 0;
        }
    }

    private static McText onOff(boolean enabled) {
        return enabled ? McText.translatable("chatupgrade.common.on") : McText.translatable("chatupgrade.common.off");
    }

    private static int sendUrl(CommandSink sink, InlineResourceType type, String url, String name) {
        if (notConnected(sink)) {
            return 0;
        }
        player().sendChat(UpgradeBracketCodec.buildSendPayload(url, name, type));
        return 1;
    }

    private static String typeKey(InlineResourceType type) {
        return switch (type) {
            case IMAGE -> "chatupgrade.type.image";
            case AUDIO -> "chatupgrade.type.audio";
            case VIDEO -> "chatupgrade.type.video";
        };
    }

    private static int uploadFromFolderPath(CommandSink sink, InlineResourceType type, String path, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        String innerPath = path.trim();
        if (innerPath.isEmpty()) {
            sink.error(McText.translatable("chatupgrade.error.empty_path").withStyle(McFormatting.RED));
            return 0;
        }
        Optional<Path> resolved = resolveLocal(type, Path.of(innerPath));
        if (resolved.isEmpty()) {
            sink.error(McText.literal(McText.translatable(notFoundKey(type)).getString())
                    .withStyle(McFormatting.RED));
            return 0;
        }
        Path file = resolved.get();
        if (!validateUploadFile(sink, file)) {
            return 0;
        }
        String displayName = displayNameArg.filter(s -> !s.isBlank()).orElseGet(() -> displayNameFromPath(file));
        byte[] bytes = readFileBytesQuiet(file);
        if (bytes == null) {
            sink.error(McText.translatable("chatupgrade.error.read_file_content").withStyle(McFormatting.RED));
            return 0;
        }
        sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
        finishUploadAndSend(sink, type, uploadFile(type, bytes, file), displayName);
        return 1;
    }

    private static int uploadViaFilePicker(CommandSink sink, InlineResourceType type, Optional<String> displayNameArg) {
        if (notConnected(sink)) {
            return 0;
        }
        sink.feedback(McText.translatable(pickerKey(type)).withStyle(McFormatting.GRAY));
        CompletableFuture.supplyAsync(() -> pickLocal(type))
                .thenAccept(picked -> McClient.getInstance().execute(() -> {
                    if (player() == null) {
                        return;
                    }
                    if (picked.isEmpty()) {
                        sink.feedback(McText.translatable("chatupgrade.upload.no_file_picked").withStyle(McFormatting.GRAY));
                        return;
                    }
                    Path file = picked.get();
                    if (!validateUploadFile(sink, file)) {
                        return;
                    }
                    String displayName = displayNameArg.orElseGet(() -> displayNameFromPath(file));
                    byte[] bytes = readFileBytesQuiet(file);
                    if (bytes == null) {
                        sink.error(McText.translatable("chatupgrade.error.read_file_content").withStyle(McFormatting.RED));
                        return;
                    }
                    sink.feedback(McText.literal(uploadHint()).withStyle(McFormatting.GRAY));
                    finishUploadAndSend(sink, type, uploadFile(type, bytes, file), displayName);
                }));
        return 1;
    }

    private static CompletableFuture<Optional<String>> uploadFile(InlineResourceType type, byte[] bytes, Path file) {
        String fileName = file.getFileName().toString();
        return UploadRouter.uploadBytes(type, bytes, fileName, MediaContentTypes.detect(bytes, fileName, type));
    }

    private static boolean validateUploadFile(CommandSink sink, Path file) {
        try {
            return !rejectIfUploadTooLarge(sink, Files.size(file));
        } catch (IOException e) {
            sink.error(McText.translatable("chatupgrade.error.read_file_size", e.getMessage()).withStyle(McFormatting.RED));
            return false;
        }
    }

    private static Optional<Path> resolveLocal(InlineResourceType type, Path path) {
        return switch (type) {
            case IMAGE -> LocalImageSources.resolveFolderOrFile(path);
            case AUDIO -> LocalImageSources.resolveAudioFolderOrFile(path);
            case VIDEO -> LocalImageSources.resolveVideoFolderOrFile(path);
        };
    }

    private static Optional<Path> pickLocal(InlineResourceType type) {
        return switch (type) {
            case IMAGE -> LocalImageSources.pickImageWithFileChooser();
            case AUDIO -> LocalImageSources.pickAudioWithFileChooser();
            case VIDEO -> LocalImageSources.pickVideoWithFileChooser();
        };
    }

    private static String notFoundKey(InlineResourceType type) {
        return switch (type) {
            case IMAGE -> "chatupgrade.error.image_not_found";
            case AUDIO -> "chatupgrade.error.audio_not_found";
            case VIDEO -> "chatupgrade.error.video_not_found";
        };
    }

    private static String pickerKey(InlineResourceType type) {
        return switch (type) {
            case IMAGE -> "chatupgrade.upload.open_image_picker";
            case AUDIO -> "chatupgrade.upload.open_audio_picker";
            case VIDEO -> "chatupgrade.upload.open_video_picker";
        };
    }

    private static String uploadActionKey(InlineResourceType type) {
        return switch (type) {
            case IMAGE -> "chatupgrade.upload.action.upload";
            case AUDIO -> "chatupgrade.upload.action.audio_upload";
            case VIDEO -> "chatupgrade.upload.action.video_upload";
        };
    }

    private static String uploadSentKey(InlineResourceType type) {
        return switch (type) {
            case IMAGE -> "chatupgrade.upload.sent";
            case AUDIO -> "chatupgrade.upload.audio_sent";
            case VIDEO -> "chatupgrade.upload.video_sent";
        };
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
        finishUploadAndSend(sink, InlineResourceType.IMAGE, UploadRouter.uploadBytes(InlineResourceType.IMAGE, png.get(), "paste.png", "image/png"), displayName);
        return 1;
    }

    private static void finishUploadAndSend(CommandSink sink, InlineResourceType type, CompletableFuture<Optional<String>> uploadFuture, String displayName) {
        uploadFuture.thenAccept(urlOpt -> McClient.getInstance().execute(() -> {
            if (player() == null) {
                return;
            }
            if (urlOpt.isEmpty()) {
                sink.error(uploadFailedMessage(McText.translatable(uploadActionKey(type)).getString()));
                return;
            }
            String url = urlOpt.get();
            player().sendChat(UpgradeBracketCodec.buildSendPayload(url, displayName, type));
            sink.feedback(McText.translatable(uploadSentKey(type), url).withStyle(McFormatting.GREEN));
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

    @FunctionalInterface
    private interface BoolConfigHandler {
        int run(CommandSink sink, boolean enabled);
    }

    @FunctionalInterface
    private interface VolumeConfigHandler {
        int run(CommandSink sink, int percent);
    }
}
