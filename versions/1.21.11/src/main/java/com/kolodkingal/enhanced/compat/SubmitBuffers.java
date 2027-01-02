package com.kolodkingal.enhanced.compat;
//#norenames

import com.kolodkingal.enhanced.client.render.ShaderPacks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 1.21.11 only: from 1.21.9 an entity's, a layer's and a block entity's renderer does not draw into a
 * {@link MultiBufferSource}: it submits to a {@code SubmitNodeCollector}, which draws everything later in the frame. The
 * mod's renderers were written to draw (1.21.1's and 1.21.4's way), so they draw into this: every vertex is recorded
 * here as it is given (already moved by the pose, as a {@code MultiBufferSource}'s buffer takes it), per render type and
 * in order, and {@link #flush} submits each render type's vertices once as custom geometry, replayed as they were
 * recorded. What is drawn is the same; it is only drawn later.
 */
public final class SubmitBuffers implements MultiBufferSource {
    private static final PoseStack IDENTITY = new PoseStack();
    private final SubmitNodeCollector collector;
    private final Map<RenderType, Recorder> recorders = new LinkedHashMap<>();

    public SubmitBuffers(SubmitNodeCollector collector) {
        this.collector = collector;
    }

    private int outlineColor;

    public SubmitNodeCollector collector() {
        return collector;
    }

    /** The glowing outline's colour of what is drawn (0: none), as 1.21.4's outline buffers drew it. */
    public SubmitBuffers outline(int color) {
        outlineColor = color;
        return this;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return recorders.computeIfAbsent(type, t -> new Recorder());
    }

    /**
     * Runs {@code action} with the collector things drawn into {@code buffers} are submitted to: a {@code SubmitBuffers}'
     * own, or (other buffers: the mod drawing at once, in a level stage) the game's, drawn there and then.
     */
    public static void submit(MultiBufferSource buffers, java.util.function.Consumer<SubmitNodeCollector> action) {
        if (buffers instanceof com.kolodkingal.enhanced.client.render.ShapeCapture capture) {
            action.accept(new CaptureCollector(capture)); // (3.33: Mystique's scales)
            return;
        }
        if (buffers instanceof SubmitBuffers sb) {
            action.accept(sb.collector);
            return;
        }
        net.minecraft.client.renderer.GameRenderer game = net.minecraft.client.Minecraft.getInstance().gameRenderer;
        action.accept(game.getSubmitNodeStorage());
        game.getFeatureRenderDispatcher().renderAllFeatures();
    }

    /** Submits what was drawn (each render type's vertices once) and forgets it, so the buffers can be drawn into again. */
    public void flush() {
        if (recorders.isEmpty()) {
            return;
        }
        for (Map.Entry<RenderType, Recorder> e : recorders.entrySet()) {
            Recorder r = e.getValue();
            if (r.close() == 0) {
                r.release();
                continue;
            }
            RenderType type = e.getKey();
            if (ShaderPacks.leavesOut(type)) {
                r.release();
                continue;
            }
            VertexPool.submitted(r);
            boolean lines = type.format().contains(VertexFormatElement.LINE_WIDTH);
            if (afterWater && com.kolodkingal.enhanced.client.render.AfterWater.applies(type)) {
                AFTER_WATER.add(new Deferred(type, r, lines));
            } else {
                collector.submitCustomGeometry(IDENTITY, type, (pose, vc) -> r.replay(vc, lines, 0));
            }
            if (outlineColor != 0 && type.outline().isPresent()) {
                int outline = outlineColor;
                collector.submitCustomGeometry(IDENTITY, type.outline().get(), (pose, vc) -> r.replay(vc, false, outline));
            }
        }
        recorders.clear();
    }

    // ---- ability effects over water (3.27.2, client.render.AfterWater) ----

    /** A glow drawn into the level's entities, kept to be drawn after the translucent terrain. */
    private record Deferred(RenderType type, Recorder vertices, boolean lines) {
    }

    private static final java.util.List<Deferred> AFTER_WATER = new java.util.ArrayList<>();
    /** Whether the level's entities are being submitted (from its opaque blocks to its translucent ones). */
    private static boolean afterWater;

    /**
     * The level's opaque blocks are drawn: what its entities submit from now on in a render type that blends and writes
     * no depth (AfterWater) is kept, not submitted: the custom geometry is drawn with the entities, before the water, and
     * the water was blended over it.
     */
    public static void openAfterWater() {
        AFTER_WATER.clear();
        afterWater = true;
    }

    /** The level's translucent blocks (the water) are drawn: draws what was kept, over them. */
    public static void drawAfterWater() {
        afterWater = false;
        if (AFTER_WATER.isEmpty()) {
            return;
        }
        MultiBufferSource.BufferSource buffers = net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
        for (Deferred d : AFTER_WATER) {
            d.vertices().replay(buffers.getBuffer(d.type()), d.lines(), 0);
        }
        AFTER_WATER.clear();
        buffers.endBatch();
    }

    /** The vertices drawn into one render type: x y z, then colour, uv, overlay, light, normal, line width. */
    static final class Recorder implements VertexConsumer {
        static final int FLOATS = 9;
        static final int INTS = 3;
        private VertexPool.Block block = VertexPool.take(VertexPool.LEAST);
        private float[] f = block.f();
        private int[] i = block.i();
        int count;
        private boolean open;
        /** Submitted: what is still drawn into it is not seen. */
        private boolean closed;
        // the vertex being built
        private float x, y, z, u, v, nx, ny, nz, width = 2.5F;
        private int color = -1, overlay, light;

        /** Ends the recording; returns how many vertices it has. From now on it is only replayed. */
        int close() {
            end();
            closed = true;
            return count;
        }

        /** Its vertices are not needed any more. */
        void release() {
            closed = true;
            count = 0;
            if (block != null) {
                VertexPool.give(block);
                block = null;
                f = null;
                i = null;
            }
        }

        void end() {
            if (!open) {
                return;
            }
            open = false;
            if (closed) {
                return;
            }
            if (count == block.vertices()) {
                VertexPool.Block bigger = VertexPool.take(count * 2);
                System.arraycopy(f, 0, bigger.f(), 0, count * FLOATS);
                System.arraycopy(i, 0, bigger.i(), 0, count * INTS);
                VertexPool.give(block);
                block = bigger;
                f = bigger.f();
                i = bigger.i();
            }
            int b = count * FLOATS;
            f[b] = x;
            f[b + 1] = y;
            f[b + 2] = z;
            f[b + 3] = u;
            f[b + 4] = v;
            f[b + 5] = nx;
            f[b + 6] = ny;
            f[b + 7] = nz;
            f[b + 8] = width;
            int c = count * INTS;
            i[c] = color;
            i[c + 1] = overlay;
            i[c + 2] = light;
            count++;
        }

        void replay(VertexConsumer out, boolean lines, int colorOverride) {
            for (int k = 0; k < count; k++) {
                int b = k * FLOATS;
                int c = k * INTS;
                out.addVertex(f[b], f[b + 1], f[b + 2]);
                out.setColor(colorOverride != 0 ? colorOverride : i[c]);
                out.setUv(f[b + 3], f[b + 4]);
                out.setOverlay(i[c + 1]);
                out.setLight(i[c + 2]);
                out.setNormal(f[b + 5], f[b + 6], f[b + 7]);
                if (lines) {
                    out.setLineWidth(f[b + 8]);
                }
            }
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            end();
            open = true;
            this.x = x;
            this.y = y;
            this.z = z;
            color = -1;
            u = v = 0.0F;
            overlay = 0;
            light = 0xF000F0;
            nx = 0.0F;
            ny = 1.0F;
            nz = 0.0F;
            width = 2.5F;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            color = (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | b & 255;
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            color = argb;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            overlay = u & 65535 | (v & 65535) << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            light = u & 65535 | (v & 65535) << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            nx = x;
            ny = y;
            nz = z;
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            this.width = width;
            return this;
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                              float nx, float ny, float nz) {
            addVertex(x, y, z);
            this.color = color;
            this.u = u;
            this.v = v;
            this.overlay = overlay;
            this.light = light;
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;
        }
    }
}
