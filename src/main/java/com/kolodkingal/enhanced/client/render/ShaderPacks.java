package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.eternity.EternityRealm;
import com.kolodkingal.enhanced.nexus.Nexus;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * Shader packs (3.47, Yuval: "make the mod fully support shaders"): what the mod asks of Iris, by its public API ({@code
 * net.irisshaders.iris.api.v0}), by name only, so the mod neither needs Iris nor is built against it. Without Iris every
 * answer is "no" and nothing changes.
 * <ul>
 *   <li>From 1.21.5 a render type is a render pipeline, and a pack draws only the pipelines it knows: a mod's own pipeline
 *   that was never {@link #assign assigned} to one of the pack's programs is not drawn at all. So each of the mod's own
 *   pipelines is assigned where it is made.</li>
 *   <li>A pack draws the world's entities once more, from the sun ({@link #shadowPass}): a glow has no shadow, so the
 *   mod's glows are left out of it.</li>
 * </ul>
 */
public final class ShaderPacks {
    /**
     * Programs of a pack, the first one this Iris knows is used: each must take the vertices of its pipeline (TEXTURED drops
     * a block vertex's colour, so the build ghost is a BLOCK). Not its TRANSLUCENT or TERRAIN (Iris for 26.3 has them only
     * while the terrain is drawn, and crashes), nor its SKY ones (a pack paints its own sky with them, not the mod's).
     */
    public static final String[] GLOW = {"LIGHTNING", "BASIC"};
    public static final String[] FLAT = {"BASIC"};
    public static final String[] TEXTURED = {"TEXTURED", "BASIC"};
    public static final String[] GHOST = {"BLOCK", "TEXTURED"};

    private static final String API = "net.irisshaders.iris.api.v0.IrisApi";
    private static final Object IRIS = iris();
    private static final BooleanSupplier IN_USE = question("isShaderPackInUse");
    private static final BooleanSupplier SHADOW_PASS = question("isRenderingShadowPass");

    private ShaderPacks() {
    }

    /** Whether Iris is there (a pack may be on or off). */
    public static boolean installed() {
        return IRIS != null;
    }

    /** Whether a shader pack draws the world now. */
    public static boolean inUse() {
        return IN_USE.getAsBoolean();
    }

    /** Whether the world is being drawn for its shadows now. */
    public static boolean shadowPass() {
        return SHADOW_PASS.getAsBoolean();
    }

    /** Whether {@code type}'s geometry is left out now: a glow, while the shadows are drawn. */
    public static boolean leavesOut(RenderType type) {
        return IRIS != null && shadowPass() && AfterWater.applies(type);
    }

    /** Has a shader pack draw {@code pipeline} (1.21.5 and later: a RenderPipeline) with one of its {@code programs}. */
    public static <P> P assign(P pipeline, String... programs) {
        if (IRIS == null) {
            return pipeline;
        }
        try {
            for (Method method : Class.forName(API).getMethods()) {
                if (!method.getName().equals("assignPipeline") || method.getParameterCount() != 2) {
                    continue;
                }
                Object program = program(method.getParameterTypes()[1], programs);
                if (program != null) {
                    method.invoke(IRIS, pipeline, program);
                    return pipeline;
                }
            }
            Enhanced.LOGGER.warn("This Iris has no program for {}: shader packs may not draw it", pipeline);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Enhanced.LOGGER.warn("Could not tell Iris about {}: shader packs may not draw it", pipeline, e);
        }
        return pipeline;
    }

    /**
     * Which dimension a pack should take this world for (Iris's id), or null: as Iris does. The worlds that hang in space are
     * like the End to it, else it paints the Overworld's clouds, day and evening over their dark skies.
     */
    public static Object likeDimension() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != Nexus.KEY && level.dimension() != EternityRealm.LEVEL) {
            return null;
        }
        try {
            return Class.forName("net.irisshaders.iris.shaderpack.DimensionId").getField("END").get(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    /**
     * What a see-through body that shines by itself is drawn with. The game's own kind of it is, for a pack, a glow (as a
     * spider's eyes): it is added to what is behind it, so a body of many layers burnt to white and a dark one was not seen at
     * all. Under a pack it is an ordinary see-through body, which its full light makes bright.
     */
    public static RenderType shining(ResourceLocation texture) {
        return inUse() ? RenderType.entityTranslucent(texture) : RenderType.entityTranslucentEmissive(texture);
    }

    /**
     * A sky of the mod's begins ({@code on}) or ends: before 1.21.5 Iris tells by the moment what is drawn, and what is drawn
     * while the sky is, a pack paints its own sky with. So for that while it is told that it is nothing special.
     */
    public static void ownSky(boolean on) {
        //#if <1.21.5
        if (!inUse()) {
            return;
        }
        try {
            Class<?> phase = Class.forName("net.irisshaders.iris.pipeline.WorldRenderingPhase");
            Class.forName("net.irisshaders.iris.layer.GbufferPrograms").getMethod("setOverridePhase", phase)
                    .invoke(null, on ? phase.getField("NONE").get(null) : null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return; // (this Iris has it elsewhere: the pack's own sky is seen instead)
        }
        //#endif
    }

    /**
     * One wall ({@code s}: x, z, x, z) of a sky's box, shaded from {@code low} at {@code from} to {@code high} at {@code to}.
     * Packs give each triangle one colour of its own, so under a pack the wall is drawn in thin bands.
     */
    public static void skyWall(VertexConsumer b, Matrix4f m, float[] s, float from, int low, float to, int high) {
        int bands = low != high && inUse() ? 32 : 1;
        for (int i = 0; i < bands; i++) {
            float a = (float) i / bands;
            float c = (float) (i + 1) / bands;
            float y0 = from + (to - from) * a;
            float y1 = from + (to - from) * c;
            int rgb0 = mix(low, high, bands == 1 ? 0.0F : (a + c) / 2.0F);
            int rgb1 = bands == 1 ? high : rgb0;
            skyVertex(b, m, s[0], y0, s[1], rgb0);
            skyVertex(b, m, s[2], y0, s[3], rgb0);
            skyVertex(b, m, s[2], y1, s[3], rgb1);
            skyVertex(b, m, s[0], y1, s[1], rgb1);
        }
    }

    private static int mix(int from, int to, float at) {
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 255;
            int b = to >> shift & 255;
            rgb |= Math.round(a + (b - a) * at) << shift;
        }
        return rgb;
    }

    private static void skyVertex(VertexConsumer b, Matrix4f m, float x, float y, float z, int rgb) {
        b.addVertex(m, x, y, z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255);
    }

    /** A buffer that draws nothing: what a glow is drawn into while the shadows are. */
    public enum Nowhere implements VertexConsumer {
        INSTANCE;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
        //#if >=1.21.11
        //$$
        //$$ @Override
        //$$ public VertexConsumer setColor(int argb) {
        //$$     return this;
        //$$ }
        //$$
        //$$ @Override
        //$$ public VertexConsumer setLineWidth(float width) {
        //$$     return this;
        //$$ }
        //#endif
        //#if >=26.3
        //$$
        //$$ @Override
        //$$ public VertexConsumer setUv3(float u, float v) {
        //$$     return this;
        //$$ }
        //#endif
    }

    private static Object program(Class<?> type, String[] names) {
        Object[] all = type.getEnumConstants();
        if (all != null) {
            for (String name : names) {
                for (Object one : all) {
                    if (((Enum<?>) one).name().equals(name)) {
                        return one;
                    }
                }
            }
        }
        return null;
    }

    private static Object iris() {
        try {
            return Class.forName(API).getMethod("getInstance").invoke(null);
        } catch (ClassNotFoundException e) {
            return null; // (no Iris)
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Enhanced.LOGGER.warn("Iris is there, but its API did not answer", e);
            return null;
        }
    }

    private static BooleanSupplier question(String name) {
        if (IRIS == null) {
            return () -> false;
        }
        try {
            Method method = Class.forName(API).getMethod(name);
            return () -> {
                try {
                    return (boolean) method.invoke(IRIS);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    return false;
                }
            };
        } catch (ReflectiveOperationException | LinkageError e) {
            return () -> false;
        }
    }
}
