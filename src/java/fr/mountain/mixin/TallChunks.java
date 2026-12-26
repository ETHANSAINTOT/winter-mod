package fr.mountain.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Chunks are saved with the height of each section in one byte. The alpine dimension has 368 sections: past 127
 * the numbers wrap and the empty sky of a column would come back in place of its ground. Those are saved whole.
 */
@Mixin(SerializableChunkData.class)
abstract class TallChunks {
    @Redirect(method = "write", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;putByte(Ljava/lang/String;B)V"))
    private void mountainHigh(CompoundTag tag, String key, byte value, @Local SerializableChunkData.SectionData section) {
        if (section.y() == value) {
            tag.putByte(key, value);
        } else {
            tag.putInt(key, section.y());
        }
    }

    @ModifyVariable(method = "parse", at = @At("STORE"), name = "y")
    private static int mountainWhole(int section, @Local(name = "sectionTag") CompoundTag tag) {
        return tag.getIntOr("Y", 0);
    }
}
