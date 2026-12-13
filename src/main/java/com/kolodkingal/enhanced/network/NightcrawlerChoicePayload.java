package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.nightcrawler.NightcrawlerAbilities;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client → server (3.24): what Nightcrawler chose on his teleport screen: go to a place (alone or with the people near
 * him), mark the place he stands on, or forget a mark. The server checks everything again (the range, the cooldown).
 *
 * @param action {@link #GO}, {@link #MARK} or {@link #FORGET}
 * @param key    the entry's key ({@code NightcrawlerPlacesPayload.Entry.key}); empty for {@link #MARK}
 * @param carry  whether the people near him go too
 */
public record NightcrawlerChoicePayload(int action, String key, boolean carry) implements CustomPacketPayload {
    public static final int GO = 0;
    public static final int MARK = 1;
    public static final int FORGET = 2;

    public static final Type<NightcrawlerChoicePayload> TYPE = new Type<>(Enhanced.id("nightcrawler_choice"));

    public static final StreamCodec<ByteBuf, NightcrawlerChoicePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, NightcrawlerChoicePayload::action,
            ByteBufCodecs.stringUtf8(64), NightcrawlerChoicePayload::key,
            ByteBufCodecs.BOOL, NightcrawlerChoicePayload::carry,
            NightcrawlerChoicePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(NightcrawlerChoicePayload payload, PacketContext context) {
        if (context.player() instanceof ServerPlayer player) {
            NightcrawlerAbilities.choose(player, payload.action(), payload.key(), payload.carry());
        }
    }
}
