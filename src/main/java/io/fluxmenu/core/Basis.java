package io.fluxmenu.core;

import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * 一块屏幕的世界基：origin 为屏幕中心，right/up 为屏幕平面，normal 指向玩家一侧。
 * 局部坐标：x 向右、y 向上、z 沿 normal 朝向玩家。
 */
public final class Basis {
    private final Vector3d origin;
    private final Vector3d right;
    private final Vector3d up;
    private final Vector3d normal;

    public Basis(Vector3d origin, Vector3d right, Vector3d up, Vector3d normal) {
        this.origin = new Vector3d(origin);
        this.right = new Vector3d(right).normalize();
        this.up = new Vector3d(up).normalize();
        this.normal = new Vector3d(normal).normalize();
    }

    /** 由玩家眼睛与视线求一块正对玩家的屏幕基（只取水平朝向）。 */
    public static Basis facing(Vector3d eye, Vector3d look, double distance) {
        Vector3d flat = new Vector3d(look.x, 0, look.z);
        if (flat.lengthSquared() < 1e-9) flat.set(0, 0, 1);
        flat.normalize();
        Vector3d normal = new Vector3d(flat).negate();
        Vector3d up = new Vector3d(0, 1, 0);
        Vector3d right = new Vector3d(up).cross(normal).normalize();
        Vector3d center = new Vector3d(eye).add(new Vector3d(flat).mul(distance));
        return new Basis(center, right, up, normal);
    }

    public Vector3d origin() { return new Vector3d(origin); }

    /** 位置固定、只让平面转向某个方向（normal 指向观察者）。 */
    public static Basis facingAt(Vector3d origin, Vector3d normal) {
        Vector3d n = new Vector3d(normal.x, 0, normal.z);
        if (n.lengthSquared() < 1e-9) n.set(0, 0, 1);
        n.normalize();
        Vector3d up = new Vector3d(0, 1, 0);
        Vector3d right = new Vector3d(up).cross(n).normalize();
        return new Basis(origin, right, up, n);
    }
    public Vector3d right() { return new Vector3d(right); }
    public Vector3d up() { return new Vector3d(up); }
    public Vector3d normal() { return new Vector3d(normal); }

    public Vector3d toLocal(Vector3d world) {
        Vector3d d = new Vector3d(world).sub(origin);
        return new Vector3d(d.dot(right), d.dot(up), d.dot(normal));
    }

    public Vector3d toWorld(Vector3d local) {
        return new Vector3d(origin)
                .add(new Vector3d(right).mul(local.x))
                .add(new Vector3d(up).mul(local.y))
                .add(new Vector3d(normal).mul(local.z));
    }

    /** 局部 +Z 朝向玩家，所以玩家在平面正前方时 dot(normal, eye-origin) > 0。 */
    public boolean isInFront(Vector3d eye) {
        return new Vector3d(eye).sub(origin).dot(normal) > 0;
    }

    /** 视线与屏幕平面求交，返回局部点（z=0）；不相交返回 null。 */
    public Vector3d intersect(Vector3d rayOrigin, Vector3d rayDir) {
        Vector3d o = toLocal(rayOrigin);
        Vector3d d = new Vector3d(rayDir).mul(1.0);
        double dz = d.dot(normal);
        if (Math.abs(dz) < 1e-7) return null;
        double t = -o.z / dz;
        if (t <= 0) return null;
        Vector3d hit = toLocal(new Vector3d(rayOrigin).add(new Vector3d(rayDir).mul(t)));
        hit.z = 0;
        return hit;
    }

    /** 屏幕局部坐标 -> 世界矩阵（实体变换用）。 */
    public Matrix4d baseMatrix() {
        Matrix4d m = new Matrix4d();
        m.m00(right.x); m.m01(up.x); m.m02(normal.x); m.m03(origin.x);
        m.m10(right.y); m.m11(up.y); m.m12(normal.y); m.m13(origin.y);
        m.m20(right.z); m.m21(up.z); m.m22(normal.z); m.m23(origin.z);
        m.m30(0); m.m31(0); m.m32(0); m.m33(1);
        return m;
    }
}
