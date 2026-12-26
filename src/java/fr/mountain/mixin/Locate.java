package fr.mountain.mixin;

import fr.mountain.Mountain;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.LocateCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Up here a place without its altitude is of little use: /locate gives the real one, and its link leads to the ground. */
@Mixin(LocateCommand.class)
public class Locate {
    @ModifyVariable(method = "showLocateResult(Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/core/BlockPos;Lcom/mojang/datafixers/util/Pair;Ljava/lang/String;ZLjava/lang/String;Ljava/time/Duration;)I", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static boolean mountain$height(boolean absolute, CommandSourceStack s) {
        return absolute || s.getLevel().dimension() == Mountain.WORLD;
    }
}
