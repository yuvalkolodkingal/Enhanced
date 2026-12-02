package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client (3.20): a moment of Storm's power everyone nearby should see.
 *
 * @param kind     {@link #BOLT} or {@link #SUPERSTORM}
 * @param entityId Storm (the storm's owner), or -1
 * @param a        a bolt's top (in the sky), or the Superstorm's centre on the ground
 * @param b        a bolt's end (where it strikes); unused by the Superstorm
 * @param color    the lightning's colour (her look's)
 * @param glow     the lightning's glow
 * @param ticks    how long the Superstorm rages (0: it ends now); a bolt's size in tenths
 * @param radius   the Superstorm's radius in tenths of a block
 */
public record StormFxPayload(int kind, int entityId, Vec3 a, Vec3 b, int color, int glow, int ticks, int radius)
        implements CustomPacketPayload {
    /** A bolt of lightning falls from {@code a} to {@code b}. */
    public static final int BOLT = 0;
    /** The Superstorm comes down from the sky at {@code a} (or, with {@code ticks} 0, it ends). */
    public static final int SUPERSTORM = 1;

    public static final Type<StormFxPayload> TYPE = new Type<>(Enhanced.id("storm_fx"));

    // (By hand: the composite codecs of 1.21.1 take at most six fields.)
    public static final StreamCodec<ByteBuf, StormFxPayload> STREAM_CODEC = StreamCodec.of(StormFxPayload::write, StormFxPayload::read);

    private static void write(ByteBuf buf, StormFxPayload p) {
        ByteBufCodecs.VAR_INT.encode(buf, p.kind);
        ByteBufCodecs.VAR_INT.encode(buf, p.entityId);
        buf.writeDouble(p.a.x);
        buf.writeDouble(p.a.y);
        buf.writeDouble(p.a.z);
        buf.writeDouble(p.b.x);
        buf.writeDouble(p.b.y);
        buf.writeDouble(p.b.z);
        buf.writeInt(p.color);
        buf.writeInt(p.glow);
        ByteBufCodecs.VAR_INT.encode(buf, p.ticks);
        ByteBufCodecs.VAR_INT.encode(buf, p.radius);
    }

    private static StormFxPayload read(ByteBuf buf) {
        int kind = ByteBufCodecs.VAR_INT.decode(buf);
        int id = ByteBufCodecs.VAR_INT.decode(buf);
        Vec3 a = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 b = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        int color = buf.readInt();
        int glow = buf.readInt();
        int ticks = ByteBufCodecs.VAR_INT.decode(buf);
        int radius = ByteBufCodecs.VAR_INT.decode(buf);
        return new StormFxPayload(kind, id, a, b, color, glow, ticks, radius);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(StormFxPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.render.StormFx.add(payload);
    }
}
