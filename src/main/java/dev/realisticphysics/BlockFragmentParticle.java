package dev.realisticphysics;

import net.minecraft.block.BlockState;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Small textured cuboid rendered as real 3D geometry inside the terrain particle
 * batch. Motion and collision remain client-side and bounded.
 */
public final class BlockFragmentParticle extends BlockDustParticle {
    private static final int MAX_BOUNCES = 2;

    private final float halfX;
    private final float halfY;
    private final float halfZ;
    private final float spinX;
    private final float spinY;
    private final float spinZ;
    private int bounceCount;
    private float rotationX;
    private float rotationY;
    private float rotationZ;

    public BlockFragmentParticle(
            ClientWorld world,
            double x, double y, double z,
            double velocityX, double velocityY, double velocityZ,
            BlockState state, BlockPos blockPos,
            float sizeX, float sizeY, float sizeZ,
            float spinX, float spinY, float spinZ
    ) {
        super(world, x, y, z, velocityX, velocityY, velocityZ, state, blockPos);
        this.halfX = sizeX;
        this.halfY = sizeY;
        this.halfZ = sizeZ;
        this.spinX = spinX;
        this.spinY = spinY;
        this.spinZ = spinZ;
        this.gravityStrength = 0.92f;
        this.velocityMultiplier = 0.94f;
        this.collidesWithWorld = true;
        this.setBoundingBoxSpacing(Math.max(sizeX, sizeZ) * 2.0f, sizeY * 2.0f);
        this.setMaxAge(30 + this.random.nextInt(15));
        this.rotationX = this.random.nextFloat() * (float) (Math.PI * 2.0);
        this.rotationY = this.random.nextFloat() * (float) (Math.PI * 2.0);
        this.rotationZ = this.random.nextFloat() * (float) (Math.PI * 2.0);
    }

    @Override
    public void tick() {
        boolean wasOnGround = this.onGround;
        super.tick();

        if (!wasOnGround && this.onGround && this.bounceCount < MAX_BOUNCES) {
            this.bounceCount++;
            this.velocityY = this.bounceCount == 1 ? 0.17 : 0.09;
            this.velocityX *= 0.58;
            this.velocityZ *= 0.58;
            this.onGround = false;
        } else if (this.onGround) {
            this.velocityX *= 0.72;
            this.velocityZ *= 0.72;
        }

        this.rotationX += this.spinX;
        this.rotationY += this.spinY;
        this.rotationZ += this.spinZ;

        if (this.age > this.maxAge - 8) {
            this.setAlpha(Math.max(0.0f, (this.maxAge - this.age) / 8.0f));
        }
    }

    @Override
    public void buildGeometry(VertexConsumer vertices, Camera camera, float tickDelta) {
        Vec3d cameraPos = camera.getPos();
        float px = (float) (this.prevPosX + (this.x - this.prevPosX) * tickDelta - cameraPos.x);
        float py = (float) (this.prevPosY + (this.y - this.prevPosY) * tickDelta - cameraPos.y);
        float pz = (float) (this.prevPosZ + (this.z - this.prevPosZ) * tickDelta - cameraPos.z);

        float cX = (float) Math.cos(this.rotationX);
        float sX = (float) Math.sin(this.rotationX);
        float cY = (float) Math.cos(this.rotationY);
        float sY = (float) Math.sin(this.rotationY);
        float cZ = (float) Math.cos(this.rotationZ);
        float sZ = (float) Math.sin(this.rotationZ);

        float[][] points = {
                {-halfX, -halfY, -halfZ}, {halfX, -halfY, -halfZ},
                {halfX, halfY, -halfZ}, {-halfX, halfY, -halfZ},
                {-halfX, -halfY, halfZ}, {halfX, -halfY, halfZ},
                {halfX, halfY, halfZ}, {-halfX, halfY, halfZ}
        };

        for (float[] point : points) {
            float x = point[0], y = point[1], z = point[2];
            float y1 = y * cX - z * sX;
            float z1 = y * sX + z * cX;
            float x2 = x * cY + z1 * sY;
            float z2 = -x * sY + z1 * cY;
            point[0] = x2 * cZ - y1 * sZ + px;
            point[1] = x2 * sZ + y1 * cZ + py;
            point[2] = z2 + pz;
        }

        float minU = this.getMinU(), maxU = this.getMaxU();
        float minV = this.getMinV(), maxV = this.getMaxV();
        int light = this.getBrightness(tickDelta);
        int overlay = OverlayTexture.DEFAULT_UV;

        emitFace(vertices, points, new int[]{0, 1, 2, 3}, 0, 0, -1, minU, minV, maxU, maxV, light, overlay);
        emitFace(vertices, points, new int[]{5, 4, 7, 6}, 0, 0, 1, minU, minV, maxU, maxV, light, overlay);
        emitFace(vertices, points, new int[]{4, 0, 3, 7}, -1, 0, 0, minU, minV, maxU, maxV, light, overlay);
        emitFace(vertices, points, new int[]{1, 5, 6, 2}, 1, 0, 0, minU, minV, maxU, maxV, light, overlay);
        emitFace(vertices, points, new int[]{3, 2, 6, 7}, 0, 1, 0, minU, minV, maxU, maxV, light, overlay);
        emitFace(vertices, points, new int[]{4, 5, 1, 0}, 0, -1, 0, minU, minV, maxU, maxV, light, overlay);
    }

    private static void emitFace(
            VertexConsumer vertices, float[][] points, int[] face,
            float nx, float ny, float nz,
            float minU, float minV, float maxU, float maxV,
            int light, int overlay
    ) {
        int[] uv = {0, 1, 2, 3};
        float[] us = {minU, maxU, maxU, minU};
        float[] vs = {maxV, maxV, minV, minV};
        for (int i = 0; i < 4; i++) {
            float[] p = points[face[i]];
            vertices.vertex(p[0], p[1], p[2], 0xFFFFFFFF,
                    us[uv[i]], vs[uv[i]], overlay, light, nx, ny, nz);
        }
    }
}
