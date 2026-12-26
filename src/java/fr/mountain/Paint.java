package fr.mountain;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What is drawn by hand during one picture. The game sorts everything it draws by kind of surface: the shapes are laid down here first,
 * already in their place, then handed over one kind at a time.
 */
final class Paint {
    /** Vertices of one kind of surface: eleven numbers each. */
    static final class Sheet implements VertexConsumer {
        private static final int N = 11;
        private float[] f = new float[N * 256];
        private int n = -1;

        private void start(float x, float y, float z) {
            n++;
            if ((n + 1) * N > f.length) {
                f = Arrays.copyOf(f, f.length * 2);
            }
            int o = n * N;
            f[o] = x;
            f[o + 1] = y;
            f[o + 2] = z;
        }

        public VertexConsumer addVertex(float x, float y, float z) {
            start(x, y, z);
            int o = n * N;
            f[o + 3] = Float.intBitsToFloat(-1);
            f[o + 4] = f[o + 5] = 0;
            f[o + 6] = Float.intBitsToFloat(OverlayTexture.NO_OVERLAY);
            f[o + 7] = 0;
            f[o + 8] = f[o + 10] = 0;
            f[o + 9] = 1;
            return this;
        }

        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            start(x, y, z);
            int o = n * N;
            f[o + 3] = Float.intBitsToFloat(color);
            f[o + 4] = u;
            f[o + 5] = v;
            f[o + 6] = Float.intBitsToFloat(overlay);
            f[o + 7] = Float.intBitsToFloat(light);
            f[o + 8] = nx;
            f[o + 9] = ny;
            f[o + 10] = nz;
        }

        public VertexConsumer setColor(int r, int g, int b, int a) {
            return setColor(a << 24 | r << 16 | g << 8 | b);
        }

        public VertexConsumer setColor(int c) {
            f[n * N + 3] = Float.intBitsToFloat(c);
            return this;
        }

        public VertexConsumer setUv(float u, float v) {
            f[n * N + 4] = u;
            f[n * N + 5] = v;
            return this;
        }

        public VertexConsumer setUv1(int u, int v) {
            f[n * N + 6] = Float.intBitsToFloat(u & 65535 | v << 16);
            return this;
        }

        public VertexConsumer setUv2(int u, int v) {
            f[n * N + 7] = Float.intBitsToFloat(u & 65535 | v << 16);
            return this;
        }

        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        public VertexConsumer setNormal(float x, float y, float z) {
            f[n * N + 8] = x;
            f[n * N + 9] = y;
            f[n * N + 10] = z;
            return this;
        }

        public VertexConsumer setLineWidth(float w) {
            return this;
        }

        private void replay(VertexConsumer out) {
            for (int k = 0, o = 0; k <= n; k++, o += N) {
                out.addVertex(f[o], f[o + 1], f[o + 2], Float.floatToRawIntBits(f[o + 3]), f[o + 4], f[o + 5], Float.floatToRawIntBits(f[o + 6]),
                    Float.floatToRawIntBits(f[o + 7]), f[o + 8], f[o + 9], f[o + 10]);
            }
        }
    }

    /** A text waiting for its turn: the game draws letters itself. */
    private record Words(Component text, float x, float y, int color, int light, PoseStack.Pose at) {
    }

    /** One face of a block, read once from its model. */
    private record Face(RenderType type, float[] at, float[] uv, float nx, float ny, float nz, int glow) {
    }

    /** Sheets given back: those of the last picture may still be on their way to the screen, so they rest for a while. */
    private static final List<ArrayDeque<Sheet>> REST = List.of(new ArrayDeque<>(), new ArrayDeque<>(), new ArrayDeque<>());
    private static final ArrayDeque<Sheet> FREE = new ArrayDeque<>();
    private static int turn;

    private static final Map<BlockState, List<Face>> FACES = new IdentityHashMap<>();
    private static BlockStateModelSet known;

    private final Map<RenderType, Sheet> sheets = new LinkedHashMap<>();
    private final List<Words> words = new ArrayList<>();
    private final Vector3f v = new Vector3f();

    /** A new picture begins. */
    static void frame() {
        turn = (turn + 1) % REST.size();
        var back = REST.get(turn);
        FREE.addAll(back);
        back.clear();
        while (FREE.size() > 512) {
            FREE.pop();
        }
    }

    VertexConsumer getBuffer(RenderType t) {
        return sheets.computeIfAbsent(t, k -> {
            Sheet s = FREE.isEmpty() ? new Sheet() : FREE.pop();
            s.n = -1;
            return s;
        });
    }

    private static List<Face> faces(BlockState s) {
        BlockStateModelSet all = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        if (all != known) {
            // The resources were loaded again.
            known = all;
            FACES.clear();
        }
        return FACES.computeIfAbsent(s, k -> {
            List<BlockStateModelPart> parts = new ArrayList<>();
            all.get(k).collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, k, RandomSource.create(42), parts);
            List<Face> out = new ArrayList<>();
            for (BlockStateModelPart p : parts) {
                for (int side = 0; side <= 6; side++) {
                    for (BakedQuad q : p.getQuads(side == 6 ? null : Direction.from3DDataValue(side))) {
                        float[] at = new float[12], uv = new float[8];
                        for (int i = 0; i < 4; i++) {
                            var a = q.position(i);
                            at[i * 3] = a.x();
                            at[i * 3 + 1] = a.y();
                            at[i * 3 + 2] = a.z();
                            uv[i * 2] = UVPair.unpackU(q.packedUV(i));
                            uv[i * 2 + 1] = UVPair.unpackV(q.packedUV(i));
                        }
                        var n = q.direction().getUnitVec3f();
                        out.add(new Face(q.materialInfo().itemRenderType(), at, uv, n.x(), n.y(), n.z(), q.materialInfo().lightEmission()));
                    }
                }
            }
            return out;
        });
    }

    /** A block, one metre wide in the frame of the pose. */
    void block(BlockState s, PoseStack pose, int light) {
        Matrix4f m = pose.last().pose();
        Matrix3f turned = pose.last().normal();
        RenderType last = null;
        VertexConsumer out = null;
        for (Face q : faces(s)) {
            if (q.type != last) {
                out = getBuffer(last = q.type);
            }
            turned.transform(v.set(q.nx, q.ny, q.nz)).normalize();
            float nx = v.x, ny = v.y, nz = v.z;
            int lit = q.glow == 0 ? light : net.minecraft.util.LightCoordsUtil.lightCoordsWithEmission(light, q.glow);
            for (int i = 0; i < 4; i++) {
                m.transformPosition(q.at[i * 3], q.at[i * 3 + 1], q.at[i * 3 + 2], v);
                out.addVertex(v.x, v.y, v.z, -1, q.uv[i * 2], q.uv[i * 2 + 1], OverlayTexture.NO_OVERLAY, lit, nx, ny, nz);
            }
        }
    }

    void text(String s, float x, float y, int color, PoseStack pose, int light) {
        words.add(new Words(Component.literal(s), x, y, color, light, pose.last().copy()));
    }

    /** Hands everything over to the game; the sheets are used again a few pictures later. */
    void flush(SubmitNodeCollector to) {
        PoseStack flat = new PoseStack();
        sheets.forEach((t, s) -> {
            if (s.n >= 0) {
                to.submitCustomGeometry(flat, t, (pose, out) -> s.replay(out));
            }
            REST.get(turn).add(s);
        });
        sheets.clear();
        for (Words w : words) {
            flat.pushPose();
            flat.last().set(w.at);
            to.submitText(flat, w.x, w.y, w.text.getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, w.light, w.color, 0, 0);
            flat.popPose();
        }
        words.clear();
    }
}
