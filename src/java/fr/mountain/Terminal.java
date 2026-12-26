package fr.mountain;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The sign workshop, and the yellow information post: lifts, runs, weather and cameras of the resort. */
final class Terminal extends Block {
    final boolean transit;

    Terminal(boolean transit) {
        super(Mountain.props().strength(2).lightLevel(state -> transit ? 12 : 5));
        this.transit = transit;
    }

    public InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            if (!transit) {
                p.sendSystemMessage(T.of("Hold a direction board, then type %s", "/piste red 12 The Wall"));
            }
        } else if (transit) {
            Phone.open.run();
        }
        return InteractionResult.SUCCESS;
    }
}
