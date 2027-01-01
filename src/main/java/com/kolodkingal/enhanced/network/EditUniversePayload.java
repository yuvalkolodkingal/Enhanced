package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.multiverse.UniverseTravel;
import com.kolodkingal.enhanced.multiverse.made.UniverseRules;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.47): "Save changes" on the maker's screen: the number of a universe of the player's own and its new
 * rules. The server checks whose it is, who asks and what.
 */
public record EditUniversePayload(int universe, UniverseRules rules) implements CustomPacketPayload {
    public static final Type<EditUniversePayload> TYPE = new Type<>(Enhanced.id("edit_universe"));

    public static final StreamCodec<ByteBuf, EditUniversePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EditUniversePayload::universe,
            UniverseRules.STREAM_CODEC, EditUniversePayload::rules,
            EditUniversePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(EditUniversePayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player && player.isAlive()) {
            UniverseTravel.edit(player, payload.universe(), payload.rules());
        }
    }
}
