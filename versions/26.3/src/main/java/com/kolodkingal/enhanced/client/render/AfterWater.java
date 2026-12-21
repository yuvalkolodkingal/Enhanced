package com.kolodkingal.enhanced.client.render;
//#norenames

import com.kolodkingal.enhanced.compat.SubmitBuffers;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 26.3's way of the 1.21.1 file (it says why): compat.SubmitBuffers submits such render types to the phase drawn after
 * the translucent terrain.
 */
public final class AfterWater {
    private AfterWater() {
    }

    /** Whether {@code type} is drawn after the translucent terrain: it blends and writes no depth. */
    public static boolean applies(RenderType type) {
        return SubmitBuffers.afterTerrain(type);
    }
}
