package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.mixin.client.CompositeRenderTypeAccessor;
import com.kolodkingal.enhanced.mixin.client.CompositeStateAccessor;
import com.kolodkingal.enhanced.mixin.client.WriteMaskStateShardAccessor;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Ability effects over water (3.27.2, Yuval: "they look like they're under the fluid instead of over it"). Almost every
 * effect (beams, lightning, fields, glows, ghosts) is drawn in a render type that blends and writes no depth. Drawn
 * with the entities it came before the water, and the water, which it did not hide, was blended over it. Such render
 * types are now drawn after the translucent terrain (as the translucent particles are): in the level's buffers they
 * get a buffer of their own (mixin BufferSourceMixin), which is drawn after the water; from 1.21.11 they are submitted
 * to the phase after the terrain (compat.SubmitBuffers). With Fabulous graphics nothing changes.
 */
public final class AfterWater {
    private static final Map<RenderType, Boolean> KNOWN = new IdentityHashMap<>();

    private AfterWater() {
    }

    /** Whether {@code type} is drawn after the translucent terrain: it blends and writes no depth. */
    public static boolean applies(RenderType type) {
        Boolean known = KNOWN.get(type);
        if (known == null) {
            known = test(type);
            KNOWN.put(type, known);
        }
        return known;
    }

    private static boolean test(RenderType type) {
        if (type.isOutline() || !(type instanceof CompositeRenderTypeAccessor composite)) {
            return false;
        }
        CompositeStateAccessor state = (CompositeStateAccessor) (Object) composite.enhanced$state();
        if (state == null || state.enhanced$transparency() == RenderStateShard.NO_TRANSPARENCY) {
            return false;
        }
        RenderStateShard.WriteMaskStateShard mask = state.enhanced$writeMask();
        return mask != null && !((WriteMaskStateShardAccessor) mask).enhanced$writeDepth();
    }
}
