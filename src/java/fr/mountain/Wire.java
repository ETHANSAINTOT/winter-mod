package fr.mountain;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Every message between the server and the players: a channel and a sheet of bytes, written and read by whoever owns the channel. */
final class Wire {
    record Letter(CustomPacketPayload.Type<Letter> type, byte[] body) implements CustomPacketPayload {
    }

    interface ToServer {
        void read(MinecraftServer server, ServerPlayer p, FriendlyByteBuf b);
    }

    interface ToClient {
        void read(Minecraft mc, FriendlyByteBuf b);
    }

    /** What the server says, then what the players ask. */
    private static final Identifier[] SAID = {Mountain.RELIEF, Mountain.RULES, SnowCover.PACKET, Zones.PACKET, ControlRoom.TELL, LiftNetwork.LIST,
        LiftNetwork.ONE, LiftNetwork.GONE, Contest.TELL, Contest.GHOST},
        ASKED = {Mountain.STATE, Plan.PRINT, ControlRoom.ASK, ControlRoom.ORDER, SkiPass.BUY, LiftNetwork.SET, Contest.ASK, Contest.ORDER, Zones.ORDER, LiftKit.CHOOSE, LiftKit.DISMANTLE};
    private static final Map<Identifier, ToServer> SERVER = new HashMap<>();
    private static final Map<Identifier, ToClient> CLIENT = new HashMap<>();

    private Wire() {
    }

    private static CustomPacketPayload.Type<Letter> type(Identifier id) {
        return new CustomPacketPayload.Type<>(id);
    }

    private static StreamCodec<RegistryFriendlyByteBuf, Letter> codec(Identifier id) {
        return StreamCodec.of((b, l) -> b.writeByteArray(l.body), b -> new Letter(type(id), b.readByteArray()));
    }

    static void register(RegisterPayloadHandlersEvent e) {
        var post = e.registrar("5");
        for (Identifier id : SAID) {
            post.playToClient(type(id), codec(id), (l, ctx) -> {
                ToClient r = CLIENT.get(id);
                if (r != null) {
                    r.read(Minecraft.getInstance(), new FriendlyByteBuf(Unpooled.wrappedBuffer(l.body)));
                }
            });
        }
        for (Identifier id : ASKED) {
            post.playToServer(type(id), codec(id), (l, ctx) -> {
                ToServer r = SERVER.get(id);
                if (r != null && ctx.player() instanceof ServerPlayer p) {
                    r.read(p.level().getServer(), p, new FriendlyByteBuf(Unpooled.wrappedBuffer(l.body)));
                }
            });
        }
    }

    static void onServer(Identifier id, ToServer r) {
        SERVER.put(id, r);
    }

    static void onClient(Identifier id, ToClient r) {
        CLIENT.put(id, r);
    }

    static FriendlyByteBuf sheet() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    private static Letter seal(Identifier id, FriendlyByteBuf b) {
        byte[] body = new byte[b.readableBytes()];
        b.getBytes(b.readerIndex(), body);
        return new Letter(type(id), body);
    }

    static boolean hears(ServerPlayer p, Identifier id) {
        return p.connection != null && p.connection.hasChannel(id);
    }

    static void send(ServerPlayer p, Identifier id, FriendlyByteBuf b) {
        if (hears(p, id)) {
            PacketDistributor.sendToPlayer(p, seal(id, b));
        }
    }

    /** From the computer of a player. */
    static void ask(Identifier id, FriendlyByteBuf b) {
        var c = Minecraft.getInstance().getConnection();
        if (c != null && c.hasChannel(id)) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(seal(id, b));
        }
    }
}
