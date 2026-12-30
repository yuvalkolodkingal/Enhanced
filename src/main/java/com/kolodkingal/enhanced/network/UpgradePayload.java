package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import com.kolodkingal.enhanced.upgrade.Upgrades;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.39): a button of the upgrade menu.
 *
 * @param action {@link #BUY} an ability, {@link #WEAR} a look, {@link #RESTART} the hero from the beginning, or {@link #HAND_IN} a mission's items
 * @param id     the ability's, the look's or the mission's id
 */
public record UpgradePayload(int action, String id) implements CustomPacketPayload {
    public static final int BUY = 0;
    public static final int WEAR = 1;
    public static final int RESTART = 2;
    public static final int HAND_IN = 3;

    public static final Type<UpgradePayload> TYPE = new Type<>(Enhanced.id("upgrade"));

    public static final StreamCodec<ByteBuf, UpgradePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UpgradePayload::action,
            ByteBufCodecs.stringUtf8(64), UpgradePayload::id,
            UpgradePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(UpgradePayload payload, PacketContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
            return;
        }
        switch (payload.action()) {
            case BUY -> Upgrades.buy(player, payload.id());
            case WEAR -> Upgrades.wear(player, payload.id());
            case RESTART -> Upgrades.restart(player);
            case HAND_IN -> Upgrades.handIn(player, payload.id());
            default -> {
            }
        }
    }
}
