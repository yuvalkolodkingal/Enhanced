package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.multiverse.made.Summons;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.38): someone chosen on the summoning screen.
 *
 * @param index his place in {@link Summons#KINDS}, or {@link Summons#AWAY} to send everyone away
 * @param crowd whether a few of him come at once
 */
public record SummonPayload(int index, boolean crowd) implements CustomPacketPayload {
    public static final Type<SummonPayload> TYPE = new Type<>(Enhanced.id("summon"));

    public static final StreamCodec<ByteBuf, SummonPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SummonPayload::index,
            ByteBufCodecs.BOOL, SummonPayload::crowd,
            SummonPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SummonPayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Summons.choose(player, payload.index(), payload.crowd());
        }
    }
}
