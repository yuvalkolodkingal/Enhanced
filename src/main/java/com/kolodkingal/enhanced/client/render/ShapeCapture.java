package com.kolodkingal.enhanced.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Buffers that keep what is drawn into them, face by face, instead of drawing it: a creature or a player drawn into one
 * (with a pose of its own, so its feet are at 0, 0, 0) is a list of faces that {@link ScaleFlip} breaks into scales. From
 * 1.21.9 a renderer submits its models: the versions' {@code compat.CaptureCollector} draws them into this.
 */
public final class ShapeCapture implements MultiBufferSource {
    /** How a face is shown while the scales turn. */
    public enum Kind {
        /** The body, clothes and armour: broken into scales. */
        SCALES,
        /** Glows and other thin things over it: whole, there or not. */
        WHOLE,
        /** What it holds (drawn with the block atlas): always the new shape's. */
        ITEM,
        /** Names, lines, the enchantment's shimmer: not drawn while she changes. */
        SKIP
    }

    /** One face: four corners (x, y, z, u, v each), one normal, and the first corner's colour, overlay and light. */
    public static final class Quad {
        final float[] at = new float[12];
        final float[] uv = new float[8];
        float nx;
        float ny;
        float nz;
        int color;
        int overlay;
        int light;

        /** As a new one. */
        private Quad cleared() {
            java.util.Arrays.fill(uv, 0.0F);
            nx = ny = nz = 0.0F;
            color = overlay = light = 0;
            return this;
        }
    }

    private static final Map<RenderType, Kind> KINDS = new HashMap<>();

    final Map<RenderType, List<Quad>> faces = new LinkedHashMap<>();
    private final Map<RenderType, Recorder> recorders = new HashMap<>();
    /** Where the changing player is really drawn, and into what: what can't be kept (1.21.9 on: items) goes there at once. */
    private final MultiBufferSource target;
    private final PoseStack pose;
    private final boolean items;
    /** Faces of a capture that is not drawn any more, used again (a hall of holograms is captured every frame). */
    private final ArrayDeque<Quad> spare = new ArrayDeque<>();

    ShapeCapture(MultiBufferSource target, PoseStack pose, boolean items) {
        this.target = target;
        this.pose = pose;
        this.items = items;
    }

    /** Takes the faces of {@code old}, which is not drawn any more, to use them again. */
    void reuse(ShapeCapture old) {
        spare.addAll(old.spare);
        old.faces.values().forEach(spare::addAll);
        old.faces.clear();
        old.spare.clear();
    }

    private Quad quad() {
        Quad quad = spare.pollLast();
        return quad == null ? new Quad() : quad.cleared();
    }

    public MultiBufferSource target() {
        return target;
    }

    /** Whether what this shape holds is drawn. */
    public boolean items() {
        return items;
    }

    /** A pose given in this capture's space, in the space of the {@link #target()}. */
    public PoseStack placed(PoseStack given) {
        PoseStack out = new PoseStack();
        out.last().pose().set(pose.last().pose()).mul(given.last().pose());
        out.last().normal().set(pose.last().normal()).mul(given.last().normal());
        return out;
    }

    static Kind kind(RenderType type) {
        return KINDS.computeIfAbsent(type, t -> {
            String all = t.toString();
            int from = all.indexOf('[') + 1;
            int to = all.indexOf(':', from);
            String name = to > from ? all.substring(from, to) : all;
            if (name.startsWith("text") || name.contains("glint") || name.contains("line") || name.contains("leash")
                    || name.contains("shadow") || name.contains("water_mask")) {
                return Kind.SKIP;
            }
            if (all.contains("textures/atlas/")) {
                return Kind.ITEM;
            }
            return name.contains("entity_") || name.contains("armor") ? Kind.SCALES : Kind.WHOLE;
        });
    }

    static void forget() {
        KINDS.clear();
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return recorders.computeIfAbsent(type, t -> {
            List<Quad> list = new ArrayList<>();
            if (kind(t) != Kind.SKIP) {
                faces.put(t, list);
            }
            return new Recorder(list, this);
        });
    }

    /** The end of the drawing: the last face of each kind is whole. */
    void end() {
        recorders.values().forEach(Recorder::end);
    }

    private static final class Recorder implements VertexConsumer {
        private final List<Quad> out;
        private final ShapeCapture capture;
        private Quad quad;
        private int corner = -1;

        Recorder(List<Quad> out, ShapeCapture capture) {
            this.out = out;
            this.capture = capture;
            quad = capture.quad();
        }

        void end() {
            if (corner == 3) {
                out.add(quad);
                quad = capture.quad();
                corner = -1;
            }
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            end();
            corner++;
            quad.at[corner * 3] = x;
            quad.at[corner * 3 + 1] = y;
            quad.at[corner * 3 + 2] = z;
            if (corner == 0) {
                quad.color = -1;
                quad.light = 0xF000F0;
                quad.ny = 1.0F;
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return setColor((a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | b & 255);
        }

        public VertexConsumer setColor(int argb) {
            quad.color = argb;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            quad.uv[corner * 2] = u;
            quad.uv[corner * 2 + 1] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            quad.overlay = u & 65535 | (v & 65535) << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            quad.light = u & 65535 | (v & 65535) << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            quad.nx = x;
            quad.ny = y;
            quad.nz = z;
            return this;
        }

        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
