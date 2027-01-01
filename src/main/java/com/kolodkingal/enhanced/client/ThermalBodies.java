package com.kolodkingal.enhanced.client;

import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.kolodkingal.enhanced.platform.event.client.RenderLevelStageEvent;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * Thermal vision under a shader pack (3.47): {@link ThermalVision#shape} draws a warm creature in an exact key colour, which
 * the thermal picture turns into its heat; but a pack lights and grades every colour it draws, so the key was lost. With a
 * pack on, the shapes are kept here instead, and drawn over the pack's finished picture, unchanged (hidden, as ever, by what
 * stands before them), before the thermal picture is made.
 */
public final class ThermalBodies {
    private static final Kept KEPT = new Kept();

    private ThermalBodies() {
    }

    /** What a warm creature's shape is drawn into while a shader pack is on. */
    static VertexConsumer buffer() {
        return KEPT;
    }

    /** As the level's drawing goes on: forgets what was kept outside it (a body in a menu), and at its end {@link #draw}. */
    public static void stage(RenderLevelStageEvent event) {
        //#if <26.3
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY || stage == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) {
            KEPT.count = 0;
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL && KEPT.count > 0) {
            draw(event);
        }
        //#endif
    }

    /** The level is drawn, and the pack is done with it: draws the shapes kept while it was. */
    private static void draw(RenderLevelStageEvent event) {
        // (1.21.4's event gives its projection here as the model-view: the camera's turn says it on every version)
        Matrix4f view = new Matrix4f().rotation(event.getCamera().rotation().conjugate(new org.joml.Quaternionf()));
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = EnhancedRenderTypes.ENERGY_VEIL;
        KEPT.replay(buffers.getBuffer(type), view);
        buffers.endBatch(type);
    }

    /** The places and colours of the vertices drawn into it. */
    static final class Kept implements VertexConsumer {
        private float[] places = new float[3 * 1024];
        private int[] colors = new int[1024];
        int count;

        void replay(VertexConsumer out, Matrix4f view) {
            for (int i = 0; i < count; i++) {
                out.addVertex(view, places[i * 3], places[i * 3 + 1], places[i * 3 + 2]).setColor(colors[i]);
            }
            count = 0;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count == colors.length) {
                colors = java.util.Arrays.copyOf(colors, count * 2);
                places = java.util.Arrays.copyOf(places, count * 6);
            }
            places[count * 3] = x;
            places[count * 3 + 1] = y;
            places[count * 3 + 2] = z;
            colors[count++] = -1;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            colors[count - 1] = a << 24 | r << 16 | g << 8 | b;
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
        //$$     colors[count - 1] = argb;
        //$$     return this;
        //$$ }
        //$$
        //$$ @Override
        //$$ public VertexConsumer setLineWidth(float width) {
        //$$     return this;
        //$$ }
        //#endif
    }
}
