package dev.realisticphysics.mixin;

import dev.realisticphysics.RealisticPhysicsClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client-only visual debris for explosions. */
@Mixin(Explosion.class)
public abstract class ExplosionClientMixin {
    @Shadow @Final private World world;

    @Inject(method = "affectWorld", at = @At("HEAD"))
    private void realisticphysics$captureExplosionFragments(boolean particles, CallbackInfo ci) {
        if (particles && world instanceof ClientWorld clientWorld) {
            RealisticPhysicsClient.captureExplosionFragments(
                    clientWorld, (Explosion) (Object) this
            );
        }
    }

    @Inject(method = "affectWorld", at = @At("TAIL"))
    private void realisticphysics$spawnExplosionFragments(boolean particles, CallbackInfo ci) {
        if (particles && world instanceof ClientWorld clientWorld) {
            RealisticPhysicsClient.spawnExplosionFragments(
                    clientWorld, (Explosion) (Object) this
            );
        }
    }
}
