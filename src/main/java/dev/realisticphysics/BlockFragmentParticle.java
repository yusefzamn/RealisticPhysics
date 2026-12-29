package dev.realisticphysics;

import java.util.Optional;

import net.minecraft.block.BlockState;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleGroup;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Small textured cuboid rendered as 3D geometry in the terrain particle batch.
 * Motion and collision remain client-side and bounded.
 */
public final class BlockFragmentParticle extends BlockDustParticle {
    private static final int MAX_BOUNCES = 2;
    private static final ParticleGroup FRAGMENT_GROUP = new ParticleGroup(96);
    private static final float DEFAULT_GROUND_FRICTION = 0.72f;
    private static final float MIN_GROUND_FRICTION = 0.55f;
    private static final float MAX_GROUND_FRICTION = 0.92f;
    private static final int[][] FACES = {
            {0, 3, 2, 1}, {5, 6, 7, 4}, {4, 7, 3, 0},
            {1, 2, 6, 5}, {3, 7, 6, 2}, {4, 0, 1, 5}
    };
    private static final float[][] NORMALS = {
            {0, 0, -1}, {0, 0, 1}, {-1, 0, 0},
            {1, 0, 0}, {0, 1, 0}, {0, -1, 0}
    };

    private final float halfX;
    private final float halfY;
    private final float halfZ;
    private float spinX;
    private float spinY;
    private float spinZ;
    private final float[] renderPoints = new float[24];
    private int bounceCount;
    private boolean hasEnteredWater;
    private float rotationX;
    private float rotationY;
    private float rotationZ;
    private float previousRotationX;
    private float previousRotationY;
    private float previousRotationZ;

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
        this.previousRotationX = this.rotationX;
        this.previousRotationY = this.rotationY;
        this.previousRotationZ = this.rotationZ;
    }

    @Override
    public void tick() {
        this.previousRotationX = this.rotationX;
        this.previousRotationY = this.rotationY;
        this.previousRotationZ = this.rotationZ;
        boolean wasOnGround = this.onGround;
        double incomingX = this.velocityX;
        double incomingY = this.velocityY;
        double incomingZ = this.velocityZ;
        super.tick();
        handleWaterContact();

        // Particle.move clips blocked motion. A sharp loss of displacement
        // indicates contact; use a small damped response instead of a rigid solver.
        double movedX = this.x - this.prevPosX;
        double movedY = this.y - this.prevPosY;
        double movedZ = this.z - this.prevPosZ;
        boolean hitX = Math.abs(incomingX) > 0.035
                && Math.abs(movedX) < Math.abs(incomingX) * 0.35;
        boolean hitZ = Math.abs(incomingZ) > 0.035
                && Math.abs(movedZ) < Math.abs(incomingZ) * 0.35;
        if (hitX) {
            this.velocityX = -incomingX * 0.18;
        }
        if (hitZ) {
            this.velocityZ = -incomingZ * 0.18;
        }
        // A ceiling impact is handled separately from the floor bounce so a
        // fragment cannot retain upward velocity after its movement was clipped.
        boolean hitCeiling = incomingY > 0.045 && movedY < incomingY * 0.35;
        if (hitCeiling) {
            this.velocityY = -incomingY * 0.12;
        }
        boolean hitFloor = !wasOnGround && this.onGround;

        if (hitFloor && incomingY < -0.12
                && this.bounceCount < MAX_BOUNCES) {
            this.bounceCount++;
            this.velocityY = Math.min(0.20, Math.max(0.055, -incomingY * 0.30));
            this.velocityX *= 0.58;
            this.velocityZ *= 0.58;
            this.onGround = false;
        } else if (this.onGround) {
            // Read the block directly below only while grounded. Its slipperiness
            // controls how quickly fragments slide, without extra world scans.
            float friction = getGroundFriction();
            this.spinX = clamp(this.spinX * 0.45f + (float) this.velocityZ * 1.8f, -0.22f, 0.22f);
            this.spinZ = clamp(this.spinZ * 0.45f - (float) this.velocityX * 1.8f, -0.22f, 0.22f);
            this.velocityX *= friction;
            this.velocityZ *= friction;
            this.spinY *= 0.68f;

            if (Math.abs(this.velocityX) < 0.008) this.velocityX = 0.0;
            if (Math.abs(this.velocityZ) < 0.008) this.velocityZ = 0.0;
            if (this.velocityX == 0.0 && this.velocityZ == 0.0) {
                this.spinX *= 0.62f;
                this.spinZ *= 0.62f;
                if (Math.abs(this.spinX) < 0.012f) this.spinX = 0.0f;
                if (Math.abs(this.spinZ) < 0.012f) this.spinZ = 0.0f;
            }
        }

        if (hitX || hitZ || hitCeiling || hitFloor) {
            BlockPos impactPos;
            if (hitX) {
                impactPos = BlockPos.ofFloored(
                        this.x + Math.signum(incomingX) * (this.halfX + 0.02f), this.y, this.z);
            } else if (hitZ) {
                impactPos = BlockPos.ofFloored(
                        this.x, this.y, this.z + Math.signum(incomingZ) * (this.halfZ + 0.02f));
            } else if (hitCeiling) {
                impactPos = BlockPos.ofFloored(this.x, this.y + this.halfY + 0.02f, this.z);
            } else {
                impactPos = BlockPos.ofFloored(this.x, this.y - this.halfY - 0.02f, this.z);
            }
            RealisticPhysicsClient.spawnFragmentImpactDust(
                    this.world, impactPos, this.x, this.y, this.z,
                    incomingX, incomingY, incomingZ
            );
        }

        this.rotationX += this.spinX;
        this.rotationY += this.spinY;
        this.rotationZ += this.spinZ;

        if (this.age > this.maxAge - 8) {
            this.setAlpha(Math.max(0.0f, (this.maxAge - this.age) / 8.0f));
        }
    }

    private void handleWaterContact() {
        if (this.hasEnteredWater) {
            return;
        }
        BlockPos fluidPos = BlockPos.ofFloored(this.x, this.y, this.z);
        if (!this.world.getFluidState(fluidPos).isIn(FluidTags.WATER)) {
            return;
        }

        this.hasEnteredWater = true;
        this.velocityX *= 0.62;
        this.velocityY *= 0.38;
        this.velocityZ *= 0.62;

        // One lightweight splash per fragment, never a per-tick water effect.
        this.world.addParticle(
                ParticleTypes.SPLASH,
                this.x, this.y, this.z,
                this.velocityX * 0.18, 0.035, this.velocityZ * 0.18
        );
    }

    private float getGroundFriction() {
        BlockPos below = BlockPos.ofFloored(this.x, this.y - 0.05, this.z);
        if (!this.world.isChunkLoaded(below.getX() >> 4, below.getZ() >> 4)) {
            return DEFAULT_GROUND_FRICTION;
        }
        float slipperiness = this.world.getBlockState(below).getBlock().getSlipperiness();
        return clamp(DEFAULT_GROUND_FRICTION * (slipperiness / 0.6f),
                MIN_GROUND_FRICTION, MAX_GROUND_FRICTION);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public Optional<ParticleGroup> getGroup() {
        return Optional.of(FRAGMENT_GROUP);
    }

    @Override
    public void buildGeometry(VertexConsumer vertices, Camera camera, float tickDelta) {
        Vec3d cameraPos = camera.getPos();
        float px = (float) (this.prevPosX + (this.x - this.prevPosX) * tickDelta - cameraPos.x);
        float py = (float) (this.prevPosY + (this.y - this.prevPosY) * tickDelta - cameraPos.y);
        float pz = (float) (this.prevPosZ + (this.z - this.prevPosZ) * tickDelta - cameraPos.z);

        float renderRotationX = this.previousRotationX + (this.rotationX - this.previousRotationX) * tickDelta;
        float renderRotationY = this.previousRotationY + (this.rotationY - this.previousRotationY) * tickDelta;
        float renderRotationZ = this.previousRotationZ + (this.rotationZ - this.previousRotationZ) * tickDelta;
        float cX = (float) Math.cos(renderRotationX), sX = (float) Math.sin(renderRotationX);
        float cY = (float) Math.cos(renderRotationY), sY = (float) Math.sin(renderRotationY);
        float cZ = (float) Math.cos(renderRotationZ), sZ = (float) Math.sin(renderRotationZ);

        setPoint(0, -halfX, -halfY, -halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(1,  halfX, -halfY, -halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(2,  halfX,  halfY, -halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(3, -halfX,  halfY, -halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(4, -halfX, -halfY,  halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(5,  halfX, -halfY,  halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(6,  halfX,  halfY,  halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);
        setPoint(7, -halfX,  halfY,  halfZ, px, py, pz, cX, sX, cY, sY, cZ, sZ);

        int light = this.getBrightness(tickDelta);
        for (int face = 0; face < FACES.length; face++) {
            float[] normal = NORMALS[face];
            emitFace(vertices, FACES[face], normal[0], normal[1], normal[2],
                    cX, sX, cY, sY, cZ, sZ, light);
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
        int offset = index * 3;
        this.renderPoints[offset] = x2 * cZ - y1 * sZ + px;
        this.renderPoints[offset + 1] = x2 * sZ + y1 * cZ + py;
        this.renderPoints[offset + 2] = z2 + pz;
    }

    private void emitFace(
            VertexConsumer vertices, int[] face, float nx, float ny, float nz,
            float cX, float sX, float cY, float sY, float cZ, float sZ,
            int light
    ) {
        float ny1 = ny * cX - nz * sX;
        float nz1 = ny * sX + nz * cX;
        float nx2 = nx * cY + nz1 * sY;
        float normalY = nx2 * sZ + ny1 * cZ;
        float shade = 0.58f + Math.max(0.0f, normalY) * 0.42f;
        float particleAlpha = this.alpha;

        float minU = this.getMinU(), maxU = this.getMaxU();
        float minV = this.getMinV(), maxV = this.getMaxV();
        for (int i = 0; i < 4; i++) {
            int pointOffset = face[i] * 3;
            float u = (i == 0 || i == 3) ? minU : maxU;
            float v = i < 2 ? maxV : minV;
            vertices.vertex(
                    this.renderPoints[pointOffset],
                    this.renderPoints[pointOffset + 1],
                    this.renderPoints[pointOffset + 2])
                    .color(shade, shade, shade, particleAlpha)
                    .texture(u, v)
                    .light(light);
        }
    }
}
