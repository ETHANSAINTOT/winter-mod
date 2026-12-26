package fr.mountain;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.*;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import static net.minecraft.commands.Commands.*;
import static fr.mountain.Mountain.*;

final class SignMaker {
    private static final List<String> COLOURS = List.of("green", "blue", "red", "black");

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = literal("piste");
        Map.of("green", DyeColor.LIME, "blue", DyeColor.BLUE, "red", DyeColor.RED, "black", DyeColor.BLACK)
            .forEach((label, color) -> root.then(literal(label).then(argument("number", IntegerArgument.integer(1, 999))
                .then(argument("name", StringArgument.greedyString()).executes(
                    ctx -> print(ctx.getSource().getPlayerOrException(), label, color, IntegerArgument.getInteger(ctx, "number"),
                        StringArgument.getString(ctx, "name")))))));
        dispatcher.register(root);
    }

    static int print(ServerPlayer p, String label, DyeColor color, int number, String name) {
        if (name.isBlank() || name.length() > 24) {
            info(p, "The name takes 1 to 24 characters");
            return 0;
        }
        ItemStack stack = p.getMainHandItem();
        if (!stack.is(Items.SPRUCE_SIGN) && !stack.is(items.get("direction_board"))) {
            info(p, "Hold a direction board or a spruce sign");
            return 0;
        }
        for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-4, -3, -4), p.blockPosition().offset(4, 3, 4))) {
            if (!p.level().getBlockState(b).is(blocks.get("maker"))) {
                continue;
            }
            var data = DirectionBoard.BoardText.tag(Integer.toString(number), name, Resort.COLOURS[COLOURS.indexOf(label)], 1);
            data.putInt("Color", COLOURS.indexOf(label));
            ItemStack sign = new ItemStack(items.get("direction_board"));
            Tags.edit(sign, own -> own.merge(data));
            sign.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(number + " • " + name));
            if (!p.isCreative()) {
                stack.shrink(1);
            }
            if (!p.addItem(sign)) {
                Block.popResource(p.level(), b, sign);
            }
            p.sendOverlayMessage(Component.literal(number + " • " + name));
            return 1;
        }
        info(p, "Come closer to the sign workshop");
        return 0;
    }
}
