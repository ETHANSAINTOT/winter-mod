package fr.mountain.mixin;

import java.util.*;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Most of the 320 sections of an alpine column hold a single block. Vanilla still unpacks and repacks their
 * 4096 values on the server thread at every save; the result is always that one value and no storage.
 */
@Mixin(PalettedContainer.class)
abstract class Uniform<T> {
    @Inject(method = "pack", at = @At("HEAD"), cancellable = true)
    private void mountainUniform(Strategy<T> strategy,
        CallbackInfoReturnable<PalettedContainerRO.PackedData<T>> cir) {
        List<T> seen = new ArrayList<>(2);
        // The test runs once per palette entry and stops at the second; a global palette answers without running it.
        boolean several = ((PalettedContainer<T>) (Object) this).maybeHas(v -> {
            seen.add(v);
            return seen.size() > 1;
        });
        if (!several && seen.size() == 1) {
            cir.setReturnValue(new PalettedContainerRO.PackedData<>(List.of(seen.get(0)), Optional.empty(), 0));
        }
    }
}
