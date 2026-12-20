package com.kolodkingal.enhanced.compat;
//#norenames

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;

import java.util.List;

/** 26.3: the four lines of one side of a sign (26.3's sign text is a list, its side a {@link SignTextSlot}). */
public final class SignLines {
    private SignLines() {
    }

    public static Component[] read(SignBlockEntity sign, boolean front) {
        return sign.getText(front ? SignTextSlot.FRONT : SignTextSlot.BACK).getMessages(false).toArray(new Component[0]);
    }

    public static void write(SignBlockEntity sign, boolean front, Component[] lines) {
        SignTextSlot slot = front ? SignTextSlot.FRONT : SignTextSlot.BACK;
        SignText old = sign.getText(slot);
        List<Component> list = List.of(lines);
        sign.setText(new SignText(list, list, old.getColor(), old.hasGlowingText()), slot);
    }
}
