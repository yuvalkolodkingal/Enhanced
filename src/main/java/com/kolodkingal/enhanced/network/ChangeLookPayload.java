package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import com.kolodkingal.enhanced.power.Powers;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server: the Change Look key was pressed (step +1 for the next look, -1 for the previous one: Sneak). 3.8:
 * for Iron Man it is the suit key (H: suit up, take off, deploy, switch; {@code IronSuits.onSuitKey}); every other hero
 * cycles his looks as before.
 */
public record ChangeLookPayload(int step) implements CustomPacketPayload {
    public static final Type<ChangeLookPayload> TYPE = new Type<>(Enhanced.id("change_look"));

    public static final StreamCodec<ByteBuf, ChangeLookPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChangeLookPayload::step,
            ChangeLookPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ChangeLookPayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) {
            // (3.18) cosmic, H switches between his two cosmic looks
            if (com.kolodkingal.enhanced.ability.CosmicSpider.cosmicKeys(Powers.get(player))) {
                com.kolodkingal.enhanced.ability.CosmicSpider.switchLook(player, Powers.get(player));
                return;
            }
            // (3.19) Ultimate Wanda: H switches her menu, Sneak + H her hair
            if (com.kolodkingal.enhanced.ability.UltimateWanda.onLookKey(player, Powers.get(player), payload.step() < 0 ? -1 : 1)) {
                return;
            }
            // (3.18.1) Billy the Demiurge: H and Sneak + H step through the magic types
            if (com.kolodkingal.enhanced.ability.Demiurge.cycle(player, Powers.get(player), payload.step() < 0 ? -1 : 1)) {
                return;
            }
            // (3.23) Rogue: H steps through the powers she holds (and her own keys); Sneak + H is her look
            if (com.kolodkingal.enhanced.rogue.RogueAbilities.cycle(player, Powers.get(player), payload.step() < 0 ? -1 : 1)) {
                return;
            }
            if (Powers.power(player) == com.kolodkingal.enhanced.power.Power.IRON_MAN) {
                com.kolodkingal.enhanced.ironman.IronSuits.onSuitKey(player, payload.step() < 0 ? -1 : 1);
                return;
            }
            if (!Powers.cycleVariant(player, payload.step() < 0 ? -1 : 1) && Powers.power(player).hasPowers()) {
                player.displayClientMessage(Component.translatable("message.enhanced.look.none"), true);
            }
        }
    }
}
