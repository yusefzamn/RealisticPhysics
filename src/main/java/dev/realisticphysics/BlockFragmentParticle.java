package dev.realisticphysics;

import net.minecraft.block.BlockState;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

/**
 * Lightweight block-textured shard with independent spin and bounded ground bounces.
 * This is a visual particle, not a world entity or a full 3D rigid body.
 */
public final class BlockFragmentParticle extends BlockDustParticle {
    private static final int MAX_BOUNCES = 2;
    private final float spin;
    private int bounceCount;

    public BlockFragmentParticle(
            ClientWorld world,
            double x, double y, double z,
            double velocityX, double velocityY, double velocityZ,
            BlockState state, BlockPos blockPos,
            float size, float spin
    ) {
        super(world, x, y, z, velocityX, velocityY, velocityZ, state, blockPos);
        this.spin = spin;
        this.gravityStrength = 0.92f;
        this.velocityMultiplier = 0.94f;
        this.collidesWithWorld = true;
        this.setMaxAge(28 + this.random.nextInt(15));
        this.scale(size);
        this.angle = this.random.nextFloat() * (float) (Math.PI * 2.0);
        this.prevAngle = this.angle;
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

        this.prevAngle = this.angle;
        this.angle += this.spin;
        if (this.age > this.maxAge - 8) {
            this.setAlpha(Math.max(0.0f, (this.maxAge - this.age) / 8.0f));
        }
    }
}
