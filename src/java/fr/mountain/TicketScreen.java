package fr.mountain;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The ticket machine: one button for every kind of pass. */
final class TicketScreen extends Screen {
    private static final String[] HELP = {"One day, every lift of this resort", "Seven days, every lift of this resort", "Ninety days, every lift of this resort",
        "One day, cabins and trains only", "One day, the learners' lifts only", "Seven days, every lift of every resort"};
    private final BlockPos at;

    TicketScreen(BlockPos at) {
        super(T.of("Ticket machine"));
        this.at = at;
    }

    public boolean isPauseScreen() {
        return false;
    }

    protected void init() {
        int y = height / 2 - 62;
        for (SkiPass.Kind k : SkiPass.Kind.values()) {
            var b = addRenderableWidget(Button.builder(T.of(k.price == 1 ? "%s: %s emerald" : "%s: %s emeralds", T.of(k.label), k.price), x -> {
                var buf = Wire.sheet();
                buf.writeBlockPos(at);
                buf.writeByte(k.ordinal());
                Wire.ask(SkiPass.BUY, buf);
                onClose();
            }).bounds(width / 2 - 100, y, 200, 20).build());
            b.setTooltip(Tooltip.create(T.of(HELP[k.ordinal()])));
            b.active = minecraft.player.isCreative() || minecraft.player.getInventory().countItem(Items.EMERALD) >= k.price;
            y += 22;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(width / 2 - 50, y + 6, 100, 20).build());
    }

    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int mx = g.mouseX(), my = g.mouseY();
        Ink.centred(g, font, title, width / 2, height / 2 - 92, 0xffffff);
        Ink.centred(g, font, T.of(Settings.rules.passes ? "The lifts ask for a pass here" : "The lifts are free here: a pass only counts your rides"), width / 2, height / 2 - 78, 0xa8c4d8);
        g.item(new ItemStack(Mountain.items.get("lift_pass")), width / 2 - 124, height / 2 - 96);
    }
}
