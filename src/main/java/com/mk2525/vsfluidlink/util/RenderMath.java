package com.mk2525.vsfluidlink.util;

import com.mojang.math.Quaternion;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Minecraft 1.19.2 renders with com.mojang.math, while the renderers calculate with JOML (bundled with Valkyrien Skies). */
public final class RenderMath {
    private RenderMath() {}

    public static Quaternion rotationTo(Vector3f from, Vector3f to) {
        Quaternionf rotation = new Quaternionf().rotationTo(from, to);
        return new Quaternion(rotation.x, rotation.y, rotation.z, rotation.w);
    }

    public static Vector3f toVector3f(Vec3 vec) {
        return new Vector3f((float) vec.x, (float) vec.y, (float) vec.z);
    }
}
