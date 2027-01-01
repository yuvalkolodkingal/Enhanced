package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.client.Shapeshifts;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mystique's change of shape as in the X-Men films (3.33, Yuval: "like in movies when you see her scales flip"). It starts
 * at the eyes and runs over the head and down the body as a wave; where the wave is, the skin she wears breaks into small
 * scales that stand up off her, long and pointed and blue-black, with the blue of her own skin under them, then lie down
 * again as the skin of the new shape, its colours the last to come.
 *
 * <p>Both shapes, the old and the new, are really drawn, whatever they are (a player's skin with its clothes and armour, an
 * animal), into a {@link ShapeCapture}; their faces are cut into scales here and each is drawn where the wave has got to.
 * Between shapes of different sizes the body grows or shrinks into the new one as the wave runs.
 */
public final class ScaleFlip {
    /** How long the wave takes to run from the eyes to the last scale, how long one scale's turn takes, its colours' end. */
    private static final float WAVE = 21.0F;
    private static final float TURN = 9.0F;
    private static final float FADE = 5.0F;
    private static final float TOTAL = WAVE + TURN + FADE;
    /** A scale's side (blocks) on a body as tall as a player: two pixels of a skin. */
    private static final float SCALE = 0.125F;
    private static final int MOST_ACROSS = 12;
    /** How far a scale leans back when it stands (degrees), how much longer it is then, how narrow its point. */
    private static final float LEAN = 112.0F;
    private static final float LONGER = 1.1F;
    private static final float POINT = 0.3F;

    /** One change under way: from the shape {@code from} (drawn on {@code body} if it is a creature). */
    private static final class Flip {
        final String from;
        final int start;
        @Nullable
        final LivingEntity body;

        Flip(String from, int start, @Nullable LivingEntity body) {
            this.from = from;
            this.start = start;
            this.body = body;
        }
    }

    /** Each shapeshifter's shape as it was last seen, by the player's entity id. */
    private static final Map<Integer, String> SEEN = new HashMap<>();
    private static final Map<Integer, Flip> FLIPS = new HashMap<>();

    /** Called every client tick: starts the changes, and keeps the old shapes moving. */
    public static void tick(ClientLevel level) {
        SEEN.keySet().removeIf(id -> !(level.getEntity(id) instanceof Player));
        FLIPS.entrySet().removeIf(e -> !(level.getEntity(e.getKey()) instanceof Player p) || age(p, e.getValue(), 0.0F) > TOTAL);
        for (Player player : level.players()) {
            look(player);
            Flip flip = FLIPS.get(player.getId());
            if (flip != null && flip.body != null) {
                Shapeshifts.animate(player, flip.body);
            }
        }
    }

    public static void clear() {
        SEEN.clear();
        FLIPS.clear();
        ShapeCapture.forget();
        HologramPuppets.clear();
    }

    private static float age(Player player, Flip flip, float partialTick) {
        int ticks = player.tickCount - flip.start;
        return ticks < 0 ? TOTAL + 1.0F : ticks + partialTick;
    }

    /** Sees whether this player's shape has changed (also just before she is drawn, so the new one never shows first). */
    private static void look(Player player) {
        PowerData data = Powers.get(player);
        if (!data.has(HeroAbility.MYSTIQUE_SHAPESHIFT)) {
            SEEN.remove(player.getId());
            FLIPS.remove(player.getId());
            return;
        }
        String now = data.form();
        String was = SEEN.put(player.getId(), now);
        if (was != null && !was.equals(now)) {
            FLIPS.put(player.getId(), new Flip(was, player.tickCount, Shapeshifts.lastBody(player)));
        }
    }

    /** Draws the player changing; false if they are not. */
    public static boolean draw(Player player, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        look(player);
        Flip flip = FLIPS.get(player.getId());
        if (flip == null) {
            return false;
        }
        float age = age(player, flip, partialTick);
        if (age >= TOTAL) {
            return false;
        }
        ShapeCapture before = new ShapeCapture(buffers, pose, false);
        ShapeCapture after = new ShapeCapture(buffers, pose, true);
        if (!Shapeshifts.drawAs(player, flip.from, flip.body, partialTick, before, light)
                || !Shapeshifts.drawAs(player, Powers.get(player).form(), null, partialTick, after, light)) {
            FLIPS.remove(player.getId());
            return false;
        }
        before.end();
        after.end();
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        Shape old = Shape.of(before, yaw);
        Shape next = Shape.of(after, yaw);
        if (old == null || next == null) {
            return false; // (she can't be seen now: invisible)
        }
        float k = Mth.clamp((age - 2.0F) / (WAVE + TURN - 4.0F), 0.0F, 1.0F);
        k = k * k * (3.0F - 2.0F * k);
        PoseStack.Pose at = pose.last();
        old.draw(before, buffers, at, age, false, stretch(k, old.side, next.side), stretch(k, old.top, next.top),
                stretch(k, old.front, next.front));
        next.draw(after, buffers, at, age, true, stretch(1.0F - k, next.side, old.side), stretch(1.0F - k, next.top, old.top),
                stretch(1.0F - k, next.front, old.front));
        return true;
    }

    /** How much a body {@code mine} long is stretched on the way ({@code k} of it) to one {@code other} long. */
    private static float stretch(float k, float mine, float other) {
        return Mth.lerp(k, 1.0F, Mth.clamp(other / Math.max(0.05F, mine), 0.1F, 8.0F));
    }

    /** One of the two shapes, measured: its half-widths and height, where its eyes are and how far its farthest scale is. */
    private static final class Shape {
        private final float sin;
        private final float cos;
        float side;
        float top;
        float front;
        private float eyeX;
        private float eyeY;
        private float eyeZ;
        private float far;

        private Shape(float yaw) {
            sin = Mth.sin(yaw);
            cos = Mth.cos(yaw);
        }

        /** The shape drawn into {@code c}, facing {@code yaw}; null if nothing was drawn. */
        @Nullable
        static Shape of(ShapeCapture c, float yaw) {
            Shape s = new Shape(yaw);
            float ahead = 0.0F;
            boolean any = false;
            for (Map.Entry<RenderType, List<ShapeCapture.Quad>> e : c.faces.entrySet()) {
                if (ShapeCapture.kind(e.getKey()) != ShapeCapture.Kind.SCALES) {
                    continue;
                }
                for (ShapeCapture.Quad q : e.getValue()) {
                    for (int i = 0; i < 12; i += 3) {
                        any = true;
                        s.side = Math.max(s.side, Math.abs(q.at[i] * s.cos + q.at[i + 2] * s.sin));
                        s.top = Math.max(s.top, q.at[i + 1]);
                        float f = -q.at[i] * s.sin + q.at[i + 2] * s.cos;
                        s.front = Math.max(s.front, Math.abs(f));
                        ahead = Math.max(ahead, f);
                    }
                }
            }
            if (!any) {
                return null;
            }
            // (the eyes: at the front, near the top)
            s.eyeX = -s.sin * ahead;
            s.eyeY = s.top * 0.88F;
            s.eyeZ = s.cos * ahead;
            for (Map.Entry<RenderType, List<ShapeCapture.Quad>> e : c.faces.entrySet()) {
                if (ShapeCapture.kind(e.getKey()) == ShapeCapture.Kind.SCALES) {
                    for (ShapeCapture.Quad q : e.getValue()) {
                        for (int i = 0; i < 12; i += 3) {
                            s.far = Math.max(s.far, s.fromEyes(q.at[i], q.at[i + 1], q.at[i + 2]));
                        }
                    }
                }
            }
            s.far = Math.max(s.far, 0.05F);
            return s;
        }

        private float fromEyes(float x, float y, float z) {
            float dx = x - eyeX;
            float dy = y - eyeY;
            float dz = z - eyeZ;
            return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        /** When the wave comes to a place. */
        private float arrives(float x, float y, float z) {
            return WAVE * Mth.clamp(fromEyes(x, y, z) / far, 0.0F, 1.0F);
        }

        void draw(ShapeCapture c, MultiBufferSource buffers, PoseStack.Pose pose, float age, boolean mineIsNew, float sx, float sy,
                  float sz) {
            Pen pen = new Pen(pose, sin, cos, sx, sy, sz);
            float size = SCALE * Mth.clamp(top / 1.8F, 0.35F, 4.0F);
            for (Map.Entry<RenderType, List<ShapeCapture.Quad>> e : c.faces.entrySet()) {
                if (e.getValue().isEmpty()) {
                    continue;
                }
                ShapeCapture.Kind kind = ShapeCapture.kind(e.getKey());
                if (kind == ShapeCapture.Kind.ITEM && !mineIsNew) {
                    continue;
                }
                pen.out = buffers.getBuffer(e.getKey());
                int n = 0;
                for (ShapeCapture.Quad q : e.getValue()) {
                    pen.quad = q;
                    n++;
                    if (kind == ShapeCapture.Kind.SCALES) {
                        scales(pen, q, n, size, age, mineIsNew);
                        continue;
                    }
                    float x = (q.at[0] + q.at[6]) * 0.5F;
                    float y = (q.at[1] + q.at[7]) * 0.5F;
                    float z = (q.at[2] + q.at[8]) * 0.5F;
                    if (kind == ShapeCapture.Kind.ITEM || age > arrives(x, y, z) + (mineIsNew ? TURN : 0.0F) == mineIsNew) {
                        pen.whole(q);
                    }
                }
            }
        }

        /** One face, cut into scales. */
        private void scales(Pen pen, ShapeCapture.Quad q, int number, float size, float age, boolean mineIsNew) {
            int across = pieces(q, 0, 3, size);
            int down = pieces(q, 3, 6, size);
            for (int i = 0; i < across; i++) {
                for (int j = 0; j < down; j++) {
                    float a0 = (float) i / across;
                    float a1 = (float) (i + 1) / across;
                    float b0 = (float) j / down;
                    float b1 = (float) (j + 1) / down;
                    float x = mix(q.at, 3, 0, (a0 + a1) / 2, (b0 + b1) / 2);
                    float y = mix(q.at, 3, 1, (a0 + a1) / 2, (b0 + b1) / 2);
                    float z = mix(q.at, 3, 2, (a0 + a1) / 2, (b0 + b1) / 2);
                    int dice = (number * 73856093 ^ i * 19349663 ^ j * 83492791) * 0x9E3779B1;
                    float luck = (dice >>> 24) / 255.0F;
                    float shade = (dice >>> 16 & 255) / 255.0F;
                    float t = age - arrives(x, y, z) - luck * 2.5F;
                    if (mineIsNew ? t < TURN * 0.5F : t >= TURN * 0.5F) {
                        continue; // (the other shape's scale is here)
                    }
                    // How far it stands: the old one rises to the middle of its turn, the new one lies down from there.
                    float up = mineIsNew ? 1.0F - Mth.clamp((t - TURN * 0.5F) / (TURN * 0.5F), 0.0F, 1.0F)
                            : Mth.clamp(t / (TURN * 0.5F), 0.0F, 1.0F);
                    float rise = up * up * (3.0F - 2.0F * up);
                    float blue = mineIsNew ? Mth.clamp(1.0F - (t - TURN * 0.6F) / (TURN * 0.4F + FADE), 0.0F, 1.0F)
                            : Mth.clamp(rise * 1.6F, 0.0F, 1.0F);
                    pen.piece(a0, a1, b0, b1);
                    if (rise > 0.01F) {
                        pen.flat(-0.006F, blue(q.color, 1.0F, 0.45F + shade * 0.55F));
                        pen.stand(x - eyeX, y - eyeY, z - eyeZ, rise, blue(q.color, blue, 0.25F + shade * 0.5F));
                    } else {
                        pen.flat(0.0F, blue(q.color, blue, 0.55F + shade * 0.45F));
                    }
                }
            }
        }

        private static int pieces(ShapeCapture.Quad q, int from, int to, float size) {
            float dx = q.at[to] - q.at[from];
            float dy = q.at[to + 1] - q.at[from + 1];
            float dz = q.at[to + 2] - q.at[from + 2];
            return Mth.clamp(Math.round((float) Math.sqrt(dx * dx + dy * dy + dz * dz) / size), 1, MOST_ACROSS);
        }
    }

    /** A corner's value {@code k} at {@code a} along the face's first side and {@code b} along its second. */
    private static float mix(float[] of, int stride, int k, float a, float b) {
        return (of[k] * (1 - a) + of[stride + k] * a) * (1 - b) + (of[stride * 3 + k] * (1 - a) + of[stride * 2 + k] * a) * b;
    }

    /** The colour {@code argb} turned {@code much} into the blue of her scales, {@code bright} of the brightest. */
    private static int blue(int argb, float much, float bright) {
        int r = Math.round((argb >> 16 & 255) * Mth.lerp(much, 1.0F, 0.20F * bright));
        int g = Math.round((argb >> 8 & 255) * Mth.lerp(much, 1.0F, 0.46F * bright));
        int b = Math.round((argb & 255) * Mth.lerp(much, 1.0F, bright));
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Draws scales of one face, in her place in the world, stretched toward the other shape's size. */
    private static final class Pen {
        private final PoseStack.Pose pose;
        private final float sin;
        private final float cos;
        private final float sx;
        private final float sy;
        private final float sz;
        private final float[] p = new float[12];
        private final float[] uv = new float[8];
        private final float[] stood = new float[12];
        VertexConsumer out;
        ShapeCapture.Quad quad;

        Pen(PoseStack.Pose pose, float sin, float cos, float sx, float sy, float sz) {
            this.pose = pose;
            this.sin = sin;
            this.cos = cos;
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
        }

        void piece(float a0, float a1, float b0, float b1) {
            corner(0, a0, b0);
            corner(1, a1, b0);
            corner(2, a1, b1);
            corner(3, a0, b1);
        }

        private void corner(int i, float a, float b) {
            for (int k = 0; k < 3; k++) {
                p[i * 3 + k] = mix(quad.at, 3, k, a, b);
            }
            uv[i * 2] = mix(quad.uv, 2, 0, a, b);
            uv[i * 2 + 1] = mix(quad.uv, 2, 1, a, b);
        }

        /** The scale lying on the body, {@code lift} off it. */
        void flat(float lift, int color) {
            for (int i = 0; i < 4; i++) {
                vertex(p[i * 3] + quad.nx * lift, p[i * 3 + 1] + quad.ny * lift, p[i * 3 + 2] + quad.nz * lift, i, color, quad.nx,
                        quad.ny, quad.nz);
            }
        }

        /**
         * The scale standing: hinged on its side nearest the eyes ({@code gx, gy, gz} points away from them), leaning over
         * backwards, longer and pointed.
         */
        void stand(float gx, float gy, float gz, float rise, int color) {
            float ax = p[3] - p[0];
            float ay = p[4] - p[1];
            float az = p[5] - p[2];
            float bx = p[9] - p[0];
            float by = p[10] - p[1];
            float bz = p[11] - p[2];
            float da = (ax * gx + ay * gy + az * gz) / (float) Math.sqrt(ax * ax + ay * ay + az * az + 1.0E-9F);
            float db = (bx * gx + by * gy + bz * gz) / (float) Math.sqrt(bx * bx + by * by + bz * bz + 1.0E-9F);
            // the two corners of the hinge, and the free corner opposite each
            int h0;
            int h1;
            int f0;
            int f1;
            if (Math.abs(da) > Math.abs(db)) {
                h0 = da > 0 ? 0 : 1;
                h1 = da > 0 ? 3 : 2;
                f0 = da > 0 ? 1 : 0;
                f1 = da > 0 ? 2 : 3;
            } else {
                h0 = db > 0 ? 0 : 3;
                h1 = db > 0 ? 1 : 2;
                f0 = db > 0 ? 3 : 0;
                f1 = db > 0 ? 2 : 1;
            }
            float tx = p[f0 * 3] - p[h0 * 3];
            float ty = p[f0 * 3 + 1] - p[h0 * 3 + 1];
            float tz = p[f0 * 3 + 2] - p[h0 * 3 + 2];
            float len = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (len < 1.0E-6F) {
                return;
            }
            float angle = LEAN * rise * Mth.DEG_TO_RAD;
            float along = Mth.cos(angle) * (1.0F + LONGER * rise);
            float off = Mth.sin(angle) * (1.0F + LONGER * rise) * len;
            float wide = Mth.lerp(rise, 0.5F, 0.5F * POINT);
            System.arraycopy(p, 0, stood, 0, 12);
            for (int k = 0; k < 3; k++) {
                float t = k == 0 ? tx : k == 1 ? ty : tz;
                float n = k == 0 ? quad.nx : k == 1 ? quad.ny : quad.nz;
                float mid = (p[h0 * 3 + k] + p[h1 * 3 + k]) * 0.5F;
                float half = p[h1 * 3 + k] - p[h0 * 3 + k];
                stood[f0 * 3 + k] = mid - half * wide + t * along + n * off;
                stood[f1 * 3 + k] = mid + half * wide + t * along + n * off;
            }
            // its face turns with it
            float c = Mth.cos(angle);
            float s = Mth.sin(angle) / len;
            float nx = quad.nx * c - tx * s;
            float ny = quad.ny * c - ty * s;
            float nz = quad.nz * c - tz * s;
            for (int i = 0; i < 4; i++) {
                vertex(stood[i * 3], stood[i * 3 + 1], stood[i * 3 + 2], i, color, nx, ny, nz);
            }
            for (int i = 3; i >= 0; i--) {
                vertex(stood[i * 3], stood[i * 3 + 1], stood[i * 3 + 2], i, color, -nx, -ny, -nz); // (its back)
            }
        }

        void whole(ShapeCapture.Quad q) {
            System.arraycopy(q.at, 0, p, 0, 12);
            System.arraycopy(q.uv, 0, uv, 0, 8);
            flat(0.0F, q.color);
        }

        private void vertex(float x, float y, float z, int i, int color, float nx, float ny, float nz) {
            float side = (x * cos + z * sin) * sx;
            float front = (-x * sin + z * cos) * sz;
            out.addVertex(pose, side * cos - front * sin, y * sy, side * sin + front * cos).setColor(color).setUv(uv[i * 2], uv[i * 2 + 1])
                    .setOverlay(quad.overlay).setLight(quad.light).setNormal(pose, nx, ny, nz);
        }
    }

    private ScaleFlip() {
    }
}
