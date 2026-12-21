package com.kolodkingal.enhanced.nightcrawler;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Nightcrawler's state (3.24): the attachment {@code ModAttachments.NIGHTCRAWLER}. Saved and kept on death (his marked
 * places and the people he has met stay his), synced to everyone who sees him: the weapon his tail holds is drawn on its
 * tip. Immutable: every change makes a new record.
 *
 * @param marks      the places he marked to teleport back to (Sneak + B), at most {@link NightcrawlerAbilities#MAX_MARKS}
 * @param met        the players he has met (seen near him), to teleport to, at most {@link NightcrawlerAbilities#MAX_MET}
 * @param tailWeapon the weapon he gave his tail (Sneak + V), or empty
 */
public record NightcrawlerState(List<Mark> marks, List<Met> met, ItemStack tailWeapon) {
    public static final NightcrawlerState EMPTY = new NightcrawlerState(List.of(), List.of(), ItemStack.EMPTY);

    /** A marked place: its name, its dimension (an id) and where his feet were. */
    public record Mark(String name, String dimension, double x, double y, double z) {
        public static final Codec<Mark> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Mark::name),
                Codec.STRING.fieldOf("dimension").forGetter(Mark::dimension),
                Codec.DOUBLE.fieldOf("x").forGetter(Mark::x),
                Codec.DOUBLE.fieldOf("y").forGetter(Mark::y),
                Codec.DOUBLE.fieldOf("z").forGetter(Mark::z)
        ).apply(i, Mark::new));

        public static final StreamCodec<io.netty.buffer.ByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Mark::name,
                ByteBufCodecs.stringUtf8(256), Mark::dimension,
                ByteBufCodecs.DOUBLE, Mark::x,
                ByteBufCodecs.DOUBLE, Mark::y,
                ByteBufCodecs.DOUBLE, Mark::z,
                Mark::new);
    }

    /** A player he has met: his id (a UUID's text) and his name when they met. */
    public record Met(String id, String name) {
        public static final Codec<Met> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Met::id),
                Codec.STRING.fieldOf("name").forGetter(Met::name)
        ).apply(i, Met::new));

        public static final StreamCodec<io.netty.buffer.ByteBuf, Met> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Met::id,
                ByteBufCodecs.stringUtf8(64), Met::name,
                Met::new);
    }

    public static final Codec<NightcrawlerState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Mark.CODEC.listOf().optionalFieldOf("marks", List.of()).forGetter(NightcrawlerState::marks),
            Met.CODEC.listOf().optionalFieldOf("met", List.of()).forGetter(NightcrawlerState::met),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("tail_weapon", ItemStack.EMPTY).forGetter(NightcrawlerState::tailWeapon)
    ).apply(i, NightcrawlerState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, NightcrawlerState> STREAM_CODEC = StreamCodec.composite(
            Mark.STREAM_CODEC.apply(ByteBufCodecs.list(64)), NightcrawlerState::marks,
            Met.STREAM_CODEC.apply(ByteBufCodecs.list(64)), NightcrawlerState::met,
            ItemStack.OPTIONAL_STREAM_CODEC, NightcrawlerState::tailWeapon,
            NightcrawlerState::new);

    /** Whether there is nothing to save. */
    public boolean isEmpty() {
        return marks.isEmpty() && met.isEmpty() && tailWeapon.isEmpty();
    }

    public NightcrawlerState withMarks(List<Mark> value) {
        return new NightcrawlerState(List.copyOf(value), met, tailWeapon);
    }

    public NightcrawlerState withMet(List<Met> value) {
        return new NightcrawlerState(marks, List.copyOf(value), tailWeapon);
    }

    public NightcrawlerState withTailWeapon(ItemStack value) {
        return new NightcrawlerState(marks, met, value.copy());
    }

    /** The marks with one more at the end (the oldest goes when there are too many). */
    public NightcrawlerState plusMark(Mark mark, int max) {
        List<Mark> list = new ArrayList<>(marks);
        list.add(mark);
        while (list.size() > max) {
            list.remove(0);
        }
        return withMarks(list);
    }
}
