package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.27.1): the keys of the one at the wheel of a car to fly (forward, sideways, up: -1, 0 or 1 each).
 * The server flies the car from them ({@link FlyingCarEntity#input}); the game's own vehicle sync, which differs from
 * version to version, is left out of it.
 */
public record FlyingCarPayload(byte forward, byte strafe, byte up) implements CustomPacketPayload {
    public static final Type<FlyingCarPayload> TYPE = new Type<>(Enhanced.id("flying_car"));
    public static final StreamCodec<ByteBuf, FlyingCarPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, FlyingCarPayload::forward,
            ByteBufCodecs.BYTE, FlyingCarPayload::strafe,
            ByteBufCodecs.BYTE, FlyingCarPayload::up,
            FlyingCarPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FlyingCarPayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            FlyingCarEntity.input(player, payload.forward(), payload.strafe(), payload.up());
        }
    }
}
