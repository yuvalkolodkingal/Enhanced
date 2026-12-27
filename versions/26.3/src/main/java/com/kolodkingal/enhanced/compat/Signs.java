package com.kolodkingal.enhanced.compat;
//#norenames

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

import java.lang.reflect.Field;
import java.util.List;

/** 26.3's own way of {@code Signs}: a sign's text is a list of lines on a slot, and it is set by the slot. */
public final class Signs {
    private Signs() {
    }

    /** Writes the four lines on the sign's front, in black, and waxes it. */
    public static void write(SignBlockEntity sign, Component[] lines) {
        SignText text = new SignText(List.of(lines), List.of(lines), DyeColor.BLACK, false);
        if (sign.getLevel() != null) {
            sign.setText(text, SignTextSlot.FRONT);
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
            com.kolodkingal.enhanced.Enhanced.LOGGER.warn("A generated sign could not be written ({})", name, e);
        }
    }
}
