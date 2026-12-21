package com.kolodkingal.enhanced.fantastic;

import com.kolodkingal.enhanced.ability.BlockRights;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Invisible Woman, Sue Storm (3.26), as Eilon wrote her:
 * <ul>
 *   <li>R: she turns <b>invisible</b>, wholly (her clothes and what she holds too); Sneak + R lays an unseen <b>field
 *   of invisibility</b> round her: whoever is in it is invisible as well, until she turns it off;</li>
 *   <li>G: the <b>force push</b>: a wave of force before her throws back blocks, people and everything, and hurts;</li>
 *   <li>V: the <b>force grab</b>: a field closes round the creature she looks at; it cannot move and it is crushed,
 *   bit by bit (V again lets go);</li>
 *   <li>B: she <b>hurls a force field</b> far away, a great blow where it lands.</li>
 * </ul>
 */
public final class SueAbilities {
    public static final double FIELD_RADIUS = 6.0;
    /** 3.26.3 (Eilon): the push is giant, far and wide, six waves half a second apart. */
    public static final double PUSH_RANGE = 30.0;
    /** The cosine of half the push's cone (110 degrees wide). */
    static final double PUSH_CONE = Math.cos(Math.toRadians(55));
    /** 3.27.1 (Eilon): the push takes three hearts from each creature it strikes, once a push (not once a wave). */
    static final float PUSH_DAMAGE = 6.0F;
    public static final int PUSH_WAVES = 6;
    public static final int PUSH_GAP = 10;
    /** 3.27.1 (Eilon): 20 seconds from one push to the next. */
    static final int PUSH_COOLDOWN = 400;
    static final int PUSH_BLOCKS = 24;
    static final float PUSH_HARDNESS = 3.0F;
    public static final double GRAB_RANGE = 32.0;
    public static final int GRAB_TICKS = 100;
    static final float GRAB_DAMAGE = 1.5F;
    static final int GRAB_COOLDOWN = 60;
    static final double HURL_SPEED = 2.0;
    public static final double HURL_RANGE = 120.0;
    static final float HURL_DAMAGE = 16.0F;
    static final float HURL_SPLASH = 8.0F;
    static final double HURL_SPLASH_RADIUS = 3.0;
    static final int HURL_COOLDOWN = 30;

    /** Her field of invisibility. */
    record Field(ResourceKey<Level> level, Vec3 center, double radius) {
        boolean holds(Entity entity) {
            return entity.level().dimension() == level && entity.position().add(0, entity.getBbHeight() * 0.5, 0)
                    .distanceToSqr(center) <= radius * radius;
        }
    }

    /** A creature she holds, where, until when, and its next crush. */
    static final class Grab {
        final UUID owner;
        final int target;
        final ResourceKey<Level> level;
        final Vec3 at;
        final long until;
        long nextCrush;

        Grab(UUID owner, int target, ResourceKey<Level> level, Vec3 at, long until, long nextCrush) {
            this.owner = owner;
            this.target = target;
            this.level = level;
            this.at = at;
            this.until = until;
            this.nextCrush = nextCrush;
        }
    }

    /** A force field she hurled, on its way. */
    static final class Hurl {
        final UUID owner;
        final int id;
        final ResourceKey<Level> level;
        Vec3 at;
        final Vec3 motion;
        double travelled;

        Hurl(UUID owner, int id, ResourceKey<Level> level, Vec3 at, Vec3 motion) {
            this.owner = owner;
            this.id = id;
            this.level = level;
            this.at = at;
            this.motion = motion;
        }
    }

    private static final Map<UUID, Field> FIELDS = new HashMap<>();
    private static final Map<UUID, Grab> GRABS = new HashMap<>();
    private static final List<Hurl> HURLS = new ArrayList<>();
    /** The waves of a push still to come: her id, how many are left, the tick of the next. */
    private static final Map<UUID, long[]> WAVES = new HashMap<>();
    /** (3.27.1) Who the waves of her current push have hurt already: each is hurt by one wave only. */
    private static final Map<UUID, java.util.Set<UUID>> PUSH_HURT = new HashMap<>();
    private static int nextHurl;

    private SueAbilities() {
    }

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down) {
            return;
        }
        long now = player.level().getGameTime();
        switch (ability) {
            case 1 -> {
                if (alt) {
                    field(player, data);
                } else {
                    invisible(player, data);
                }
            }
            case 2 -> push(player, data, now);
            case 3 -> grab(player, data, now);
            case 4 -> hurl(player, data, now);
            case 5 -> {
                if (alt) {
                    SueShield.eject(player);
                } else {
                    SueShield.toggle(player, data, now);
                }
            }
            default -> {
            }
        }
    }

    // ---- R: invisible; Sneak + R: the field ----

    public static void invisible(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.SUE_INVISIBILITY)) {
            return;
        }
        boolean on = !data.is(Live.SUE_INVISIBLE);
        data.set(Live.SUE_INVISIBLE, on);
        if (on) {
            hide(player);
        } else {
            player.removeEffect(MobEffects.INVISIBILITY);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE,
                SoundSource.PLAYERS, 0.8F, on ? 1.4F : 0.9F);
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.sue.invisible.on"
                : "message.enhanced.sue.invisible.off").withStyle(ChatFormatting.AQUA), true);
    }

    public static void field(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.SUE_INVISIBILITY)) {
            return;
        }
        if (data.is(Live.SUE_FIELD)) {
            endField(player, data);
            player.displayClientMessage(Component.translatable("message.enhanced.sue.field.off").withStyle(ChatFormatting.AQUA), true);
            return;
        }
        Field field = new Field(player.level().dimension(), center(player), FIELD_RADIUS);
        FIELDS.put(player.getUUID(), field);
        data.set(Live.SUE_FIELD, true);
        sendField(player, field, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE,
                SoundSource.PLAYERS, 0.7F, 1.6F);
        player.displayClientMessage(Component.translatable("message.enhanced.sue.field.on").withStyle(ChatFormatting.AQUA), true);
    }

    private static Vec3 center(Player player) {
        return player.position().add(0, player.getBbHeight() * 0.5, 0);
    }

    static void endField(ServerPlayer player, PowerData data) {
        Field field = FIELDS.remove(player.getUUID());
        data.set(Live.SUE_FIELD, false);
        if (field != null) {
            sendField(player, field, false);
        }
    }

    private static void sendField(ServerPlayer player, Field field, boolean on) {
        FantasticFour.fx(player, FantasticFxPayload.FIELD, field.center(), Vec3.ZERO, (int) Math.round(field.radius() * 10),
                on ? 1 : 0);
    }

    /** Whether the creature stands in a field of invisibility of hers (the tests'). */
    public static boolean inField(Entity entity) {
        for (Field field : FIELDS.values()) {
            if (field.holds(entity)) {
                return true;
            }
        }
        return false;
    }

    /** Her invisibility (and the field's): hidden, without particles or an icon. */
    static void hide(LivingEntity entity) {
        MobEffectInstance current = entity.getEffect(MobEffects.INVISIBILITY);
        if (current == null || current.getDuration() < 20) {
            entity.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false, false));
        }
    }

    // ---- G: the force push ----

    public static boolean push(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.SUE_PUSH) || !data.isReady(HeroAbility.SUE_PUSH, now)) {
            return false;
        }
        data.startCooldown(HeroAbility.SUE_PUSH, now, PUSH_COOLDOWN);
        PUSH_HURT.put(player.getUUID(), new java.util.HashSet<>());
        wave(player);
        WAVES.put(player.getUUID(), new long[] {PUSH_WAVES - 1, now + PUSH_GAP});
        return true;
    }

    /** One wave of the push (the first at once, then one each {@link #PUSH_GAP} ticks). */
    static void wave(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        AABB box = player.getBoundingBox().inflate(PUSH_RANGE);
        for (Entity e : level.getEntities(player, box, e -> e.isAlive() && !e.isSpectator())) {
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double distance = to.length();
            if (distance > PUSH_RANGE || distance < 1.0E-3 || to.normalize().dot(look) < PUSH_CONE) {
                continue;
            }
            double strength = 2.4 * (1.0 - distance / (PUSH_RANGE + 2.0)) + 0.8;
            if (e instanceof LivingEntity living) {
                if (!FantasticFour.mayHurt(player, living)) {
                    continue;
                }
                if (PUSH_HURT.computeIfAbsent(player.getUUID(), k -> new java.util.HashSet<>()).add(living.getUUID())) {
                    FantasticFour.hurt(player, living, PUSH_DAMAGE);
                }
                FantasticFour.push(living, eye, strength, 0.45, player);
            } else if (!(e instanceof Player)) {
                e.setDeltaMovement(e.getDeltaMovement().add(to.normalize().scale(strength)).add(0, 0.3, 0));
                e.hurtMarked = true;
            }
        }
        throwBlocks(player, level, eye, look);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS, 2.0F, 0.6F);
        FantasticFour.fx(player, FantasticFxPayload.PUSH, eye, look, (int) PUSH_RANGE, 0);
    }

    /** The soft blocks in the push's way fly off with it. */
    private static void throwBlocks(ServerPlayer player, ServerLevel level, Vec3 eye, Vec3 look) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }
        int thrown = 0;
        for (double d = 2.0; d <= PUSH_RANGE && thrown < PUSH_BLOCKS; d += 1.0) {
            double spread = d * 0.45;
            for (int i = 0; i < 6 && thrown < PUSH_BLOCKS; i++) {
                Vec3 at = eye.add(look.scale(d)).add((level.random.nextDouble() - 0.5) * spread * 2,
                        (level.random.nextDouble() - 0.6) * spread * 2, (level.random.nextDouble() - 0.5) * spread * 2);
                BlockPos pos = BlockPos.containing(at);
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                    continue;
                }
                float hardness = state.getDestroySpeed(level, pos);
                if (hardness < 0 || hardness > PUSH_HARDNESS || !BlockRights.mayBreak(player, level, pos, state)) {
                    continue;
                }
                FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
                falling.setHurtsEntities(2.0F, 20);
                falling.setDeltaMovement(look.scale(1.6 + level.random.nextDouble() * 0.6).add(0, 0.35, 0));
                falling.hurtMarked = true;
                thrown++;
            }
        }
    }

    // ---- V: the force grab ----

    public static boolean grab(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.SUE_GRAB)) {
            return false;
        }
        if (GRABS.containsKey(player.getUUID())) {
            letGo(player, data);
            return false;
        }
        if (!data.isReady(HeroAbility.SUE_GRAB, now)) {
            return false;
        }
        EntityHitResult hit = Raycasts.entity(player, GRAB_RANGE, 0.6,
                e -> e instanceof LivingEntity l && FantasticFour.mayHurt(player, l), 1.0F);
        if (hit == null) {
            return false;
        }
        return grab(player, data, (LivingEntity) hit.getEntity(), now);
    }

    /** She holds this creature (the tests' aim). */
    public static boolean grab(ServerPlayer player, PowerData data, LivingEntity target, long now) {
        data.startCooldown(HeroAbility.SUE_GRAB, now, GRAB_COOLDOWN);
        GRABS.put(player.getUUID(), new Grab(player.getUUID(), target.getId(), target.level().dimension(), target.position(),
                now + GRAB_TICKS, now + 10));
        data.set(Live.SUE_GRABBING, true);
        target.setDeltaMovement(Vec3.ZERO);
        player.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEACON_POWER_SELECT,
                SoundSource.PLAYERS, 1.0F, 1.5F);
        FantasticFour.fx(player, FantasticFxPayload.GRAB, target.position(), Vec3.ZERO, target.getId(), 1);
        return true;
    }

    static void letGo(ServerPlayer player, PowerData data) {
        Grab grab = GRABS.remove(player.getUUID());
        data.set(Live.SUE_GRABBING, false);
        if (grab != null) {
            FantasticFour.fx(player, FantasticFxPayload.GRAB, grab.at, Vec3.ZERO, grab.target, 0);
        }
    }

    /** Whether one of her fields holds the creature (the tests'). */
    public static boolean held(Entity entity) {
        for (Grab grab : GRABS.values()) {
            if (grab.target == entity.getId() && grab.level == entity.level().dimension()) {
                return true;
            }
        }
        return false;
    }

    // ---- B: the hurled field ----

    public static boolean hurl(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.SUE_HURL) || !data.isReady(HeroAbility.SUE_HURL, now)) {
            return false;
        }
        data.startCooldown(HeroAbility.SUE_HURL, now, HURL_COOLDOWN);
        Vec3 look = player.getLookAngle();
        Vec3 from = player.getEyePosition().add(look.scale(1.2)).add(0, -0.2, 0);
        Hurl hurl = new Hurl(player.getUUID(), ++nextHurl, player.level().dimension(), from, look.scale(HURL_SPEED));
        HURLS.add(hurl);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_SHOOT,
                SoundSource.PLAYERS, 1.2F, 0.6F);
        FantasticFour.fx(player, FantasticFxPayload.HURL, from, hurl.motion, hurl.id, 0);
        return true;
    }

    // ---- the server's tick: the grabs and the hurled fields ----

    public static void serverTick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (!WAVES.isEmpty()) {
            Iterator<Map.Entry<UUID, long[]>> waves = WAVES.entrySet().iterator();
            while (waves.hasNext()) {
                Map.Entry<UUID, long[]> w = waves.next();
                ServerPlayer owner = server.getPlayerList().getPlayer(w.getKey());
                if (owner == null || !owner.isAlive() || !Powers.get(owner).has(HeroAbility.SUE_PUSH)) {
                    waves.remove();
                    continue;
                }
                if (owner.level().getGameTime() >= w.getValue()[1]) {
                    wave(owner);
                    w.getValue()[0]--;
                    w.getValue()[1] = owner.level().getGameTime() + PUSH_GAP;
                    if (w.getValue()[0] <= 0) {
                        waves.remove();
                    }
                }
            }
        }
        SueShield.serverTick(server);
        if (!GRABS.isEmpty()) {
            Iterator<Grab> grabs = GRABS.values().iterator();
            while (grabs.hasNext()) {
                Grab grab = grabs.next();
                ServerPlayer owner = server.getPlayerList().getPlayer(grab.owner);
                ServerLevel level = server.getLevel(grab.level);
                Entity target = level == null ? null : level.getEntity(grab.target);
                if (owner == null || !(target instanceof LivingEntity living) || !living.isAlive() || now >= grab.until
                        || owner.level() != level || owner.distanceToSqr(living) > (GRAB_RANGE + 8) * (GRAB_RANGE + 8)) {
                    grabs.remove();
                    if (owner != null) {
                        Powers.get(owner).set(Live.SUE_GRABBING, false);
                        FantasticFour.fx(owner, FantasticFxPayload.GRAB, grab.at, Vec3.ZERO, grab.target, 0);
                    }
                    continue;
                }
                living.setDeltaMovement(Vec3.ZERO);
                if (living.position().distanceToSqr(grab.at) > 0.01) {
                    living.teleportTo(grab.at.x, grab.at.y, grab.at.z);
                }
                living.hurtMarked = true;
                living.fallDistance = 0.0F;
                if (living instanceof Mob mob) {
                    mob.getNavigation().stop();
                }
                if (now >= grab.nextCrush) {
                    grab.nextCrush = now + 10;
                    FantasticFour.hurt(owner, living, GRAB_DAMAGE);
                    level.sendParticles(ParticleTypes.ENCHANTED_HIT, living.getX(), living.getY() + living.getBbHeight() * 0.5,
                            living.getZ(), 6, 0.3, 0.4, 0.3, 0.05);
                }
            }
        }
        if (!HURLS.isEmpty()) {
            Iterator<Hurl> hurls = HURLS.iterator();
            while (hurls.hasNext()) {
                Hurl hurl = hurls.next();
                ServerPlayer owner = server.getPlayerList().getPlayer(hurl.owner);
                ServerLevel level = server.getLevel(hurl.level);
                if (owner == null || level == null || flyHurl(owner, level, hurl)) {
                    hurls.remove();
                }
            }
        }
    }

    /** One tick of a hurled field. Returns whether it is over. */
    static boolean flyHurl(ServerPlayer owner, ServerLevel level, Hurl hurl) {
        int steps = 4;
        Vec3 step = hurl.motion.scale(1.0 / steps);
        for (int i = 0; i < steps; i++) {
            Vec3 next = hurl.at.add(step);
            hurl.travelled += step.length();
            if (!level.isLoaded(BlockPos.containing(next))) {
                burst(owner, level, hurl, hurl.at, null);
                return true;
            }
            AABB box = new AABB(next, next).inflate(1.0);
            List<LivingEntity> hits = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> FantasticFour.mayHurt(owner, e));
            if (!hits.isEmpty()) {
                burst(owner, level, hurl, next, hits.get(0));
                return true;
            }
            BlockPos pos = BlockPos.containing(next);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                burst(owner, level, hurl, hurl.at, null);
                return true;
            }
            hurl.at = next;
            if (hurl.travelled >= HURL_RANGE) {
                burst(owner, level, hurl, next, null);
                return true;
            }
        }
        if (level.getGameTime() % 2 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, hurl.at.x, hurl.at.y, hurl.at.z, 1, 0.1, 0.1, 0.1, 0.0);
        }
        return false;
    }

    /** The hurled field lands: the great blow on what it struck, and round it. */
    static void burst(ServerPlayer owner, ServerLevel level, Hurl hurl, Vec3 at, LivingEntity struck) {
        if (struck != null) {
            FantasticFour.hurt(owner, struck, HURL_DAMAGE);
            FantasticFour.push(struck, at.subtract(hurl.motion), 2.4, 0.5, owner);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(HURL_SPLASH_RADIUS),
                e -> e != struck && FantasticFour.mayHurt(owner, e))) {
            if (e.position().distanceTo(at) <= HURL_SPLASH_RADIUS + e.getBbWidth()) {
                FantasticFour.hurt(owner, e, HURL_SPLASH);
                FantasticFour.push(e, at, 1.4, 0.4, owner);
            }
        }
        level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 2.0F, 0.5F);
        FantasticFour.fx(level, owner.getId(), FantasticFxPayload.HURL_END, at, Vec3.ZERO, hurl.id, 0);
    }

    // ---- every tick of hers ----

    static void tick(ServerPlayer player, PowerData data) {
        //#if >=1.21.11
        //$$ // (3.27.7, Yuval) invisible, she is not on anyone's locator bar either
        //$$ FantasticFour.setModifier(player, net.minecraft.world.entity.ai.attributes.Attributes.WAYPOINT_TRANSMIT_RANGE,
        //$$         com.kolodkingal.enhanced.Enhanced.id("sue_unseen_on_locator_bar"), -1.0, data.is(Live.SUE_INVISIBLE),
        //$$         net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        //#endif
        if (data.is(Live.SUE_INVISIBLE)) {
            hide(player);
            drop(player);
        }
        Field field = FIELDS.get(player.getUUID());
        if (field != null) {
            if (field.level() != player.level().dimension() || !data.has(HeroAbility.SUE_INVISIBILITY)) {
                endField(player, data);
            } else {
                // 3.26.1 (Yuval): the field goes with her
                field = new Field(field.level(), center(player), field.radius());
                FIELDS.put(player.getUUID(), field);
                ServerLevel level = player.serverLevel();
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                        new AABB(field.center(), field.center()).inflate(field.radius() + 1.0), field::holds)) {
                    hide(e);
                    if (e instanceof Player p) {
                        drop(p);
                    }
                }
                if (player.tickCount % 40 == 0) {
                    sendField(player, field, true);
                }
            }
        } else if (data.is(Live.SUE_FIELD)) {
            data.set(Live.SUE_FIELD, false);
        }
        if (!GRABS.containsKey(player.getUUID()) && data.is(Live.SUE_GRABBING)) {
            data.set(Live.SUE_GRABBING, false);
        }
    }

    /** The mobs that hunt an unseen player lose her. */
    private static void drop(Player hidden) {
        for (Mob mob : hidden.level().getEntitiesOfClass(Mob.class, hidden.getBoundingBox().inflate(32),
                m -> m.getTarget() == hidden && m.distanceToSqr(hidden) > 4.0)) {
            mob.setTarget(null);
        }
    }

    static void endAll(ServerPlayer player, PowerData data) {
        if (data.is(Live.SUE_INVISIBLE)) {
            player.removeEffect(MobEffects.INVISIBILITY);
        }
        data.set(Live.SUE_INVISIBLE, false);
        endField(player, data);
        letGo(player, data);
        HURLS.removeIf(h -> h.owner.equals(player.getUUID()));
        WAVES.remove(player.getUUID());
        PUSH_HURT.remove(player.getUUID());
        SueShield.end(player);
    }

    static void release(ServerPlayer player) {
        PowerData data = Powers.get(player);
        endField(player, data);
        letGo(player, data);
        HURLS.removeIf(h -> h.owner.equals(player.getUUID()));
        WAVES.remove(player.getUUID());
        PUSH_HURT.remove(player.getUUID());
        SueShield.end(player);
    }

    static void clear() {
        WAVES.clear();
        PUSH_HURT.clear();
        SueShield.clear();
        FIELDS.clear();
        GRABS.clear();
        HURLS.clear();
    }
}
