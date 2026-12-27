package com.chat.upgrade.api.mc.render;

import com.chat.upgrade.api.mc.client.McResourceId;

import java.util.function.Supplier;

import net.minecraft.client.Minecraft;

public final class McTextures {
    private McTextures() {
    }

    public static void register(McResourceId id, Supplier<String> label, McImage image) {
        registerPrebuilt(id, label, image);
    }

    public static McTexture registerPrebuilt(McResourceId id, Supplier<String> label, McImage image) {
        Minecraft minecraft = Minecraft.getInstance();
        //? if >=26.4 {
        net.minecraft.client.renderer.texture.TextureResources resources =
                net.minecraft.client.renderer.texture.TextureResources.from2dImage(label, image.unwrap());
        minecraft.getTextureManager().registerProvider(id.unwrap(), new PrebuiltTextureProvider(resources));
        return new McTexture(resources, image);
        //? } else {
        /* net.minecraft.client.renderer.texture.DynamicTexture texture = */
                /* new net.minecraft.client.renderer.texture.DynamicTexture(label, image.unwrap()); */
        /* minecraft.getTextureManager().register(id.unwrap(), texture); */
        /* return new McTexture(texture, image); */
        //? }
    }

    public static void release(McResourceId id) {
        if (id == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.getTextureManager().release(id.unwrap());
        }
    }

    //? if >=26.4 {
    private static final class PrebuiltTextureProvider implements
            net.minecraft.client.renderer.texture.TextureProvider<
                    net.minecraft.client.renderer.texture.TextureContents,
                    net.minecraft.client.renderer.texture.TextureResources> {
        private final net.minecraft.client.renderer.texture.TextureResources resources;

        private PrebuiltTextureProvider(net.minecraft.client.renderer.texture.TextureResources resources) {
            this.resources = resources;
        }

        @Override
        public net.minecraft.client.renderer.texture.TextureContents prepareState(
                net.minecraft.server.packs.resources.ResourceManager resourceManager,
                net.minecraft.resources.Identifier id) {
            return net.minecraft.client.renderer.texture.TextureContents.createMissing();
        }

        @Override
        public net.minecraft.client.renderer.texture.TextureContents missingState() {
            return net.minecraft.client.renderer.texture.TextureContents.createMissing();
        }

        @Override
        public net.minecraft.client.renderer.texture.TextureResources createTexture(
                net.minecraft.client.renderer.texture.TextureContents contents,
                net.minecraft.resources.Identifier id) {
            return resources;
        }

        @Override
        public void dumpContents(
                net.minecraft.resources.Identifier id,
                java.nio.file.Path path,
                net.minecraft.client.renderer.texture.TextureResources resources) {
            resources.dumpContents(id, path);
        }

        @Override
        public void releaseTexture(net.minecraft.client.renderer.texture.TextureResources resources) {
            resources.close();
        }
    }
    //? }
}
