package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.hologram.HologramScreen;
import com.kolodkingal.enhanced.hologram.HologramMakerBlock;
import com.kolodkingal.enhanced.hologram.HologramShow;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Client → server (3.46): what a player chose in a hologram's menu. {@link Menu}: server → client, the menu opens. */
public record HologramPayload(BlockPos pos, HologramShow show) implements CustomPacketPayload {
    public static final Type<HologramPayload> TYPE = new Type<>(Enhanced.id("hologram"));

    public static final StreamCodec<ByteBuf, HologramPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, HologramPayload::pos,
            HologramShow.STREAM_CODEC, HologramPayload::show,
            HologramPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(HologramPayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            HologramMakerBlock.choose(player, payload.pos(), payload.show());
        }
    }

    /** The menu of the hologram at {@code pos}, which shows {@code show} now. */
    public record Menu(BlockPos pos, HologramShow show) implements CustomPacketPayload {
        public static final Type<Menu> TYPE = new Type<>(Enhanced.id("hologram_menu"));

        public static final StreamCodec<ByteBuf, Menu> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Menu::pos,
                HologramShow.STREAM_CODEC, Menu::show,
                Menu::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(Menu payload, PacketContext context) {
            HologramScreen.open(payload.pos(), payload.show());
        }
    }
}
