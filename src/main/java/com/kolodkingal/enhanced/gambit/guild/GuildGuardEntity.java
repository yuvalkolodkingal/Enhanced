package com.kolodkingal.enhanced.gambit.guild;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * A guard of one of the two guilds (3.34): a quick thief, or an assassin who leaps and hits harder. They keep to their
 * house, never leave it for good, and go for every player they see, all together once one of them is hurt. Gambit is the
 * one both guilds wait for: they leave him alone unless he strikes first.
 */
public class GuildGuardEntity extends Monster {
    /** How far from its post a guard strolls. */
    private static final int POST = 10;

    private final Guild guild;
    private boolean settled;

    public GuildGuardEntity(EntityType<? extends GuildGuardEntity> type, Level level, Guild guild) {
        super(type, level);
        this.guild = guild;
        this.xpReward = 8;
        if (guild == Guild.ASSASSINS) {
            goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.4F));
        }
    }

    public Guild guild() {
        return guild;
    }

    public static AttributeSupplier.Builder thief() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    public static AttributeSupplier.Builder assassin() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 32.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Both guilds know the White Devil: Gambit is no enemy, until he strikes one of them. */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (target instanceof Player player && Powers.is(player, Power.GAMBIT) && getLastHurtByMob() != target) {
            return false;
        }
        return super.canAttack(target);
    }

    @Override
    public void tick() {
        super.tick();
        if (!settled && !level().isClientSide()) {
            // its post is where it stands when it first wakes (again after a restart: it never strays far), its blade in hand
            settled = true;
            restrictTo(blockPosition(), POST);
            if (getMainHandItem().isEmpty()) {
                setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(guild == Guild.THIEVES ? Items.STONE_SWORD : Items.IRON_SWORD));
            }
            setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
