package dev.realisticphysics;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

/**
 * Lightweight geometric water ripples. The rings are rendered as translucent
 * world-space quads with a small animated vertical displacement; no shader or
 * replacement of Minecraft's water renderer is required.
 */
public final class WaterWaveRenderer {
    private static final int SEGMENTS = 40;
    private static final int MAX_WAVES = 12;
    private static final List<Wave> WAVES = new ArrayList<>();

    private WaterWaveRenderer() {
    }

    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> render(
                context.matrixStack(), context.consumers(), context.camera()
        ));
    }

    public static void addWave(double x, double y, double z, double strength) {
        if (WAVES.size() >= MAX_WAVES) {
            WAVES.remove(0);
        }
        WAVES.add(new Wave(x, y, z, Math.max(0.55, Math.min(1.35, strength))));
    }

    public static void tick() {
        Iterator<Wave> iterator = WAVES.iterator();
        while (iterator.hasNext()) {
            Wave wave = iterator.next();
            wave.age++;
            if (wave.age >= 30) {
                iterator.remove();
            }
        }
    }

    private static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera) {
        if (matrices == null || consumers == null || WAVES.isEmpty()) {
            return;
        }

        Vec3d cameraPos = camera.getPos();
        matrices.push();
        matrices.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        VertexConsumer vertices = consumers.getBuffer(RenderLayer.getDebugQuads());

        for (Wave wave : WAVES) {
            float progress = wave.age / 30.0f;
            float radius = (0.30f + progress * 1.75f) * (float) wave.strength;
            float halfWidth = 0.045f * (1.0f - progress * 0.55f);
            float alpha = 0.34f * (1.0f - progress);
            double phase = wave.age * 0.34;

            for (int i = 0; i < SEGMENTS; i++) {
                double a0 = Math.PI * 2.0 * i / SEGMENTS;
                double a1 = Math.PI * 2.0 * (i + 1) / SEGMENTS;
                emitSegment(vertices, matrix, wave, radius, halfWidth, a0, a1,
                        phase, alpha);
            }
        }
        matrices.pop();
    }

    private static void emitSegment(
            VertexConsumer out, Matrix4f matrix, Wave wave,
            float radius, float halfWidth, double a0, double a1,
            double phase, float alpha
    ) {
        float inner = Math.max(0.08f, radius - halfWidth);
        float outer = radius + halfWidth;

        // Wave height is stored as a double, so keep these calculations in double
        // precision and convert only when submitting each vertex.
        double y0 = wave.y + Math.sin(phase + a0 * 2.0) * 0.018;
        double y1 = wave.y + Math.sin(phase + a1 * 2.0) * 0.018;

        vertex(out, matrix, wave.x + Math.cos(a0) * inner, y0,
                wave.z + Math.sin(a0) * inner, alpha);
        vertex(out, matrix, wave.x + Math.cos(a0) * outer, y0 + 0.006,
                wave.z + Math.sin(a0) * outer, alpha);
        vertex(out, matrix, wave.x + Math.cos(a1) * outer, y1 + 0.006,
                wave.z + Math.sin(a1) * outer, alpha);
        vertex(out, matrix, wave.x + Math.cos(a1) * inner, y1,
                wave.z + Math.sin(a1) * inner, alpha);
    }

    private static void vertex(
            VertexConsumer out, Matrix4f matrix,
            double x, double y, double z, float alpha
    ) {
        // In Minecraft 1.21.1, setting the final POSITION_COLOR element completes
        // the vertex. VertexConsumer.next() is not part of this version's API.
        out.vertex(matrix, (float) x, (float) y, (float) z)
                .color(75, 190, 235, (int) (alpha * 255.0f));
    }

    private static final class Wave {
        final double x;
        final double y;
        final double z;
        final double strength;
        int age;

        Wave(double x, double y, double z, double strength) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.strength = strength;
        }
    }
}
