package fr.mountain;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Office of the competitions: programme, rankings, replays and heats. */
final class EventBoard extends Fittings.Fixed {
    /** Opens the screen; filled in by the client. */
    static Runnable open = () -> {
    };

    EventBoard() {
        super(Fittings.wood().lightLevel(s -> 7), true, 0, 0, 6, 16, 19, 10);
    }

    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide()) {
            open.run();
        }
        return InteractionResult.SUCCESS;
    }
}
