package fr.mountain;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.mountain.Drawing.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What moves or changes on the equipment of a resort, and the ski patrol. */
final class FittingRenderer extends Drawing.Fixture<Fittings.FittingEntity> {
    private final Font font;

    FittingRenderer(BlockEntityRendererProvider.Context c) {
        font = c.font();
    }

    static final class PatrollerRenderer extends HumanoidMobRenderer<Rescue.Patroller, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
        private static final Identifier SKIN = Mountain.id("textures/entity/patroller.png");

        PatrollerRenderer(EntityRendererProvider.Context c) {
            super(c, new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER)), .5f);
        }

        public HumanoidRenderState createRenderState() {
            return new HumanoidRenderState();
        }

        public Identifier getTextureLocation(HumanoidRenderState s) {
            return SKIN;
        }
    }

    public int getViewDistance() {
        return 64;
    }

    void draw(Fittings.FittingEntity e, float part, PoseStack pose, Paint buffers, int light) {
        BlockState s = e.getBlockState();
        Level l = e.getLevel();
        if (l == null) {
            return;
        }
        Block b = s.getBlock();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        Draw d = new Draw(pose, buffers, light);
        if (b instanceof RunFittings.WindGauge g) {
            wind(d, pose, g.sock, e, l, part);
        } else {
            pose.rotateDegrees(Axis.YP, -s.getValue(Fittings.FACE).toYRot());
            if (b instanceof VillageFittings.ShopSign) {
                for (int side = 0; side < 2; side++) {
                    pose.pushPose();
                    pose.rotateDegrees(Axis.YP, side * 180);
                    pose.translate(0, .46, .08);
                    write(T.of(e.text.isEmpty() ? "Shop" : T.raw(e.text)).getString(), .72f, .02f, 0xfff4e2b0, pose, buffers, light);
                    pose.popPose();
                }
            } else if (b instanceof RunFittings.Marker) {
                pose.translate(0, 1.08, .14);
                write("" + s.getValue(RunFittings.KILOMETRE), .4f, .034f, 0xff101010, pose, buffers, light);
            } else if (b instanceof VillageFittings.Rack) {
                for (int k = 0; k < 3; k++) {
                    skis(d, pose, e.items.get(k), (k - 1) * .32);
                }
            } else if (b instanceof LiftFittings.GarageRail && s.getValue(Fittings.ON)) {
                parked(d, pose, l, e.getBlockPos());
            }
        }
        pose.popPose();
    }

    private void write(String s, float max, float size, int color, PoseStack pose, Paint buffers, int light) {
        float k = Math.min(size, max / Math.max(1, font.width(s)));
        pose.pushPose();
        pose.scale(k, -k, k);
        buffers.text(s, -font.width(s) / 2f, -4, color, pose, light);
        pose.popPose();
    }

    private static void wind(Draw d, PoseStack pose, boolean sock, Fittings.FittingEntity e, Level l, float part) {
        double now = l.getGameTime() + part, blow = Weather.gust(l, e.getBlockPos(), now), a = Weather.heading(l, e.getBlockPos());
        if (!sock) {
            pose.pushPose();
            pose.translate(0, 1.02, 0);
            pose.rotateDegrees(Axis.YP, Mth.lerp(part, e.turnO, e.turn));
            for (int k = 0; k < 3; k++) {
                pose.rotateDegrees(Axis.YP, 120);
                d.box(Blocks.CONCRETE.gray(), .16, 0, 0, .3, .02, .02);
                d.box(Blocks.CONCRETE.white(), .32, 0, 0, .06, .12, .12);
            }
            pose.popPose();
            // The vane below the cups points into the wind.
            pose.translate(0, .82, 0);
            pose.rotate(Axis.YP, (float) -a);
            d.box(Blocks.CONCRETE.red(), .16, 0, 0, .2, .14, .02);
            d.box(Blocks.CONCRETE.gray(), -.04, 0, 0, .5, .02, .02);
            return;
        }
        // Five rings, each hanging a little more than the one before; a strong wind holds them level.
        pose.translate(0, .92, 0);
        pose.rotate(Axis.YP, (float) (-a + Math.sin(now * .05) * .12));
        double hang = Math.max(0, 1 - blow / 45);
        for (int k = 0; k < 5; k++) {
            float dip = (float) (hang * 26 * (k == 0 ? 1.2 : .75) + Math.sin(now * (.15 + blow * .004) - k * .9) * Math.min(7, blow * .16));
            pose.rotateDegrees(Axis.ZP, -dip);
            double w = .34 - k * .045;
            d.box(k % 2 == 0 ? Blocks.WOOL.red() : Blocks.WOOL.white(), .15, 0, 0, .3, w, w);
            pose.translate(.29, 0, 0);
        }
    }

    private static void skis(Draw d, PoseStack pose, ItemStack s, double x) {
        if (!(s.getItem() instanceof Mountain.Gear g)) {
            return;
        }
        pose.pushPose();
        pose.translate(x, .92, .02);
        pose.rotateDegrees(Axis.XP, -97);
        pose.scale(.9f, .9f, .9f);
        Drawing.planks(d, g.name, true, false);
        pose.popPose();
    }

    /** One of the vehicles of the nearest lift, hung on the rail for the night. */
    private static void parked(Draw d, PoseStack pose, Level l, BlockPos p) {
        Ropeway best = null;
        double least = 1e18;
        java.util.List<Ropeway> all = new java.util.ArrayList<>(LiftNetwork.client.around(p.getX(), p.getZ(), 300));
        Resort r = l.dimension() == Mountain.WORLD && Terrain.seed != 0 ? Lattice.at(Terrain.seed, p.getX(), p.getZ()) : null;
        if (r != null && r.isReady()) {
            r.lifts.forEach(q -> all.add(Ropeway.of(r, q)));
        }
        for (Ropeway w : all) {
            double far = Math.hypot(w.heads[0].x() - p.getX(), w.heads[0].z() - p.getZ());
            if (far < least && (w.kind.family == LiftKind.Family.CHAIR || w.kind.family == LiftKind.Family.CABIN) && w.kind != LiftKind.CABLE_CAR) {
                least = far;
                best = w;
            }
        }
        if (best == null) {
            return;
        }
        boolean near = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceToSqr(p.getX(), p.getY(), p.getZ()) < 24 * 24;
        pose.pushPose();
        pose.translate(0, .7 - best.hang(), 0);
        LiftModels.vehicle(d, best, 0, new LiftModels.Look(0, 0, 0, false, near, false, 1 + Math.floorMod(p.getX() * 7 + p.getZ(), 60)));
        pose.popPose();
    }
}
