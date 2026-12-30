package com.kolodkingal.enhanced.network;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.net.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → client (3.36): where the Ten Rings of a player are now, for his HUD, his arms and what the Rings are doing. Sent
 * when it changes, and again every second to those near him.
 *
 * @param playerId whose rings
 * @param main     how many are on his main arm (0-5)
 * @param off      how many are on his other arm (0-5)
 * @param act      what the Rings do ({@code ShangChiAbilities.Act}, its ordinal)
 * @param targetId the creature they hold, or -1
 * @param since    the game time the act began
 * @param steps    whether he walks on the Rings
 */
public record RingsPayload(int playerId, int main, int off, int act, int targetId, long since, boolean steps) implements CustomPacketPayload {
    public static final Type<RingsPayload> TYPE = new Type<>(Enhanced.id("rings"));

    // (By hand: the composite codecs of 1.21.1 take at most six fields.)
    public static final StreamCodec<ByteBuf, RingsPayload> STREAM_CODEC = StreamCodec.of(RingsPayload::write, RingsPayload::read);

    private static void write(ByteBuf buf, RingsPayload p) {
        ByteBufCodecs.VAR_INT.encode(buf, p.playerId);
        buf.writeByte(p.main);
        buf.writeByte(p.off);
        buf.writeByte(p.act);
        ByteBufCodecs.VAR_INT.encode(buf, p.targetId);
        buf.writeLong(p.since);
        buf.writeBoolean(p.steps);
    }

    private static RingsPayload read(ByteBuf buf) {
        int id = ByteBufCodecs.VAR_INT.decode(buf);
        int main = buf.readByte();
        int off = buf.readByte();
        int act = buf.readByte();
        int target = ByteBufCodecs.VAR_INT.decode(buf);
        long since = buf.readLong();
        return new RingsPayload(id, main, off, act, target, since, buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(RingsPayload payload, PacketContext context) {
        com.kolodkingal.enhanced.client.render.ShangChiActing.onState(payload);
    }
}
