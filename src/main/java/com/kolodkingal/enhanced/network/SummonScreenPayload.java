package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.screen.SummonScreen;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client (3.38): Sneak + V looking straight up in a universe of one's own opens the summoning screen. */
public record SummonScreenPayload() implements CustomPacketPayload {
    public static final Type<SummonScreenPayload> TYPE = new Type<>(Enhanced.id("summon_screen"));

    public static final StreamCodec<ByteBuf, SummonScreenPayload> STREAM_CODEC = StreamCodec.unit(new SummonScreenPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SummonScreenPayload payload, PacketContext context) {
        SummonScreen.open();
    }
}
