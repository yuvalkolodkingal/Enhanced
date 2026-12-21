package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client (3.26): a moment of the Fantastic Four that everyone near should see: Mister Fantastic's arm stretched
 * out to a punch and his neck stretched out, the Invisible Woman's force fields (the push, the grab, the fields she
 * hurls, her field of invisibility), the Human Torch's Supernova and the Thing's ground pound. The client draws them
 * ({@code client.render.FantasticFx}).
 *
 * @param kind     what happened (a constant of this record)
 * @param entityId the hero
 * @param a        where it is (the meaning depends on the kind)
 * @param b        a second point or a direction
 * @param arg      a number (the meaning depends on the kind)
 * @param arg2     a second number
 */
public record FantasticFxPayload(int kind, int entityId, Vec3 a, Vec3 b, int arg, int arg2) implements CustomPacketPayload {
    /** Reed's punch: the fist goes out to {@code a} and back over {@code arg} ticks. */
    public static final int STRETCH = 0;
    /** Reed's neck: his head is at {@code a} ({@code arg} 1), or back on his shoulders ({@code arg} 0). */
    public static final int HEAD = 1;
    /** Sue's force push from {@code a} along {@code b}. */
    public static final int PUSH = 2;
    /** Sue holds entity {@code arg} in a force field ({@code arg2} 1), or lets it go (0). */
    public static final int GRAB = 3;
    /** Sue hurls a force field from {@code a} with the motion {@code b} (blocks a tick), {@code arg}: its id. */
    public static final int HURL = 4;
    /** Sue's hurled field {@code arg} burst at {@code a}. */
    public static final int HURL_END = 5;
    /** Sue's field of invisibility round {@code a}, radius {@code arg} tenths of a block ({@code arg2} 1 on, 0 gone). */
    public static final int FIELD = 6;
    /** The Torch's Supernova: a ring of fire from {@code a} out to {@code arg} blocks. */
    public static final int NOVA = 7;
    /** The Thing's quake: a ring of shaken ground from {@code a} out to {@code arg} blocks. */
    public static final int QUAKE = 8;
    /** The cosmic rays strike the rocket at {@code a}: a storm of light {@code arg} blocks round. */
    public static final int COSMIC = 9;
    /** (3.26.3) Sue's force shield round {@code a}, radius {@code arg} tenths, {@code arg2} its health (0: gone). */
    public static final int SHIELD = 10;
    /** (3.27.2) Reed's stretch swing: his arm holds on at {@code a}, swinging about {@code b} ({@code arg} 1), or lets go (0). */
    public static final int SWING = 11;
    /** (3.27.2) Reed's rubber bind: his arm is wrapped round entity {@code arg} ({@code arg2} 1), or lets go (0). */
    public static final int WRAP = 12;
    /** (3.27.2) Reed's stretch grab: his arm goes out to entity {@code arg} and drags it to him over {@code arg2} ticks. */
    public static final int PULL = 13;
    /** (3.30) Reed winds up his punch ({@code arg} 1: R held), or stops (0). */
    public static final int WIND = 14;
    /** (3.30) Reed's fist lands at {@code a}: {@code arg} its strength (0-100), {@code arg2} 1 on a creature, 0 on a block. */
    public static final int IMPACT = 15;
    /** (3.30) Reed's rubber body bounces where he lands at {@code a}: {@code arg} the bounce's strength (0-100). */
    public static final int BOUNCE = 16;
    /** (3.30) Reed throws the creature {@code arg} he held bound, from {@code a} along {@code b}. */
    public static final int FLING = 17;

    public static final Type<FantasticFxPayload> TYPE = new Type<>(Enhanced.id("fantastic_fx"));

    public static final StreamCodec<ByteBuf, FantasticFxPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FantasticFxPayload::kind,
            ByteBufCodecs.VAR_INT, FantasticFxPayload::entityId,
            PayloadCodecs.VEC3, FantasticFxPayload::a,
            PayloadCodecs.VEC3, FantasticFxPayload::b,
            ByteBufCodecs.VAR_INT, FantasticFxPayload::arg,
            ByteBufCodecs.VAR_INT, FantasticFxPayload::arg2,
            FantasticFxPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FantasticFxPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.render.FantasticFx.onPayload(payload);
    }
}
