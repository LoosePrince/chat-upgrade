package com.chat.upgrade.api.mc.text;

import net.minecraft.network.chat.HoverEvent;

public final class McHoverEvent {
    private final HoverEvent mc;

    private McHoverEvent(HoverEvent mc) {
        this.mc = mc;
    }

    public static McHoverEvent of(HoverEvent event) {
        return event == null ? null : new McHoverEvent(event);
    }

    public static McHoverEvent showText(McText text) {
        return new McHoverEvent(new HoverEvent.ShowText(text == null ? McText.empty().unwrap() : text.unwrap()));
    }

    public HoverEvent unwrap() {
        return mc;
    }

    public McHoverAction action() {
        return McHoverAction.fromName(mc.action().name());
    }

    public boolean isShowText() {
        return mc instanceof HoverEvent.ShowText;
    }

    public McText showTextValue() {
        if (mc instanceof HoverEvent.ShowText showText) {
            return McText.of(showText.value());
        }
        return null;
    }
}
