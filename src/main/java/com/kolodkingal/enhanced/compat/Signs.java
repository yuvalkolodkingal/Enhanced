package com.kolodkingal.enhanced.compat;

import com.kolodkingal.enhanced.Enhanced;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

import java.lang.reflect.Field;

/**
 * A structure's sign, written the same way on every game version (26.3 has its own). The game's {@code setText} and
 * {@code setWaxed} tell the level that the block changed, and a block entity of a chunk still being generated has no
 * level yet: they crash the server in "Feature placement". Without a level the text and the wax are set as loading them
 * would set them.
 */
public final class Signs {
    private Signs() {
    }

    /** Writes the four lines on the sign's front, in black, and waxes it. */
    public static void write(SignBlockEntity sign, Component[] lines) {
        SignText text = new SignText(lines, lines, DyeColor.BLACK, false);
        if (sign.getLevel() != null) {
            sign.setText(text, true);
            sign.setWaxed(true);
        } else {
            set(sign, "frontText", text);
            set(sign, "isWaxed", true);
        }
    }

    private static void set(SignBlockEntity sign, String name, Object value) {
        try {
            Field field = SignBlockEntity.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(sign, value);
        } catch (ReflectiveOperationException e) {
            Enhanced.LOGGER.warn("A generated sign could not be written ({})", name, e);
        }
    }
}
