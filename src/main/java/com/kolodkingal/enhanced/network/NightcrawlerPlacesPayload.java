package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Server → client (3.24): opens Nightcrawler's teleport screen (B, or Sneak + N to take the people near him along) with
 * where he can go: the places he marked and the players he has met, each with how far it is (the server knows where
 * the players are).
 *
 * @param carry   whether the people near him go with him (Sneak + N)
 * @param entries what the screen lists
 */
public record NightcrawlerPlacesPayload(boolean carry, List<Entry> entries) implements CustomPacketPayload {
    /** At most this many entries. */
    public static final int MAX = 64;

    /**
     * One place.
     *
     * @param key      what the choice sends back: {@code m<index>} a mark, {@code p<uuid>} a player
     * @param name     the mark's or the player's name
     * @param distance how many blocks away (-1: in another world, or not online)
     * @param reach    whether he can teleport there (within 3000 blocks, in his world)
     */
    public record Entry(String key, String name, int distance, boolean reach) {
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Entry::key,
                ByteBufCodecs.stringUtf8(64), Entry::name,
                ByteBufCodecs.VAR_INT, Entry::distance,
                ByteBufCodecs.BOOL, Entry::reach,
                Entry::new);
    }

    public static final Type<NightcrawlerPlacesPayload> TYPE = new Type<>(Enhanced.id("nightcrawler_places"));

    public static final StreamCodec<ByteBuf, NightcrawlerPlacesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, NightcrawlerPlacesPayload::carry,
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX)), NightcrawlerPlacesPayload::entries,
            NightcrawlerPlacesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(NightcrawlerPlacesPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.screen.BamfPlacesScreen.open(payload);
    }
}
