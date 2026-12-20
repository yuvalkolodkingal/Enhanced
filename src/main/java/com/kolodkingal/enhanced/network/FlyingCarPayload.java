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
 * Client → server (3.27.1; 3.27.3 with the car's place): the keys of the one at the wheel of a car to fly (forward,
 * sideways, up: -1, 0 or 1 each, packed as (f+1)*9 + (s+1)*3 + (u+1)), and where his own game has flown the car to, and
 * its heading. The server takes that place if it is near ({@link FlyingCarEntity#input}).
 */
public record FlyingCarPayload(byte keys, double x, double y, double z, float yaw) implements CustomPacketPayload {
    public static final Type<FlyingCarPayload> TYPE = new Type<>(Enhanced.id("flying_car"));
    public static final StreamCodec<ByteBuf, FlyingCarPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, FlyingCarPayload::keys,
            ByteBufCodecs.DOUBLE, FlyingCarPayload::x,
            ByteBufCodecs.DOUBLE, FlyingCarPayload::y,
            ByteBufCodecs.DOUBLE, FlyingCarPayload::z,
            ByteBufCodecs.FLOAT, FlyingCarPayload::yaw,
            FlyingCarPayload::new);

    public static byte pack(int forward, int strafe, int up) {
        return (byte) ((forward + 1) * 9 + (strafe + 1) * 3 + (up + 1));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FlyingCarPayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            int k = Math.floorMod(payload.keys(), 27);
            FlyingCarEntity.input(player, k / 9 - 1, k / 3 % 3 - 1, k % 3 - 1,
                    new net.minecraft.world.phys.Vec3(payload.x(), payload.y(), payload.z()), payload.yaw());
        }
    }
}
