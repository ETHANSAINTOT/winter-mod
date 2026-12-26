package fr.mountain.mixin;

import fr.mountain.Ahead;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Chunks are sent nearest first, around the point where a fast traveller is about to be. Not vital: another mod may have its own way. */
@Mixin(PlayerChunkSender.class)
abstract class Sent {
    @Redirect(method = "sendNextChunks", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;chunkPosition()Lnet/minecraft/world/level/ChunkPos;"), require = 0)
    private ChunkPos mountainAhead(ServerPlayer p) {
        return Ahead.centre(p, p.chunkPosition());
    }
}
