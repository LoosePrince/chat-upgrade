package com.chat.upgrade.api.mc.render;

import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;

public final class McPose {
    private final Matrix3x2fStack mc;

    McPose(Matrix3x2fStack mc) {
        this.mc = mc;
    }

    public Matrix3x2fStack unwrap() {
        return mc;
    }

    public void pushMatrix() {
        mc.pushMatrix();
    }

    public void popMatrix() {
        mc.popMatrix();
    }

    public void translate(float x, float y) {
        mc.translate(x, y);
    }

    public void scale(float x, float y) {
        mc.scale(x, y);
    }

    public void rotate(float angle) {
        mc.rotate(angle);
    }

    public Vector2f transformPosition(Vector2f position) {
        return mc.transformPosition(position);
    }
}
