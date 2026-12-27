package com.chat.upgrade.feature.chat;

import com.chat.upgrade.ChatUpgrade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;

import com.chat.upgrade.protocol.ServerMediaUrl;
import com.chat.upgrade.bootstrap.ChatUpgradeConfig;
import com.chat.upgrade.bootstrap.ChatUpgradeFormatters;
import com.chat.upgrade.feature.media.audio.AudioEntry;
import com.chat.upgrade.feature.media.audio.AudioLoader;
import com.chat.upgrade.feature.media.audio.AudioPlayerService;
import com.chat.upgrade.feature.media.image.ImageEntry;
import com.chat.upgrade.feature.media.image.ImageLoader;
import com.chat.upgrade.feature.media.model.MediaFailureKind;
import com.chat.upgrade.feature.media.model.InlineResourceType;
import com.chat.upgrade.feature.media.model.RichAttachment;
import com.chat.upgrade.feature.net.servermedia.ServerMediaClient;
import com.chat.upgrade.feature.media.video.VideoEntry;
import com.chat.upgrade.feature.media.video.VideoLoader;
import com.chat.upgrade.feature.media.video.VideoPlayerService;

import com.chat.upgrade.api.mc.text.McFormatting;
import com.chat.upgrade.api.mc.client.McI18n;
import com.chat.upgrade.api.mc.text.McClickEvent;
import com.chat.upgrade.api.mc.text.McText;
import com.chat.upgrade.api.mc.text.McHoverEvent;
import com.chat.upgrade.api.mc.text.McStyle;
import com.chat.upgrade.api.mc.text.McFormattedText;

/**
 * Encodes and decodes bracketed URL payloads {@code [[tag,url=…]]} for chat.
 */
public final class UpgradeBracketCodec {
    /** Standard Chat Upgrade bracket tag for outgoing messages. */
    public static final String WIRE_TAG_NATIVE = "ChatUpgrade";

    /** Supported CICode bracket tag used when {@link ChatUpgradeConfig#ciCompatibility} is enabled. */
    public static final String WIRE_TAG_CI_COMPAT = "CICode";

    /**
     * Shown when the URL payload was replaced in chat ({@link #buildPlaceholder})
     * but the resource could not be loaded.
     * Used by
     * {@link #replaceVisiblePlaceholderWithLoadFailed(McFormattedText)} on
     * HUD lines.
     */
    public static final String LOAD_FAILED_VISIBLE = McI18n.get("chatupgrade.visible.image.load_failed");
    public static final String AUDIO_LOAD_FAILED_VISIBLE = McI18n.get("chatupgrade.visible.audio.load_failed");
    public static final String VIDEO_LOAD_FAILED_VISIBLE = McI18n.get("chatupgrade.visible.video.load_failed");

    /**
     * Shown when the remote image exceeds
     * {@link ChatUpgradeConfig#maxReceiveBytes}.
     */
    public static final String IMAGE_OVERSIZE_VISIBLE = McI18n.get("chatupgrade.visible.image.oversize");
    public static final String AUDIO_OVERSIZE_VISIBLE = McI18n.get("chatupgrade.visible.audio.oversize");
    public static final String VIDEO_OVERSIZE_VISIBLE = McI18n.get("chatupgrade.visible.video.oversize");

    private static final Pattern BRACKET_PAYLOAD = Pattern.compile(
            "\\[\\[(ChatUpgrade|CICode),([^\\]]+)\\]\\]");

    private static final Pattern BRACKET_PAYLOAD_LOOSE = Pattern.compile(
            "\\[\\[(?:ChatUpgrade|CICode),url=[^\\]]+(?:,[^\\]]+)?\\]\\]");

    /**
     * Matches image/audio placeholders and fullwidth-colon variants after wrapping
     * / font shaping.
     */
    private static final Pattern VISIBLE_PLACEHOLDER = Pattern.compile("\\[(?:.+?)[:：]\\s*[^\\]]+\\]");

    private UpgradeBracketCodec() {
    }

    public record DecodedBracket(
            McText modified,
            List<RichAttachment> attachments) {
        public DecodedBracket {
            attachments = List.copyOf(attachments == null ? List.of() : attachments);
        }

        public Optional<RichAttachment> attachment() {
            return attachments.stream().findFirst();
        }

        public boolean hasUrl() {
            return attachments.stream().anyMatch(RichAttachment::hasRenderableUrl);
        }

        public @Nullable String url() {
            return attachment().map(RichAttachment::urlOrNull).orElse(null);
        }

        public @Nullable String name() {
            return attachment().map(RichAttachment::displayName).orElse(null);
        }

        public InlineResourceType resourceType() {
            return attachment().map(RichAttachment::type).orElse(InlineResourceType.IMAGE);
        }
    }

    public static DecodedBracket decodeIncoming(McText original) {
        McText modified = original;
        List<RichAttachment> attachments = new ArrayList<>();
        Matcher matcher = BRACKET_PAYLOAD.matcher(buildFullText(original));
        while (matcher.find()) {
            Map<String, String> attributes = parsePayloadAttributes(matcher.group(2));
            String url = attributes.getOrDefault("url", "").trim();
            if (url.isBlank()) {
                continue;
            }
            InlineResourceType type = InlineResourceType.fromWire(attributes.get("type"));
            String defaultName = switch (type) {
                case IMAGE -> McI18n.get("chatupgrade.type.image");
                case AUDIO -> McI18n.get("chatupgrade.type.audio");
                case VIDEO -> McI18n.get("chatupgrade.type.video");
            };
            String name = attributes.getOrDefault("name", defaultName).trim();
            RichAttachment attachment = resolveIncomingAttachment(url, name, type);
            modified = replaceMatchedPayload(modified, matcher.group(0), attachment);
            attachments.add(attachment);
        }
        return new DecodedBracket(modified, attachments);
    }

    private static RichAttachment resolveIncomingAttachment(String url, String name, InlineResourceType type) {
        Optional<RichAttachment> cachedAttachment = ServerMediaClient.cachedAttachmentForUrl(url)
                .map(RichAttachment::fromStructured);
        if (cachedAttachment.isPresent()) {
            return cachedAttachment.get();
        }
        ServerMediaClient.requestAttachmentForUrlIfNeeded(url);
        return RichAttachment.bracketProtocol(url, name, type);
    }

    private static McText replaceMatchedPayload(
            McText component,
            String exactPayload,
            RichAttachment attachment) {
        String name = attachment.displayName();
        String url = attachment.urlOrNull();
        InlineResourceType type = attachment.type();
        String probe = buildFullText(component);
        if (!probe.contains("[[" + WIRE_TAG_NATIVE) && !probe.contains("[[" + WIRE_TAG_CI_COMPAT)) {
            return component;
        }

        List<StyledRun> runs = collectStyledRuns(component, McStyle.EMPTY);
        if (runs.isEmpty()) {
            return replaceMatchedPayloadFlatten(component, probe, exactPayload, name, url, type);
        }

        StringBuilder joined = new StringBuilder();
        for (StyledRun run : runs) {
            joined.append(run.text);
        }
        String fullText = joined.toString();

        int replaceStart = fullText.indexOf(exactPayload);
        int replaceEnd;
        if (replaceStart >= 0) {
            replaceEnd = replaceStart + exactPayload.length();
        } else {
            Matcher fm = BRACKET_PAYLOAD_LOOSE.matcher(fullText);
            if (!fm.find()) {
                return component;
            }
            replaceStart = fm.start();
            replaceEnd = fm.end();
        }

        McText out = McText.empty().withStyle(component.getStyle());
        boolean inserted = false;
        int g = 0;
        for (StyledRun run : runs) {
            int rb = g;
            int re = g + run.text.length();
            g = re;

            if (re <= replaceStart) {
                appendStyledFragment(out, run.style, run.text);
                continue;
            }
            if (rb >= replaceEnd) {
                appendStyledFragment(out, run.style, run.text);
                continue;
            }
            if (rb < replaceStart) {
                appendStyledFragment(out, run.style, run.text.substring(0, replaceStart - rb));
            }
            if (!inserted) {
                out.append(buildPlaceholderComponent(type, name, url));
                inserted = true;
            }
            if (re > replaceEnd) {
                appendStyledFragment(out, run.style, run.text.substring(replaceEnd - rb));
            }
        }

        if (!inserted) {
            return replaceMatchedPayloadFlatten(component, fullText, exactPayload, name, url, type);
        }
        return out;
    }

    /**
     * Fallback when structured visit yields no runs (e.g. unusual {@link McText}
     * types).
     */
    private static McText replaceMatchedPayloadFlatten(
            McText component,
            String fullText,
            String exactPayload,
            String name,
            String url,
            InlineResourceType type) {
        String replaced = fullText.replace(exactPayload, buildPlaceholder(type, name));
        if (replaced.equals(fullText)) {
            replaced = BRACKET_PAYLOAD_LOOSE.matcher(fullText)
                    .replaceFirst(Matcher.quoteReplacement(buildPlaceholder(type, name)));
        }
        return McText.literal(replaced).withStyle(component.getStyle());
    }

    private static Map<String, String> parsePayloadAttributes(String attrs) {
        Map<String, String> out = new HashMap<>();
        for (String token : attrs.split(",")) {
            int eq = token.indexOf('=');
            if (eq <= 0 || eq >= token.length() - 1) {
                continue;
            }
            String k = token.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String v = token.substring(eq + 1).trim();
            if (!k.isBlank() && !v.isBlank()) {
                out.put(k, v);
            }
        }
        return out;
    }

    private record StyledRun(McStyle style, String text) {
    }

    /**
     * Depth-first plain-text segments in the same order as
     * {@link #buildFullText(McText)}, each with the effective
     * style used when that substring is drawn.
     */
    private static List<StyledRun> collectStyledRuns(McText c, McStyle inherited) {
        List<StyledRun> out = new ArrayList<>();
        collectStyledRunsInto(c, inherited, out);
        return out;
    }

    private static void collectStyledRunsInto(McText c, McStyle inherited, List<StyledRun> out) {
        McStyle here = inherited.applyTo(c.getStyle());
        c.visit( (st, text) -> {
            if (!text.isEmpty()) {
                out.add(new StyledRun(here.applyTo(st), text));
            }
            return Optional.empty();
        }, here);
        for (McText sibling : c.getSiblings()) {
            collectStyledRunsInto(sibling, here, out);
        }
    }

    private static void appendStyledFragment(McText out, McStyle style, String fragment) {
        if (fragment.isEmpty()) {
            return;
        }
        McText bit = McText.literal(fragment);
        if (!style.isEmpty()) {
            bit.setStyle(style);
        }
        out.append(bit);
    }

    private static String buildFullText(McText component) {
        StringBuilder sb = new StringBuilder();
        component.visit( s -> {
            sb.append(s);
            return Optional.empty();
        });
        return sb.toString();
    }

    public static McText buildPlaceholderComponent(InlineResourceType type, String name, String imageUrl) {
        McStyle style = McStyle.EMPTY.withColor(McFormatting.AQUA).withItalic(true)
                .withHoverEvent(McHoverEvent.showText(McText.literal(buildLabelHoverText(type, name, imageUrl))));
        boolean manualRevealEnabled = switch (type) {
            case IMAGE -> ChatUpgradeConfig.get().manualImageReveal;
            case AUDIO -> ChatUpgradeConfig.get().manualAudioReveal;
            case VIDEO -> ChatUpgradeConfig.get().manualVideoReveal;
        };
        if (imageUrl != null && !imageUrl.isBlank()) {
            String actionText = manualRevealEnabled
                    ? switch (type) {
                        case IMAGE -> McI18n.get("chatupgrade.placeholder.click_reload_image");
                        case AUDIO -> McI18n.get("chatupgrade.placeholder.click_reload_audio");
                        case VIDEO -> McI18n.get("chatupgrade.placeholder.click_reload_video");
                    }
                    : McI18n.get("chatupgrade.placeholder.click_force_reload");
            style = style.withUnderlined(true)
                    .withClickEvent(ManualRevealClickEvent.forResource(type, imageUrl))
                    .withHoverEvent(McHoverEvent.showText(
                            McText.literal(actionText + "\n" + buildLabelHoverText(type, name, imageUrl))));
        }
        String label = switch (type) {
            case IMAGE -> McI18n.get("chatupgrade.type.image");
            case AUDIO -> McI18n.get("chatupgrade.type.audio");
            case VIDEO -> McI18n.get("chatupgrade.type.video");
        };
        McText left = McText.literal("[" + label + ": " + name + "]").withStyle(style);
        McText urlToken = McText.literal(" [url]").withStyle(buildUrlTokenStyle(imageUrl));
        return left.append(urlToken);
    }

    private static String buildPlaceholder(InlineResourceType type, String name) {
        String label = switch (type) {
            case IMAGE -> McI18n.get("chatupgrade.type.image");
            case AUDIO -> McI18n.get("chatupgrade.type.audio");
            case VIDEO -> McI18n.get("chatupgrade.type.video");
        };
        return "[" + label + ": " + name + "] [url]";
    }

    private static McStyle buildUrlTokenStyle(String url) {
        McStyle style = McStyle.EMPTY.withColor(McFormatting.GRAY).withUnderlined(true).withItalic(false)
                .withHoverEvent(McHoverEvent.showText(McText.translatable("chatupgrade.hover.open_url", (url == null ? "" : url))));
        if (url == null || url.isBlank()) {
            return style;
        }
        try {
            return style.withClickEvent(McClickEvent.openUrl(url));
        } catch (Exception e) {
            return style;
        }
    }

    private static String buildLabelHoverText(InlineResourceType type, String name, String url) {
        String typeText = switch (type) {
            case IMAGE -> McI18n.get("chatupgrade.type.image");
            case AUDIO -> McI18n.get("chatupgrade.type.audio");
            case VIDEO -> McI18n.get("chatupgrade.type.video");
        };
        String currentWireTag = ChatUpgradeConfig.get().ciCompatibility ? WIRE_TAG_CI_COMPAT : WIRE_TAG_NATIVE;
        String receiveLimit = ChatUpgradeConfig.formatBytesHuman(ChatUpgradeConfig.get().maxReceiveBytes);
        StringBuilder sb = new StringBuilder();
        sb.append(McI18n.get("chatupgrade.hover.resource_type")).append(": ").append(typeText).append('\n');
        sb.append(McI18n.get("chatupgrade.hover.display_name")).append(": ")
                .append(name == null || name.isBlank() ? McI18n.get("chatupgrade.common.na") : name).append('\n');
        sb.append(McI18n.get("chatupgrade.hover.url")).append(": ")
                .append(url == null || url.isBlank() ? McI18n.get("chatupgrade.common.na") : url).append('\n');
        if (type == InlineResourceType.IMAGE) {
            sb.append(McI18n.get("chatupgrade.hover.parse_mode")).append(": ").append(currentWireTag).append('\n');
        }
        sb.append(McI18n.get("chatupgrade.hover.receive_limit")).append(": ").append(receiveLimit).append('\n');
        appendResourceDetails(sb, type, url);
        sb.append(McI18n.get("chatupgrade.hover.interaction")).append(":\n");
        sb.append(" - ").append(McI18n.get("chatupgrade.hover.interaction.open_url")).append('\n');
        sb.append(" - ").append(McI18n.get("chatupgrade.hover.interaction.hover_preview"));
        return sb.toString();
    }

    private static void appendResourceDetails(StringBuilder sb, InlineResourceType type, String url) {
        if (url == null || url.isBlank()) {
            sb.append(McI18n.get("chatupgrade.detail.status")).append(": ").append(McI18n.get("chatupgrade.detail.not_cached")).append('\n');
            return;
        }
        switch (type) {
            case IMAGE -> {
                ImageEntry e = ImageLoader.getIfPresent(url);
                if (e == null) {
                    sb.append(McI18n.get("chatupgrade.detail.status")).append(": ").append(McI18n.get("chatupgrade.detail.not_cached")).append('\n');
                    return;
                }
                sb.append(McI18n.get("chatupgrade.detail.status")).append(": ").append(switch (e.getState()) {
                    case LOADING -> McI18n.get("chatupgrade.detail.loading", e.getLoadPhase() == ImageEntry.LoadPhase.DECODE
                            ? McI18n.get("chatupgrade.detail.phase.decode")
                            : McI18n.get("chatupgrade.detail.phase.download"));
                    case LOADED -> McI18n.get("chatupgrade.detail.loaded");
                    case FAILED -> {
                        MediaFailureKind fk = e.getFailureKind();
                        yield switch (fk) {
                            case RESPONSE_BODY_TOO_LARGE -> McI18n.get("chatupgrade.detail.failed.too_large");
                            case INVALID_FILE -> McI18n.get("chatupgrade.detail.failed.invalid");
                            case EXPIRED_FILE -> McI18n.get("chatupgrade.detail.failed.expired");
                            case MISSING_FILE -> McI18n.get("chatupgrade.detail.failed.missing");
                            case UNAVAILABLE_FILE -> McI18n.get("chatupgrade.detail.failed.unavailable");
                            case NETWORK_ERROR -> McI18n.get("chatupgrade.detail.failed.network_error");
                            case DECODER_UNAVAILABLE, UNSUPPORTED_FORMAT -> McI18n.get("chatupgrade.detail.failed.unknown");
                            case UNKNOWN -> McI18n.get("chatupgrade.detail.failed.unknown");
                        };
                    }
                }).append('\n');
                sb.append(McI18n.get("chatupgrade.detail.transferred")).append(": ")
                        .append(ChatUpgradeFormatters.formatBytes(e.getFetchedByteLength())).append('\n');
                sb.append("MD5: ").append(e.getMd5Hex() == null ? McI18n.get("chatupgrade.common.na") : e.getMd5Hex()).append('\n');
                if (e.isLoaded()) {
                    sb.append(McI18n.get("chatupgrade.detail.pixel_size")).append(": ").append(e.getRawPixelWidth()).append('×').append(e.getRawPixelHeight())
                            .append('\n');
                    sb.append(McI18n.get("chatupgrade.detail.preview_size")).append(": ").append(e.getWidth()).append('×').append(e.getHeight()).append('\n');
                    sb.append(McI18n.get("chatupgrade.detail.texture_size")).append(": ").append(e.getTextureWidth()).append('×').append(e.getTextureHeight())
                            .append('\n');
                    if (e.isAnimated()) {
                        sb.append(McI18n.get("chatupgrade.detail.animated", e.getAnimationFrameCount())).append('\n');
                    }
                    sb.append(McI18n.get("chatupgrade.detail.pixel_format")).append(": ")
                            .append(e.getDecodedFormatName() == null ? McI18n.get("chatupgrade.common.na") : e.getDecodedFormatName())
                            .append('\n');
                }
                sb.append(McI18n.get("chatupgrade.detail.manual_reveal")).append('=')
                        .append(ChatUpgradeConfig.get().manualImageReveal ? McI18n.get("chatupgrade.common.on") : McI18n.get("chatupgrade.common.off"))
                        .append('\n');
            }
            case AUDIO -> {
                AudioEntry e = AudioLoader.getIfPresent(url);
                if (e == null) {
                    sb.append(McI18n.get("chatupgrade.detail.status")).append(": ").append(McI18n.get("chatupgrade.detail.not_cached")).append('\n');
                    return;
                }
                sb.append(McI18n.get("chatupgrade.detail.status")).append(": ").append(switch (e.getState()) {
                    case LOADING -> McI18n.get("chatupgrade.detail.loading", e.getLoadPhase() == AudioEntry.LoadPhase.DECODE
                            ? McI18n.get("chatupgrade.detail.phase.decode")
                            : McI18n.get("chatupgrade.detail.phase.download"));
                    case LOADED -> AudioPlayerService.isPlaying(url) ? McI18n.get("chatupgrade.detail.playing")
                            : McI18n.get("chatupgrade.detail.loaded_paused");
                    case FAILED -> {
                        MediaFailureKind fk = e.getFailureKind();
                        yield switch (fk) {
                            case RESPONSE_BODY_TOO_LARGE -> McI18n.get("chatupgrade.detail.failed.too_large");
                            case INVALID_FILE -> McI18n.get("chatupgrade.detail.failed.invalid");
                            case EXPIRED_FILE -> McI18n.get("chatupgrade.detail.failed.expired");
                            case MISSING_FILE -> McI18n.get("chatupgrade.detail.failed.missing");
                            case UNAVAILABLE_FILE -> McI18n.get("chatupgrade.detail.failed.unavailable");
                            case NETWORK_ERROR -> McI18n.get("chatupgrade.detail.failed.network_error");
                            case DECODER_UNAVAILABLE, UNSUPPORTED_FORMAT -> McI18n.get("chatupgrade.detail.failed.audio_unsupported");
                            case UNKNOWN -> McI18n.get("chatupgrade.detail.failed.unknown");
                        };
                    }
                }).append('\n');
                sb.append(McI18n.get("chatupgrade.detail.transferred")).append(": ")
                        .append(ChatUpgradeFormatters.formatBytes(e.getFetchedByteLength())).append('\n');
                sb.append("MD5: ").append(e.getMd5Hex() == null ? McI18n.get("chatupgrade.common.na") : e.getMd5Hex()).append('\n');
                sb.append(McI18n.get("chatupgrade.detail.duration")).append(": ").append(ChatUpgradeFormatters.formatMs(e.getDurationMs())).append('\n');
                sb.append(McI18n.get("chatupgrade.detail.volume")).append(": ").append(ChatUpgradeConfig.get().audioVolumePercent).append("%\n");
                sb.append(McI18n.get("chatupgrade.detail.manual_reveal")).append('=')
                        .append(ChatUpgradeConfig.get().manualAudioReveal ? McI18n.get("chatupgrade.common.on") : McI18n.get("chatupgrade.common.off")).append('\n');
            }
            case VIDEO -> {
                VideoEntry e = VideoLoader.getIfPresent(url);
                if (e == null) {
                    sb.append(McI18n.get("chatupgrade.detail.status")).append(": ").append(McI18n.get("chatupgrade.detail.not_cached")).append('\n');
                    return;
                }
                sb.append(McI18n.get("chatupgrade.detail.status")).append(": ").append(switch (e.getState()) {
                    case LOADING -> McI18n.get("chatupgrade.detail.loading", e.getLoadPhase() == VideoEntry.LoadPhase.DECODE
                            ? McI18n.get("chatupgrade.detail.phase.decode")
                            : McI18n.get("chatupgrade.detail.phase.download"));
                    case LOADED -> VideoPlayerService.isPlaying(url) ? McI18n.get("chatupgrade.detail.playing")
                            : McI18n.get("chatupgrade.detail.loaded_paused");
                    case FAILED -> {
                        MediaFailureKind fk = e.getFailureKind();
                        yield switch (fk) {
                            case RESPONSE_BODY_TOO_LARGE -> McI18n.get("chatupgrade.detail.failed.too_large");
                            case INVALID_FILE -> McI18n.get("chatupgrade.detail.failed.invalid");
                            case EXPIRED_FILE -> McI18n.get("chatupgrade.detail.failed.expired");
                            case MISSING_FILE -> McI18n.get("chatupgrade.detail.failed.missing");
                            case UNAVAILABLE_FILE -> McI18n.get("chatupgrade.detail.failed.unavailable");
                            case NETWORK_ERROR -> McI18n.get("chatupgrade.detail.failed.network_error");
                            case DECODER_UNAVAILABLE -> McI18n.get("chatupgrade.detail.failed.decoder_unavailable");
                            case UNSUPPORTED_FORMAT -> McI18n.get("chatupgrade.detail.failed.video_unsupported");
                            case UNKNOWN -> McI18n.get("chatupgrade.detail.failed.unknown");
                        };
                    }
                }).append('\n');
                sb.append(McI18n.get("chatupgrade.detail.transferred")).append(": ")
                        .append(ChatUpgradeFormatters.formatBytes(e.getFetchedByteLength())).append('\n');
                sb.append("MD5: ").append(e.getMd5Hex() == null ? McI18n.get("chatupgrade.common.na") : e.getMd5Hex()).append('\n');
                sb.append(McI18n.get("chatupgrade.detail.duration")).append(": ").append(ChatUpgradeFormatters.formatMs(e.getDurationMs())).append('\n');
                sb.append(McI18n.get("chatupgrade.detail.volume")).append(": ").append(ChatUpgradeConfig.get().videoVolumePercent).append("%\n");
                sb.append(McI18n.get("chatupgrade.detail.manual_reveal")).append('=')
                        .append(ChatUpgradeConfig.get().manualVideoReveal ? McI18n.get("chatupgrade.common.on") : McI18n.get("chatupgrade.common.off")).append('\n');
                if (e.isLoaded()) {
                    sb.append(McI18n.get("chatupgrade.detail.pixel_size")).append(": ").append(e.getRawWidth()).append('×').append(e.getRawHeight()).append('\n');
                    sb.append(McI18n.get("chatupgrade.detail.preview_size")).append(": ").append(e.getDisplayWidth()).append('×').append(e.getDisplayHeight())
                            .append('\n');
                }
            }
        }
    }

    /**
     * When an inline preview fails to load asynchronously, the HUD still shows
     * {@link #buildPlaceholder(String)} on
     * {@link net.minecraft.client.multiplayer.chat.GuiMessage.Line}s. The chat list
     * is updated at runtime (see
     * {@link UpgradePhantomHudLayout}) by replacing that visible segment with
     * {@link #LOAD_FAILED_VISIBLE} while
     * keeping the rest of the line (e.g. player name).
     *
     * @return a new sequence if a placeholder was replaced; {@code null} if none
     *         matched
     */
    public static @Nullable McFormattedText replaceVisiblePlaceholderWithLoadFailed(McFormattedText seq) {
        return replaceVisiblePlaceholderWithVisibleText(seq, LOAD_FAILED_VISIBLE);
    }

    public static @Nullable McFormattedText replaceVisiblePlaceholderWithOversize(McFormattedText seq) {
        return replaceVisiblePlaceholderWithVisibleText(seq, IMAGE_OVERSIZE_VISIBLE);
    }

    public static @Nullable McFormattedText replaceVisibleAudioPlaceholderWithLoadFailed(
            McFormattedText seq) {
        return replaceVisiblePlaceholderWithVisibleText(seq, AUDIO_LOAD_FAILED_VISIBLE);
    }

    public static @Nullable McFormattedText replaceVisibleAudioPlaceholderWithOversize(
            McFormattedText seq) {
        return replaceVisiblePlaceholderWithVisibleText(seq, AUDIO_OVERSIZE_VISIBLE);
    }

    public static @Nullable McFormattedText replaceVisibleVideoPlaceholderWithLoadFailed(
            McFormattedText seq) {
        return replaceVisiblePlaceholderWithVisibleText(seq, VIDEO_LOAD_FAILED_VISIBLE);
    }

    public static @Nullable McFormattedText replaceVisibleVideoPlaceholderWithOversize(
            McFormattedText seq) {
        return replaceVisiblePlaceholderWithVisibleText(seq, VIDEO_OVERSIZE_VISIBLE);
    }

    public static @Nullable McFormattedText replaceVisibleVideoPlaceholderWithFailure(
            McFormattedText seq,
            MediaFailureKind failureKind) {
        String key = switch (failureKind) {
            case RESPONSE_BODY_TOO_LARGE -> "chatupgrade.visible.video.oversize";
            case INVALID_FILE -> "chatupgrade.visible.video.invalid";
            case EXPIRED_FILE -> "chatupgrade.visible.video.expired";
            case MISSING_FILE -> "chatupgrade.visible.video.missing";
            case UNAVAILABLE_FILE -> "chatupgrade.visible.video.unavailable";
            case NETWORK_ERROR -> "chatupgrade.visible.video.network_error";
            case DECODER_UNAVAILABLE -> "chatupgrade.visible.video.decoder_unavailable";
            case UNSUPPORTED_FORMAT -> "chatupgrade.visible.video.unsupported";
            case UNKNOWN -> "chatupgrade.visible.video.load_failed";
        };
        return replaceVisiblePlaceholderWithVisibleText(seq, McI18n.get(key));
    }

    /**
     * Replaces the first {@link #VISIBLE_PLACEHOLDER} match with
     * {@code visibleReplacement} (plain text, one style).
     *
     * @return a new sequence if matched; {@code null} if none
     */
    public static @Nullable McFormattedText replaceVisiblePlaceholderWithVisibleText(
            McFormattedText seq,
            String visibleReplacement) {
        PlainAndStyles ps = extractPlainAndStyles(seq);
        Matcher m = VISIBLE_PLACEHOLDER.matcher(ps.plain);
        if (!m.find()) {
            return null;
        }
        int start = m.start();
        int end = m.end();
        List<McFormattedText> parts = new ArrayList<>(3);
        if (start > 0) {
            parts.add(span(ps, 0, start));
        }
        parts.add(McFormattedText.fromString(visibleReplacement, ps.styleAt(start)));
        if (end < ps.plain.length()) {
            parts.add(span(ps, end, ps.plain.length()));
        }
        return compositeSequences(parts);
    }

    public static @Nullable McFormattedText refreshVisiblePlaceholderHover(
            McFormattedText seq,
            InlineResourceType type,
            @Nullable String url,
            @Nullable String nameHint) {
        PlainAndStyles ps = extractPlainAndStyles(seq);
        Matcher m = VISIBLE_PLACEHOLDER.matcher(ps.plain);
        if (!m.find()) {
            return null;
        }
        int start = m.start();
        int end = m.end();
        String matched = ps.plain.substring(start, end);
        String parsedName = parseNameFromVisiblePlaceholder(matched);
        String name = (nameHint != null && !nameHint.isBlank()) ? nameHint : parsedName;
        McStyle base = ps.styleAt(start);
        McStyle refreshed = base
                .withHoverEvent(McHoverEvent.showText(McText.literal(buildLabelHoverText(type, name, url))));
        List<McFormattedText> parts = new ArrayList<>(3);
        if (start > 0) {
            parts.add(span(ps, 0, start));
        }
        parts.add(McFormattedText.fromString(matched, refreshed));
        if (end < ps.plain.length()) {
            parts.add(span(ps, end, ps.plain.length()));
        }
        return compositeSequences(parts);
    }

    private static String parseNameFromVisiblePlaceholder(String text) {
        int colon = text.indexOf(':');
        if (colon < 0) {
            colon = text.indexOf('：');
        }
        if (colon < 0) {
            return "—";
        }
        int close = text.lastIndexOf(']');
        if (close < 0 || close <= colon + 1) {
            close = text.length();
        }
        String raw = text.substring(colon + 1, close).trim();
        return raw.isBlank() ? "—" : raw;
    }

    private static McFormattedText compositeSequences(List<McFormattedText> parts) {
        parts.removeIf(p -> p == McFormattedText.EMPTY);
        if (parts.isEmpty()) {
            return McFormattedText.EMPTY;
        }
        if (parts.size() == 1) {
            return parts.getFirst();
        }
        return McFormattedText.composite(parts);
    }

    private static McFormattedText span(PlainAndStyles ps, int from, int to) {
        if (from >= to) {
            return McFormattedText.EMPTY;
        }
        List<McFormattedText> sub = new ArrayList<>();
        int i = from;
        while (i < to) {
            McStyle s = ps.styles.get(i);
            int j = i + 1;
            while (j < to && ps.styles.get(j).equals(s)) {
                j++;
            }
            sub.add(McFormattedText.fromString(ps.plain.substring(i, j), s));
            i = j;
        }
        return compositeSequences(sub);
    }

    private static PlainAndStyles extractPlainAndStyles(McFormattedText seq) {
        StringBuilder sb = new StringBuilder();
        List<McStyle> styles = new ArrayList<>();
        seq.accept((index, style, codePoint) -> {
            if (Character.isBmpCodePoint(codePoint)) {
                sb.append((char) codePoint);
                styles.add(style);
            } else {
                sb.append(Character.toChars(codePoint));
                styles.add(style);
                styles.add(style);
            }
            return true;
        });
        return new PlainAndStyles(sb.toString(), styles);
    }

    private static final class PlainAndStyles {
        final String plain;
        final List<McStyle> styles;

        PlainAndStyles(String plain, List<McStyle> styles) {
            this.plain = plain;
            this.styles = styles;
        }

        McStyle styleAt(int index) {
            return styles.get(index);
        }
    }

    /**
     * Outgoing payload; tag depends on {@link ChatUpgradeConfig#ciCompatibility}.
     */
    public static String buildSendPayload(String url, String name) {
        return buildSendPayload(url, name, InlineResourceType.IMAGE);
    }

    public static String buildSendPayload(String url, String name, InlineResourceType type) {
        boolean useCiCompat = type == InlineResourceType.IMAGE
                && ChatUpgradeConfig.get().ciCompatibility
                && !ServerMediaUrl.isServerMediaUrl(url);
        return useCiCompat
                ? encodeCiCompatTagBlock(url, name, type)
                : encodeNativeTagBlock(url, name, type);
    }

    public static String encodeNativeTagBlock(String url, String name) {
        return encodeNativeTagBlock(url, name, InlineResourceType.IMAGE);
    }

    public static String encodeNativeTagBlock(String url, String name, InlineResourceType type) {
        String typeField = switch (type) {
            case IMAGE -> "";
            case AUDIO -> ",type=audio";
            case VIDEO -> ",type=video";
        };
        if (name != null && !name.isBlank()) {
            return "[[" + WIRE_TAG_NATIVE + ",url=" + url + ",name=" + name + typeField + "]]";
        }
        return "[[" + WIRE_TAG_NATIVE + ",url=" + url + typeField + "]]";
    }

    public static String encodeCiCompatTagBlock(String url, String name) {
        return encodeCiCompatTagBlock(url, name, InlineResourceType.IMAGE);
    }

    public static String encodeCiCompatTagBlock(String url, String name, InlineResourceType type) {
        String typeField = switch (type) {
            case IMAGE -> "";
            case AUDIO -> ",type=audio";
            case VIDEO -> ",type=video";
        };
        if (name != null && !name.isBlank()) {
            return "[[" + WIRE_TAG_CI_COMPAT + ",url=" + url + ",name=" + name + typeField + "]]";
        }
        return "[[" + WIRE_TAG_CI_COMPAT + ",url=" + url + typeField + "]]";
    }
}
