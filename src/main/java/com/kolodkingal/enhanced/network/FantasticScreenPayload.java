package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → client (3.26): open a screen of Earth-828: the Baxter Building's elevator ({@code arg}: the floor he is on),
 * or the cosmic rays' choice of who he becomes ({@code arg} unused).
 */
public record FantasticScreenPayload(int screen, int arg) implements CustomPacketPayload {
    public static final int ELEVATOR = 0;
    public static final int COSMIC = 1;

    public static final Type<FantasticScreenPayload> TYPE = new Type<>(Enhanced.id("fantastic_screen"));
    public static final StreamCodec<ByteBuf, FantasticScreenPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FantasticScreenPayload::screen,
            ByteBufCodecs.VAR_INT, FantasticScreenPayload::arg,
            FantasticScreenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Only ever runs on a client. */
    static void handle(FantasticScreenPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.screen.FantasticScreens.open(payload);
    }
}
