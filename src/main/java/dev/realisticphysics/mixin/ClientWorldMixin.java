package dev.realisticphysics.mixin;

import dev.realisticphysics.RealisticPhysicsClient;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
    @Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true)
    private void realisticphysics$replaceVanillaBreakParticles(
            BlockPos pos, BlockState state, CallbackInfo ci
    ) {
        RealisticPhysicsClient.spawnBlockBreakEffects((ClientWorld) (Object) this, pos, state);
        // The custom fragments and dust replace the vanilla high-count block debris burst.
        ci.cancel();
    }
}