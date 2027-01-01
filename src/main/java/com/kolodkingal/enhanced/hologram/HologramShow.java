package com.kolodkingal.enhanced.hologram;

import com.kolodkingal.enhanced.power.Power;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/**
 * What a hologram shows (3.46): a hero in one of their looks or suits ({@code thor/ragnarok}, {@code iron_man/mark_85}), a
 * ready-made symbol ({@code symbol/shield}), or a player's own picture ({@code picture}); how big; and for a symbol or a
 * picture, in what colour. What comes from a player goes through {@link #checked}.
 *
 * @param shown   one of the above
 * @param size    in hundredths ({@link #MIN_SIZE} to {@link #MAX_SIZE}; 100: a hero as tall as they are)
 * @param tint    0xRRGGBB, or -1 for a picture's own colours
 * @param picture the player's own picture (else {@link PixelPicture#EMPTY})
 */
public record HologramShow(String shown, int size, int tint, PixelPicture picture) {
    public static final int MIN_SIZE = 25;
    public static final int MAX_SIZE = 500;
    public static final String SYMBOL = "symbol/";
    public static final String PICTURE = "picture";
    /** A hologram just placed: the Sentry, in whose laboratory the projector is found. */
    public static final HologramShow FIRST = new HologramShow("sentry/mcu", 100, -1, PixelPicture.EMPTY);

    private static final int MAX_NAME = 64;

    public static final StreamCodec<ByteBuf, HologramShow> STREAM_CODEC = StreamCodec.of((buf, s) -> {
        ByteBufCodecs.stringUtf8(MAX_NAME).encode(buf, s.shown);
        ByteBufCodecs.VAR_INT.encode(buf, s.size);
        buf.writeInt(s.tint);
        PixelPicture p = s.picture;
        buf.writeBoolean(p.sharp());
        buf.writeShort(p.width());
        buf.writeShort(p.height());
        buf.writeByte(p.palette().length);
        for (int c : p.palette()) {
            buf.writeInt(c);
        }
        if (p.sharp()) {
            buf.writeShort(p.packed().length);
            buf.writeBytes(p.packed());
        } else {
            buf.writeBytes(p.pixels());
        }
    }, buf -> {
        String shown = ByteBufCodecs.stringUtf8(MAX_NAME).decode(buf);
        int size = ByteBufCodecs.VAR_INT.decode(buf);
        int tint = buf.readInt();
        boolean sharp = buf.readBoolean();
        int width = buf.readUnsignedShort();
        int height = buf.readUnsignedShort();
        int colors = buf.readUnsignedByte();
        int side = sharp ? PixelPicture.SHARP_SIDE : PixelPicture.MAX_SIDE;
        if (width > side || height > side || !sharp && colors > PixelPicture.MAX_COLORS) {
            throw new io.netty.handler.codec.DecoderException("a hologram's picture is too big");
        }
        int[] palette = new int[colors];
        for (int i = 0; i < colors; i++) {
            palette[i] = buf.readInt();
        }
        int length = sharp ? buf.readUnsignedShort() : width * height;
        if (sharp && length > PixelPicture.MAX_PACKED) {
            throw new io.netty.handler.codec.DecoderException("a hologram's picture is too long");
        }
        byte[] pixels = new byte[length];
        buf.readBytes(pixels);
        PixelPicture picture = sharp ? PixelPicture.unpacked(width, height, palette, pixels) : PixelPicture.checked(width, height, palette, pixels);
        if (picture == null) {
            throw new io.netty.handler.codec.DecoderException("a hologram's picture is broken");
        }
        return new HologramShow(shown, size, tint, picture);
    });

    /** With its size and colour within bounds, or null when nothing of the mod goes by this name. */
    @Nullable
    public HologramShow checked() {
        boolean own = shown.equals(PICTURE);
        if (own ? picture.isEmpty() : symbol() != null ? !HologramSymbols.ALL.contains(symbol()) : look() == null) {
            return null;
        }
        return new HologramShow(shown, Math.max(MIN_SIZE, Math.min(MAX_SIZE, size)), tint < 0 ? -1 : tint & 0xFFFFFF,
                own ? picture : PixelPicture.EMPTY);
    }

    /** The ready-made symbol it shows, or null. */
    @Nullable
    public String symbol() {
        return shown.startsWith(SYMBOL) ? shown.substring(SYMBOL.length()) : null;
    }

    public boolean isPicture() {
        return shown.equals(PICTURE);
    }

    /** The hero's look it shows, or null. */
    @Nullable
    public HologramLooks.Look look() {
        int slash = shown.indexOf('/');
        Power hero = slash <= 0 ? null : Power.byName(shown.substring(0, slash));
        return hero == null ? null : HologramLooks.find(hero, shown.substring(slash + 1));
    }

    public HologramShow withShown(String value) {
        return new HologramShow(value, size, tint, picture);
    }

    public HologramShow withSize(int value) {
        return new HologramShow(shown, value, tint, picture);
    }

    public HologramShow withTint(int value) {
        return new HologramShow(shown, size, value, picture);
    }

    public HologramShow withPicture(PixelPicture value) {
        return new HologramShow(PICTURE, size, tint, value);
    }

    void write(CompoundTag tag) {
        tag.putString("shown", shown);
        tag.putInt("size", size);
        tag.putInt("tint", tint);
        if (isPicture()) {
            tag.putInt("width", picture.width());
            tag.putInt("height", picture.height());
            tag.putIntArray("palette", picture.palette());
            if (picture.sharp()) {
                tag.putByteArray("packed", picture.packed());
            } else {
                tag.putByteArray("pixels", picture.pixels());
            }
        }
    }

    static HologramShow read(CompoundTag tag) {
        PixelPicture picture = tag.contains("pixels") ? PixelPicture.checked(tag.getInt("width"), tag.getInt("height"),
                tag.getIntArray("palette"), tag.getByteArray("pixels")) : tag.contains("packed") ? PixelPicture.unpacked(tag.getInt("width"),
                tag.getInt("height"), tag.getIntArray("palette"), tag.getByteArray("packed")) : null;
        HologramShow show = new HologramShow(tag.getString("shown"), tag.getInt("size"), tag.contains("tint") ? tag.getInt("tint") : -1,
                picture == null ? PixelPicture.EMPTY : picture).checked();
        return show == null ? FIRST : show;
    }
}
