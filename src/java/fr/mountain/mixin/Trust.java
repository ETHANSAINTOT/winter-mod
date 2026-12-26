package fr.mountain.mixin;

import fr.mountain.Ride;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/**
 * The server replays every move of a mount in one straight line. Skis hop several bumps within a tick, so the replay stops
 * at the first one, and past a quarter of a block the rider is thrown back. Leave room for one tick at full speed; the
 * place reached must still be free of blocks.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class Trust {
    @Shadow
    public ServerPlayer player;

    @ModifyConstant(method = "handleMoveVehicle", constant = @Constant(doubleValue = .0625))
    private double mountainTolerance(double d) {
        return player.getRootVehicle() instanceof Ride ? 16 : d;
    }
}
