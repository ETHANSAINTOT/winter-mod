package fr.mountain.mixin;

import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/**
 * Packed positions spend 26 bits on X and Z and 12 on Y, which caps every world at 4064 blocks.
 * One bit less on each side (16.7 million blocks from the origin) leaves 14 for the height.
 */
@Mixin(BlockPos.class)
abstract class Packing {
    @ModifyConstant(method = "<clinit>", constant = @Constant(intValue = 30000000))
    private static int mountainTall(int limit) {
        return 16000000;
    }
}
