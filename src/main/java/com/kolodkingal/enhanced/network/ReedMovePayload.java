package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.fantastic.ReedAbilities;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.30): Mister Fantastic's rubber body moved him on his own client (a player's movement is his
 * client's): he spread out to glide ({@link #GLIDE}, {@code value} 1 or 0) or bounced where he landed ({@link #BOUNCE},
 * {@code value} its strength 0-100). The server checks he is Reed and tells the players near ({@link ReedAbilities#moved}).
 */
public record ReedMovePayload(int kind, int value) implements CustomPacketPayload {
    public static final int GLIDE = 0;
    public static final int BOUNCE = 1;

    public static final Type<ReedMovePayload> TYPE = new Type<>(Enhanced.id("reed_move"));
    public static final StreamCodec<ByteBuf, ReedMovePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ReedMovePayload::kind,
            ByteBufCodecs.VAR_INT, ReedMovePayload::value,
            ReedMovePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ReedMovePayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ReedAbilities.moved(player, payload.kind(), payload.value());
        }
    }
}
