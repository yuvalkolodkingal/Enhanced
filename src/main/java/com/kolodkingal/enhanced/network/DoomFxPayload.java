package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client (3.29): a moment of Doctor Doom's dark magic that everyone near should see, whoever cast it (the player
 * who is Doom, his witch, the Doom boss and the witches of his throne room). What flies (the orbs, the barrage) and what
 * stands (the runes, the dome, a lifted creature's aura) are entities of their own and draw themselves; these are the
 * moments between ({@code client.doom.DoomFx} draws them).
 *
 * @param kind     what happened (a constant of this record)
 * @param entityId the caster (or, for {@link #ROT}, the one who rots)
 * @param a        where it is (the meaning depends on the kind)
 * @param b        a second point or a direction
 * @param arg      a number (the meaning depends on the kind)
 * @param arg2     a second number
 */
public record DoomFxPayload(int kind, int entityId, Vec3 a, Vec3 b, int arg, int arg2) implements CustomPacketPayload {
    /** Green and black smoke bursts at {@code a} (a witch arrives or leaves, a change of shape); {@code arg}: her tint. */
    public static final int SMOKE = 0;
    /** The shock ring of the barrage at {@code a}, {@code arg} tenths of a block wide; {@code arg2}: the tint. */
    public static final int RING = 1;
    /** Entity {@code entityId} rots for {@code arg} ticks: sickly green spores and black flecks rise off it. */
    public static final int ROT = 2;
    /** A slash of the magic blade by {@code entityId}: an arc at {@code a} facing {@code b}; {@code arg}: the tint. */
    public static final int SLASH = 3;
    /** A step through a green portal from {@code a} to {@code b} ({@code teleportFx}); {@code arg}: the tint. */
    public static final int PORTAL = 4;
    /** The power absorption: a stream from entity {@code arg} into the caster's hand for {@code arg2} ticks. */
    public static final int DRAIN = 5;
    /** A mob caster's hand crackles with green lightning for {@code arg} ticks (a player's is told by its Live state). */
    public static final int CAST = 6;
    /** A blow strikes Doom's shield at {@code a}: a ripple of runes; {@code arg} 1: it shattered. */
    public static final int SHIELD_HIT = 7;

    public static final Type<DoomFxPayload> TYPE = new Type<>(Enhanced.id("doom_fx"));

    public static final StreamCodec<ByteBuf, DoomFxPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DoomFxPayload::kind,
            ByteBufCodecs.VAR_INT, DoomFxPayload::entityId,
            PayloadCodecs.VEC3, DoomFxPayload::a,
            PayloadCodecs.VEC3, DoomFxPayload::b,
            ByteBufCodecs.VAR_INT, DoomFxPayload::arg,
            ByteBufCodecs.VAR_INT, DoomFxPayload::arg2,
            DoomFxPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DoomFxPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.doom.DoomFx.onPayload(payload);
    }
}
