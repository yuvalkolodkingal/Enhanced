package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client (3.37): a moment of the Sentry's powers that everyone near should see.
 *
 * @param kind     {@link #GAZE} and the others
 * @param entityId the Sentry
 * @param targetId whom it is about, or -1
 * @param at       where it happens
 */
public record SentryFxPayload(int kind, int entityId, int targetId, Vec3 at) implements CustomPacketPayload {
    /** His look burns, and rests on the target (sent again every few ticks while it does). */
    public static final int GAZE = 0;
    public static final int GAZE_OFF = 1;
    /** He flies at the enemy, fist first. */
    public static final int DASH = 2;
    /** The blow that sends it into the sky. */
    public static final int STRIKE = 3;
    /** The blow that smashes it down. */
    public static final int SMASH = 4;
    /** It strikes the ground. */
    public static final int CRASH = 5;
    /** The Void takes him, and lets him go. */
    public static final int VOID_COMES = 6;
    public static final int VOID_GOES = 7;
    /** Whom the Void looks at now (his own view turns there). */
    public static final int VOID_LOOKS = 8;
    /** A blow of the Void's fist. */
    public static final int VOID_BLOW = 9;
    /** (3.40) A ray of the Sun Beam, that ends there. */
    public static final int BEAM = 10;
    /** (3.40) He swings it round over his head (-1: he has let go). (3.44: {@code at} is the way it starts from him, level.) */
    public static final int SPIN = 11;
    /** (3.44) A moment of the giant beam of the sun, that ends there. */
    public static final int GIANT_BEAM = 12;
    /** (3.44) A telepath has set his mind free. */
    public static final int FREED = 13;
    /** (3.44) The hill he threw strikes there. */
    public static final int HILL = 14;

    public static final Type<SentryFxPayload> TYPE = new Type<>(Enhanced.id("sentry_fx"));
    public static final StreamCodec<ByteBuf, SentryFxPayload> STREAM_CODEC = StreamCodec.of(SentryFxPayload::write, SentryFxPayload::read);

    private static void write(ByteBuf buf, SentryFxPayload p) {
        buf.writeByte(p.kind);
        ByteBufCodecs.VAR_INT.encode(buf, p.entityId);
        ByteBufCodecs.VAR_INT.encode(buf, p.targetId + 1);
        buf.writeDouble(p.at.x);
        buf.writeDouble(p.at.y);
        buf.writeDouble(p.at.z);
    }

    private static SentryFxPayload read(ByteBuf buf) {
        int kind = buf.readByte();
        int id = ByteBufCodecs.VAR_INT.decode(buf);
        int target = ByteBufCodecs.VAR_INT.decode(buf) - 1;
        return new SentryFxPayload(kind, id, target, new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SentryFxPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.render.SentryActing.onFx(payload);
    }
}
