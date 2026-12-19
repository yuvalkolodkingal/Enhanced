package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.fantastic.ReedAbilities;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Client → server (3.26.1): where Mister Fantastic steered his stretched-out head (the movement keys move it while his
 * body stays). The server checks the step, the reach and the blocks again ({@link ReedAbilities#steerHead}).
 */
public record FantasticHeadPayload(double x, double y, double z) implements CustomPacketPayload {
    public static final Type<FantasticHeadPayload> TYPE = new Type<>(Enhanced.id("fantastic_head"));
    public static final StreamCodec<ByteBuf, FantasticHeadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, FantasticHeadPayload::x,
            ByteBufCodecs.DOUBLE, FantasticHeadPayload::y,
            ByteBufCodecs.DOUBLE, FantasticHeadPayload::z,
            FantasticHeadPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FantasticHeadPayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ReedAbilities.steerHead(player, new Vec3(payload.x(), payload.y(), payload.z()));
        }
    }
}
