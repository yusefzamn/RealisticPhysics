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
 * Small textured cuboid rendered as 3D geometry in the terrain particle batch.
 * Motion and collision remain client-side and bounded.
 */
public final class BlockFragmentParticle extends BlockDustParticle {
    private static final int MAX_BOUNCES = 2;
    private static final int[][] FACES = {
            {0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7},
            {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}
    };
    private static final float[][] NORMALS = {
            {0, 0, -1}, {0, 0, 1}, {-1, 0, 0},
            {1, 0, 0}, {0, 1, 0}, {0, -1, 0}
    };

    private final float halfX;
    private final float halfY;
    private final float halfZ;
    private final float spinX;
    private final float spinY;
    private final float spinZ;
    private final float[][] renderPoints = new float[8][3];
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

        float cX = (float) Math.cos(this.rotationX), sX = (float) Math.sin(this.rotationX);
        float cY = (float) Math.cos(this.rotationY), sY = (float) Math.sin(this.rotationY);
        float cZ = (float) Math.cos(this.rotationZ), sZ = (float) Math.sin(this.rotationZ);

        setPoint(0, -halfX, -halfY, -halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(1,  halfX, -halfY, -halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(2,  halfX,  halfY, -halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(3, -halfX,  halfY, -halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(4, -halfX, -halfY,  halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(5,  halfX, -halfY,  halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(6,  halfX,  halfY,  halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(7, -halfX,  halfY,  halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);

        int light = this.getBrightness(tickDelta);
        int overlay = OverlayTexture.DEFAULT_UV;
        for (int face = 0; face < FACES.length; face++) {
            float[] normal = NORMALS[face];
            emitFace(vertices, FACES[face], normal[0], normal[1], normal[2],
                    cX, sX, cY, sY, cZ, sZ, light, overlay);
        }
    }

    private void setPoint(
            int index, float x, float y, float z, float px, float py, float pz,
            float cX, float sX, float cY, float sY, float cZ, float sZ
    ) {
        float y1 = y * cX - z * sX;
        float z1 = y * sX + z * cX;
        float x2 = x * cY + z1 * sY;
        float z2 = -x * sY + z1 * cY;
        float[] point = this.renderPoints[index];
        point[0] = x2 * cZ - y1 * sZ + px;
        point[1] = x2 * sZ + y1 * cZ + py;
        point[2] = z2 + pz;
    }

    private void emitFace(
            VertexConsumer vertices, int[] face, float nx, float ny, float nz,
            float cX, float sX, float cY, float sY, float cZ, float sZ,
            int light, int overlay
    ) {
        float ny1 = ny * cX - nz * sX;
        float nz1 = ny * sX + nz * cX;
        float nx2 = nx * cY + nz1 * sY;
        float nz2 = -nx * sY + nz1 * cY;
        float normalX = nx2 * cZ - ny1 * sZ;
        float normalY = nx2 * sZ + ny1 * cZ;
        float normalZ = nz2 + 0.0f;

        float minU = this.getMinU(), maxU = this.getMaxU();
        float minV = this.getMinV(), maxV = this.getMaxV();
        for (int i = 0; i < 4; i++) {
            float[] point = this.renderPoints[face[i]];
            float u = (i == 0 || i == 3) ? minU : maxU;
            float v = i < 2 ? maxV : minV;
            vertices.vertex(point[0], point[1], point[2], 0xFFFFFFFF,
                    u, v, overlay, light, normalX, normalY, normalZ);
        }
    }
}
