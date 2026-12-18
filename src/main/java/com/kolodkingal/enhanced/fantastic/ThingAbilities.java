package com.kolodkingal.enhanced.fantastic;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.hulk.HulkAbilities;
import com.kolodkingal.enhanced.hulk.HulkBoulderEntity;
import com.kolodkingal.enhanced.hulk.SuperLeap;
import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Thing, Ben Grimm (3.26), as Eilon wrote him:
 * <ul>
 *   <li>his <b>rock body</b>: it guards him as diamond armour does, he is far stronger, and he is as big as the Hulk in
 *   his Ragnarok suit (half as big again as a man);</li>
 *   <li>R: he <b>throws a giant brick</b>;</li>
 *   <li>G: the <b>ground pound</b>: he beats the ground again and again, it shakes, and everyone near flies back;</li>
 *   <li>V: the <b>crushing leap</b>: he leaps onto the enemy with all his strength and crushes him.</li>
 * </ul>
 */
public final class ThingAbilities {
    /** His size: the Hulk's in his Ragnarok suit. */
    public static final double SCALE = 0.5;
    /** Diamond armour: 20 points, 8 toughness. */
    public static final double ARMOR = 20.0;
    public static final double TOUGHNESS = 8.0;
    static final double HEALTH = 10.0;
    static final double STRENGTH = 8.0;
    static final double STEADY = 0.8;

    static final float BRICK_DAMAGE = 14.0F;
    static final float BRICK_SPLASH = 7.0F;
    static final double BRICK_SPEED = 1.7;
    static final int BRICK_COOLDOWN = 20;

    /** The beats of the pound (ticks from its start), and the quake after them. */
    static final int[] BEATS = {0, 8, 16};
    public static final int QUAKE_AT = 26;
    public static final double QUAKE_RADIUS = 10.0;
    static final float QUAKE_DAMAGE = 10.0F;
    static final float BEAT_DAMAGE = 3.0F;
    static final double BEAT_RADIUS = 4.0;
    static final int POUND_COOLDOWN = 100;

    public static final double CRUSH_RADIUS = 4.0;
    static final float CRUSH_DAMAGE = 18.0F;
    static final int CRUSH_COOLDOWN = 80;

    private static final ResourceLocation ROCK_ARMOR = Enhanced.id("thing_armor");
    private static final ResourceLocation ROCK_TOUGHNESS = Enhanced.id("thing_toughness");
    private static final ResourceLocation ROCK_HEALTH = Enhanced.id("thing_health");
    private static final ResourceLocation ROCK_STRENGTH = Enhanced.id("thing_strength");
    private static final ResourceLocation ROCK_STEADY = Enhanced.id("thing_steady");
    private static final ResourceLocation ROCK_SCALE = Enhanced.id("thing_scale");

    /** When his pound started; when his leap did. */
    private static final Map<UUID, Long> POUNDS = new HashMap<>();
    private static final Map<UUID, Long> LEAPS = new HashMap<>();

    private ThingAbilities() {
    }

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down) {
            return;
        }
        long now = player.level().getGameTime();
        switch (ability) {
            case 1 -> brick(player, data, now);
            case 2 -> pound(player, data, now);
            case 3 -> crush(player, data, now);
            default -> {
            }
        }
    }

    // ---- his body ----

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean rock = data.has(HeroAbility.THING_ROCK);
        FantasticFour.setModifier(player, Attributes.ARMOR, ROCK_ARMOR, ARMOR, rock);
        FantasticFour.setModifier(player, Attributes.ARMOR_TOUGHNESS, ROCK_TOUGHNESS, TOUGHNESS, rock);
        FantasticFour.setModifier(player, Attributes.MAX_HEALTH, ROCK_HEALTH, HEALTH, rock);
        FantasticFour.setModifier(player, Attributes.ATTACK_DAMAGE, ROCK_STRENGTH, STRENGTH, rock);
        FantasticFour.setModifier(player, Attributes.KNOCKBACK_RESISTANCE, ROCK_STEADY, STEADY, rock);
        FantasticFour.setModifier(player, Attributes.SCALE, ROCK_SCALE, SCALE, rock);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    // ---- R: the giant brick ----

    public static HulkBoulderEntity brick(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.THING_BRICK) || !data.isReady(HeroAbility.THING_BRICK, now)) {
            return null;
        }
        data.startCooldown(HeroAbility.THING_BRICK, now, BRICK_COOLDOWN);
        ServerLevel level = player.serverLevel();
        HulkBoulderEntity brick = new HulkBoulderEntity(ModEntities.HULK_BOULDER.get(), level);
        brick.setOwner(player);
        brick.setBlock(Blocks.BRICKS.defaultBlockState());
        brick.setDamage(BRICK_DAMAGE, BRICK_SPLASH);
        Vec3 look = player.getLookAngle();
        Vec3 at = player.getEyePosition().add(look.scale(1.0 + player.getBbWidth()));
        brick.moveTo(at.x, at.y - 0.5, at.z, player.getYRot(), 0.0F);
        brick.setDeltaMovement(look.scale(BRICK_SPEED));
        level.addFreshEntity(brick);
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
                1.2F, 0.5F);
        return brick;
    }

    // ---- G: the ground pound ----

    public static boolean pound(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.THING_POUND) || POUNDS.containsKey(player.getUUID())
                || !data.isReady(HeroAbility.THING_POUND, now)) {
            return false;
        }
        data.startCooldown(HeroAbility.THING_POUND, now, POUND_COOLDOWN);
        POUNDS.put(player.getUUID(), now);
        data.set(Live.THING_POUNDING, true);
        return true;
    }

    private static void beat(ServerPlayer player, ServerLevel level, boolean quake) {
        Vec3 at = player.position();
        double radius = quake ? QUAKE_RADIUS : BEAT_RADIUS;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius, 3, radius),
                e -> FantasticFour.mayHurt(player, e) && (quake || e.onGround()))) {
            double distance = e.position().distanceTo(at);
            if (distance > radius) {
                continue;
            }
            float falloff = (float) (1.0 - 0.5 * distance / radius);
            FantasticFour.hurt(player, e, quake ? QUAKE_DAMAGE * falloff : BEAT_DAMAGE);
            FantasticFour.push(e, at, quake ? 2.5 * falloff + 0.5 : 0.5, quake ? 0.7 : 0.3, player);
        }
        BlockPos under = player.blockPosition().below();
        BlockState ground = level.getBlockState(under);
        if (ground.isAir()) {
            ground = Blocks.DIRT.defaultBlockState();
        }
        int count = quake ? 140 : 30;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, count, radius * 0.4,
                0.1, radius * 0.4, 0.2);
        level.playSound(null, at.x, at.y, at.z, quake ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.ANVIL_LAND,
                SoundSource.PLAYERS, quake ? 1.6F : 0.8F, quake ? 0.6F : 0.5F);
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        FantasticFour.fx(player, FantasticFxPayload.QUAKE, at, Vec3.ZERO, (int) radius, quake ? 1 : 0);
    }

    // ---- V: the crushing leap ----

    public static boolean crush(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.THING_CRUSH) || LEAPS.containsKey(player.getUUID()) || HulkAbilities.moving(player)
                || !data.isReady(HeroAbility.THING_CRUSH, now)) {
            return false;
        }
        return crushTo(player, data, SuperLeap.aim(player), now);
    }

    /** He leaps onto this spot (the tests' aim). */
    public static boolean crushTo(ServerPlayer player, PowerData data, Vec3 target, long now) {
        data.startCooldown(HeroAbility.THING_CRUSH, now, CRUSH_COOLDOWN);
        SuperLeap.leapTo(player, target);
        LEAPS.put(player.getUUID(), now);
        data.set(Live.THING_LEAPING, true);
        return true;
    }

    private static void land(ServerPlayer player, ServerLevel level) {
        Vec3 at = player.position();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(CRUSH_RADIUS, 2,
                CRUSH_RADIUS), e -> FantasticFour.mayHurt(player, e))) {
            if (e.position().distanceTo(at) <= CRUSH_RADIUS + e.getBbWidth() * 0.5) {
                FantasticFour.hurt(player, e, ModDamageTypes.HULK_LEAP, CRUSH_DAMAGE, player);
                FantasticFour.push(e, at, 1.2, 0.5, player);
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 3, 1.0, 0.2, 1.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.3F, 0.8F);
        FantasticFour.fx(player, FantasticFxPayload.QUAKE, at, Vec3.ZERO, (int) CRUSH_RADIUS, 1);
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        ServerLevel level = player.serverLevel();
        Long pound = POUNDS.get(player.getUUID());
        if (pound != null) {
            int t = (int) (now - pound);
            for (int beat : BEATS) {
                if (t == beat) {
                    beat(player, level, false);
                }
            }
            if (t >= QUAKE_AT) {
                beat(player, level, true);
                POUNDS.remove(player.getUUID());
                data.set(Live.THING_POUNDING, false);
            }
        } else if (data.is(Live.THING_POUNDING)) {
            data.set(Live.THING_POUNDING, false);
        }
        Long leap = LEAPS.get(player.getUUID());
        if (leap != null) {
            HulkAbilities.driveMove(player, data);
            if (now - leap > 2 && !HulkAbilities.moving(player)) {
                LEAPS.remove(player.getUUID());
                data.set(Live.THING_LEAPING, false);
                land(player, level);
            } else if (now - leap > 200) {
                LEAPS.remove(player.getUUID());
                data.set(Live.THING_LEAPING, false);
            }
        } else if (data.is(Live.THING_LEAPING)) {
            data.set(Live.THING_LEAPING, false);
        }
    }

    static void endAll(ServerPlayer player, PowerData data) {
        data.set(Live.THING_POUNDING, false);
        data.set(Live.THING_LEAPING, false);
        forget(player.getUUID());
        FantasticFour.setModifier(player, Attributes.ARMOR, ROCK_ARMOR, 0, false);
        FantasticFour.setModifier(player, Attributes.ARMOR_TOUGHNESS, ROCK_TOUGHNESS, 0, false);
        FantasticFour.setModifier(player, Attributes.MAX_HEALTH, ROCK_HEALTH, 0, false);
        FantasticFour.setModifier(player, Attributes.ATTACK_DAMAGE, ROCK_STRENGTH, 0, false);
        FantasticFour.setModifier(player, Attributes.KNOCKBACK_RESISTANCE, ROCK_STEADY, 0, false);
        FantasticFour.setModifier(player, Attributes.SCALE, ROCK_SCALE, 0, false);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    static void forget(UUID player) {
        POUNDS.remove(player);
        LEAPS.remove(player);
    }

    static void clear() {
        POUNDS.clear();
        LEAPS.clear();
    }
}
