package fr.mountain;

import net.minecraft.server.permissions.Permissions;
import java.io.File;
import java.io.IOException;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Packed block positions have 14 bits of height here instead of 12. Other mods may have written packed positions in their own
 * files: the layout used is noted in the save, and compared before the world opens.
 */
final class SaveFormat {
    private static final Logger LOG = LoggerFactory.getLogger("mountain");
    /** Version of everything Mountain writes itself; raised whenever a reader needs to know. */
    static final int VERSION = 4;
    private static String warning;

    private SaveFormat() {
    }

    /** Bits given to the height in a packed position, measured rather than assumed: another mod may have changed them as well. */
    static int heightBits() {
        int bits = 12;
        while (bits < 24 && BlockPos.getY(BlockPos.asLong(3, 1 << bits - 1, 5)) == 1 << bits - 1) {
            bits++;
        }
        return bits;
    }

    private static File file(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("data/mountain_format.dat").toFile();
    }

    /** What is wrong with a save written with these values, or null. */
    static String compare(CompoundTag saved, boolean older, int bits) {
        if (saved == null) {
            return older ? "This world was made without Mountain: positions packed by other mods may be misread. Keep a copy of it" : null;
        }
        if (saved.getIntOr("HeightBits", 0) != bits) {
            return T.pack("This world was saved with %s bits of height in packed positions, the game now uses %s: transport lines may be misplaced. Restore a copy or the former mods", saved.getIntOr("HeightBits", 0), bits);
        }
        if (saved.getIntOr("Version", 0) > VERSION) {
            return "This world was saved by a newer version of Mountain: some of it may be lost";
        }
        return null;
    }

    /** Before any dimension is read. */
    static void check(MinecraftServer s) {
        warning = null;
        File f = file(s);
        CompoundTag saved = null;
        try {
            if (f.isFile()) {
                saved = NbtIo.readCompressed(f.toPath(), net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            }
        } catch (IOException e) {
            LOG.warn("Unreadable save format note", e);
        }
        boolean older = s.getWorldPath(LevelResource.ROOT).resolve("region").toFile().isDirectory() && !s.getWorldPath(LevelResource.ROOT).resolve("dimensions/mountain").toFile().isDirectory();
        int bits = heightBits();
        if (bits < 14) {
            LOG.error("Packed positions only have {} bits of height: another mod undoes the change Mountain needs above 2047 blocks", bits);
        }
        warning = compare(saved, older, bits);
        if (warning != null) {
            LOG.warn("{}", T.of(warning).getString());
            if (saved != null && saved.getIntOr("HeightBits", 0) != bits) {
                // Not overwritten: the warning comes back until somebody has dealt with it.
                return;
            }
        }
        CompoundTag t = new CompoundTag();
        t.putInt("HeightBits", bits);
        t.putInt("Version", VERSION);
        try {
            f.getParentFile().mkdirs();
            NbtIo.writeCompressed(t, f.toPath());
        } catch (IOException e) {
            LOG.warn("Could not note the save format", e);
        }
    }

    /** Whoever runs the world hears about it. */
    static void warn(ServerPlayer p) {
        if (warning != null && (p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || p.level().getServer().isSingleplayer())) {
            p.sendSystemMessage(T.of(warning).withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    }
}
