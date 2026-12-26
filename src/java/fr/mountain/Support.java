package fr.mountain;

import net.minecraft.world.level.block.sounds.BlockSoundSets;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** What a cable hangs from: the bullwheel of a station or the head of a pylon, set on whatever one likes to build. */
final class Support extends Block implements Mountain.Told {
    /** Opens the control panel; filled in by the client. */
    static Consumer<Ropeway> panel = w -> {
    };
    final LiftTrack.Role role;
    /** Bullwheels end a line; the others carry it. */
    final boolean wheel;

    Support(LiftTrack.Role role) {
        super(Mountain.props().strength(2.5f).sound(BlockSoundSets.METAL).noOcclusion());
        this.role = role;
        wheel = role == LiftTrack.Role.END;
    }

    public InteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).getItem() instanceof Cable) {
            return InteractionResult.PASS;
        }
        Ropeway w = LiftNetwork.through(l, p);
        if (l.isClientSide()) {
            if (w != null) {
                panel.accept(w);
            }
            return InteractionResult.SUCCESS;
        }
        if (w == null && player instanceof ServerPlayer sp) {
            Mountain.info(sp, wheel ? "Link it to another bullwheel with a haul cable"
                : role == LiftTrack.Role.STATION ? "A haul cable stops here on its way" : "A haul cable can pass here");
        }
        return InteractionResult.CONSUME;
    }

    public void neighborChanged(BlockState s, Level l, BlockPos p, Block b, net.minecraft.world.level.redstone.Orientation from, boolean moved) {
        if (role != LiftTrack.Role.PYLON && l instanceof ServerLevel sl) {
            Ropeway w = LiftNetwork.through(sl, p);
            if (w != null) {
                LiftNetwork.power(sl, w);
            }
        }
    }

    /** Says where the vehicles would hit something, one line for each block, the first ones only. */
    static void obstacles(ServerLevel l, ServerPlayer p, Ropeway w) {
        var report = LiftNetwork.of(l).inspect(l, w);
        if (report.crossed() != null) {
            p.sendSystemMessage(T.of("Meets another lift: %s", T.of(report.crossed())).withStyle(net.minecraft.ChatFormatting.RED));
        }
        if (report.blocks().isEmpty()) {
            return;
        }
        var out = T.of("In the way of the vehicles:").withStyle(net.minecraft.ChatFormatting.RED);
        for (BlockPos b : report.blocks().subList(0, Math.min(6, report.blocks().size()))) {
            out.append(" [" + b.getX() + " " + b.getY() + " " + b.getZ() + "]");
        }
        p.sendSystemMessage(out);
    }

    protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel l, BlockPos p, boolean moved) {
        LiftNetwork.broken(l, p);
        super.affectNeighborsAfterRemoval(s, l, p, moved);
    }

    public void tell(java.util.function.Consumer<Component> out) {
        out.accept(T.of(wheel ? "One at each end of a lift, on any structure"
            : role == LiftTrack.Role.STATION ? "Half-way: riders get on and off, the cable may turn"
                : "Along the way, on top of any pillar")
            .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** The haul cable: click a bullwheel, the pylons in order, then the other bullwheel. */
    static final class Cable extends Item {
        Cable() {
            super(Mountain.goods().stacksTo(1));
        }

        static List<BlockPos> line(ItemStack s) {
            int[] a = Tags.ints(Tags.of(s), "Line");
            List<BlockPos> l = new ArrayList<>();
            for (int i = 0; i + 2 < a.length; i += 3) {
                l.add(new BlockPos(a[i], a[i + 1], a[i + 2]));
            }
            return l;
        }

        private static void keep(ItemStack s, List<BlockPos> l) {
            if (l.isEmpty()) {
                Tags.edit(s, t -> t.remove("Line"));
                return;
            }
            int[] a = new int[l.size() * 3];
            int i = 0;
            for (BlockPos p : l) {
                a[i++] = p.getX();
                a[i++] = p.getY();
                a[i++] = p.getZ();
            }
            Tags.edit(s, t -> t.putIntArray("Line", a));
        }

        public boolean isFoil(ItemStack s) {
            return !line(s).isEmpty();
        }

        public void appendHoverText(ItemStack s, net.minecraft.world.item.Item.TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay shown, java.util.function.Consumer<Component> out, TooltipFlag f) {
            for (String t : new String[] {"Click a bullwheel, then each pylon head, then the other bullwheel",
                "Sneak + click: start again"}) {
                out.accept(T.of(t).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        }

        public InteractionResult use(Level l, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (!p.isShiftKeyDown() || line(s).isEmpty()) {
                return InteractionResult.PASS;
            }
            if (p instanceof ServerPlayer sp) {
                keep(s, List.of());
                Mountain.info(sp, "Cable rolled up");
            }
            return InteractionResult.SUCCESS;
        }

        public InteractionResult useOn(UseOnContext c) {
            Level l = c.getLevel();
            BlockPos p = c.getClickedPos();
            ItemStack s = c.getItemInHand();
            if (c.getPlayer() != null && c.getPlayer().isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            if (!(l.getBlockState(p).getBlock() instanceof Support b)) {
                return InteractionResult.PASS;
            }
            if (!(l instanceof ServerLevel sl) || !(c.getPlayer() instanceof ServerPlayer sp)) {
                return InteractionResult.SUCCESS;
            }
            List<BlockPos> line = line(s);
            // A saved cable may refer to supports broken since, or left in another world.
            line.removeIf(q -> sl.isLoaded(q) && !(sl.getBlockState(q).getBlock() instanceof Support));
            if (LiftNetwork.through(sl, p) != null) {
                Mountain.info(sp, "This support already carries a cable");
                return InteractionResult.CONSUME;
            }
            if (line.isEmpty() && !b.wheel) {
                Mountain.info(sp, "A lift starts from a bullwheel");
                return InteractionResult.CONSUME;
            }
            if (!line.isEmpty()) {
                String no = LiftBuilder.refuse(sl, line, p);
                if (no != null) {
                    Mountain.info(sp, no);
                    return InteractionResult.CONSUME;
                }
            }
            line.add(p.immutable());
            if (line.size() > 1 && b.wheel) {
                Ropeway w = LiftBuilder.create(sl, sp, line);
                keep(s, List.of());
                Logbook.grant(sp, "engineer");
                sp.sendOverlayMessage(T.of("%s: %s m, %s vehicles • click a bullwheel to set it up", T.of(w.name), (int) w.track.top, w.count));
                if (w.obstructed) {
                    obstacles(sl, sp, w);
                }
                l.playSound(null, p, net.minecraft.sounds.SoundEvents.ANVIL_USE, net.minecraft.sounds.SoundSource.BLOCKS, .7f, 1.3f);
                return InteractionResult.CONSUME;
            }
            keep(s, line);
            l.playSound(null, p, Noise.of("block.chain.place"), net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
            Mountain.info(sp,
                line.size() == 1 ? "Now the first pylon head, or the other bullwheel" : T.pack("Support %s attached", line.size()));
            return InteractionResult.CONSUME;
        }
    }
}
