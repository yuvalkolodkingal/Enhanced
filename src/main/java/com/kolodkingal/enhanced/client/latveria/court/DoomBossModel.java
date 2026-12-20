package com.kolodkingal.enhanced.client.latveria.court;

import com.kolodkingal.enhanced.latveria.court.DoomBossEntity;
import com.kolodkingal.enhanced.latveria.court.DoomBossEntity.Act;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * The body of Doctor Doom on his throne (3.29): the player model, posed from what he does ({@link Act}) and how long he has
 * done it. On the throne he sits upright and regal, his forearms on its arms, his chin raised, breathing slowly; rising,
 * his arms open as he lifts; in the air his legs trail and his cape hangs; each casting has its own wind-up (a hand
 * thrust out for the orbs, both arms raised for the barrage, a hand pressed down for the runes, a hand lifting for the
 * throw, the arm drawn back for the blade, both arms spread for the dome); ascending he hangs with his arms wide and his
 * head back; beaten, he comes down on one knee, and when his mask cracks from his face he hides it behind his hand.
 */
public class DoomBossModel extends PlayerModel<DoomBossEntity> {
    private float partialTick;

    public DoomBossModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void prepareMobModel(DoomBossEntity doom, float limbSwing, float limbSwingAmount, float partialTick) {
        super.prepareMobModel(doom, limbSwing, limbSwingAmount, partialTick);
        this.partialTick = partialTick;
    }

    @Override
    public void setupAnim(DoomBossEntity doom, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        Act act = doom.act();
        riding = act == Act.SEATED;
        crouching = false;
        // (he glides: his legs never walk)
        super.setupAnim(doom, 0.0F, 0.0F, ageInTicks, netHeadYaw, headPitch);
        pose(doom, act, doom.actTime(partialTick), ageInTicks);
        hat.copyFrom(head);
        jacket.copyFrom(body);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
        rightPants.copyFrom(rightLeg);
        leftPants.copyFrom(leftLeg);
    }

    /** 0 to 1 over {@code ticks}, eased at both ends. */
    private static float ease(float time, float ticks) {
        float k = Mth.clamp(time / ticks, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    private void arms(float rx, float ry, float rz, float lx, float ly, float lz) {
        rightArm.xRot = rx;
        rightArm.yRot = ry;
        rightArm.zRot = rz;
        leftArm.xRot = lx;
        leftArm.yRot = ly;
        leftArm.zRot = lz;
    }

    /** The legs of one who hangs in the air: together, trailing a little behind, swaying. */
    private void hang(float ageInTicks, float trail) {
        float sway = Mth.sin(ageInTicks * 0.08F) * 0.04F;
        rightLeg.xRot = trail + sway;
        leftLeg.xRot = trail * 0.7F - sway;
        rightLeg.yRot = 0.0F;
        leftLeg.yRot = 0.0F;
        rightLeg.zRot = 0.03F;
        leftLeg.zRot = -0.03F;
    }

    private void pose(DoomBossEntity doom, Act act, float time, float ageInTicks) {
        float breath = Mth.sin(ageInTicks * 0.05F) * 0.025F;
        switch (act) {
            case SEATED -> {
                // upright on the throne: forearms on its arms, knees apart, the chin a little raised
                arms(-0.62F + breath, 0.0F, 0.22F, -0.62F + breath, 0.0F, -0.22F);
                rightLeg.xRot = -1.45F;
                leftLeg.xRot = -1.45F;
                rightLeg.yRot = 0.22F;
                leftLeg.yRot = -0.22F;
                rightLeg.zRot = 0.0F;
                leftLeg.zRot = 0.0F;
                head.xRot -= 0.06F;
            }
            case RISING -> {
                float k = ease(time, DoomBossEntity.RISE_TICKS);
                // the seat's legs straighten as he lifts; the arms open out and down, palms forward
                rightLeg.xRot = Mth.lerp(k, -1.45F, 0.18F);
                leftLeg.xRot = Mth.lerp(k, -1.45F, 0.10F);
                rightLeg.yRot = Mth.lerp(k, 0.22F, 0.0F);
                leftLeg.yRot = Mth.lerp(k, -0.22F, 0.0F);
                arms(Mth.lerp(k, -0.62F, -0.25F), 0.0F, Mth.lerp(k, 0.22F, 0.95F), Mth.lerp(k, -0.62F, -0.25F), 0.0F, Mth.lerp(k, -0.22F, -0.95F));
                head.xRot = Mth.lerp(k, head.xRot, -0.2F);
            }
            case HOVER -> {
                hang(ageInTicks, 0.2F);
                arms(-0.12F + breath, 0.0F, 0.32F + breath, -0.12F - breath, 0.0F, -0.32F - breath);
                body.xRot = 0.05F;
            }
            case ORBS -> {
                // the right hand thrust at his foe, fingers of the left curled at his side
                float k = ease(time, 8.0F);
                hang(ageInTicks, 0.22F);
                arms(Mth.lerp(k, -0.2F, -1.5F) + head.xRot * 0.6F, head.yRot * 0.8F - 0.12F * k, 0.0F, -0.25F, 0.0F, -0.45F);
                rightArm.xRot += Mth.sin(time * 1.4F) * 0.05F * k; // (the hand shakes with what gathers in it)
            }
            case BARRAGE -> {
                // both arms raised over his head, drawing it in; thrown forward as it goes
                float k = ease(time, 14.0F);
                float out = ease(time - (Act.BARRAGE.windup - 5), 5.0F);
                hang(ageInTicks, 0.3F);
                float up = Mth.lerp(out, -2.75F, -1.45F);
                arms(Mth.lerp(k, -0.2F, up), 0.0F, Mth.lerp(k, 0.3F, 0.35F - out * 0.3F), Mth.lerp(k, -0.2F, up), 0.0F, Mth.lerp(k, -0.3F, -0.35F + out * 0.3F));
                head.xRot = Mth.lerp(k, head.xRot, head.xRot - 0.25F + out * 0.3F);
                body.xRot = -0.08F * k + 0.16F * out;
            }
            case RUNES -> {
                // the left hand pressed down at the floor where the circle closes, turning
                float k = ease(time, 10.0F);
                hang(ageInTicks, 0.18F);
                arms(-0.2F, 0.0F, 0.4F, Mth.lerp(k, -0.2F, -0.95F), 0.25F * k, Mth.lerp(k, -0.3F, -0.25F) + Mth.sin(time * 0.5F) * 0.12F * k);
                head.xRot += 0.15F * k;
            }
            case THROW -> {
                // the right hand low, palm up, then lifting what it holds from afar
                float k = ease(time, Act.THROW.windup);
                hang(ageInTicks, 0.2F);
                arms(Mth.lerp(k, -0.5F, -2.2F), -0.2F, 0.15F, -0.2F, 0.0F, -0.4F);
            }
            case BLADE -> {
                // the arm drawn back across his body, then cut through
                float k = ease(time, Act.BLADE.windup);
                hang(ageInTicks, 0.1F);
                arms(Mth.lerp(k, -1.9F, -0.6F), Mth.lerp(k, -0.9F, 0.7F), 0.0F, -0.2F, 0.0F, -0.35F);
                body.yRot = Mth.lerp(k, -0.45F, 0.35F);
            }
            case DOME -> {
                float k = ease(time, Act.DOME.windup);
                hang(ageInTicks, 0.15F);
                arms(-0.1F, 0.0F, Mth.lerp(k, 0.3F, 1.55F), -0.1F, 0.0F, Mth.lerp(k, -0.3F, -1.55F));
            }
            case ASCEND -> {
                // hung in the storm: arms wide and a little back, head thrown back, legs loose
                float k = ease(time, 20.0F);
                float shake = Mth.sin(time * 0.9F) * 0.03F;
                hang(ageInTicks, 0.35F * k);
                arms(0.25F * k, 0.0F, Mth.lerp(k, 0.3F, 1.9F) + shake, 0.25F * k, 0.0F, Mth.lerp(k, -0.3F, -1.9F) - shake);
                head.xRot = Mth.lerp(k, head.xRot, -0.75F);
                body.xRot = -0.12F * k;
            }
            case FALLEN -> {
                // on one knee: the right foot planted before him, the left knee on the floor, bowed over his knee
                float k = ease(time, 14.0F);
                rightLeg.xRot = Mth.lerp(k, 0.1F, -1.45F);
                leftLeg.xRot = Mth.lerp(k, 0.1F, 0.95F);
                rightLeg.yRot = Mth.lerp(k, 0.0F, 0.12F);
                leftLeg.yRot = 0.0F;
                rightLeg.zRot = 0.0F;
                leftLeg.zRot = -0.05F;
                body.xRot = 0.3F * k;
                head.xRot = Mth.lerp(k, head.xRot, 0.55F);
                // the right forearm on his knee; the left hand down at the floor, then up over his face when the mask cracks
                float hide = ease(time - DoomBossEntity.MASK_CRACK_TICKS, 6.0F);
                arms(Mth.lerp(k, 0.0F, -0.95F), -0.25F * k, 0.1F,
                        Mth.lerp(hide, Mth.lerp(k, 0.0F, -0.25F), -2.15F), Mth.lerp(hide, 0.0F, 0.55F), Mth.lerp(hide, -0.15F, 0.0F));
                head.yRot = Mth.lerp(hide, head.yRot, -0.35F); // (and turns his face away)
            }
            default -> {
            }
        }
    }
}
