package dev.realisticphysics;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import org.joml.Matrix4f;

/**
 * Draws a continuously animated, tessellated water surface over exposed water.
 * The vertex heights are recalculated every frame; this is not a set of
 * player-triggered particles or a stationary ring effect.
 */
public final class WaterSurfaceRenderer {
    private static final int REFRESH_INTERVAL_TICKS = 8;
    private static final int MAX_SURFACES = 384;
    private static final int VERTICAL_BELOW_CAMERA = 24;
    private static final int VERTICAL_ABOVE_CAMERA = 8;
    private static final double BASE_LIFT = 0.003;

    private static final Identifier WATER_STILL = Identifier.ofVanilla("block/water_still");
    private static final List<SurfaceBlock> SURFACES = new ArrayList<>();

    private static ClientWorld cachedWorld;
    private static int ticksSinceRefresh;
    private static Sprite cachedWaterSprite;

    private WaterSurfaceRenderer() {
    }

    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(WaterSurfaceRenderer::render);
    }

    public static void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        if (world == null || client.player == null) {
            SURFACES.clear();
            cachedWorld = null;
            ticksSinceRefresh = 0;
            return;
        }

        if (world != cachedWorld || ++ticksSinceRefresh >= REFRESH_INTERVAL_TICKS) {
            refreshSurfaceCache(client, world);
            cachedWorld = world;
            ticksSinceRefresh = 0;
        }
    }

    private static void refreshSurfaceCache(MinecraftClient client, ClientWorld world) {
        SURFACES.clear();

        int centerX = MathHelper.floor(client.player.getX());
        int centerY = MathHelper.floor(client.player.getY());
        int centerZ = MathHelper.floor(client.player.getZ());
        int radius = Math.max(6, Math.min(18, WaterWaveSettings.renderRadius));
        int minY = Math.max(world.getBottomY(), centerY - VERTICAL_BELOW_CAMERA);
        int maxY = Math.min(world.getBottomY() + world.getHeight() - 1,
                centerY + VERTICAL_ABOVE_CAMERA);

        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int x = centerX - radius; x <= centerX + radius && SURFACES.size() < MAX_SURFACES; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius && SURFACES.size() < MAX_SURFACES; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;

                for (int y = maxY; y >= minY; y--) {
                    pos.set(x, y, z);
                    FluidState fluid = world.getFluidState(pos);
                    if (!fluid.isIn(FluidTags.WATER) || !world.getBlockState(pos).isOf(Blocks.WATER)) {
                        continue;
                    }

                    pos.set(x, y + 1, z);
                    if (world.getFluidState(pos).isIn(FluidTags.WATER)
                            || world.getBlockState(pos).isOpaque()) {
                        continue;
                    }

                    pos.set(x, y, z);
                    float height = fluid.getHeight(world, pos);
                    if (height <= 0.01f) continue;

                    BlockPos immutable = pos.toImmutable();
                    BlockState state = world.getBlockState(immutable);
                    int light = WorldRenderer.getLightmapCoordinates(world, state, immutable);
                    SURFACES.add(new SurfaceBlock(immutable, y + (double) height, light));
                    break;
                }
            }
        }
    }

    private static void render(WorldRenderContext context) {
        if (!WaterWaveSettings.enabled || SURFACES.isEmpty()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (world == null || matrices == null || consumers == null || cachedWorld != world) return;

        Sprite sprite = getWaterSprite(client);
        if (sprite == null) return;

        Vec3d cameraPos = context.camera().getPos();
        double time = world.getTime() / 20.0;
        double amplitude = Math.max(0.005, Math.min(0.09, WaterWaveSettings.amplitude));
        double speed = Math.max(0.1, Math.min(2.5, WaterWaveSettings.speed));
        double wavelength = Math.max(2.5, Math.min(18.0, WaterWaveSettings.wavelength));
        int subdivisions = Math.max(1, Math.min(4, WaterWaveSettings.detail));

        VertexConsumer vertices = consumers.getBuffer(
                RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE));

        matrices.push();
        matrices.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        for (SurfaceBlock surface : SURFACES) {
            drawSurface(vertices, matrix, sprite, surface, time, amplitude, speed,
                    wavelength, subdivisions);
        }

        matrices.pop();
    }

    private static Sprite getWaterSprite(MinecraftClient client) {
        try {
            cachedWaterSprite = client.getSpriteAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).apply(WATER_STILL);
            return cachedWaterSprite;
        } catch (Exception exception) {
            RealisticPhysics.LOGGER.warn("Could not access the vanilla water sprite for animated surfaces.", exception);
            return null;
        }
    }

    private static void drawSurface(
            VertexConsumer out, Matrix4f matrix, Sprite sprite, SurfaceBlock surface,
            double time, double amplitude, double speed, double wavelength, int subdivisions
    ) {
        double x0 = surface.pos().getX();
        double z0 = surface.pos().getZ();
        double baseY = surface.surfaceY() + amplitude + BASE_LIFT;
        int light = surface.light();

        float minU = sprite.getMinU();
        float maxU = sprite.getMaxU();
        float minV = sprite.getMinV();
        float maxV = sprite.getMaxV();

        for (int sx = 0; sx < subdivisions; sx++) {
            for (int sz = 0; sz < subdivisions; sz++) {
                double fx0 = sx / (double) subdivisions;
                double fx1 = (sx + 1) / (double) subdivisions;
                double fz0 = sz / (double) subdivisions;
                double fz1 = (sz + 1) / (double) subdivisions;

                SurfaceVertex a = vertex(x0 + fx0, z0 + fz0, baseY, time, amplitude, speed, wavelength);
                SurfaceVertex b = vertex(x0 + fx0, z0 + fz1, baseY, time, amplitude, speed, wavelength);
                SurfaceVertex c = vertex(x0 + fx1, z0 + fz1, baseY, time, amplitude, speed, wavelength);
                SurfaceVertex d = vertex(x0 + fx1, z0 + fz0, baseY, time, amplitude, speed, wavelength);

                float u0 = minU + (maxU - minU) * (float) fx0;
                float u1 = minU + (maxU - minU) * (float) fx1;
                float v0 = minV + (maxV - minV) * (float) fz0;
                float v1 = minV + (maxV - minV) * (float) fz1;

                emitTriangle(out, matrix, a, b, c, u0, v0, u0, v1, u1, v1, light);
                emitTriangle(out, matrix, a, c, d, u0, v0, u1, v1, u1, v0, light);
            }
        }
    }

    private static SurfaceVertex vertex(
            double x, double z, double baseY,
            double time, double amplitude, double speed, double wavelength
    ) {
        double y = baseY + waveHeight(x, z, time, amplitude, speed, wavelength);
        double epsilon = 0.035;
        double dx = (waveHeight(x + epsilon, z, time, amplitude, speed, wavelength)
                - waveHeight(x - epsilon, z, time, amplitude, speed, wavelength)) / (2.0 * epsilon);
        double dz = (waveHeight(x, z + epsilon, time, amplitude, speed, wavelength)
                - waveHeight(x, z - epsilon, time, amplitude, speed, wavelength)) / (2.0 * epsilon);

        double nx = -dx;
        double ny = 1.0;
        double nz = -dz;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        return new SurfaceVertex(x, y, z, nx / length, ny / length, nz / length);
    }

    /** Three travelling wave components produce broad swells and smaller cross-ripples. */
    private static double waveHeight(
            double x, double z, double time, double amplitude, double speed, double wavelength
    ) {
        double k = (Math.PI * 2.0) / wavelength;
        double p1 = (x * 0.78 + z * 0.62) * k - time * speed * 0.82;
        double p2 = (x * -0.46 + z * 0.89) * (k * 1.72) - time * speed * 1.27;
        double p3 = (x * 0.96 - z * 0.22) * (k * 0.48) - time * speed * 0.43;

        return amplitude * (
                0.48 * Math.sin(p1)
                        + 0.32 * Math.sin(p2)
                        + 0.20 * Math.sin(p3)
        );
    }

    private static void emitTriangle(
            VertexConsumer out, Matrix4f matrix,
            SurfaceVertex a, SurfaceVertex b, SurfaceVertex c,
            float au, float av, float bu, float bv, float cu, float cv,
            int light
    ) {
        emitVertex(out, matrix, a, au, av, light);
        emitVertex(out, matrix, b, bu, bv, light);
        emitVertex(out, matrix, c, cu, cv, light);
    }

    private static void emitVertex(
            VertexConsumer out, Matrix4f matrix, SurfaceVertex point,
            float u, float v, int light
    ) {
        out.vertex(matrix, (float) point.x(), (float) point.y(), (float) point.z())
                .color(224, 244, 255, 205)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light == 0 ? LightmapTextureManager.MAX_LIGHT_COORDINATE : light)
                .normal((float) point.nx(), (float) point.ny(), (float) point.nz());
    }

    private record SurfaceBlock(BlockPos pos, double surfaceY, int light) {
    }

    private record SurfaceVertex(
            double x, double y, double z,
            double nx, double ny, double nz
    ) {
    }
}
