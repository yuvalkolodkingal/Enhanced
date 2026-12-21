package com.kolodkingal.enhanced.client.doom;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.doom.DoomWitch;
import com.kolodkingal.enhanced.doom.DoomWitchEntity;
import com.kolodkingal.enhanced.power.LokiForm;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Doom's witches (3.29): three women of Latveria in hooded robes of purple, green and orange, their faces hidden behind
 * black masks with no eyes; on the slim player model, floating, the hands raised as they cast (both hands forward for
 * the orbs, one hand high for the barrage). While one wears a disguise (her trick) she is drawn as that creature, or as
 * that player in their skin.
 */
public class DoomWitchRenderer extends LivingEntityRenderer<DoomWitchEntity, PlayerModel<DoomWitchEntity>> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[DoomWitch.SUITS.length];

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = Enhanced.id("textures/entity/suit/doom_witch_" + DoomWitch.SUITS[i] + ".png");
        }
    }

    /** The bodies drawn for disguised witches (by witch entity id). Never added to the level. */
    private static final Map<Integer, LivingEntity> BODIES = new HashMap<>();
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();

    private final PlayerModel<DoomWitchEntity> slim;
    private final PlayerModel<DoomWitchEntity> wide;

    public DoomWitchRenderer(EntityRendererProvider.Context context) {
        super(context, new WitchModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.4F);
        this.slim = model;
        this.wide = new WitchModel(context.bakeLayer(ModelLayers.PLAYER), false);
    }

    @Override
    public void render(DoomWitchEntity witch, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight) {
        LokiForm form = witch.disguise().isEmpty() ? null : LokiForm.parse(witch.disguise()).orElse(null);
        if (form != null && !form.isPlayer() && !BROKEN.contains(form.type())) {
            LivingEntity body = body(witch, form);
            if (body != null) {
                follow(witch, body);
                try {
                    EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body);
                    float partialTick = partialTicks;
                    renderer.render(body, Mth.lerp(partialTick, witch.yRotO, witch.getYRot()), partialTick, poseStack, buffer, packedLight);
                    return;
                } catch (RuntimeException e) {
                    Enhanced.LOGGER.warn("Couldn't draw a witch of Latveria as {}", EntityType.getKey(body.getType()), e);
                    BROKEN.add(body.getType());
                    BODIES.remove(witch.getId());
                }
            }
        }
        PlayerSkin borrowed = form != null && form.isPlayer() ? skinOf(form) : null;
        model = borrowed != null && borrowed.model() != PlayerSkin.Model.SLIM ? wide : slim;
        model.setAllVisible(true);
        super.render(witch, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(DoomWitchEntity witch) {
        LokiForm form = witch.disguise().isEmpty() ? null : LokiForm.parse(witch.disguise()).orElse(null);
        if (form != null && form.isPlayer()) {
            return skinOf(form).texture();
        }
        return TEXTURES[Math.floorMod(witch.suit(), TEXTURES.length)];
    }

    @Override
    protected void scale(DoomWitchEntity witch, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
        if (witch.disguise().isEmpty()) {
            // floating: a slow bob over the ground
            poseStack.translate(0.0F, -0.06F * Mth.sin((witch.tickCount + partialTick) * 0.1F + witch.getId()), 0.0F);
        }
    }

    @Override
    protected boolean shouldShowName(DoomWitchEntity witch) {
        return witch.hasCustomName() && super.shouldShowName(witch);
    }

    /** A copied player's skin: theirs if they are nearby, else the one they joined with. */
    private static PlayerSkin skinOf(LokiForm form) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && form.player() != null && mc.level.getPlayerByUUID(form.player()) instanceof AbstractClientPlayer other) {
            return other.getSkin();
        }
        PlayerInfo info = mc.getConnection() == null || form.player() == null ? null : mc.getConnection().getPlayerInfo(form.player());
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(form.player() != null ? form.player() : java.util.UUID.randomUUID());
    }

    @Nullable
    private static LivingEntity body(DoomWitchEntity witch, LokiForm form) {
        LivingEntity body = BODIES.get(witch.getId());
        if (body != null && body.getType() == form.type() && body.level() == witch.level()) {
            return body;
        }
        if (BODIES.size() > 64) {
            BODIES.clear();
        }
        Entity created = form.type().create(witch.level());
        if (!(created instanceof LivingEntity living)) {
            BROKEN.add(form.type());
            return null;
        }
        BODIES.put(witch.getId(), living);
        return living;
    }

    /** Puts the disguise where the witch is, turned and moving as she is. */
    private static void follow(DoomWitchEntity witch, LivingEntity body) {
        body.setPos(witch.getX(), witch.getY(), witch.getZ());
        body.xo = witch.xo;
        body.yo = witch.yo;
        body.zo = witch.zo;
        body.xOld = witch.xOld;
        body.yOld = witch.yOld;
        body.zOld = witch.zOld;
        body.setYRot(witch.getYRot());
        body.yRotO = witch.yRotO;
        body.setXRot(witch.getXRot());
        body.xRotO = witch.xRotO;
        body.yBodyRot = witch.yBodyRot;
        body.yBodyRotO = witch.yBodyRotO;
        body.yHeadRot = witch.yHeadRot;
        body.yHeadRotO = witch.yHeadRotO;
        body.setOnGround(true);
        body.tickCount = witch.tickCount;
        body.hurtTime = witch.hurtTime;
        body.hurtDuration = witch.hurtDuration;
        body.walkAnimation.update(witch.walkAnimation.speed(), 1.0F);
    }

    /** The witch on the player model: arms raised as she casts, the legs hanging loose as she floats. */
    static final class WitchModel extends PlayerModel<DoomWitchEntity> {
        WitchModel(ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void setupAnim(DoomWitchEntity witch, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                              float headPitch) {
            super.setupAnim(witch, limbSwing * 0.3F, limbSwingAmount * 0.3F, ageInTicks, netHeadYaw, headPitch);
            if (!witch.disguise().isEmpty()) {
                return;
            }
            float t = ageInTicks * 0.08F + witch.getId();
            // floating: legs together, swaying a little; arms a little out
            rightLeg.xRot = 0.12F + Mth.sin(t) * 0.06F;
            leftLeg.xRot = 0.06F - Mth.sin(t) * 0.06F;
            rightLeg.zRot = 0.03F;
            leftLeg.zRot = -0.03F;
            rightArm.zRot += 0.18F + Mth.sin(t * 1.3F) * 0.05F;
            leftArm.zRot -= 0.18F + Mth.sin(t * 1.3F) * 0.05F;
            float pitch = headPitch * Mth.DEG_TO_RAD;
            switch (witch.casting()) {
                case 1 -> {
                    // the orbs: both hands thrust forward at the target
                    rightArm.xRot = -Mth.HALF_PI + pitch - 0.1F;
                    leftArm.xRot = -Mth.HALF_PI + pitch - 0.1F;
                    rightArm.yRot = -0.25F;
                    leftArm.yRot = 0.25F;
                    rightArm.zRot = 0.0F;
                    leftArm.zRot = 0.0F;
                }
                case 2 -> {
                    // the barrage: the right hand high over her head, the left forward
                    rightArm.xRot = -2.7F;
                    rightArm.zRot = 0.25F;
                    leftArm.xRot = -Mth.HALF_PI + pitch;
                    leftArm.yRot = 0.2F;
                }
                default -> {
                }
            }
            hat.copyFrom(head);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }
    }
}
