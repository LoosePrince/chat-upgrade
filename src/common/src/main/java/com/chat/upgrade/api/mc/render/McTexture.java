package com.chat.upgrade.api.mc.render;

public final class McTexture {
    //? if >=26.4 {
    private final net.minecraft.client.renderer.texture.TextureResources resources;
    private final McImage image;

    McTexture(net.minecraft.client.renderer.texture.TextureResources resources, McImage image) {
        this.resources = resources;
        this.image = image;
    }

    public void upload(McImage image) {
        image.unwrap().writeToGpuTexture(
                com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder(),
                resources.texture());
    }
    //? } else {
    /* private final net.minecraft.client.renderer.texture.DynamicTexture texture; */
    /* private final McImage image; */
    /* McTexture(net.minecraft.client.renderer.texture.DynamicTexture texture, McImage image) { this.texture = texture; this.image = image; } */
    /* public void upload(McImage image) { texture.upload(); } */
    //? }
}
