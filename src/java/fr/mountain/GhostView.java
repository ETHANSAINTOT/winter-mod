package fr.mountain;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The best run of a course, ridden again beside the player or watched from behind; it exists on this computer only. */
final class GhostView {
    /** Nobody one can touch: drawn half transparent, as a friend under a potion of invisibility. */
    private static final class Shade extends RemotePlayer {
        Shade(ClientLevel l, GameProfile who) {
            super(l, who);
        }

        public boolean isInvisible() {
            return true;
        }

        public boolean isInvisibleTo(Player p) {
            return false;
        }

        public boolean shouldShowName() {
            return true;
        }
    }

    private static Rankings.Ghost run;
    private static Shade shade;
    private static Ride mount;
    private static boolean replay;
    private static double at;
    private static CameraType before;

    private GhostView() {
    }

    static void show(CompoundTag t) {
        clear();
        Minecraft mc = Minecraft.getInstance();
        Rankings.Ghost g = t == null ? null : Rankings.Ghost.read(t);
        if (g == null || mc.level == null || g.frames().length < 2 * Rankings.Ghost.STRIDE) {
            return;
        }
        replay = t.getBooleanOr("Replay", false);
        if (!replay && !Settings.client.ghosts) {
            return;
        }
        run = g;
        shade = new Shade(mc.level, new GameProfile(g.who(), g.name()));
        var item = Mountain.items.get(g.gear());
        if (item != null) {
            mount = Ride.create(mc.level, new ItemStack(item), 0, 0, 0, 0);
            shade.startRiding(mount, true, true);
        }
        at = 0;
        place(true);
        if (replay) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.setCameraEntity(shade);
        }
    }

    static void clear() {
        Minecraft mc = Minecraft.getInstance();
        if (replay && mc.player != null) {
            mc.setCameraEntity(mc.player);
            if (before != null) {
                mc.options.setCameraType(before);
            }
        }
        run = null;
        shade = null;
        mount = null;
        replay = false;
        before = null;
    }

    private static void place(boolean first) {
        int s = Rankings.Ghost.STRIDE, i = (int) at, n = run.frames().length / s;
        int[] f = run.frames();
        int a = Math.min(i, n - 1) * s, b = Math.min(i + 1, n - 1) * s;
        double t = at - i;
        Vec3 p = new Vec3(Mth.lerp(t, f[a], f[b]) / 32, Mth.lerp(t, f[a + 1], f[b + 1]) / 32, Mth.lerp(t, f[a + 2], f[b + 2]) / 32);
        float yaw = Mth.rotLerp((float) t, f[a + 3], f[b + 3]), lean = (float) Mth.lerp(t, f[a + 4], f[b + 4]);
        if (mount != null) {
            step(mount, mount.position(), p, yaw, first);
            mount.leanO = mount.lean;
            mount.lean = lean;
            mount.tiltO = mount.tilt;
            double run = Math.hypot(mount.getX() - mount.xo, mount.getZ() - mount.zo);
            mount.tilt += ((run > .05 ? (float) Math.toDegrees(Math.atan2(mount.getY() - mount.yo, run)) : 0) - mount.tilt) * .3f;
            p = p.add(0, .1, 0);
        }
        step(shade, shade.position(), p, yaw, first);
        shade.yBodyRotO = shade.yBodyRot = shade.yHeadRotO = shade.yHeadRot = yaw;
        shade.tickCount++;
    }

    private static void step(Entity e, Vec3 old, Vec3 p, float yaw, boolean first) {
        e.snapTo(p.x, p.y, p.z, yaw, replay ? 14 : 0);
        Vec3 o = first ? p : old;
        e.xo = e.xOld = o.x;
        e.yo = e.yOld = o.y;
        e.zo = e.zOld = o.z;
        e.yRotO = yaw;
        e.xRotO = e.getXRot();
    }

    static void tick(Minecraft mc) {
        if (run == null || mc.isPaused()) {
            return;
        }
        if (mc.level == null || shade.level() != mc.level || replay && mc.player != null && mc.player.isShiftKeyDown()) {
            clear();
            return;
        }
        at += 1.0 / Rankings.Ghost.EVERY;
        // Far away the ground is not there to be seen: the pictures of that part are passed over.
        while (replay && at < last() && !mc.level.hasChunk(frame(0) >> 9, frame(2) >> 9)) {
            at++;
        }
        if (at >= last()) {
            clear();
            return;
        }
        place(false);
    }

    private static int last() {
        return run.frames().length / Rankings.Ghost.STRIDE - 1;
    }

    private static int frame(int k) {
        return run.frames()[Math.min((int) at, last()) * Rankings.Ghost.STRIDE + k];
    }

    static void draw(Glide.View c, SubmitNodeCollector to, CameraRenderState camera) {
        if (run == null) {
            return;
        }
        var all = Minecraft.getInstance().getEntityRenderDispatcher();
        for (Entity e : mount == null ? new Entity[]{shade} : new Entity[]{mount, shade}) {
            var s = all.extractEntity(e, c.part());
            if (c.eye().distanceToSqr(s.x, s.y, s.z) < 160 * 160) {
                all.submit(s, camera, s.x - c.eye().x, s.y - c.eye().y, s.z - c.eye().z, c.pose(), to);
            }
        }
    }
}
