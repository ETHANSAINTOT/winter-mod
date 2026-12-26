package fr.mountain;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import static net.minecraft.commands.Commands.literal;

/** /mountainview: what concerns this screen only, the server has no say in it. */
final class ClientGuide {
    private ClientGuide() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("mountainview")
            .then(literal("performance").executes(c -> performance(c.getSource()))
                .then(literal("reset").executes(c -> {
                    Timings.reset();
                    c.getSource().sendSystemMessage(T.of("Measures started again"));
                    return 1;
                })))
            .then(literal("modest").executes(c -> {
                Settings.client.modest = !Settings.client.modest;
                Settings.saveClient();
                c.getSource().sendSystemMessage(T.of(Settings.client.modest ? "Light graphics" : "Full graphics"));
                return 1;
            }))
            .then(literal("reload").executes(c -> {
                Settings.loadClient();
                c.getSource().sendSystemMessage(T.of("Configuration read again"));
                return 1;
            })));
    }

    private static int performance(CommandSourceStack s) {
        s.sendSystemMessage(T.of("— Drawing —").withStyle(ChatFormatting.AQUA));
        s.sendSystemMessage(T.of(T.pack("%s frames a second", Minecraft.getInstance().getFps())));
        for (String l : Timings.report(true)) {
            s.sendSystemMessage(T.of(l));
        }
        return 1;
    }
}
