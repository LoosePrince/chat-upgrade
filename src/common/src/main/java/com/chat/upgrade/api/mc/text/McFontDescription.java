package com.chat.upgrade.api.mc.text;

import com.chat.upgrade.api.mc.client.McResourceId;

import net.minecraft.network.chat.FontDescription;

public final class McFontDescription {
    private final FontDescription mc;

    private McFontDescription(FontDescription mc) {
        this.mc = mc;
    }

    public static McFontDescription resource(McResourceId id) {
        return new McFontDescription(new FontDescription.Resource(id.unwrap()));
    }

    public static McFontDescription of(FontDescription description) {
        return description == null ? null : new McFontDescription(description);
    }

    public FontDescription unwrap() {
        return mc;
    }
}
