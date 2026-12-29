package dev.realisticphysics.mixin;

import dev.realisticphysics.StructuralCollapseManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @Shadow @Final private World world;

    @Inject(method = "affectWorld", at = @At("HEAD"))
    private void realisticphysics$captureExplosionDebris(boolean particles, CallbackInfo ci) {
        if (world instanceof ServerWorld serverWorld) {
            StructuralCollapseManager.beforeExplosion(serverWorld, (Explosion) (Object) this);
        }
    }

    @Inject(method = "affectWorld", at = @At("TAIL"))
    private void realisticphysics$processExplosionDebris(boolean particles, CallbackInfo ci) {
        if (world instanceof ServerWorld serverWorld) {
            StructuralCollapseManager.onExplosion(serverWorld, (Explosion) (Object) this);
        }
    }
}
