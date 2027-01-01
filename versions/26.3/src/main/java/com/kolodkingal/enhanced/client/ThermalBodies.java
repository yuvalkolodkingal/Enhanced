package com.kolodkingal.enhanced.client;
//#norenames

import com.kolodkingal.enhanced.compat.Gl;
import com.kolodkingal.enhanced.platform.event.client.RenderLevelStageEvent;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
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

    /** (26.3: the mod's level stages only submit; NeoForge's own event after the level is listened to instead) */
    public static void stage(RenderLevelStageEvent event) {
        if (!listening) {
            listening = true;
            var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
            bus.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, e -> KEPT.count = 0);
            bus.addListener(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterLevel.class,
                    e -> draw(new Matrix4f(e.getModelViewMatrix())));
        }
    }

    private static boolean listening;

    /** The level is drawn, and the pack is done with it: draws the shapes kept while it was. */
    private static void draw(Matrix4f view) {
        if (KEPT.count == 0) {
            return;
        }
        try (ByteBufferBuilder memory = new ByteBufferBuilder(Math.max(256, KEPT.count * DefaultVertexFormat.POSITION_COLOR.getVertexSize()))) {
            BufferBuilder builder = new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
            KEPT.replay(builder, new Matrix4f());
            MeshData mesh = builder.build();
            if (mesh != null) {
                Gl.drawOver(mesh, view);
            }
        }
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

        @Override
        public VertexConsumer setColor(int argb) {
            colors[count - 1] = argb;
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }
    }
}
