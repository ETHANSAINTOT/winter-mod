package fr.mountain;

import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Sounds of the blocks of the game, by their name. */
final class Noise {
    private Noise() {
    }

    static SoundEvent of(String name) {
        return BuiltInRegistries.SOUND_EVENT.getValue(Identifier.withDefaultNamespace(name));
    }

    /** A sound for one player only. */
    static void tell(ServerPlayer p, SoundEvent s, SoundSource from, float loud, float pitch) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), from, p.getX(), p.getY(), p.getZ(), loud, pitch, p.getRandom().nextLong()));
    }
}
