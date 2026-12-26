package com.chat.upgrade.client.ui.render;

/**
 * Version bridge for the GUI textured pipeline. Minecraft 26.3 moved the pipeline
 * type to renderpearl, and 26.4 moved GUI pipelines to {@code GuiPipeline}.
 */
public final class GuiPipelines {
    private GuiPipelines() {
    }

    //? if >=26.4 {
    public static final net.minecraft.client.gui.GuiPipeline TEXTURED =
            net.minecraft.client.gui.GuiPipeline.TEXTURED;
    //? } elif >=26.3 {
    /* public static final com.mojang.renderpearl.api.pipeline.RenderPipeline TEXTURED = */
            /* net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED; */
    //? } else {
    /* public static final com.mojang.blaze3d.pipeline.RenderPipeline TEXTURED = */
            /* net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED; */
    //? }
}
