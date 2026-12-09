package com.unkclient.mods;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

/** Where a point in the world shows up on the HUD, so labels can float over things (like TNT). */
public final class WorldToScreen {
    public record Point(float x, float y, float pxPerBlock, double distance) {
    }

    private WorldToScreen() {
    }

    /** Null if the point is behind the camera. Screen size is in GUI pixels. */
    public static Point project(Vec3d world, int screenW, int screenH) {
        MinecraftClient client = MinecraftClient.getInstance();
        Camera cam = client.gameRenderer.getCamera();
        if (cam == null || !cam.isReady()) {
            return null;
        }
        Vec3d rel = world.subtract(cam.getCameraPos());
        double yaw = Math.toRadians(cam.getYaw());
        double pitch = Math.toRadians(cam.getPitch());
        double fx = -Math.sin(yaw) * Math.cos(pitch);
        double fy = -Math.sin(pitch);
        double fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        double ux = -rz * fy;
        double uy = rz * fx - rx * fz;
        double uz = rx * fy;
        double cx = rel.x * rx + rel.z * rz;
        double cy = rel.x * ux + rel.y * uy + rel.z * uz;
        double cz = rel.x * fx + rel.y * fy + rel.z * fz;
        if (cz < 0.1) {
            return null;
        }
        double fov = client.options.getFov().getValue() * ZoomState.fovFactor();
        double focal = (screenH / 2.0) / Math.tan(Math.toRadians(fov) / 2.0);
        return new Point((float) (screenW / 2.0 + cx / cz * focal), (float) (screenH / 2.0 - cy / cz * focal), (float) (focal / cz), rel.length());
    }
}
