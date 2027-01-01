package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.Enhanced;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;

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
     * Programs of a pack, the first one this Iris knows is used. Not its TRANSLUCENT or TERRAIN (Iris for 26.3 has them only
     * while the terrain is drawn, and crashes), nor its SKY ones (a pack paints its own sky with them, not the mod's).
     */
    public static final String[] GLOW = {"LIGHTNING", "BASIC"};
    public static final String[] FLAT = {"BASIC"};
    public static final String[] TEXTURED = {"TEXTURED", "BASIC"};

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
     * What a pack that has nothing of its own for {@code dimension} (Iris's id of it) should take it for: the worlds that
     * hang in space are like the End to it, else it paints the Overworld's blue day and orange evening over their dark
     * skies. Null: as Iris does.
     */
    public static Object likeDimension(Object dimension) {
        String id = String.valueOf(dimension);
        if (!id.endsWith("enhanced:nexus") && !id.endsWith("enhanced:eternity")) {
            return null;
        }
        try {
            return Class.forName("net.irisshaders.iris.shaderpack.DimensionId").getField("END").get(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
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
