package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.multiverse.made.MadeUniverses;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Server → client (3.38): the universes Wanda and Billy made, with their rules: all of them for a player who joins
 * ({@code everything}), or the new one when someone makes one.
 */
public record MadeUniversesPayload(boolean everything, List<MadeUniverses.Made> universes) implements CustomPacketPayload {
    public static final Type<MadeUniversesPayload> TYPE = new Type<>(Enhanced.id("made_universes"));

    public static final StreamCodec<ByteBuf, MadeUniversesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, MadeUniversesPayload::everything,
            MadeUniverses.Made.STREAM_CODEC.apply(ByteBufCodecs.list()), MadeUniversesPayload::universes,
            MadeUniversesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(MadeUniversesPayload payload, PacketContext context) {
        MadeUniverses.told(payload.everything(), payload.universes());
    }
}
