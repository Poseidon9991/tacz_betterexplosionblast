package com.poseidon.tacz_betterexplosion.mixin;

import com.poseidon.tacz_betterexplosion.fx.BlastLightMap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Injects transient client-side explosion flash light levels into vanilla {@link BlockLightEngine} so nearby
 * blocks, entities, and particles briefly illuminate with real shadow propagation — works with vanilla lighting,
 * Embeddium/Rubidium, and Oculus shaders without touching server blocks.
 */
@Mixin(BlockLightEngine.class)
public abstract class BlockLightEngineMixin {

    @Inject(method = "getEmission", at = @At("RETURN"), cancellable = true, require = 0)
    private void tacz_betterexplosion$applyFlashLight(
            long packedPos, BlockState state, CallbackInfoReturnable<Integer> cir) {
        if (!BlastLightMap.hasActive()) {
            return;
        }
        BlockGetter getter = ((LightEngineAccessor) this).tacz_betterexplosion$getChunkSource().getLevel();
        if (!(getter instanceof Level level) || !level.isClientSide()) {
            return;
        }
        int extra = BlastLightMap.emissionAt(packedPos);
        if (extra > cir.getReturnValueI()) {
            cir.setReturnValue(extra);
        }
    }
}
