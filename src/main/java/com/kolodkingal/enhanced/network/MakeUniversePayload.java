package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.multiverse.UniverseTravel;
import com.kolodkingal.enhanced.multiverse.made.UniverseRules;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Client → server (3.38): "Create World" on the maker's screen, with the rules chosen. The server checks who asks and what. */
public record MakeUniversePayload(UniverseRules rules) implements CustomPacketPayload {
    public static final Type<MakeUniversePayload> TYPE = new Type<>(Enhanced.id("make_universe"));

    public static final StreamCodec<ByteBuf, MakeUniversePayload> STREAM_CODEC = StreamCodec.composite(
            UniverseRules.STREAM_CODEC, MakeUniversePayload::rules,
            MakeUniversePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(MakeUniversePayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player && player.isAlive()) {
            UniverseTravel.make(player, payload.rules());
        }
    }
}
