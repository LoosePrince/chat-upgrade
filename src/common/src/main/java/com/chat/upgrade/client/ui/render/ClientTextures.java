package com.chat.upgrade.client.ui.render;

import java.util.function.Supplier;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Version bridge for registering dynamic textures. Minecraft 26.4 replaced
 * {@code DynamicTexture} with {@code TextureResources} + {@code TextureProvider}.
 */
public final class ClientTextures {
    private ClientTextures() {
    }

    public static void register(Identifier id, Supplier<String> label, NativeImage image) {
        Minecraft minecraft = Minecraft.getInstance();
        //? if >=26.4 {
        net.minecraft.client.renderer.texture.TextureResources resources =
                net.minecraft.client.renderer.texture.TextureResources.from2dImage(label, image);
        minecraft.getTextureManager().registerProvider(id, new PrebuiltTextureProvider(resources));
        //? } else {
         /* net.minecraft.client.renderer.texture.DynamicTexture texture = */
                /* new net.minecraft.client.renderer.texture.DynamicTexture(label, image); */
        /* minecraft.getTextureManager().register(id, texture); */
        //? }
    }

    //? if >=26.4 {
    public static net.minecraft.client.renderer.texture.TextureResources registerPrebuilt(
            Identifier id,
            Supplier<String> label,
            NativeImage image) {
        net.minecraft.client.renderer.texture.TextureResources resources =
                net.minecraft.client.renderer.texture.TextureResources.from2dImage(label, image);
        Minecraft.getInstance().getTextureManager().registerProvider(id, new PrebuiltTextureProvider(resources));
        return resources;
    }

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
                Identifier id) {
            return net.minecraft.client.renderer.texture.TextureContents.createMissing();
        }

        @Override
        public net.minecraft.client.renderer.texture.TextureContents missingState() {
            return net.minecraft.client.renderer.texture.TextureContents.createMissing();
        }

        @Override
        public net.minecraft.client.renderer.texture.TextureResources createTexture(
                net.minecraft.client.renderer.texture.TextureContents contents,
                Identifier id) {
            return resources;
        }

        @Override
        public void dumpContents(
                Identifier id,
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
