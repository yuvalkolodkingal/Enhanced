package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.iceman.IcemanAbilities;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.21): the weapon Iceman chose on his ice weapons screen ({@code IcemanAbilities.WEAPONS}). The server
 * checks that he can make ice weapons; a forged choice is refused.
 *
 * @param weapon the index in {@code IcemanAbilities.WEAPONS}
 */
public record IcemanWeaponPayload(int weapon) implements CustomPacketPayload {
    public static final Type<IcemanWeaponPayload> TYPE = new Type<>(Enhanced.id("iceman_weapon"));

    public static final StreamCodec<ByteBuf, IcemanWeaponPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, IcemanWeaponPayload::weapon,
            IcemanWeaponPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(IcemanWeaponPayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            IcemanAbilities.makeWeapon(player, payload.weapon());
        }
    }
}
