package com.kolodkingal.enhanced.compat;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

/** The four lines of one side of a sign, read and written the same way on every game version (26.3 has its own). */
public final class SignLines {
    private SignLines() {
    }

    public static Component[] read(SignBlockEntity sign, boolean front) {
        SignText text = front ? sign.getFrontText() : sign.getBackText();
        Component[] lines = new Component[4];
        for (int i = 0; i < 4; i++) {
            lines[i] = text.getMessage(i, false);
        }
        return lines;
    }

    public static void write(SignBlockEntity sign, boolean front, Component[] lines) {
        SignText text = front ? sign.getFrontText() : sign.getBackText();
        for (int i = 0; i < 4; i++) {
            text = text.setMessage(i, lines[i]);
        }
        sign.setText(text, front);
    }
}
