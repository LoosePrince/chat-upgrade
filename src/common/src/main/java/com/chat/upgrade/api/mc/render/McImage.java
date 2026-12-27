package com.chat.upgrade.api.mc.render;

import java.io.IOException;
import java.nio.ByteBuffer;

import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.NativeImage;

public final class McImage {
    private final NativeImage mc;

    private McImage(NativeImage mc) {
        this.mc = mc;
    }

    public static McImage createRgba(int width, int height) {
        return new McImage(new NativeImage(NativeImage.Format.RGBA, width, height, false));
    }

    public static McImage read(byte[] bytes) throws IOException {
        return new McImage(NativeImage.read(bytes));
    }

    public static McImage of(NativeImage image) {
        return image == null ? null : new McImage(image);
    }

    public NativeImage unwrap() {
        return mc;
    }

    public int getWidth() {
        return mc.getWidth();
    }

    public int getHeight() {
        return mc.getHeight();
    }

    public String formatName() {
        return mc.format().name();
    }

    public int getPixel(int x, int y) {
        return mc.getPixel(x, y);
    }

    public void setPixel(int x, int y, int color) {
        mc.setPixel(x, y, color);
    }

    public void setPixelABGR(int x, int y, int color) {
        mc.setPixelABGR(x, y, color);
    }

    public int[] getPixels() {
        return mc.getPixels();
    }

    public McImage newSized(int width, int height) {
        return new McImage(new NativeImage(mc.format(), width, height, false));
    }

    public void resizeSubRectTo(int x, int y, int width, int height, McImage destination) {
        mc.resizeSubRectTo(x, y, width, height, destination.mc);
    }

    public void copyFromBuffer(ByteBuffer buffer) {
        int byteSize = mc.getWidth() * mc.getHeight() * 4;
        if (buffer.remaining() < byteSize) {
            throw new IllegalArgumentException("buffer too small for image");
        }
        MemoryUtil.memCopy(MemoryUtil.memAddress(buffer), mc.getPointer(), byteSize);
    }

    public void close() {
        mc.close();
    }
}
