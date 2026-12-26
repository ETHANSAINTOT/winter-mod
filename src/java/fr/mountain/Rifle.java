package fr.mountain;

import net.minecraft.world.InteractionResult;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Biathlon rifle: it only ever touches the targets, and shakes in the hands of who has just stopped. */
final class Rifle extends Item {
    private static final double RANGE = 60;
    /** Spread at rest, and what the breath of a racer adds to it, in radians. */
    private static final double STEADY = .0025, BREATH = .03;

    Rifle() {
        super(Mountain.goods().stacksTo(1));
    }

    public InteractionResult use(Level l, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        p.getCooldowns().addCooldown(s, 22);
        if (l instanceof ServerLevel sl && p instanceof ServerPlayer sp) {
            Race race = Race.state(sp);
            double spread = STEADY + BREATH * race.breath;
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle().add(l.getRandom().nextGaussian() * spread, l.getRandom().nextGaussian() * spread, l.getRandom().nextGaussian() * spread).normalize();
            BlockHitResult hit = l.clip(new ClipContext(eye, eye.add(look.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            sl.playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1, 1.7f);
            sl.sendParticles(ParticleTypes.SMOKE, eye.x + look.x, eye.y + look.y - .1, eye.z + look.z, 3, .03, .03, .03, .01);
            var at = hit.getBlockPos();
            boolean down = hit.getType() == HitResult.Type.BLOCK && l.getBlockState(at).getBlock() instanceof RunFittings.Target && RunFittings.Target.hit(l, at, l.getBlockState(at));
            if (down) {
                race.runShots++;
                Logbook.score(sp, "ski", 5);
            }
            Mountain.info(sp, down ? T.pack("Hit! • %s of 5", Math.min(5, race.runShots)) : race.breath > .4 ? "Missed • Catch your breath first" : "Missed");
        }
        return InteractionResult.SUCCESS;
    }

    public void appendHoverText(ItemStack s, net.minecraft.world.item.Item.TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay shown, java.util.function.Consumer<Component> out, TooltipFlag f) {
        out.accept(T.of("Click: shoot at a biathlon target").withStyle(ChatFormatting.GRAY));
        out.accept(T.of("Stand still a moment: your breath makes it shake").withStyle(ChatFormatting.GRAY));
    }
}
