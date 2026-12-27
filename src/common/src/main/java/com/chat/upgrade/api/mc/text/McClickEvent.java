package com.chat.upgrade.api.mc.text;

import com.chat.upgrade.api.mc.client.McResourceId;

import java.net.URI;
import java.util.Optional;

import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;

public final class McClickEvent {
    private final ClickEvent mc;

    private McClickEvent(ClickEvent mc) {
        this.mc = mc;
    }

    public static McClickEvent of(ClickEvent event) {
        return event == null ? null : new McClickEvent(event);
    }

    public static McClickEvent custom(McResourceId id, String payload) {
        return new McClickEvent(new ClickEvent.Custom(
                id.unwrap(),
                Optional.of(StringTag.valueOf(payload == null ? "" : payload))));
    }

    public static McClickEvent suggestCommand(String command) {
        return new McClickEvent(new ClickEvent.SuggestCommand(command));
    }

    public static McClickEvent runCommand(String command) {
        return new McClickEvent(new ClickEvent.RunCommand(command));
    }

    public static McClickEvent openUrl(String url) {
        return new McClickEvent(new ClickEvent.OpenUrl(URI.create(url)));
    }

    public static McClickEvent copyToClipboard(String value) {
        return new McClickEvent(new ClickEvent.CopyToClipboard(value));
    }

    public static McClickEvent changePage(int page) {
        return new McClickEvent(new ClickEvent.ChangePage(page));
    }

    public ClickEvent unwrap() {
        return mc;
    }

    public McClickAction action() {
        return McClickAction.fromName(mc.action().name());
    }

    public boolean isCustom() {
        return mc instanceof ClickEvent.Custom;
    }

    public boolean isCustom(McResourceId id) {
        return mc instanceof ClickEvent.Custom custom
                && id != null
                && id.unwrap().equals(custom.id());
    }

    public Optional<String> customPayload() {
        if (mc instanceof ClickEvent.Custom custom) {
            return custom.payload().flatMap(Tag::asString);
        }
        return Optional.empty();
    }

    public boolean isSuggestCommand() {
        return mc instanceof ClickEvent.SuggestCommand;
    }

    public boolean isRunCommand() {
        return mc instanceof ClickEvent.RunCommand;
    }

    public boolean isOpenUrl() {
        return mc instanceof ClickEvent.OpenUrl;
    }

    public boolean isCopyToClipboard() {
        return mc instanceof ClickEvent.CopyToClipboard;
    }

    public boolean isChangePage() {
        return mc instanceof ClickEvent.ChangePage;
    }

    public String command() {
        if (mc instanceof ClickEvent.SuggestCommand suggest) {
            return suggest.command();
        }
        if (mc instanceof ClickEvent.RunCommand run) {
            return run.command();
        }
        return "";
    }

    public String value() {
        if (mc instanceof ClickEvent.CopyToClipboard copy) {
            return copy.value();
        }
        if (mc instanceof ClickEvent.OpenUrl open) {
            return open.uri().toString();
        }
        return command();
    }

    public String url() {
        return mc instanceof ClickEvent.OpenUrl open ? open.uri().toString() : "";
    }

    public int page() {
        return mc instanceof ClickEvent.ChangePage change ? change.page() : 0;
    }
}
