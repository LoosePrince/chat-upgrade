package com.chat.upgrade.api.mc.render;

public final class McPipeline {
    //? if >=26.4 {
    private final net.minecraft.client.gui.GuiPipeline mc;

    private McPipeline(net.minecraft.client.gui.GuiPipeline mc) {
        this.mc = mc;
    }

    public static McPipeline textured() {
        return new McPipeline(net.minecraft.client.gui.GuiPipeline.TEXTURED);
    }

    public net.minecraft.client.gui.GuiPipeline unwrap() {
        return mc;
    }
    //? } elif >=26.3 {
    /* private final com.mojang.renderpearl.api.pipeline.RenderPipeline mc; */
    /* private McPipeline(com.mojang.renderpearl.api.pipeline.RenderPipeline mc) { this.mc = mc; } */
    /* public static McPipeline textured() { return new McPipeline(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED); } */
    /* public com.mojang.renderpearl.api.pipeline.RenderPipeline unwrap() { return mc; } */
    //? } else {
    /* private final com.mojang.blaze3d.pipeline.RenderPipeline mc; */
    /* private McPipeline(com.mojang.blaze3d.pipeline.RenderPipeline mc) { this.mc = mc; } */
    /* public static McPipeline textured() { return new McPipeline(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED); } */
    /* public com.mojang.blaze3d.pipeline.RenderPipeline unwrap() { return mc; } */
    //? }
}
