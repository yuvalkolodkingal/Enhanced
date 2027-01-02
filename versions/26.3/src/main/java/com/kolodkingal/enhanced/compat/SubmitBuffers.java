package com.kolodkingal.enhanced.compat;
//#norenames

import com.kolodkingal.enhanced.client.render.ShaderPacks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 1.21.11 and 26.3: an entity's, a layer's and a block entity's renderer does not draw into buffers: it submits to a
 * {@code SubmitNodeCollector}, which draws everything later in the frame. The mod's renderers were written to draw
 * (1.21.1's way), so they draw into this: every vertex is recorded here as it is given (already moved by the pose, as
 * 1.21.1's buffers took it), per render type and in order, and {@link #flush} submits each render type's vertices once
 * as custom geometry, replayed as they were recorded. What is drawn is the same; it is only drawn later.
 *
 * <p>26.3 has no buffers to draw into at once at all: what the mod drew in a level stage (1.21.1's
 * {@code renderBuffers().bufferSource()}, {@link MultiBufferSource#immediate()}) goes into the stage's buffers
 * ({@link #stage()}), which the bridge opens while NeoForge's {@code SubmitCustomGeometryEvent} is fired and submits
 * when it ends; outside it, into buffers that draw nothing.
 */
public final class SubmitBuffers implements MultiBufferSource.BufferSource {
    private static final PoseStack IDENTITY = new PoseStack();
    private static SubmitBuffers stage;
    private final SubmitNodeCollector collector;
    private final Map<RenderType, Recorder> recorders = new LinkedHashMap<>();

    public SubmitBuffers(SubmitNodeCollector collector) {
        this.collector = collector;
    }

    private int outlineColor;

    public SubmitNodeCollector collector() {
        return collector;
    }

    public int outlineColor() {
        return outlineColor;
    }

    /** The glowing outline's colour of what is drawn (0: none), as 1.21.4's outline buffers drew it. */
    public SubmitBuffers outline(int color) {
        outlineColor = color;
        return this;
    }

    /** The buffers of the level stage being drawn (a stage's drawing at once), or buffers that draw nothing. */
    public static SubmitBuffers stage() {
        return stage != null ? stage : new SubmitBuffers(null);
    }

    /** Opens the stage's buffers on {@code collector} (null: closes them, submitting what was drawn). */
    public static void openStage(SubmitNodeCollector collector) {
        if (stage != null) {
            stage.flush();
        }
        stage = collector == null ? null : new SubmitBuffers(collector);
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return recorders.computeIfAbsent(type, t -> new Recorder());
    }

    @Override
    public void endBatch() {
        flush();
    }

    @Override
    public void endBatch(RenderType type) {
        flush();
    }

    /**
     * Runs {@code action} with the collector things drawn into {@code buffers} are submitted to: a {@code SubmitBuffers}'
     * own (none for other buffers: 26.3 has nothing else to draw into).
     */
    public static void submit(MultiBufferSource buffers, java.util.function.Consumer<SubmitNodeCollector> action) {
        if (buffers instanceof com.kolodkingal.enhanced.client.render.ShapeCapture capture) {
            action.accept(new CaptureCollector(capture)); // (3.33: Mystique's scales)
            return;
        }
        if (buffers instanceof SubmitBuffers sb && sb.collector != null) {
            action.accept(sb.collector);
        }
    }

    /** Submits what was drawn (each render type's vertices once) and forgets it, so the buffers can be drawn into again. */
    public void flush() {
        if (recorders.isEmpty()) {
            return;
        }
        if (collector == null) {
            recorders.clear();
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
            boolean lines = type.format().contains("LineWidth");
            submit(type, (pose, vc) -> r.replay(vc, lines, 0));
            if (outlineColor != 0 && type.outline().isPresent()) {
                int outline = outlineColor;
                collector.submitCustomGeometry(IDENTITY, type.outline().get(), (pose, vc) -> r.replay(vc, false, outline));
            }
        }
        recorders.clear();
    }

    /**
     * Submits one render type's geometry. A glow that blends and writes no depth (energy, lightning, fields, ghosts:
     * almost every ability effect) goes into the phase drawn after the translucent terrain, as the particles' own does:
     * in the translucent phase it was drawn before the water, and the water, which it does not hide, was blended over
     * it, so next to water or lava the effect looked as if it were under the fluid. (With improved transparency both
     * phases are the same order-independent one, which was right already.)
     */
    private void submit(RenderType type, net.minecraft.client.renderer.SubmitNodeCollector.CustomGeometryRenderer geometry) {
        if (afterTerrain(type)) {
            net.minecraft.client.renderer.SubmitNodeCollection orders = collector instanceof net.minecraft.client.renderer.SubmitNodeCollection c
                    ? c : collector instanceof net.minecraft.client.renderer.SubmitNodeStorage s ? s.order(0) : null;
            if (orders != null) {
                orders.afterTerrain.submit(new net.minecraft.client.renderer.feature.CustomFeatureRenderer.Submit(
                        IDENTITY.last().copy(), type, geometry));
                return;
            }
        }
        collector.submitCustomGeometry(IDENTITY, type, geometry);
    }

    /** (A development switch, -Denhanced.afterwater.off=true: draws them as before 3.27.3, to compare.) */
    private static final boolean BEFORE_WATER = Boolean.getBoolean("enhanced.afterwater.off");

    /** Whether {@code type} is drawn after the translucent terrain: it blends and writes no depth (see {@link #submit}). */
    public static boolean afterTerrain(RenderType type) {
        if (BEFORE_WATER || type.isOutline() || !type.hasBlending()) {
            return false;
        }
        com.mojang.renderpearl.api.pipeline.DepthStencilState depth = type.pipeline().getDepthStencilState();
        return depth == null || !depth.writeDepth();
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
        public VertexConsumer setUv3(float u, float v) {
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
