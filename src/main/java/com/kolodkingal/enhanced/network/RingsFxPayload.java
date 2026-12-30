package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client (3.36): a moment of the Ten Rings that everyone near should see.
 *
 * @param kind     {@link #THROW} and the others
 * @param entityId Shang-Chi
 * @param at       where it happens
 * @param dir      which way it goes (zero: every way)
 * @param size     how big it is, in tenths of a block; how many rings fly back ({@link #RETURN})
 */
public record RingsFxPayload(int kind, int entityId, Vec3 at, Vec3 dir, int size) implements CustomPacketPayload {
    /** He throws two rings. */
    public static final int THROW = 0;
    /** A blow of the ringed fist. */
    public static final int PUNCH = 1;
    /** The air bursts. */
    public static final int BLAST = 2;
    /** The shield's wave of air. */
    public static final int WAVE = 3;
    /** The vortex closes and all its energy goes off. */
    public static final int BOOM = 4;
    /** {@code size} rings fly back to his arms from {@code at}. */
    public static final int RETURN = 5;
    /** He leaps off the air. */
    public static final int LEAP = 6;
    /** What he holds in the whip is hurled away. */
    public static final int HURL = 7;

    public static final Type<RingsFxPayload> TYPE = new Type<>(Enhanced.id("rings_fx"));
    public static final StreamCodec<ByteBuf, RingsFxPayload> STREAM_CODEC = StreamCodec.of(RingsFxPayload::write, RingsFxPayload::read);

    private static void write(ByteBuf buf, RingsFxPayload p) {
        buf.writeByte(p.kind);
        ByteBufCodecs.VAR_INT.encode(buf, p.entityId);
        buf.writeDouble(p.at.x);
        buf.writeDouble(p.at.y);
        buf.writeDouble(p.at.z);
        buf.writeFloat((float) p.dir.x);
        buf.writeFloat((float) p.dir.y);
        buf.writeFloat((float) p.dir.z);
        ByteBufCodecs.VAR_INT.encode(buf, p.size);
    }

    private static RingsFxPayload read(ByteBuf buf) {
        int kind = buf.readByte();
        int id = ByteBufCodecs.VAR_INT.decode(buf);
        Vec3 at = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 dir = new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
        return new RingsFxPayload(kind, id, at, dir, ByteBufCodecs.VAR_INT.decode(buf));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(RingsFxPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.render.ShangChiActing.onFx(payload);
    }
}
