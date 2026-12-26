package fr.mountain.mixin;

import fr.mountain.Timings;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Measures the lighting of a chunk, from the request to the result. */
@Mixin(ThreadedLevelLightEngine.class)
abstract class Lit {
    @Inject(method = "lightChunk", at = @At("RETURN"), require = 0)
    private void mountainMeasure(ChunkAccess chunk, boolean lit, CallbackInfoReturnable<CompletableFuture<ChunkAccess>> r) {
        long start = System.nanoTime();
        r.getReturnValue().whenComplete((c, e) -> Timings.Stage.LIGHT.since(start));
    }
}
