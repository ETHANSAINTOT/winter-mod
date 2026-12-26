package fr.mountain;

import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.util.ProblemReporter;
import net.minecraft.nbt.NbtOps;
import net.minecraft.core.HolderLookup;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.*;

/** The mod keeps its notes as plain tags, on the items and in the saves; this is where they meet the components and codecs of the game. */
final class Tags {
    private Tags() {
    }

    /** What is written on an item, never null; changing it changes nothing. */
    static CompoundTag of(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? new CompoundTag() : d.copyTag();
    }

    static void edit(ItemStack s, Consumer<CompoundTag> how) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, how);
    }

    static UUID uuid(CompoundTag t, String key) {
        return t.read(key, UUIDUtil.CODEC).orElse(null);
    }

    static void uuid(CompoundTag t, String key, UUID id) {
        t.store(key, UUIDUtil.CODEC, id);
    }

    static int[] ints(CompoundTag t, String key) {
        return t.getIntArray(key).orElseGet(() -> new int[0]);
    }

    static byte[] bytes(CompoundTag t, String key) {
        return t.getByteArray(key).orElseGet(() -> new byte[0]);
    }

    static CompoundTag stack(ItemStack s, HolderLookup.Provider all) {
        return s.isEmpty() ? new CompoundTag() : (CompoundTag) ItemStack.CODEC.encodeStart(all.createSerializationContext(NbtOps.INSTANCE), s).result().orElseGet(CompoundTag::new);
    }

    static ItemStack stack(CompoundTag t, HolderLookup.Provider all) {
        return t.isEmpty() ? ItemStack.EMPTY : ItemStack.CODEC.parse(all.createSerializationContext(NbtOps.INSTANCE), t).result().orElse(ItemStack.EMPTY);
    }

    /** Fills in a block entity from a tag. */
    static void load(BlockEntity e, CompoundTag t, HolderLookup.Provider all) {
        e.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, all, t));
    }

    static <T extends SavedData> SavedDataType<T> saved(String name, Supplier<T> fresh, Function<CompoundTag, T> read, BiFunction<T, CompoundTag, CompoundTag> write) {
        return new SavedDataType<>(Identifier.fromNamespaceAndPath("mountain", name), fresh, CompoundTag.CODEC.xmap(read, d -> write.apply(d, new CompoundTag())));
    }
}
