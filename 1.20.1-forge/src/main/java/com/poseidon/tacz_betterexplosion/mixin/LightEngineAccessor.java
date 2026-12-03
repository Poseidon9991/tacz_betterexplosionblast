package com.poseidon.tacz_betterexplosion.mixin;

import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes {@link LightEngine#chunkSource} so {@link BlockLightEngineMixin} can verify client-side level. */
@Mixin(LightEngine.class)
public interface LightEngineAccessor {

    @Accessor("chunkSource")
    LightChunkGetter tacz_betterexplosion$getChunkSource();
}
