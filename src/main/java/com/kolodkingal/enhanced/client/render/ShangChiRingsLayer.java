package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.shangchi.RingPool;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;

/**
 * The Ten Rings on Shang-Chi's forearms (3.36): five gold bands on each arm, as many as are there now ({@link RingPool}): a
 * ring he sends away vanishes from the arm, and is on it again when it comes back. A blow of the fist slides them toward the
 * hand and makes them shine. Over any skin; in first person too ({@link #renderFirstPerson}, called where the hand is drawn).
 */
public class ShangChiRingsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** The bands, in the pixels of the arm (y runs down it, the hand's end at 10): the middle of the lowest, the way to the next. */
    private static final float LOWEST = 8.1F;
    private static final float SPACING = 1.25F;
    private static final float HEIGHT = 0.86F;
    /** How far they stand out of the arm (over the sleeve), and more over a chestplate. */
    private static final float OUT = 0.62F;
    private static final float OVER_ARMOUR = 0.75F;

    public ShangChiRingsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    static boolean wears(AbstractClientPlayer player, PowerData data) {
        return ShangChiAbilities.wears(data) && !player.isInvisible() && !data.is(Live.HIDDEN);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!wears(player, Powers.get(player))) {
            return;
        }
        float out = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? OUT : OUT + OVER_ARMOUR;
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(ShangChiFx.METAL));
        for (HumanoidArm side : HumanoidArm.values()) {
            boolean right = side == HumanoidArm.RIGHT;
            onArm(poseStack, vc, packedLight, right ? getParentModel().rightArm : getParentModel().leftArm, player, side, partialTicks, out);
        }
    }

    /** The rings on the hand of the local player in first person: called at the end of the renderer of the hand. */
    public static void renderFirstPerson(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player, ModelPart arm,
                                         PlayerRenderer renderer) {
        Minecraft mc = Minecraft.getInstance();
        if (player != mc.player || !wears(player, Powers.get(player))) {
            return;
        }
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        HumanoidArm side = arm == model.rightArm ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
        onArm(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(ShangChiFx.METAL)), packedLight, arm, player, side,
                mc.getTimer().getGameTimeDeltaPartialTick(false), OUT);
    }

    private static void onArm(PoseStack poseStack, VertexConsumer vc, int light, ModelPart arm, AbstractClientPlayer player, HumanoidArm side,
                              float pt, float out) {
        float shown = ShangChiActing.shown(player, side == player.getMainArm(), pt);
        if (shown <= 0.01F) {
            return;
        }
        float glow = side == player.getMainArm() ? ShangChiActing.glow(player, pt) : 0.0F;
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        float half = slim ? 1.5F : 2.0F;
        float centre = (side == HumanoidArm.RIGHT ? -1.0F : 1.0F) * (slim ? 0.5F : 1.0F);
        poseStack.pushPose();
        arm.translateAndRotate(poseStack);
        poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        int lit = glow > 0.05F ? LightTexture.FULL_BRIGHT : light;
        for (int i = 0; i < RingPool.PER_ARM; i++) {
            float there = Mth.clamp(shown - i, 0.0F, 1.0F);
            if (there <= 0.0F) {
                break;
            }
            // (one that comes back slips on over the hand, wide, and closes on the arm)
            float slip = 1.0F - there;
            float y = LOWEST - i * SPACING + slip * 3.0F + glow * 1.1F;
            band(poseStack.last(), vc, lit, centre, y, half + out + slip * 1.6F, 2.0F + out + slip * 1.6F);
        }
        poseStack.popPose();
    }

    /** One band round the arm: a box as wide as the arm and a little more, a rim standing out round its middle. */
    private static void band(PoseStack.Pose pose, VertexConsumer vc, int light, float x, float y, float halfX, float halfZ) {
        box(pose, vc, light, x, y, halfX - 0.16F, halfZ - 0.16F, HEIGHT * 0.5F, 0.5F, 1.0F);
        box(pose, vc, light, x, y, halfX, halfZ, HEIGHT * 0.28F, 0.0F, 0.5F);
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, int light, float x, float y, float hx, float hz, float hy, float v0, float v1) {
        Matrix4f m = pose.pose();
        float x0 = x - hx;
        float x1 = x + hx;
        float y0 = y - hy;
        float y1 = y + hy;
        quad(m, pose, vc, light, 0, 0, -1, v0, v1, x1, y0, -hz, x0, y0, -hz, x0, y1, -hz, x1, y1, -hz);
        quad(m, pose, vc, light, 0, 0, 1, v0, v1, x0, y0, hz, x1, y0, hz, x1, y1, hz, x0, y1, hz);
        quad(m, pose, vc, light, -1, 0, 0, v0, v1, x0, y0, -hz, x0, y0, hz, x0, y1, hz, x0, y1, -hz);
        quad(m, pose, vc, light, 1, 0, 0, v0, v1, x1, y0, hz, x1, y0, -hz, x1, y1, -hz, x1, y1, hz);
        quad(m, pose, vc, light, 0, -1, 0, v0, v1, x0, y0, -hz, x1, y0, -hz, x1, y0, hz, x0, y0, hz);
        quad(m, pose, vc, light, 0, 1, 0, v0, v1, x0, y1, hz, x1, y1, hz, x1, y1, -hz, x0, y1, -hz);
    }

    private static void quad(Matrix4f m, PoseStack.Pose pose, VertexConsumer vc, int light, float nx, float ny, float nz, float v0, float v1,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
        vertex(m, pose, vc, ax, ay, az, 0.0F, v0, light, nx, ny, nz);
        vertex(m, pose, vc, bx, by, bz, 1.0F, v0, light, nx, ny, nz);
        vertex(m, pose, vc, cx, cy, cz, 1.0F, v1, light, nx, ny, nz);
        vertex(m, pose, vc, dx, dy, dz, 0.0F, v1, light, nx, ny, nz);
    }

    private static void vertex(Matrix4f m, PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v, int light,
                               float nx, float ny, float nz) {
        vc.addVertex(m, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
