package io.fluxmenu.core;

import org.joml.Matrix4d;

/** 可点击区域：世界矩阵的逆 + 局部尺寸（0..w, 0..h）。 */
public record HitRegion(String id, Matrix4d inverse, float w, float h) {

    public boolean test(org.joml.Vector3d localPoint) {
        org.joml.Vector3d p = new org.joml.Vector3d(localPoint).mulPosition(inverse);
        return p.x >= 0 && p.x <= w && p.y >= 0 && p.y <= h;
    }
}