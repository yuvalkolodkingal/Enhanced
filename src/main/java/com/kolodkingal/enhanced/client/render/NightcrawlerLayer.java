package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.nightcrawler.NightcrawlerAbilities;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Nightcrawler's tail and his eyes in the dark (3.24). Eilon: every suit, the player's own skin too, has the blue demon
 * tail of the films, alive, because some of his powers need it.
 *
 * <p>The tail is drawn as a tube of {@value #SEGMENTS} joints from the small of his back, tapering to the spade of its
 * tip, in the blue of his skin ({@code nightcrawler_tail.png}). Its shape is a blend of poses, each a curve (the angle
 * at its root and at its tip, from straight down through straight back to straight up and over), a sway that runs down
 * it as a wave, and a stretch:
 * <ul>
 * <li>standing it hangs down behind him and curls up at the tip, swaying slowly; walking it streams out behind, its
 * sway quicker; sneaking it lies low; in the air it rises for balance; on a wall it curls up over his back;</li>
 * <li>the lash over the shoulder (V) rears it up behind his head and whips it down in front of him; the lash from the
 * side swings it round his hip at the height of his waist; a kick throws it out behind; out of the smoke of a bamf it
 * is coiled high and settles;</li>
 * <li>the weapon given to the tail (Sneak + V) is drawn in the grip of its tip, blade along it.</li>
 * </ul>
 * In the dark (the state {@link Live#NIGHTCRAWLER_SHADOW}) he is invisible and the tail with him: only his yellow eyes
 * glow ({@code nightcrawler_eyes.png}).
 */
public class NightcrawlerLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ResourceLocation TAIL = Enhanced.id("textures/entity/nightcrawler_tail.png");
    private static final RenderType EYES = RenderType.eyes(Enhanced.id("textures/entity/nightcrawler_eyes.png"));
    static final int SEGMENTS = 16;
    /** Each joint's length and the tube's half-width at the root and at the tip (pixels of the body). */
    static final float SEGMENT = 1.55F;
    static final float ROOT = 0.85F;
    static final float TIP = 0.32F;
    /** Where it grows from: the small of the back (body pixels: y down from the neck, z behind). */
    static final float ROOT_Y = 10.6F;
    static final float ROOT_Z = 1.9F;

    public NightcrawlerLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    /** Whether this player has the tail: Nightcrawler, or anyone with his lash. */
    static boolean hasTail(PowerData data) {
        return data.power() == Power.NIGHTCRAWLER || data.has(HeroAbility.NIGHTCRAWLER_TAIL);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw,
                       float headPitch) {
        PowerData data = Powers.get(player);
        if (!hasTail(data) || player.isSpectator()) {
            return;
        }
        if (player.isInvisible()) {
            if (data.is(Live.NIGHTCRAWLER_SHADOW)) {
                // (in the dark: only the eyes, glowing yellow)
                GlowingEyesLayer.drawEyes(poseStack, buffers, getParentModel(), EYES, 0xFFFFFFFF);
            }
            return;
        }
        Shape shape = shape(player, data, limbSwingAmount, partialTicks, ageInTicks);
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0F);
        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack);
        poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        Vec3[] points = new Vec3[SEGMENTS + 1];
        Vec3[] dirs = new Vec3[SEGMENTS + 1];
        float[] turns = new float[SEGMENTS + 1];
        curve(shape, ageInTicks, points, dirs, turns);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TAIL));
        ItemStack weapon = NightcrawlerAbilities.tailWeapon(player);
        if (weapon.isEmpty()) {
            tube(vc, poseStack.last(), points, dirs, light, overlay);
        } else {
            // (3.24.1) armed: the end of the tail is wound round the weapon's grip, and the weapon goes on from it
            Grip grip = grip(points, dirs, turns);
            path(vc, poseStack.last(), java.util.Arrays.copyOf(points, GRIP_JOINT + 1), java.util.Arrays.copyOf(dirs, GRIP_JOINT + 1),
                    ROOT, radius(GRIP_JOINT), 0.0F, 0.75F * GRIP_JOINT / SEGMENTS, light, overlay);
            path(vc, poseStack.last(), grip.coil(), grip.coilDirs(), radius(GRIP_JOINT), TIP, 0.75F * GRIP_JOINT / SEGMENTS, 0.75F,
                    light, overlay);
            weapon(poseStack, buffers, light, player, weapon, grip);
            vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TAIL));
            int last = grip.coil().length - 1;
            spade(vc, poseStack.last(), grip.coil()[last], grip.coilDirs()[last], grip.side(), 0.7F, light, overlay);
        }
        poseStack.popPose();
    }

    // ---- the shape ----

    /**
     * A pose of the tail. Angles in degrees: {@code root} and {@code tip} are the pitch of the tail at its root and at its
     * tip (0 straight down, 90 straight back, 180 straight up, 270 straight ahead); {@code side} turns the whole tail
     * round his body (positive to his right), {@code curl} turns it more toward the tip; {@code sway} and {@code pace}
     * are the wave's size and speed; {@code stretch} lengthens it (the lash).
     */
    static final class Shape {
        float root;
        float tip;
        float side;
        float curl;
        float sway;
        float pace;
        float stretch = 1.0F;

        static Shape of(float root, float tip, float side, float curl, float sway, float pace, float stretch) {
            Shape s = new Shape();
            s.root = root;
            s.tip = tip;
            s.side = side;
            s.curl = curl;
            s.sway = sway;
            s.pace = pace;
            s.stretch = stretch;
            return s;
        }

        /** This shape moved toward {@code o} by {@code w} (0-1). */
        Shape blend(Shape o, float w) {
            if (w <= 0.0F) {
                return this;
            }
            w = Math.min(1.0F, w);
            return of(Mth.lerp(w, root, o.root), Mth.lerp(w, tip, o.tip), Mth.lerp(w, side, o.side), Mth.lerp(w, curl, o.curl),
                    Mth.lerp(w, sway, o.sway), Mth.lerp(w, pace, o.pace), Mth.lerp(w, stretch, o.stretch));
        }
    }

    private static final Shape STAND = Shape.of(28, 150, 0, 0, 16, 0.07F, 1.0F);
    private static final Shape WALK = Shape.of(58, 118, 0, 0, 24, 0.22F, 1.0F);
    private static final Shape SNEAK = Shape.of(72, 122, 0, 0, 10, 0.08F, 0.95F);
    private static final Shape AIR = Shape.of(84, 168, 0, 0, 30, 0.18F, 1.0F);
    private static final Shape CLIMB = Shape.of(70, 205, 0, 0, 26, 0.16F, 1.0F);
    /** (3.28) Flat to a ceiling: the tail trails out behind him along it, its tip curling and swishing. */
    private static final Shape CEILING = Shape.of(30, 120, 0, 0, 34, 0.12F, 1.05F);
    private static final Shape KICK = Shape.of(96, 132, 0, 0, 10, 0.3F, 1.05F);
    private static final Shape LANDED = Shape.of(92, 218, 0, 0, 12, 0.1F, 1.0F);
    /** The lash over the shoulder: reared up behind the head, then down in front of him. */
    private static final Shape OVER_UP = Shape.of(140, 205, 18, 0, 4, 0.2F, 1.0F);
    private static final Shape OVER_DOWN = Shape.of(176, 292, 22, 0, 2, 0.2F, 1.45F);
    /** (3.38.3) The spear levelled: the tail up behind him and over the shoulder like a scorpion's, the point straight ahead. */
    private static final Shape LANCE = Shape.of(150, 272, 24, 0, 2, 0.12F, 1.3F);
    /** The lash from the side: wound round to the left, then swept round the right hip to the front. */
    private static final Shape SIDE_BACK = Shape.of(92, 104, -70, -20, 4, 0.2F, 1.05F);
    private static final Shape SIDE_SWEEP = Shape.of(96, 100, 92, 88, 2, 0.2F, 1.35F);

    static Shape shape(AbstractClientPlayer p, PowerData data, float limbSwingAmount, float pt, float age) {
        Shape s;
        if (NightcrawlerActing.onCeiling(p, data)) {
            s = CEILING;
        } else if (NightcrawlerActing.climbing(p, data)) {
            s = CLIMB;
        } else if (!p.onGround() && !p.isPassenger()) {
            s = STAND.blend(AIR, Mth.clamp((float) Math.abs(p.getDeltaMovement().y) * 4.0F + 0.5F, 0.0F, 1.0F));
        } else if (p.isCrouching()) {
            s = SNEAK;
        } else {
            s = STAND.blend(WALK, Mth.clamp(limbSwingAmount * 1.6F, 0.0F, 1.0F));
        }
        float landed = NightcrawlerActing.bamf(p, pt);
        if (landed >= 0.0F) {
            s = s.blend(LANDED, landed < 0.6F ? 1.0F : (1.0F - landed) / 0.4F);
        }
        float kick = NightcrawlerActing.kick(p, pt);
        if (kick >= 0.0F) {
            s = s.blend(KICK, envelope(kick, 0.15F, 0.6F));
        }
        s = s.blend(LANCE, NightcrawlerActing.lance(p, pt));
        int[] how = {0};
        float whip = NightcrawlerActing.whip(p, pt, how);
        if (whip >= 0.0F) {
            boolean side = (how[0] & 1) != 0;
            Shape back = side ? SIDE_BACK : OVER_UP;
            Shape strike = side ? SIDE_SWEEP : OVER_DOWN;
            // (wind-up to 0.22, the strike to 0.42, held a moment, home by the end)
            Shape lash = whip < 0.22F ? back : back.blend(strike, AnimMath.Ease.O.apply(Math.min(1.0F, (whip - 0.22F) / 0.2F)));
            s = s.blend(lash, envelope(whip, 0.12F, 0.62F));
        }
        if (EnhancedClientConfig.reducedMotion()) {
            s = Shape.of(s.root, s.tip, s.side, s.curl, s.sway * 0.3F, s.pace, s.stretch);
        }
        return s;
    }

    /** 0 → 1 over [0, rise], 1 until {@code fall}, then down to 0 at 1, smoothly. */
    static float envelope(float t, float rise, float fall) {
        if (t < rise) {
            return AnimMath.Ease.S.apply(t / rise);
        }
        return t < fall ? 1.0F : AnimMath.Ease.S.apply(1.0F - (t - fall) / (1.0F - fall));
    }

    /**
     * The joints of the tail for a shape at {@code age}: each joint's direction is its pitch along the curve (eased from
     * the root's to the tip's) and its turn round the body, with the sway running down the tail as a wave.
     */
    static void curve(Shape s, float age, Vec3[] points, Vec3[] dirs) {
        curve(s, age, points, dirs, new float[SEGMENTS + 1]);
    }

    /** As {@link #curve(Shape, float, Vec3[], Vec3[])}, with each joint's turn round the body (degrees) in {@code turns}. */
    static void curve(Shape s, float age, Vec3[] points, Vec3[] dirs, float[] turns) {
        Vec3 at = new Vec3(0.0, ROOT_Y, ROOT_Z);
        points[0] = at;
        float len = SEGMENT * s.stretch;
        for (int i = 0; i <= SEGMENTS; i++) {
            float u = (float) i / SEGMENTS;
            float e = u * u * (3.0F - 2.0F * u);
            float wave = Mth.sin(age * s.pace - u * 3.2F);
            float pitch = Mth.lerp(e, s.root, s.tip) + s.sway * 0.35F * u * Mth.sin(age * s.pace * 0.7F - u * 2.6F + 1.3F);
            float turn = s.side + s.curl * e + s.sway * u * wave;
            Vec3 d = direction(pitch, turn);
            dirs[i] = d;
            turns[i] = turn;
            if (i < SEGMENTS) {
                at = at.add(d.scale(len));
                points[i + 1] = at;
            }
        }
    }

    /**
     * A unit direction in body pixels (x to his left, y down, z behind) for a pitch (0 down, 90 behind, 180 up, 270 ahead)
     * turned {@code turn} degrees round the body toward his right.
     */
    static Vec3 direction(float pitch, float turn) {
        float p = pitch * Mth.DEG_TO_RAD;
        float t = turn * Mth.DEG_TO_RAD;
        double down = Mth.cos(p);
        double back = Mth.sin(p);
        // (turned round the vertical: behind goes to his right, which is -x on the model)
        return new Vec3(-back * Mth.sin(t), down, back * Mth.cos(t)).normalize();
    }

    // ---- drawing ----

    /** The tube: a four-sided ring at each joint (carried along the tail so it never twists), then the spade. */
    static void tube(VertexConsumer vc, PoseStack.Pose pose, Vec3[] points, Vec3[] dirs, int light, int overlay) {
        Vec3[] n = new Vec3[SEGMENTS + 1];
        Vec3[] b = new Vec3[SEGMENTS + 1];
        Vec3 ref = new Vec3(1, 0, 0);
        for (int i = 0; i <= SEGMENTS; i++) {
            Vec3 d = dirs[i];
            Vec3 nn = ref.subtract(d.scale(ref.dot(d)));
            if (nn.lengthSqr() < 1.0E-6) {
                nn = new Vec3(0, 0, 1).subtract(d.scale(d.z));
            }
            n[i] = nn.normalize();
            b[i] = d.cross(n[i]).normalize();
            ref = n[i];
        }
        for (int i = 0; i < SEGMENTS; i++) {
            float r0 = radius(i);
            float r1 = radius(i + 1);
            float v0 = (float) i / SEGMENTS * 0.75F;
            float v1 = (float) (i + 1) / SEGMENTS * 0.75F;
            for (int side = 0; side < 4; side++) {
                Vec3 a0 = corner(points[i], n[i], b[i], r0, side);
                Vec3 a1 = corner(points[i], n[i], b[i], r0, side + 1);
                Vec3 c0 = corner(points[i + 1], n[i + 1], b[i + 1], r1, side);
                Vec3 c1 = corner(points[i + 1], n[i + 1], b[i + 1], r1, side + 1);
                Vec3 mid = a0.add(a1).scale(0.5).subtract(points[i]);
                Vector3f normal = mid.lengthSqr() < 1.0E-8 ? new Vector3f(0, 0, 1) : mid.normalize().toVector3f();
                float u0 = side * 0.25F;
                float u1 = u0 + 0.25F;
                quad(vc, pose, a0, a1, c1, c0, u0, u1, v0, v1, normal, light, overlay);
            }
        }
        // The spade: a flat arrowhead at the tip, a little wider than deep, in the plane of the last ring's n.
        Vec3 tip = points[SEGMENTS];
        Vec3 d = dirs[SEGMENTS];
        Vec3 side = n[SEGMENTS];
        Vec3 point = tip.add(d.scale(3.0));
        Vec3 left = tip.add(d.scale(0.5)).add(side.scale(1.7));
        Vec3 right = tip.add(d.scale(0.5)).subtract(side.scale(1.7));
        Vec3 notch = tip.subtract(d.scale(0.35));
        Vector3f flat = b[SEGMENTS].toVector3f();
        quad(vc, pose, notch, left, point, right, 0.0F, 1.0F, 0.75F, 1.0F, flat, light, overlay);
    }

    private static float radius(int i) {
        float u = (float) i / SEGMENTS;
        return Mth.lerp(u, ROOT, TIP);
    }

    private static Vec3 corner(Vec3 p, Vec3 n, Vec3 b, float r, int side) {
        return switch (side & 3) {
            case 0 -> p.add(n.scale(r)).add(b.scale(r));
            case 1 -> p.subtract(n.scale(r)).add(b.scale(r));
            case 2 -> p.subtract(n.scale(r)).subtract(b.scale(r));
            default -> p.add(n.scale(r)).subtract(b.scale(r));
        };
    }

    /** The joint where the grip begins: the tail runs to it, then winds round the weapon's handle. */
    static final int GRIP_JOINT = SEGMENTS - 2;
    /** The grip: how many turns the tail winds round the handle, how long the winding is, how far from the handle. */
    static final float GRIP_TURNS = 2.25F;
    static final float GRIP_LENGTH = 3.2F;
    static final float GRIP_RADIUS = 0.62F;
    private static final int GRIP_STEPS = 18;
    /** Where the grip of a weapon's icon is (blocks from its middle, toward its bottom left), and how big it is drawn. */
    static final float ITEM_GRIP = 0.28F;
    static final float ITEM_SCALE = 0.85F;

    /**
     * (3.24.1) How the tail holds a weapon: the weapon's handle along the way the tail goes at {@link #GRIP_JOINT}
     * ({@code axis}), the coil of the tail's end wound round it ({@code coil}), the grip's middle ({@code center}), and the
     * side of the tail's bend ({@code side}: square to the axis, square to the plane the tail swings in) that the flat of
     * the blade faces, so the edge leads the lash.
     */
    record Grip(Vec3 center, Vec3 axis, Vec3 side, Vec3[] coil, Vec3[] coilDirs) {
    }

    static Grip grip(Vec3[] points, Vec3[] dirs, float[] turns) {
        Vec3 axis = dirs[GRIP_JOINT];
        // square to the plane the tail curves in at its end (the plane of down and the way it goes round the body)
        float t = turns[GRIP_JOINT] * Mth.DEG_TO_RAD;
        Vec3 side = new Vec3(Mth.cos(t), 0.0, Mth.sin(t));
        side = side.subtract(axis.scale(side.dot(axis)));
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 other = axis.cross(side).normalize();
        Vec3 start = points[GRIP_JOINT];
        Vec3 origin = start.subtract(side.scale(GRIP_RADIUS));
        Vec3[] coil = new Vec3[GRIP_STEPS + 1];
        Vec3[] coilDirs = new Vec3[GRIP_STEPS + 1];
        double sweep = GRIP_TURNS * Math.PI * 2.0;
        for (int i = 0; i <= GRIP_STEPS; i++) {
            double u = (double) i / GRIP_STEPS;
            double a = u * sweep;
            coil[i] = origin.add(axis.scale(u * GRIP_LENGTH)).add(side.scale(Math.cos(a) * GRIP_RADIUS))
                    .add(other.scale(Math.sin(a) * GRIP_RADIUS));
            Vec3 d = axis.scale(GRIP_LENGTH).add(side.scale(-Math.sin(a) * GRIP_RADIUS * sweep))
                    .add(other.scale(Math.cos(a) * GRIP_RADIUS * sweep));
            coilDirs[i] = d.normalize();
        }
        return new Grip(origin.add(axis.scale(GRIP_LENGTH * 0.5)), axis, side, coil, coilDirs);
    }

    /**
     * The weapon in the tail's grip (3.24.1: it is held, not stuck on the tip): its handle in the coil, its blade going
     * on the way the tail goes, the flat of the blade facing the side of the tail's bend. The icon is turned with a
     * whole frame ({@link #itemFrame}), not the shortest turn from one way to another, which spun it round its blade
     * as the tail moved.
     */
    static void weapon(PoseStack poseStack, MultiBufferSource buffers, int light, AbstractClientPlayer player, ItemStack weapon,
                       Grip grip) {
        poseStack.pushPose();
        poseStack.translate(grip.center().x, grip.center().y, grip.center().z);
        poseStack.scale(16.0F, 16.0F, 16.0F);
        poseStack.mulPose(new Quaternionf(itemFrame(grip.axis(), grip.side()))); // (26.3: "new Quaternionf" is renamed to rotate)
        poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
        poseStack.translate(ITEM_GRIP, ITEM_GRIP, 0.0F);
        // (an item in a frame is turned half round; turned back here, so the icon lies as itemFrame says)
        poseStack.mulPose(new Quaternionf().rotationY((float) Math.PI));
        Minecraft.getInstance().getItemRenderer().renderStatic(weapon, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, poseStack, buffers, player.level(), player.getId());
        poseStack.popPose();
    }

    /**
     * The turn that lays a weapon's icon along the tail: the icon's diagonal from its hilt (bottom left) to its point (top
     * right) along {@code axis}, its face toward {@code side}. A true turn (no mirroring): the icon's x, y and face go to
     * (axis - edge)/sqrt2, (axis + edge)/sqrt2 and side, where edge = side x axis.
     */
    static Quaternionf itemFrame(Vec3 axis, Vec3 side) {
        Vector3f a = axis.normalize().toVector3f();
        Vector3f m = side.normalize().toVector3f();
        Vector3f edge = new Vector3f(m).cross(a).normalize();
        float k = (float) (1.0 / Math.sqrt(2.0));
        Vector3f x = new Vector3f(a).sub(edge).mul(k);
        Vector3f y = new Vector3f(a).add(edge).mul(k);
        Matrix3f frame = new Matrix3f(x, y, m);
        return frame.getNormalizedRotation(new Quaternionf());
    }

    /** A tube along any path (rings carried along it so it never twists), from radius {@code r0} to {@code r1}. */
    static void path(VertexConsumer vc, PoseStack.Pose pose, Vec3[] points, Vec3[] dirs, float r0, float r1, float v0, float v1,
                     int light, int overlay) {
        int count = points.length;
        if (count < 2) {
            return;
        }
        Vec3[] n = new Vec3[count];
        Vec3[] b = new Vec3[count];
        Vec3 ref = new Vec3(1, 0, 0);
        for (int i = 0; i < count; i++) {
            Vec3 d = dirs[i];
            Vec3 nn = ref.subtract(d.scale(ref.dot(d)));
            if (nn.lengthSqr() < 1.0E-6) {
                nn = new Vec3(0, 0, 1).subtract(d.scale(d.z));
            }
            n[i] = nn.normalize();
            b[i] = d.cross(n[i]).normalize();
            ref = n[i];
        }
        for (int i = 0; i < count - 1; i++) {
            float ra = Mth.lerp((float) i / (count - 1), r0, r1);
            float rb = Mth.lerp((float) (i + 1) / (count - 1), r0, r1);
            float va = Mth.lerp((float) i / (count - 1), v0, v1);
            float vb = Mth.lerp((float) (i + 1) / (count - 1), v0, v1);
            for (int side = 0; side < 4; side++) {
                Vec3 a0 = corner(points[i], n[i], b[i], ra, side);
                Vec3 a1 = corner(points[i], n[i], b[i], ra, side + 1);
                Vec3 c0 = corner(points[i + 1], n[i + 1], b[i + 1], rb, side);
                Vec3 c1 = corner(points[i + 1], n[i + 1], b[i + 1], rb, side + 1);
                Vec3 mid = a0.add(a1).scale(0.5).subtract(points[i]);
                Vector3f normal = mid.lengthSqr() < 1.0E-8 ? new Vector3f(0, 0, 1) : mid.normalize().toVector3f();
                float u0 = side * 0.25F;
                quad(vc, pose, a0, a1, c1, c0, u0, u0 + 0.25F, va, vb, normal, light, overlay);
            }
        }
    }

    /** The spade of the tail's tip, {@code size} of its full size, flat in the plane of {@code side}. */
    static void spade(VertexConsumer vc, PoseStack.Pose pose, Vec3 tip, Vec3 d, Vec3 side, float size, int light, int overlay) {
        Vec3 point = tip.add(d.scale(3.0 * size));
        Vec3 left = tip.add(d.scale(0.5 * size)).add(side.scale(1.7 * size));
        Vec3 right = tip.add(d.scale(0.5 * size)).subtract(side.scale(1.7 * size));
        Vec3 notch = tip.subtract(d.scale(0.35 * size));
        Vector3f flat = d.cross(side).normalize().toVector3f();
        quad(vc, pose, notch, left, point, right, 0.0F, 1.0F, 0.75F, 1.0F, flat, light, overlay);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1,
                             float v0, float v1, Vector3f n, int light, int overlay) {
        vertex(vc, pose, a, u0, v0, n, light, overlay);
        vertex(vc, pose, b, u1, v0, n, light, overlay);
        vertex(vc, pose, c, u1, v1, n, light, overlay);
        vertex(vc, pose, d, u0, v1, n, light, overlay);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, Vector3f n, int light,
                               int overlay) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(overlay)
                .setLight(light).setNormal(pose, n.x(), n.y(), n.z());
    }
}
