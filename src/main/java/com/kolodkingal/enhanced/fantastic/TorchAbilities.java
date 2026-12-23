package com.kolodkingal.enhanced.fantastic;

import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.BeamFire;
import com.kolodkingal.enhanced.ability.BlockRights;
import com.kolodkingal.enhanced.ability.FireStops;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.protect.Shelters;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Human Torch, Johnny Storm (3.26), as Eilon wrote him:
 * <ul>
 *   <li>G: <b>flame flight</b>, the first Human Torch's (Jim Hammond's), and while his powers burn all of him is aflame,
 *   as in the film when he flames on (Sneak + G: <b>thermal vision</b>, Iceman's: every creature glows through the
 *   walls);</li>
 *   <li>R: a great <b>blast of fire</b> from the hand that burns all it touches (Jim Hammond's Fire Beam);</li>
 *   <li>V: <b>fireballs</b> (Jim Hammond's);</li>
 *   <li>B: a <b>wall of fire</b> across where he looks, that burns whoever goes through it;</li>
 *   <li>N: the <b>Supernova</b>: a great ring of fire bursts out of him on every side, and then for a few seconds his
 *   powers rest ({@link #REST_TICKS});</li>
 *   <li>fire cannot hurt him (Jim Hammond's immunity), and whoever strikes him while he burns is set alight.</li>
 * </ul>
 * Jim Hammond's parts are his own code, run for Johnny ({@link #borrows}: {@code PowerData.has} answers for them).
 */
public final class TorchAbilities {
    /** How long his whole body stays ablaze after he uses a power (ticks). */
    static final int FLAME_ON_TICKS = 80;
    /** The fire wall: how far ahead it stands at most, its width, its height, how long it burns. */
    static final double WALL_RANGE = 14.0;
    static final int WALL_WIDTH = 9;
    static final int WALL_HEIGHT = 4;
    public static final int WALL_TICKS = 200;
    static final int WALL_COOLDOWN = 60;
    static final float WALL_DAMAGE = 3.0F;
    /** The Supernova: its reach, its blow at the heart, the rest after it, its recharge. */
    public static final double NOVA_RADIUS = 14.0;
    static final float NOVA_DAMAGE = 22.0F;
    public static final int REST_TICKS = 100;
    static final int NOVA_COOLDOWN = 400;

    /** A wall of fire burning: its foot's middle, its way along, its end, and the fire blocks it set. */
    record Wall(UUID owner, ServerLevel level, Vec3 centre, Vec3 along, long until, List<BlockPos> fires) {
        AABB box() {
            Vec3 a = centre.add(along.scale(WALL_WIDTH / 2.0));
            Vec3 b = centre.subtract(along.scale(WALL_WIDTH / 2.0));
            return new AABB(a.x, centre.y, a.z, b.x, centre.y + WALL_HEIGHT, b.z).inflate(0.6, 0.0, 0.6);
        }

        /** The flames nearest to {@code e}, at the height of its middle. */
        Vec3 nearest(LivingEntity e) {
            double s = Mth.clamp(e.position().subtract(centre).dot(along), -WALL_WIDTH / 2.0, WALL_WIDTH / 2.0);
            Vec3 foot = centre.add(along.scale(s));
            return new Vec3(foot.x, e.getY() + e.getBbHeight() * 0.5, foot.z);
        }
    }

    private static final List<Wall> WALLS = new ArrayList<>();
    /** Until when his body stays ablaze, and until when his powers rest after the Supernova (game time). */
    private static final Map<UUID, Long> FLAME_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> REST_UNTIL = new HashMap<>();

    private TorchAbilities() {
    }

    /** The first Human Torch's abilities that are Johnny's too: the beam, the fireballs, the immunity, the burning body. */
    public static boolean borrows(HeroAbility a) {
        return a == HeroAbility.JIM_BEAM || a == HeroAbility.JIM_FIREBALL || a == HeroAbility.JIM_FIRE_IMMUNITY
                || a == HeroAbility.JIM_FLAME_BODY;
    }

    /**
     * (3.34.5) The ability of Johnny's that brings the first Human Torch's {@code a} with it, for a custom hero who picked
     * Johnny's: his blast is the Fire Beam, his fireballs Jim's, Flame On the immunity and the burning body. Null for none.
     */
    public static HeroAbility lender(HeroAbility a) {
        return switch (a) {
            case JIM_BEAM -> HeroAbility.TORCH_BLAST;
            case JIM_FIREBALL -> HeroAbility.TORCH_FIREBALL;
            case JIM_FIRE_IMMUNITY, JIM_FLAME_BODY -> HeroAbility.TORCH_FLAME_ON;
            default -> null;
        };
    }

    // ---- keys ----

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        long now = player.level().getGameTime();
        if (down && resting(player, now)) {
            player.displayClientMessage(Component.translatable("message.enhanced.torch.resting",
                    String.format(java.util.Locale.ROOT, "%.1f", (REST_UNTIL.get(player.getUUID()) - now) / 20.0))
                    .withStyle(ChatFormatting.GOLD), true);
            return;
        }
        switch (ability) {
            case 1 -> {
                AbilityHandler.heroKey(Power.JIM_HAMMOND, player, data, 1, down, false);
                if (down) {
                    flameOn(player, now);
                }
            }
            case 2 -> {
                if (!down) {
                    return;
                }
                if (alt) {
                    thermal(player, data);
                } else {
                    PowerTicker.toggleFlight(player);
                }
            }
            case 3 -> {
                AbilityHandler.heroKey(Power.JIM_HAMMOND, player, data, 3, down, false);
                if (down) {
                    flameOn(player, now);
                }
            }
            case 4 -> {
                if (down) {
                    wall(player, data, now);
                }
            }
            case 5 -> {
                if (down) {
                    supernova(player, data, now);
                }
            }
            default -> {
            }
        }
    }

    /** Whether his powers rest now (after the Supernova). */
    public static boolean resting(ServerPlayer player, long now) {
        Long until = REST_UNTIL.get(player.getUUID());
        return until != null && now < until;
    }

    private static void flameOn(ServerPlayer player, long now) {
        FLAME_UNTIL.put(player.getUUID(), now + FLAME_ON_TICKS);
    }

    // ---- Sneak + G: thermal vision ----

    private static void thermal(ServerPlayer player, PowerData data) {
        boolean on = !data.is(Live.ICEMAN_THERMAL);
        data.set(Live.ICEMAN_THERMAL, on);
        if (!on) {
            dropNightVision(player);
        }
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.torch.thermal.on"
                : "message.enhanced.torch.thermal.off"), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE,
                SoundSource.PLAYERS, 0.4F, on ? 1.6F : 0.9F);
    }

    private static void dropNightVision(ServerPlayer player) {
        MobEffectInstance vision = player.getEffect(MobEffects.NIGHT_VISION);
        if (vision != null && vision.isAmbient() && !vision.isVisible()) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    // ---- B: the wall of fire ----

    /** Where the wall stands: on the ground where he looks, at most {@link #WALL_RANGE} ahead (else that far ahead). */
    static Vec3 wallSpot(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = player.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(WALL_RANGE)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        Vec3 at = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(WALL_RANGE * 0.6)) : hit.getLocation().subtract(look.scale(0.6));
        BlockPos ground = groundBelow(player.serverLevel(), BlockPos.containing(at), 12);
        return ground == null ? new Vec3(at.x, player.getY(), at.z) : new Vec3(at.x, ground.getY() + 1, at.z);
    }

    public static boolean wall(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.TORCH_WALL) || !data.isReady(HeroAbility.TORCH_WALL, now)) {
            return false;
        }
        data.startCooldown(HeroAbility.TORCH_WALL, now, WALL_COOLDOWN);
        flameOn(player, now);
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 along = new Vec3(-flat.z, 0, flat.x);
        Vec3 centre = wallSpot(player);
        List<BlockPos> fires = new ArrayList<>();
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            for (int i = -WALL_WIDTH / 2; i <= WALL_WIDTH / 2; i++) {
                Vec3 p = centre.add(along.scale(i));
                BlockPos ground = groundBelow(level, BlockPos.containing(p.x, centre.y + 1, p.z), 4);
                if (ground == null) {
                    continue;
                }
                BlockPos above = ground.above();
                if (level.getBlockState(above).isAir() && BlockRights.mayBlast(player, level, above)
                        && BeamFire.place(player, level, above)) {
                    fires.add(above);
                }
            }
        }
        WALLS.add(new Wall(player.getUUID(), level, centre, along, now + WALL_TICKS, fires));
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.4F, 0.6F);
        level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.7F);
        return true;
    }

    /** Every tick of the server: the walls burn, and die out. */
    public static void serverTick(long now) {
        for (Iterator<Wall> it = WALLS.iterator(); it.hasNext(); ) {
            Wall wall = it.next();
            ServerLevel level = wall.level();
            if (now >= wall.until()) {
                for (BlockPos pos : wall.fires()) {
                    if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.FIRE)) {
                        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    }
                }
                it.remove();
                continue;
            }
            if (now % 2 == 0) {
                for (int i = 0; i < 18; i++) {
                    double s = (level.random.nextDouble() - 0.5) * WALL_WIDTH;
                    double h = level.random.nextDouble() * WALL_HEIGHT;
                    Vec3 p = wall.centre().add(wall.along().scale(s)).add(0, h, 0);
                    level.sendParticles(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0.1, 0.2, 0.1, 0.02);
                }
                Vec3 c = wall.centre();
                level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + WALL_HEIGHT, c.z, 2, WALL_WIDTH * 0.25, 0.3, WALL_WIDTH * 0.25, 0.01);
            }
            if (now % 10 == 0) {
                level.playSound(null, wall.centre().x, wall.centre().y, wall.centre().z, SoundEvents.FIRE_AMBIENT,
                        SoundSource.PLAYERS, 1.0F, 0.8F);
            }
            if (now % 5 == 0) {
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(wall.owner());
                Set<UUID> paid = new HashSet<>();
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, wall.box())) {
                    if (owner != null && (e == owner || !FantasticFour.mayHurt(owner, e))) {
                        continue;
                    }
                    if (owner == null) {
                        BeamFire.ignite(e, 6);
                        continue;
                    }
                    // (3.32.1, Yuval) no shield lets it by: not one held up to the flames, nor a dome (from the wall's side or his)
                    Vec3 flames = wall.nearest(e);
                    if (FireStops.guarded(e, flames) || FireStops.walled(owner, flames, e, WALL_DAMAGE, paid)
                            || owner.level() == level && Shelters.forceAgainst(level, Shelters.middle(owner), Shelters.middle(e)) != null) {
                        continue;
                    }
                    FireStops.burn(e, FantasticFour.hurt(owner, e, net.minecraft.world.damagesource.DamageTypes.IN_FIRE, WALL_DAMAGE, null), 6);
                }
            }
        }
    }

    // ---- N: the Supernova ----

    public static boolean supernova(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.TORCH_NOVA) || !data.isReady(HeroAbility.TORCH_NOVA, now)) {
            return false;
        }
        data.startCooldown(HeroAbility.TORCH_NOVA, now, NOVA_COOLDOWN);
        ServerLevel level = player.serverLevel();
        Vec3 c = player.position().add(0, player.getBbHeight() * 0.5, 0);
        Set<UUID> paid = new HashSet<>();
        List<AABB> safe = new ArrayList<>(); // (where whoever a shield saved stands: no fire is laid under them)
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(NOVA_RADIUS))) {
            if (!FantasticFour.mayHurt(player, e)) {
                continue;
            }
            double d = e.position().add(0, e.getBbHeight() * 0.5, 0).distanceTo(c);
            if (d > NOVA_RADIUS) {
                continue;
            }
            float amount = (float) (NOVA_DAMAGE * (1.0 - 0.6 * d / NOVA_RADIUS));
            // (3.32.1, Yuval) the ring breaks on every dome and wall, and on a shield held up to it
            if (FireStops.walled(player, c, e, amount, paid)) {
                continue;
            }
            boolean landed = FantasticFour.hurt(player, e, com.kolodkingal.enhanced.registry.ModDamageTypes.SOLAR_BEAM, amount, null);
            FireStops.burn(e, landed, 8);
            if (landed) {
                FantasticFour.push(e, c, 1.6, 0.5, player);
            } else {
                safe.add(e.getBoundingBox().inflate(0.6));
            }
        }
        // The ground round him catches fire, in a ring.
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            int placed = 0;
            for (int i = 0; i < 90 && placed < 40; i++) {
                double angle = level.random.nextDouble() * Mth.TWO_PI;
                double r = 3.0 + level.random.nextDouble() * (NOVA_RADIUS - 3.0);
                BlockPos ground = groundBelow(level, BlockPos.containing(c.x + Math.cos(angle) * r, c.y + 2, c.z + Math.sin(angle) * r), 8);
                if (ground != null && safe.stream().noneMatch(box -> box.contains(Vec3.atCenterOf(ground.above())))
                        && BeamFire.place(player, level, ground.above())) {
                    placed++;
                }
            }
        }
        for (int ring = 1; ring <= 4; ring++) {
            double r = NOVA_RADIUS * ring / 4.0;
            int n = (int) (r * 8);
            for (int i = 0; i < n; i++) {
                double angle = Mth.TWO_PI * i / n;
                level.sendParticles(ParticleTypes.FLAME, c.x + Math.cos(angle) * r, c.y, c.z + Math.sin(angle) * r, 1, 0.1, 0.4, 0.1, 0.02);
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.7F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 2.0F, 0.5F);
        FantasticFour.fx(player, FantasticFxPayload.NOVA, c, Vec3.ZERO, (int) NOVA_RADIUS, 0);
        // Spent: his powers rest, his flame goes out; he floats down instead of falling.
        REST_UNTIL.put(player.getUUID(), now + REST_TICKS);
        FLAME_UNTIL.remove(player.getUUID());
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, REST_TICKS + 40, 0, true, false, true));
        player.displayClientMessage(Component.translatable("message.enhanced.torch.spent", REST_TICKS / 20)
                .withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        // Jim Hammond's parts: the beam, the fireballs, the immunity, the flames while he flies.
        // (3.34.5: a custom hero with abilities of both Torches has had them ticked with Jim's own)
        if (data.power() != Power.CUSTOM || !data.acts(Power.JIM_HAMMOND)) {
            PowerTicker.heroTick(Power.JIM_HAMMOND, player, data);
        }
        boolean resting = resting(player, now);
        if (resting && player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        Long until = FLAME_UNTIL.get(player.getUUID());
        boolean flames = !resting && !"human".equals(data.variant()) && !player.isSpectator()
                && (player.getAbilities().flying || data.is(Live.BEAM_FIRING) || until != null && now < until);
        if (data.has(HeroAbility.TORCH_FLAME_ON) && data.is(Live.JIM_FLAMING) != flames) {
            data.set(Live.JIM_FLAMING, flames);
        }
        if (data.is(Live.ICEMAN_THERMAL) && (player.tickCount % 100 == 0 || !player.hasEffect(MobEffects.NIGHT_VISION))) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, false));
        }
    }

    static void endAll(ServerPlayer player, PowerData data) {
        PowerTicker.heroEnd(Power.JIM_HAMMOND, player, data);
        if (data.is(Live.ICEMAN_THERMAL)) {
            data.set(Live.ICEMAN_THERMAL, false);
            dropNightVision(player);
        }
        data.set(Live.JIM_FLAMING, false);
        forget(player.getUUID());
    }

    static void forget(UUID player) {
        FLAME_UNTIL.remove(player);
        REST_UNTIL.remove(player);
    }

    static void clear() {
        WALLS.clear();
        FLAME_UNTIL.clear();
        REST_UNTIL.clear();
    }

    /** The first solid block at or below {@code from} within {@code down} blocks, or null. */
    static BlockPos groundBelow(ServerLevel level, BlockPos from, int down) {
        BlockPos pos = from;
        for (int i = 0; i <= down; i++) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.canBeReplaced()) {
                return pos;
            }
            pos = pos.below();
        }
        return null;
    }
}
