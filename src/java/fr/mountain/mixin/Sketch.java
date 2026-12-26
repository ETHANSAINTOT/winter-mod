package fr.mountain.mixin;

import fr.mountain.Mountain;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Around every chunk generated, a wide ring of others is begun and left without a single block in it. Saving those costs more than
 * beginning them again: they are a pure function of the seed.
 */
@Mixin(ChunkMap.class)
abstract class Sketch {
    @Shadow
    @Final
    ServerLevel level;

    @Inject(method = "save", at = @At("HEAD"), cancellable = true, require = 0)
    private void mountainSketch(ChunkAccess c, CallbackInfoReturnable<Boolean> r) {
        if (level.dimension() == Mountain.WORLD && !c.getPersistedStatus().isOrAfter(ChunkStatus.TERRAIN)) {
            c.tryMarkSaved();
            r.setReturnValue(false);
        }
    }
}
