package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.36): Shang-Chi, walking on the Rings, leapt in the middle of the air on his own client (a player's
 * movement is his client's). The server checks that he may and puts a ring under him ({@link ShangChiAbilities#leapt}).
 */
public record RingLeapPayload() implements CustomPacketPayload {
    public static final Type<RingLeapPayload> TYPE = new Type<>(Enhanced.id("ring_leap"));
    public static final StreamCodec<ByteBuf, RingLeapPayload> STREAM_CODEC = StreamCodec.unit(new RingLeapPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(RingLeapPayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ShangChiAbilities.leapt(player);
        }
    }
}
