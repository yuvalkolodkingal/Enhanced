package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client (3.21): a moment of Iceman's power everyone nearby should see, or (to him alone) his ice weapons screen.
 *
 * @param kind     {@link #FREEZE}, {@link #ERUPTION}, {@link #SHATTER}, {@link #WEAPONS}, {@link #ARROW} or {@link #HUD}
 * @param entityId the frozen creature (FREEZE), the ice arrow (ARROW), or Iceman
 * @param a        the Ice Eruption's start; where a shield shattered
 * @param b        the Ice Eruption's end
 * @param ticks    how long the creature stays frozen, or the arrow is ice; the eruption's size in tenths
 * @param extra    the eruption's seed; the shattered shield's radius in tenths
 */
public record IcemanFxPayload(int kind, int entityId, Vec3 a, Vec3 b, int ticks, int extra) implements CustomPacketPayload {
    /** A creature is frozen in a block of ice for {@code ticks}. */
    public static final int FREEZE = 0;
    /** Ice bursts out of the ground from {@code a} to {@code b}. */
    public static final int ERUPTION = 1;
    /** A shield or dome of ice shattered at {@code a}. */
    public static final int SHATTER = 2;
    /** Open the ice weapons screen. */
    public static final int WEAPONS = 3;
    /** The arrow {@code entityId} is an ice arrow, for {@code ticks} (3.21.1). */
    public static final int ARROW = 4;
    /** (3.21.2, to Iceman alone) his HUD: {@code a} = (what is left of his shield or dome, its full strength, the game time the giant shrinks back; 0s for none). */
    public static final int HUD = 5;

    public static final Type<IcemanFxPayload> TYPE = new Type<>(Enhanced.id("iceman_fx"));

    // (By hand: the composite codecs of 1.21.1 take at most six fields.)
    public static final StreamCodec<ByteBuf, IcemanFxPayload> STREAM_CODEC = StreamCodec.of(IcemanFxPayload::write, IcemanFxPayload::read);

    private static void write(ByteBuf buf, IcemanFxPayload p) {
        ByteBufCodecs.VAR_INT.encode(buf, p.kind);
        ByteBufCodecs.VAR_INT.encode(buf, p.entityId);
        buf.writeDouble(p.a.x);
        buf.writeDouble(p.a.y);
        buf.writeDouble(p.a.z);
        buf.writeDouble(p.b.x);
        buf.writeDouble(p.b.y);
        buf.writeDouble(p.b.z);
        ByteBufCodecs.VAR_INT.encode(buf, p.ticks);
        buf.writeInt(p.extra);
    }

    private static IcemanFxPayload read(ByteBuf buf) {
        int kind = ByteBufCodecs.VAR_INT.decode(buf);
        int id = ByteBufCodecs.VAR_INT.decode(buf);
        Vec3 a = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 b = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        int ticks = ByteBufCodecs.VAR_INT.decode(buf);
        int extra = buf.readInt();
        return new IcemanFxPayload(kind, id, a, b, ticks, extra);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(IcemanFxPayload payload, PacketContext context) {
        if (payload.kind == WEAPONS) {
            com.kolodkingal.enhanced.client.screen.IceWeaponScreen.open();
        } else {
            com.kolodkingal.enhanced.client.render.IcemanFx.add(payload);
        }
    }
}
