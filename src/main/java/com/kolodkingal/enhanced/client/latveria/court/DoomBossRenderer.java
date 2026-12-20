package com.kolodkingal.enhanced.client.latveria.court;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.latveria.court.DoomBossEntity;
import com.kolodkingal.enhanced.latveria.court.DoomBossEntity.Act;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws Doctor Doom on his throne (3.29): the player model in the user's Doom skin (the film's look, used as it is: the
 * silver mask, the grey armour, the dark green hood and tunic), his long green cape ({@link Mantle}: down the throne's back
 * while he sits, hanging straight in the air, streaming out behind him as he glides and torn at by his storm), and the green
 * magic in his hands ({@link Glow}: a faint glow on the throne, blazing while he casts and in his storm, gone when he
 * falls). Seated he is lowered onto the seat; beaten he sinks to one knee.
 *
 * <p>FOR THE LEAD: {@link #capeLayer} is the one place the cape is made: switch it to the hero lane's reusable Doom cape
 * layer when the lanes are merged (and drop {@link Mantle} and its texture if that layer draws the same cape).
 */
public class DoomBossRenderer extends LivingEntityRenderer<DoomBossEntity, PlayerModel<DoomBossEntity>> {
    /** The user's Doom skin, as it is; the talk screen draws his face from the same file (the role's skin). */
    public static final ResourceLocation SKIN = Enhanced.id("textures/entity/asgardian/doctor_doom.png");
    public static final ResourceLocation GLOW = Enhanced.id("textures/entity/court/doctor_doom_boss_glow.png");
    public static final ResourceLocation MANTLE = Enhanced.id("textures/entity/court/doctor_doom_boss_cape.png");
    /** How far the seated body is lowered so that he sits on the seat block's top (blocks). */
    public static final float SEAT_LOWER = 0.56F;

    public DoomBossRenderer(EntityRendererProvider.Context context) {
        super(context, new DoomBossModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.6F);
        addLayer(capeLayer());
        addLayer(new Glow(this));
    }

    /** His cape. LEAD: the hook for the hero lane's shared Doom cape layer (return it here in place of {@link Mantle}). */
    private RenderLayer<DoomBossEntity, PlayerModel<DoomBossEntity>> capeLayer() {
        return new Mantle(this);
    }

    @Override
    public ResourceLocation getTextureLocation(DoomBossEntity doom) {
        return SKIN;
    }

    @Override
    public void render(DoomBossEntity doom, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        model.setAllVisible(true);
        super.render(doom, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    protected void setupRotations(DoomBossEntity doom, PoseStack poseStack, float bob, float yBodyRot, float partialTick, float scale) {
        super.setupRotations(doom, poseStack, bob, yBodyRot, partialTick, scale);
        Act act = doom.act();
        float time = doom.actTime(partialTick);
        if (act == Act.SEATED) {
            poseStack.translate(0.0F, -SEAT_LOWER, 0.0F);
        } else if (act == Act.RISING) {
            poseStack.translate(0.0F, -SEAT_LOWER * (1.0F - Mth.clamp(time / 14.0F, 0.0F, 1.0F)), 0.0F);
        } else if (act == Act.FALLEN) {
            // onto one knee: the body comes down by about the length of a shin
            poseStack.translate(0.0F, -0.42F * Mth.clamp(time / 14.0F, 0.0F, 1.0F), 0.0F);
        } else {
            // in the air he leans a little into his glide
            poseStack.mulPose(Axis.XP.rotationDegrees(act == Act.ASCEND ? -6.0F : 5.0F));
        }
    }

    /** A little taller than a player: a doom. */
    @Override
    protected void scale(DoomBossEntity doom, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.06F, 1.06F, 1.06F);
    }

    @Override
    protected boolean shouldShowName(DoomBossEntity doom) {
        return false;
    }

    @Override
    protected float getFlipDegrees(DoomBossEntity doom) {
        return 0.0F;
    }

    /** His long green cape, from the shoulders to the floor (the poster: it pools on the stairs behind him). */
    private static final class Mantle extends RenderLayer<DoomBossEntity, PlayerModel<DoomBossEntity>> {
        Mantle(RenderLayerParent<DoomBossEntity, PlayerModel<DoomBossEntity>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight, DoomBossEntity doom, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (doom.isInvisible()) {
                return;
            }
            PlayerModel<DoomBossEntity> model = getParentModel();
            Act act = doom.act();
            float time = doom.actTime(partialTick);
            double speed = doom.getDeltaMovement().horizontalDistance();
            float wind = Mth.sin(ageInTicks * 0.09F) * 2.5F + Mth.sin(ageInTicks * 0.23F) * 1.2F;
            float lift = switch (act) {
                case SEATED -> 3.0F; // down the back of the throne
                case RISING -> 3.0F + 30.0F * Mth.clamp(time / 20.0F, 0.0F, 1.0F);
                case ASCEND -> 55.0F + wind * 4.0F; // torn at by the storm
                case FALLEN -> 8.0F;
                default -> 14.0F + (float) Math.min(1.0, speed * 2.5) * 48.0F + wind;
            };
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.0F, 0.125F);
            poseStack.mulPose(Axis.XP.rotationDegrees(lift));
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(ageInTicks * 0.05F) * 1.5F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            // (the game's cloak is 16 pixels long: his cape is the same cloak made a good deal longer and a little wider)
            poseStack.scale(1.3F, act == Act.SEATED ? 1.45F : 1.6F, 1.0F);
            VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(MANTLE));
            model.renderCloak(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    /**
     * The green magic in his hands (the film: green lightning crackling round a raised hand): a faint glow while he sits,
     * blazing while a casting gathers and through his storm, flickering out as he falls.
     */
    private static final class Glow extends RenderLayer<DoomBossEntity, PlayerModel<DoomBossEntity>> {
        Glow(RenderLayerParent<DoomBossEntity, PlayerModel<DoomBossEntity>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight, DoomBossEntity doom, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (doom.isInvisible()) {
                return;
            }
            Act act = doom.act();
            float time = doom.actTime(partialTick);
            float flicker = 0.85F + 0.15F * Mth.sin(ageInTicks * 1.7F) * Mth.sin(ageInTicks * 0.63F);
            float power = switch (act) {
                case SEATED -> 0.3F + 0.08F * Mth.sin(ageInTicks * 0.08F);
                case HOVER -> doom.phase() >= 2 ? 0.75F : 0.45F;
                case RISING, ASCEND -> 1.0F;
                case FALLEN -> time < 30.0F && Mth.sin(time * 2.3F) > 0.0F ? 0.5F * (1.0F - time / 30.0F) : 0.0F; // (sputtering out)
                default -> 0.55F + 0.45F * Mth.clamp(time / Math.max(1.0F, act.windup), 0.0F, 1.0F);
            } * flicker;
            if (power <= 0.01F) {
                return;
            }
            int level = Mth.clamp((int) (power * 255.0F), 0, 255);
            int color = 0xFF000000 | level << 16 | level << 8 | level;
            getParentModel().renderToBuffer(poseStack, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, color);
        }
    }
}
