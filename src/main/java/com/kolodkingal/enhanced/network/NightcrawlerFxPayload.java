package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client (3.24): a moment of Nightcrawler everyone near should see: his "bamf" (the dark blue smoke where he
 * leaves and where he comes out), his kicks, the lash of his tail, the weapon given to it, a place marked, the people
 * he takes along. The client draws the smoke and plays his gesture ({@code client.render.NightcrawlerActing}).
 *
 * @param kind     what happened (a constant of this record)
 * @param entityId Nightcrawler
 * @param a        where it starts (the bamf: where he left; a blow: where it struck)
 * @param b        where it ends (the bamf: where he came out)
 * @param arg      a number (the meaning depends on the kind)
 */
public record NightcrawlerFxPayload(int kind, int entityId, Vec3 a, Vec3 b, int arg) implements CustomPacketPayload {
    /** He teleported from {@code a} to {@code b}; {@code arg}: how many he took along. */
    public static final int BAMF = 0;
    /** A kick of the Teleport Kick; {@code arg}: 1 the first, 2 the one from behind. */
    public static final int KICK = 1;
    /** The Tail Whip; {@code arg}: 0 over the shoulder, 1 a sweep from the side; +2 with a weapon on the tail. */
    public static final int WHIP = 2;
    /** Sneak + V: {@code arg} 1 he gave his tail the weapon, 0 he took it back. */
    public static final int TAIL_ARM = 3;
    /** Sneak + B: he marked the place he stands on. */
    public static final int MARK = 4;
    /** He grabs the people near him to take them along (just before the bamf). */
    public static final int GRAB = 5;
    /** He vanished into the dark (arg 1) or came out of it (arg 0): a wisp of smoke. */
    public static final int SHADOW = 6;
    /** (3.38.3) V held with a spear on the tail: {@code arg} 1 it is levelled (told again each second), 0 it comes down. */
    public static final int LANCE = 7;

    public static final Type<NightcrawlerFxPayload> TYPE = new Type<>(Enhanced.id("nightcrawler_fx"));

    public static final StreamCodec<ByteBuf, NightcrawlerFxPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, NightcrawlerFxPayload::kind,
            ByteBufCodecs.VAR_INT, NightcrawlerFxPayload::entityId,
            PayloadCodecs.VEC3, NightcrawlerFxPayload::a,
            PayloadCodecs.VEC3, NightcrawlerFxPayload::b,
            ByteBufCodecs.VAR_INT, NightcrawlerFxPayload::arg,
            NightcrawlerFxPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(NightcrawlerFxPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.render.NightcrawlerActing.onPayload(payload);
    }
}
