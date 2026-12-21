package com.kolodkingal.enhanced.storm;

import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.BeamFire;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.UltimateWanda;
import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.config.StormConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.custom.Shots;
import com.kolodkingal.enhanced.network.StormFxPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Storm (3.20), Ororo Munroe of the X-Men, as Eilon asked for her (and nothing more):
 * <ol>
 *   <li>flight (G);</li>
 *   <li>V, the Superstorm: like Apocalypse's Sandstorm, but a far bigger storm of grey cloud and lightning that comes down
 *   from the sky onto where she looks: its winds hurt and whirl what is inside, and bolts strike in it;</li>
 *   <li>B, the Weather Change: the sky turns to rain and thunder, and while it storms all her lightning is stronger
 *   ({@link #power});</li>
 *   <li>R, the Lightning Blast: lightning from both hands to what she looks at while R is held; Sneak + R: a stronger bolt
 *   falls from the sky onto it;</li>
 *   <li>a mind nobody can read or take, except Ultimate Wanda and Jean Grey ({@link #mindOpenTo});</li>
 *   <li>and for all that, an ordinary human body: nothing changes her health or armour.</li>
 * </ol>
 * Every bolt is drawn in her look's colour ({@link Variant#color()}): yellow in the comics and X-Men '97, blue-white in the
 * films.
 */
public final class StormAbilities {
    /** How long (ticks) the Superstorm takes to come down from the sky before it rages. */
    public static final int DESCENT_TICKS = 20;
    /** How long (ticks) her arms stay flung up after she calls the Superstorm. */
    private static final int CALLING_TICKS = 16;
    /** How often (ticks) the Superstorm's winds strike. */
    private static final int WIND_PULSE = 10;
    /** How high the bolts start above where they strike. */
    private static final double BOLT_HEIGHT = 40.0;

    private static final Map<UUID, Long> NEXT_BLAST = new HashMap<>();
    private static final Map<UUID, Long> CALLING_UNTIL = new HashMap<>();
    private static final Map<UUID, Superstorm> STORMS = new HashMap<>();

    /** A Superstorm raging where she called it. */
    public static final class Superstorm {
        public final Level level;
        public final Vec3 centre;
        public final double radius;
        public final long start;
        public final long end;
        public final float power;
        final int color;
        final int glow;

        Superstorm(Level level, Vec3 centre, double radius, long start, long end, float power, int color, int glow) {
            this.level = level;
            this.centre = centre;
            this.radius = radius;
            this.start = start;
            this.end = end;
            this.power = power;
            this.color = color;
            this.glow = glow;
        }
    }

    private StormAbilities() {
    }

    // ---- keys ----

    public static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        switch (ability) {
            case 1 -> {
                if (alt) {
                    if (down) {
                        skyBolt(player, data);
                    }
                } else {
                    blast(player, data, down);
                }
            }
            case 2 -> {
                if (down) {
                    PowerTicker.toggleFlight(player);
                }
            }
            case 3 -> {
                if (down) {
                    superstorm(player, data);
                }
            }
            case 4 -> {
                if (down) {
                    weather(player, data);
                }
            }
            case 5 -> {
                if (down) {
                    hurricane(player, data);
                }
            }
            default -> {
            }
        }
    }

    // ---- how strong: the storm ----

    /** Whether it storms for her: her own Weather Change, or a thunderstorm of the world's own where she is. */
    public static boolean storming(ServerPlayer player, PowerData data) {
        return data.is(Live.STORM_WEATHER) || player.level().isThundering();
    }

    /** How many times as strong her lightning is now: the storm multiplier while it storms, else 1. */
    public static float power(ServerPlayer player, PowerData data) {
        return storming(player, data) ? StormConfig.STORM_MULTIPLIER.get().floatValue() : 1.0F;
    }

    /** The colours of her lightning: her look's ({@code [colour, glow]}). */
    public static int[] colours(PowerData data) {
        Variant look = data.power() == Power.STORM ? Variants.current(data) : Variants.get(Power.STORM, "classic");
        return new int[]{look.color(), look.glow()};
    }

    // ---- R: the Lightning Blast ----

    private static void blast(ServerPlayer player, PowerData data, boolean down) {
        if (!down || player.isSpectator()) {
            data.set(Live.STORM_BLAST, false);
            return;
        }
        if (!data.is(Live.STORM_BLAST)) {
            data.set(Live.STORM_BLAST, true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THUNDER.value(),
                    SoundSource.PLAYERS, 0.7F, 1.4F);
        }
    }

    /** What her lightning can strike: anything a beam strikes, never herself. */
    private static boolean target(ServerPlayer player, Entity e) {
        return e != player && WandaAbilities.BEAM_TARGET.test(e);
    }

    private static void blastTick(ServerPlayer player, PowerData data) {
        if (!data.is(Live.STORM_BLAST)) {
            return;
        }
        if (player.isSpectator()) {
            data.set(Live.STORM_BLAST, false);
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        Long next = NEXT_BLAST.get(player.getUUID());
        if (next != null && now < next) {
            return;
        }
        NEXT_BLAST.put(player.getUUID(), now + StormConfig.BLAST_INTERVAL.get());
        player.causeFoodExhaustion(0.02F);
        HitResult hit = Raycasts.any(player, StormConfig.BLAST_RANGE.get(), e -> target(player, e), 1.0F);
        Vec3 at = hit.getLocation();
        if (hit instanceof EntityHitResult entityHit) {
            Entity struck = entityHit.getEntity();
            if (!(struck instanceof LivingEntity living) || AreaTargets.mayHurt(player, living, true)) {
                struck.hurt(ModDamageTypes.source(level, ModDamageTypes.LIGHTNING_BEAM, player, player),
                        StormConfig.BLAST_DAMAGE.get().floatValue() * power(player, data));
            }
        }
        if (hit.getType() != HitResult.Type.MISS) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.3);
            if (now % 8 == 0) {
                level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.3F, 1.8F);
            }
        }
    }

    // ---- Sneak + R: the bolt from the sky ----

    /** Calls a bolt down onto what she looks at (or the ground under it). @return where it struck, or null */
    @Nullable
    public static Vec3 skyBolt(ServerPlayer player, PowerData data) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (player.isSpectator() || !data.isReady(HeroAbility.STORM_LIGHTNING, now)) {
            return null;
        }
        Vec3 at = aimPoint(player, StormConfig.SKY_BOLT_RANGE.get());
        data.startCooldown(HeroAbility.STORM_LIGHTNING, now, StormConfig.SKY_BOLT_COOLDOWN.get());
        float power = power(player, data);
        strike(player, level, at, StormConfig.SKY_BOLT_DAMAGE.get().floatValue() * power,
                StormConfig.SKY_BOLT_RADIUS.get() * Math.sqrt(power), 14, StormConfig.SKY_BOLT_FIRE.get(), colours(data));
        return at;
    }

    /** Where she looks: what her look meets, or the ground under its far end. */
    static Vec3 aimPoint(ServerPlayer player, double range) {
        HitResult hit = Raycasts.any(player, range, e -> target(player, e), 1.0F);
        Vec3 at = hit.getLocation();
        if (hit instanceof EntityHitResult entityHit) {
            at = entityHit.getEntity().position();
        }
        BlockPos ground = groundBelow(player.serverLevel(), BlockPos.containing(at), 24);
        return ground == null ? at : new Vec3(at.x, ground.getY() + 1.0, at.z);
    }

    @Nullable
    private static BlockPos groundBelow(ServerLevel level, BlockPos from, int down) {
        BlockPos pos = from;
        for (int i = 0; i <= down && pos.getY() > level.getMinBuildHeight(); i++) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.canBeReplaced()) {
                return pos;
            }
            pos = pos.below();
        }
        return null;
    }

    /**
     * A bolt of lightning strikes {@code at}: everything (but her and her allies) within {@code radius} is hurt, mobs feel
     * lightning's own effect (a creeper is charged), fire may catch, and everyone near sees the bolt in her colours.
     */
    static void strike(ServerPlayer player, ServerLevel level, Vec3 at, float damage, double radius, int size, boolean fire, int[] colours) {
        for (Entity e : level.getEntities(player, new AABB(at, at).inflate(radius, radius + 1.0, radius), e -> e instanceof LivingEntity && e.isAlive())) {
            LivingEntity living = (LivingEntity) e;
            if (living.distanceToSqr(at) > (radius + 1.0) * (radius + 1.0) || !AreaTargets.mayHurt(player, living, true)
                    || living instanceof Player p && (p.isCreative() || p.isSpectator())) {
                continue;
            }
            if (!(living instanceof Player)) {
                thunderStruck(level, player, living);
            }
            living.hurt(ModDamageTypes.source(level, ModDamageTypes.LIGHTNING_BEAM, player, player), damage);
        }
        if (fire && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            BeamFire.place(player, level, BlockPos.containing(at));
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.2, at.z, 20, 0.6, 0.3, 0.6, 0.4);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 3.0F, 0.9F + level.random.nextFloat() * 0.2F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, 1.5F, 0.8F + level.random.nextFloat() * 0.2F);
        Net.sendToPlayersNear(level, null, at.x, at.y, at.z, 160, new StormFxPayload(StormFxPayload.BOLT, player.getId(),
                at.add((level.random.nextDouble() - 0.5) * 6.0, BOLT_HEIGHT, (level.random.nextDouble() - 0.5) * 6.0), at,
                colours[0], colours[1], size, 0));
    }

    /** Lightning's own effect on a creature (a creeper is charged, a pig turns into a zombified piglin), without its fire. */
    private static void thunderStruck(ServerLevel level, ServerPlayer storm, LivingEntity target) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) {
            return;
        }
        bolt.moveTo(target.getX(), target.getY(), target.getZ());
        bolt.setVisualOnly(true);
        bolt.setCause(storm);
        bolt.setDamage(0.0F);
        int fire = target.getRemainingFireTicks();
        target.thunderHit(level, bolt);
        target.setRemainingFireTicks(fire);
    }

    // ---- V: the Superstorm ----

    /** Calls the Superstorm down onto where she looks. @return the storm, or null if it is not ready */
    @Nullable
    public static Superstorm superstorm(ServerPlayer player, PowerData data) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (player.isSpectator() || !data.isReady(HeroAbility.STORM_SUPERSTORM, now)) {
            return null;
        }
        data.startCooldown(HeroAbility.STORM_SUPERSTORM, now, StormConfig.SUPERSTORM_COOLDOWN.get());
        Vec3 centre = aimPoint(player, StormConfig.SUPERSTORM_RANGE.get());
        float power = power(player, data);
        double radius = StormConfig.SUPERSTORM_RADIUS.get() * Math.sqrt(power);
        int[] colours = colours(data);
        int ticks = StormConfig.SUPERSTORM_TICKS.get();
        Superstorm storm = new Superstorm(level, centre, radius, now, now + DESCENT_TICKS + ticks, power, colours[0], colours[1]);
        Superstorm old = STORMS.put(player.getUUID(), storm);
        if (old != null && old.level instanceof ServerLevel oldLevel) {
            send(oldLevel, player, old, 0);
        }
        send(level, player, storm, DESCENT_TICKS + ticks);
        CALLING_UNTIL.put(player.getUUID(), now + CALLING_TICKS);
        data.set(Live.STORM_CALLING, true);
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 4.0F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.8F, 0.6F);
        player.causeFoodExhaustion(2.0F);
        return storm;
    }

    private static void send(ServerLevel level, ServerPlayer player, Superstorm storm, int ticks) {
        Net.sendToPlayersNear(level, null, storm.centre.x, storm.centre.y, storm.centre.z, 192, new StormFxPayload(StormFxPayload.SUPERSTORM,
                player.getId(), storm.centre, storm.centre, storm.color, storm.glow, ticks, (int) Math.round(storm.radius * 10.0)));
    }

    /** The storm she has raging now, or null. */
    @Nullable
    public static Superstorm stormOf(ServerPlayer player) {
        return STORMS.get(player.getUUID());
    }

    private static void stormTick(ServerPlayer player, PowerData data) {
        Long calling = CALLING_UNTIL.get(player.getUUID());
        long gameTime = player.level().getGameTime();
        if (calling != null && gameTime >= calling) {
            CALLING_UNTIL.remove(player.getUUID());
            data.set(Live.STORM_CALLING, false);
        }
        Superstorm storm = STORMS.get(player.getUUID());
        if (storm == null || !(storm.level instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        if (now >= storm.end) {
            STORMS.remove(player.getUUID());
            return;
        }
        long age = now - storm.start;
        if (age < DESCENT_TICKS) {
            return;
        }
        rage(player, level, storm, age);
    }

    /** One tick of a Superstorm that has come down: its winds and its bolts. */
    static void rage(ServerPlayer player, ServerLevel level, Superstorm storm, long age) {
        List<LivingEntity> inside = new ArrayList<>();
        AABB box = new AABB(storm.centre, storm.centre).inflate(storm.radius, 4.0, storm.radius).expandTowards(0, 24.0, 0);
        for (Entity e : level.getEntities(player, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
            LivingEntity living = (LivingEntity) e;
            double dx = living.getX() - storm.centre.x;
            double dz = living.getZ() - storm.centre.z;
            if (dx * dx + dz * dz > storm.radius * storm.radius || !AreaTargets.mayHurt(player, living, true)
                    || living instanceof Player p && p.isCreative()) {
                continue;
            }
            inside.add(living);
        }
        if (age % WIND_PULSE == 0) {
            float damage = StormConfig.SUPERSTORM_DAMAGE.get().floatValue() * storm.power;
            double pull = StormConfig.SUPERSTORM_PULL.get();
            for (LivingEntity living : inside) {
                living.hurt(ModDamageTypes.source(level, ModDamageTypes.LIGHTNING_BEAM, player, player), damage);
                if (pull > 0.0) {
                    // the winds whirl round the eye and lift
                    double dx = living.getX() - storm.centre.x;
                    double dz = living.getZ() - storm.centre.z;
                    double d = Math.max(0.5, Math.sqrt(dx * dx + dz * dz));
                    Vec3 in = new Vec3(-dx / d, 0, -dz / d);
                    Vec3 round = new Vec3(-dz / d, 0, dx / d);
                    living.push(in.x * pull + round.x * pull * 2.0, pull * 1.6, in.z * pull + round.z * pull * 2.0);
                    living.hurtMarked = true;
                }
            }
        }
        if (age % StormConfig.SUPERSTORM_BOLT_INTERVAL.get() == 0) {
            Vec3 at;
            if (!inside.isEmpty() && level.random.nextFloat() < 0.7F) {
                at = inside.get(level.random.nextInt(inside.size())).position();
            } else {
                double a = level.random.nextDouble() * Math.PI * 2.0;
                double r = Math.sqrt(level.random.nextDouble()) * storm.radius;
                Vec3 p = storm.centre.add(Math.cos(a) * r, 6.0, Math.sin(a) * r);
                BlockPos ground = groundBelow(level, BlockPos.containing(p), 16);
                at = ground == null ? p.subtract(0, 6.0, 0) : new Vec3(p.x, ground.getY() + 1.0, p.z);
            }
            strike(player, level, at, StormConfig.SUPERSTORM_BOLT_DAMAGE.get().floatValue() * storm.power, 1.5, 10, false,
                    new int[]{storm.color, storm.glow});
        }
    }

    // ---- B: the Weather Change ----

    /** Turns the sky to a thunderstorm, or back to clear. */
    public static void weather(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.isReady(HeroAbility.STORM_WEATHER, now)) {
            return;
        }
        data.startCooldown(HeroAbility.STORM_WEATHER, now, StormConfig.WEATHER_COOLDOWN.get());
        boolean on = !data.is(Live.STORM_WEATHER);
        data.set(Live.STORM_WEATHER, on);
        if (StormConfig.WEATHER_CHANGES_SKY.get()) {
            if (on) {
                player.server.overworld().setWeatherParameters(0, 6000, true, true);
            } else {
                player.server.overworld().setWeatherParameters(6000, 0, false, false);
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.WEATHER, on ? 2.0F : 0.8F, on ? 0.7F : 1.2F);
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.storm.weather.on" : "message.enhanced.storm.weather.off"), true);
    }

    private static void weatherTick(ServerPlayer player, PowerData data) {
        if (!data.is(Live.STORM_WEATHER) || !StormConfig.WEATHER_CHANGES_SKY.get()) {
            return;
        }
        // while her storm is on, the sky keeps raining and thundering
        if (player.server.overworld().getGameTime() % 100 == 0 && !player.server.overworld().isThundering()) {
            player.server.overworld().setWeatherParameters(0, 6000, true, true);
        }
    }

    // ---- N: the Hurricane (3.20.1; it was a small gust in 3.20.0) ----

    /**
     * The Hurricane: all the wind round her gathers and flies at what she looks at (a creature up to
     * {@code windRange} blocks away, or the place she aims at). It hits there in a blast {@code windRadius} wide: each creature
     * in it is hurt and hurled far away from her and up.
     *
     * @return how many were hurled
     */
    public static int hurricane(ServerPlayer player, PowerData data) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (player.isSpectator() || !data.isReady(HeroAbility.STORM_WIND, now)) {
            return 0;
        }
        data.startCooldown(HeroAbility.STORM_WIND, now, StormConfig.WIND_COOLDOWN.get());
        double range = StormConfig.WIND_RANGE.get();
        HitResult hit = Raycasts.any(player, range, e -> target(player, e), 1.0F);
        Vec3 eye = player.getEyePosition();
        Vec3 at = hit instanceof EntityHitResult eh ? eh.getEntity().position().add(0, eh.getEntity().getBbHeight() / 2, 0)
                : hit.getLocation();
        double radius = StormConfig.WIND_RADIUS.get();
        float damage = StormConfig.WIND_DAMAGE.get().floatValue();
        double launch = StormConfig.WIND_LAUNCH.get();
        int hurled = 0;
        for (Entity e : level.getEntities(player, new AABB(at, at).inflate(radius + 1.0),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
            LivingEntity living = (LivingEntity) e;
            if (e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(at) > radius + e.getBbWidth() / 2
                    || !AreaTargets.mayHurt(player, living, true) || e instanceof Player p && p.isCreative()) {
                continue;
            }
            Shots.hurt(player, living, damage);
            Vec3 away = e.position().subtract(player.position());
            Vec3 flat = new Vec3(away.x, 0, away.z);
            flat = flat.lengthSqr() < 1.0E-4 ? player.getLookAngle().multiply(1, 0, 1).normalize() : flat.normalize();
            // (after the hurt, whose own knockback this replaces)
            e.setDeltaMovement(flat.x * launch, 0.5 + launch * 0.35, flat.z * launch);
            e.hurtMarked = true;
            hurled++;
        }
        // the wind: streams of cloud from all round her, rushing to the target; a burst where they meet
        for (int i = 0; i < 40; i++) {
            double angle = i * (Math.PI * 2 / 40) + level.random.nextDouble() * 0.2;
            double r = 3.0 + level.random.nextDouble() * 3.0;
            Vec3 from = player.position().add(Math.cos(angle) * r, 0.3 + level.random.nextDouble() * 2.5, Math.sin(angle) * r);
            Vec3 dir = at.subtract(from);
            double length = dir.length();
            if (length < 1.0E-3) {
                continue;
            }
            dir = dir.scale(1.0 / length);
            // (count 0: the particle flies along dir, as fast as the last number)
            level.sendParticles(ParticleTypes.CLOUD, from.x, from.y, from.z, 0, dir.x, dir.y, dir.z, Math.min(2.5, length / 8.0));
        }
        for (double d = 1.5; d < eye.distanceTo(at); d += 2.0) {
            Vec3 on = eye.add(at.subtract(eye).normalize().scale(d));
            level.sendParticles(ParticleTypes.GUST, on.x, on.y, on.z, 1, 0.2, 0.2, 0.2, 0.0);
        }
        level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, at.x, at.y, at.z, 1, 0, 0, 0, 0.0);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 40, radius * 0.4, 0.8, radius * 0.4, 0.25);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.4F, 0.7F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.6F, 0.6F);
        return hurled;
    }

    // ---- the mind ----

    /**
     * Whether Storm's mind is closed to {@code telepath}: it is, to everyone but Ultimate Wanda and Jean Grey, if the target
     * has Storm's mind. (Asked by {@code Telepathy.reach}.)
     */
    public static boolean shieldedFrom(Entity telepath, Entity target) {
        return target instanceof Player player && Powers.get(player).has(HeroAbility.STORM_MIND_SHIELD) && !mindOpenTo(telepath);
    }

    /** The only telepaths Storm's mind is open to: Ultimate Wanda and Jean Grey. */
    public static boolean mindOpenTo(Entity telepath) {
        return UltimateWanda.is(telepath) || telepath instanceof Player p && Powers.get(p).power() == Power.PHOENIX;
    }

    // ---- every tick, and ending ----

    public static void tick(ServerPlayer player, PowerData data) {
        if (data.has(HeroAbility.STORM_LIGHTNING)) {
            blastTick(player, data);
        }
        stormTick(player, data);
        weatherTick(player, data);
    }

    public static void endAll(ServerPlayer player, PowerData data) {
        Superstorm storm = STORMS.remove(player.getUUID());
        if (storm != null && storm.level instanceof ServerLevel level) {
            send(level, player, storm, 0);
        }
        if (data.is(Live.STORM_WEATHER) && StormConfig.WEATHER_CHANGES_SKY.get()) {
            player.server.overworld().setWeatherParameters(6000, 0, false, false);
        }
        data.set(Live.STORM_BLAST, false);
        data.set(Live.STORM_WEATHER, false);
        data.set(Live.STORM_CALLING, false);
        forget(player.getUUID());
    }

    public static void forget(UUID player) {
        NEXT_BLAST.remove(player);
        CALLING_UNTIL.remove(player);
        STORMS.remove(player);
    }

    public static void clear() {
        NEXT_BLAST.clear();
        CALLING_UNTIL.clear();
        STORMS.clear();
    }
}
