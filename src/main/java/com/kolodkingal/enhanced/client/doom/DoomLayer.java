package com.kolodkingal.enhanced.client.doom;

import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.client.hulk.HulkPlayerRenderer;
import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.Side;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.platform.event.client.RenderArmEvent;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.strange.AstralProjection;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * What Doctor Doom wears on his body beyond the suit (3.29): his long green cape ({@link DoomCape}, in his Doomsday look)
 * and, while the Magic Blade is drawn (Sneak+G), the blade itself: a long, tapering sword of green magic grown from his
 * right fist, longer than the Mark 85's nano blade (40 pixels of the arm against its 32), white-hot at the core, green
 * through, with a black spine of dark magic down its middle, green lightning crackling along its edges and two rings of
 * turning runes round his forearm. It grows out over {@link #GROW_TICKS} ticks and folds back faster; in first person it
 * is drawn on his arm too ({@link Hooks}).
 */
public class DoomLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** The blade, in the pixels of the arm (y runs down the arm to the fist at about 10). */
    static final float BASE = 9.0F;
    static final float LENGTH = 40.0F;
    static final float WIDTH = 1.7F;
    static final int GROW_TICKS = 6;
    static final int FOLD_TICKS = 3;
    private static final int SEGMENTS = 14;

    /** Each player's blade: how far out at the last tick and at this one (0 in, 1 out). */
    private static final Int2ObjectMap<float[]> OUT = new Int2ObjectOpenHashMap<>();

    public DoomLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    // ---- how far out ----

    /** Every client tick (from {@link DoomFx#tick}): each Doom's blade grows toward its switch. */
    static void tick(ClientLevel level) {
        Int2ObjectMap<float[]> seen = new Int2ObjectOpenHashMap<>();
        for (Player p : level.players()) {
            PowerData data = Powers.get(p);
            boolean on = data.has(com.kolodkingal.enhanced.custom.HeroAbility.DOOM_BLADE) && data.is(Live.DOOM_BLADE);
            float[] f = OUT.get(p.getId());
            if (f == null) {
                if (!on) {
                    continue;
                }
                f = new float[2];
            }
            f[0] = f[1];
            f[1] = on ? Math.min(1.0F, f[1] + 1.0F / GROW_TICKS) : Math.max(0.0F, f[1] - 1.0F / FOLD_TICKS);
            if (f[0] > 0.0F || f[1] > 0.0F) {
                seen.put(p.getId(), f);
            }
        }
        OUT.clear();
        OUT.putAll(seen);
    }

    static void clear() {
        OUT.clear();
    }

    /** How far out the player's blade is this frame (0 in, 1 out, eased). */
    public static float out(Player player, float partialTick) {
        float[] f = OUT.get(player.getId());
        if (f == null) {
            return 0.0F;
        }
        float k = Mth.lerp(partialTick, f[0], f[1]);
        return k * k * (3.0F - 2.0F * k);
    }

    // ---- third person ----

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
            float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw,
            float headPitch) {
        if (player.isInvisible() || AstralProjection.isAstral(player)) {
            return;
        }
        PowerData data = Powers.get(player);
        // (3.34.5: a custom hero with the Magic Blade has the blade, not the cape)
        if (!data.has(com.kolodkingal.enhanced.custom.HeroAbility.DOOM_BLADE)) {
            return;
        }
        if (data.power() == Power.DOCTOR_DOOM && !data.ownSkin() && "doomsday".equals(Variants.drawn(data).id())
                && !player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            boolean flying = data.flying() || player.getAbilities().flying || player.isFallFlying();
            DoomCape.draw(poseStack, buffer, packedLight, LivingEntityRenderer.getOverlayCoords(player, 0.0F),
                    getParentModel().body, DoomCape.sway(player, partialTicks, ageInTicks + player.getId() * 3.7F, flying));
        }
        float out = out(player, partialTicks);
        if (out > 0.01F && player.getItemBySlot(player.getMainArm() == HumanoidArm.RIGHT ? EquipmentSlot.MAINHAND
                : EquipmentSlot.OFFHAND).isEmpty()) {
            boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
            onArm(poseStack, buffer, getParentModel().rightArm, slim, out, ageInTicks, player.getId());
        }
    }

    /** The blade on the right arm as it is posed now. */
    static void onArm(PoseStack poseStack, MultiBufferSource buffers, ModelPart arm, boolean slim, float out, float time, int seed) {
        poseStack.pushPose();
        arm.translateAndRotate(poseStack);
        poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        // the middle of the fist: an arm is 4 (or 3) wide, its left edge at -3 (or -2) for the right arm
        poseStack.translate(slim ? -0.5F : -1.0F, 0.0F, 0.0F);
        Matrix4f pose = poseStack.last().pose();
        boolean calm = EnhancedClientConfig.reducedMotion();
        // a solid green body under the light (blended, not added), so the blade reads in full daylight and over snow too
        blade(pose, buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL), LENGTH * out, 1.15F,
                DoomDraw.argb(DoomFx.GREEN, 0.55F * out), DoomDraw.argb(DoomFx.DEEP, 0.35F * out));
        light(pose, buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM), out, time, seed, slim, calm);
        dark(pose, buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL), out, time, slim);
        poseStack.popPose();
    }

    /** How wide the blade is {@code t} of the way to its tip (a long sword: full, then a sharp point over the last part). */
    private static float halfWidth(float t) {
        float body = 1.0F - t * 0.18F;
        float point = t > 0.78F ? 1.0F - (t - 0.78F) / 0.22F : 1.0F;
        float guard = t < 0.06F ? 0.75F + t / 0.06F * 0.25F : 1.0F;
        return WIDTH * 0.5F * body * Math.max(0.0F, point) * guard;
    }

    /** The bright passes (additive): glow, body, core, the crackling edges, the rune rings, the fist's halo. */
    private static void light(Matrix4f pose, VertexConsumer vc, float out, float time, int seed, boolean slim, boolean calm) {
        float length = LENGTH * out;
        float pulse = calm ? 1.0F : 0.88F + 0.12F * Mth.sin(time * 0.9F + seed);
        // three nested blades, each in two crossed planes (seen from every side)
        blade(pose, vc, length, 3.2F, DoomDraw.argb(DoomFx.GREEN, 0.20F * out * pulse), DoomDraw.argb(DoomFx.DEEP, 0.0F));
        blade(pose, vc, length, 1.35F, DoomDraw.argb(DoomFx.GREEN, 0.85F * out), DoomDraw.argb(DoomFx.GREEN, 0.35F * out));
        blade(pose, vc, length, 0.45F, DoomDraw.argb(DoomFx.CORE, 1.0F * out), DoomDraw.argb(DoomFx.CORE, 0.8F * out));
        // green lightning running along both edges (re-cut a few times a second)
        int cut = calm ? 0 : (int) (time * 0.35F);
        java.util.Random r = new java.util.Random(seed * 31L + cut);
        for (int edge = -1; edge <= 1; edge += 2) {
            for (int plane = 0; plane < 2; plane++) {
                Vec3 prev = null;
                for (int i = 0; i <= SEGMENTS; i++) {
                    float t = i / (float) SEGMENTS;
                    float w = halfWidth(t) * 1.25F + (i == 0 || i == SEGMENTS ? 0.0F : (r.nextFloat() - 0.3F) * 0.9F);
                    float y = BASE + t * length;
                    Vec3 p = plane == 0 ? new Vec3(edge * w, y, (r.nextFloat() - 0.5F) * 0.6F)
                            : new Vec3((r.nextFloat() - 0.5F) * 0.6F, y, edge * w);
                    if (prev != null) {
                        Vec3 n = plane == 0 ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
                        DoomDraw.stroke(pose, vc, prev, p, n, 0.28F, DoomDraw.argb(DoomFx.CORE, 0.75F * out));
                        DoomDraw.stroke(pose, vc, prev, p, n, 0.8F, DoomDraw.argb(DoomFx.GREEN, 0.35F * out));
                    }
                    prev = p;
                }
            }
        }
        // two rings of runes turning opposite ways round the forearm, and the halo round the fist
        float radius = (slim ? 2.6F : 3.1F);
        ring(pose, vc, 4.0F, radius, time * 4.0F, out, 0);
        ring(pose, vc, 7.0F, radius + 0.35F, -time * 5.5F, out, 5);
        Vec3 fist = new Vec3(0, BASE, 0);
        DoomDraw.disc(pose, vc, fist, new Vec3(1, 0, 0), new Vec3(0, 0, 1), 4.2F * out,
                DoomDraw.argb(DoomFx.CORE, 0.55F * out), DoomDraw.argb(DoomFx.GREEN, 0.0F), 16);
        DoomDraw.disc(pose, vc, fist, new Vec3(1, 0, 0), new Vec3(0, 1, 0), 3.4F * out,
                DoomDraw.argb(DoomFx.GREEN, 0.4F * out), DoomDraw.argb(DoomFx.GREEN, 0.0F), 16);
        DoomDraw.disc(pose, vc, fist, new Vec3(0, 0, 1), new Vec3(0, 1, 0), 3.4F * out,
                DoomDraw.argb(DoomFx.GREEN, 0.4F * out), DoomDraw.argb(DoomFx.GREEN, 0.0F), 16);
    }

    /** One blade, {@code scale} times as wide as the body, in two crossed planes; colours at the middle and the edges. */
    private static void blade(Matrix4f pose, VertexConsumer vc, float length, float scale, int middle, int edge) {
        for (int plane = 0; plane < 2; plane++) {
            for (int i = 0; i < SEGMENTS; i++) {
                float t0 = i / (float) SEGMENTS;
                float t1 = (i + 1) / (float) SEGMENTS;
                float y0 = BASE + t0 * length;
                float y1 = BASE + t1 * length;
                float w0 = halfWidth(t0) * scale;
                float w1 = halfWidth(t1) * scale;
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 a = new Vec3(0, y0, 0);
                    Vec3 b = new Vec3(0, y1, 0);
                    Vec3 c = plane == 0 ? new Vec3(side * w1, y1, 0) : new Vec3(0, y1, side * w1);
                    Vec3 d = plane == 0 ? new Vec3(side * w0, y0, 0) : new Vec3(0, y0, side * w0);
                    DoomDraw.quad(pose, vc, a, b, c, d, middle, middle, edge, edge);
                }
            }
        }
    }

    /** A ring of six runes round the forearm at {@code y}, turned by {@code angle} degrees. */
    private static void ring(Matrix4f pose, VertexConsumer vc, float y, float radius, float angle, float out, int glyph) {
        Vec3 c = new Vec3(0, y, 0);
        DoomDraw.annulus(pose, vc, c, new Vec3(1, 0, 0), new Vec3(0, 0, 1), radius - 0.15F, radius + 0.15F,
                DoomDraw.argb(DoomFx.CORE, 0.7F * out), DoomDraw.argb(DoomFx.GREEN, 0.5F * out), 24);
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(angle + i * 60.0);
            Vec3 at = new Vec3(Math.cos(a) * radius, y, Math.sin(a) * radius);
            Vec3 u = new Vec3(-Math.sin(a), 0, Math.cos(a));
            DoomDraw.rune(pose, vc, glyph + i, at.add(at.subtract(c).normalize().scale(0.05)), u, new Vec3(0, -1, 0), 1.3F, 0.22F,
                    DoomDraw.argb(DoomFx.GREEN, 0.95F * out));
        }
    }

    /** The dark pass: a black spine of dark magic down the blade's middle, and black smoke where it leaves the fist. */
    private static void dark(Matrix4f pose, VertexConsumer vc, float out, float time, boolean slim) {
        float length = LENGTH * out;
        int black = DoomDraw.argb(DoomFx.BLACK, 0.85F * out);
        int clear = DoomDraw.argb(DoomFx.BLACK, 0.0F);
        for (int plane = 0; plane < 2; plane++) {
            for (int i = 1; i < SEGMENTS - 2; i++) {
                float t0 = i / (float) SEGMENTS;
                float t1 = (i + 1) / (float) SEGMENTS;
                float w0 = halfWidth(t0) * 0.22F;
                float w1 = halfWidth(t1) * 0.22F;
                float y0 = BASE + t0 * length;
                float y1 = BASE + t1 * length;
                // in front of and behind the core plane a hair, so it is not hidden inside the white
                float off = 0.25F;
                Vec3 a = plane == 0 ? new Vec3(-w0, y0, off) : new Vec3(off, y0, -w0);
                Vec3 b = plane == 0 ? new Vec3(w0, y0, off) : new Vec3(off, y0, w0);
                Vec3 c = plane == 0 ? new Vec3(w1, y1, off) : new Vec3(off, y1, w1);
                Vec3 d = plane == 0 ? new Vec3(-w1, y1, off) : new Vec3(off, y1, -w1);
                DoomDraw.quad(pose, vc, a, b, c, d, black, black, black, black);
                Vec3 a2 = plane == 0 ? new Vec3(-w0, y0, -off) : new Vec3(-off, y0, -w0);
                Vec3 b2 = plane == 0 ? new Vec3(w0, y0, -off) : new Vec3(-off, y0, w0);
                Vec3 c2 = plane == 0 ? new Vec3(w1, y1, -off) : new Vec3(-off, y1, w1);
                Vec3 d2 = plane == 0 ? new Vec3(-w1, y1, -off) : new Vec3(-off, y1, -w1);
                DoomDraw.quad(pose, vc, a2, b2, c2, d2, black, black, black, black);
            }
        }
        float radius = slim ? 2.4F : 2.9F;
        for (int i = 0; i < 3; i++) {
            float y = 8.5F + i * 0.8F + Mth.sin(time * 0.3F + i) * 0.3F;
            DoomDraw.annulus(pose, vc, new Vec3(0, y, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), radius * 0.6F, radius + 0.8F + i * 0.4F,
                    DoomDraw.argb(DoomFx.BLACK, 0.35F * out), clear, 16);
        }
    }

    /** The blade in first person, on the arm the hand draws (after the Hulk's and the claws' hooks). */
    static void onRenderArm(RenderArmEvent event) {
        if (event.isCanceled() || event.getArm() != HumanoidArm.RIGHT) {
            return;
        }
        AbstractClientPlayer player = event.getPlayer();
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float out = out(player, partial);
        if (out <= 0.01F || player.isInvisible() || HulkPlayerRenderer.drawsAsHulk(player)) {
            return;
        }
        EntityRenderer<? super AbstractClientPlayer> any = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        if (!(any instanceof PlayerRenderer renderer)) {
            return;
        }
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ModelPart arm = model.rightArm;
        ModelPart sleeve = model.rightSleeve;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        // (As PlayerRenderer.renderHand draws it.)
        model.attackTime = 0.0F;
        model.crouching = false;
        model.swimAmount = 0.0F;
        model.setupAnim(player, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        sleeve.visible = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        arm.xRot = 0.0F;
        ResourceLocation skin = player.getSkin().texture();
        arm.render(poseStack, buffers.getBuffer(RenderType.entitySolid(skin)), light, OverlayTexture.NO_OVERLAY);
        sleeve.xRot = 0.0F;
        sleeve.render(poseStack, buffers.getBuffer(RenderType.entityTranslucent(skin)), light, OverlayTexture.NO_OVERLAY);
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        onArm(poseStack, buffers, arm, slim, out, player.tickCount + partial, player.getId());
        event.setCanceled(true);
    }

    /** The first-person hook, after the Hulk's and the claws'. */
    @Subscriber(side = Side.CLIENT)
    public static final class Hooks {
        @Subscribe(priority = Priority.LOW)
        public static void onRenderArm(RenderArmEvent event) {
            DoomLayer.onRenderArm(event);
        }

        private Hooks() {
        }
    }
}
