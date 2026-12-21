package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.fantastic.world.CosmicRays;
import com.kolodkingal.enhanced.fantastic.world.Elevator;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.26): the answer of a screen of Earth-828: the elevator's floor, or the hero the cosmic rays make
 * him (0 the Thing, 1 the Human Torch, 2 Mister Fantastic, 3 the Invisible Woman). The server checks everything again.
 */
public record FantasticChoicePayload(int screen, int choice) implements CustomPacketPayload {
    public static final Type<FantasticChoicePayload> TYPE = new Type<>(Enhanced.id("fantastic_choice"));
    public static final StreamCodec<ByteBuf, FantasticChoicePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FantasticChoicePayload::screen,
            ByteBufCodecs.VAR_INT, FantasticChoicePayload::choice,
            FantasticChoicePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(FantasticChoicePayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            if (payload.screen() == FantasticScreenPayload.ELEVATOR) {
                Elevator.ride(player, payload.choice());
            } else if (payload.screen() == FantasticScreenPayload.COSMIC) {
                CosmicRays.choose(player, payload.choice());
            }
        }
    }
}
