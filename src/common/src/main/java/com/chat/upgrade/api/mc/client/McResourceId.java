package com.chat.upgrade.api.mc.client;

import java.util.Objects;

import net.minecraft.resources.Identifier;

public final class McResourceId {
    private final Identifier mc;

    private McResourceId(Identifier mc) {
        this.mc = Objects.requireNonNull(mc, "mc");
    }

    public static McResourceId of(String namespace, String path) {
        return new McResourceId(Identifier.fromNamespaceAndPath(namespace, path));
    }

    public static McResourceId parse(String value) {
        return new McResourceId(Identifier.parse(value));
    }

    public static McResourceId of(Identifier id) {
        return id == null ? null : new McResourceId(id);
    }

    public Identifier unwrap() {
        return mc;
    }

    public String namespace() {
        return mc.getNamespace();
    }

    public String path() {
        return mc.getPath();
    }

    public String getNamespace() {
        return namespace();
    }

    public String getPath() {
        return path();
    }

    public static McResourceId withDefaultNamespace(String path) {
        return new McResourceId(Identifier.withDefaultNamespace(path));
    }

    @Override
    public String toString() {
        return mc.toString();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof McResourceId id && mc.equals(id.mc);
    }

    @Override
    public int hashCode() {
        return mc.hashCode();
    }
}
