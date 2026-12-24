package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.render.PhoenixFx;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → client (3.35.1), to Jean alone, for her HUD: how much more her force field can take before it breaks.
 *
 * @param left what is left of its strength
 * @param max  its strength when it was raised
 */
public record PhoenixShieldPayload(int left, int max) implements CustomPacketPayload {
    public static final Type<PhoenixShieldPayload> TYPE = new Type<>(Enhanced.id("phoenix_shield"));

    public static final StreamCodec<ByteBuf, PhoenixShieldPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PhoenixShieldPayload::left,
            ByteBufCodecs.VAR_INT, PhoenixShieldPayload::max,
            PhoenixShieldPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(PhoenixShieldPayload payload, PacketContext context) {
        PhoenixFx.shieldHud = payload;
    }
}
