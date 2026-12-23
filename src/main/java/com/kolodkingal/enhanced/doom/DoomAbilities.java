package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AgathaAbilities;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Telekinesis;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.multiverse.UniverseTravel;
import com.kolodkingal.enhanced.network.DoomFxPayload;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Doctor Doom as a hero (Power.DOCTOR_DOOM, 3.29), the keys Yuval and Eilon asked for and nothing else:
 * <ul>
 * <li>R: ten orbs of dark magic pour from his raised hand ({@link DoomMagic#orbs}); Sneak + R: the Mystic Energy
 * Barrage, both hands out, a torrent of green-black bolts whose strike rots ({@link DoomMagic#barrage}).</li>
 * <li>G: flight; Sneak + G: the magic blade round his right hand (a toggle: his blows are its slashes).</li>
 * <li>V: Magic Throw (the shared telekinesis in his magic, {@link Telekinesis.Mode#DOOM}: press to take a block or a
 * creature, press again to throw it); Sneak + V: the multiverse, his own green portals ({@link UniverseTravel#CHAOS}).</li>
 * <li>B (held): the mystic shield, one way, where he looks; Sneak + B: the giant dome ({@link DoomMagic#dome}).</li>
 * <li>N: his three witches ({@link DoomWitchEntity#spawnTrio}); Sneak + N: the Dark Rune Trap ({@link DoomMagic#runeTrap}).</li>
 * <li>Y: power absorption: (3.29.3) only the power of a player caught in his Dark Rune Trap ({@link #trapped}); the
 * victim is drained longer than Agatha drains, and Doom's magic grows stronger for a while ({@link #boost}).</li>
 * <li>His armour (body): netherite's protection and more strength, and a mind no telepath reads or takes
 * ({@link DoomsMind}).</li>
 * </ul>
 */
public final class DoomAbilities {
    /** R: ten orbs, each this hard; the cooldown between volleys. */
    public static final int ORB_COUNT = 10;
    public static final float ORB_DAMAGE = 3.5F;
    static final int ORB_COOLDOWN = 30;
    static final int CAST_TICKS = ORB_COUNT * DoomMagic.ORB_GAP + 8;
    /** Sneak + R: each great bolt's blow, and the rest after it. */
    public static final float BARRAGE_DAMAGE = 6.0F;
    static final int BARRAGE_COOLDOWN = 120;
    /** The blade: the extra blow of his slashes, and the sweep of its arc round the one struck. */
    public static final float BLADE_BONUS = 9.0F;
    static final float BLADE_SWEEP = 0.6F;
    /** B: the shield's strength, how fast it forms, and its rest after it shatters. */
    public static final float SHIELD_STRENGTH = 80.0F;
    static final int SHIELD_WIND_UP = 5;
    static final int SHIELD_BROKEN_COOLDOWN = 100;
    /** The cosine of half the cone the shield guards round his look (it is one-way: what comes from behind passes). */
    public static final double SHIELD_CONE = Math.cos(Math.toRadians(75));
    /** Sneak + B: how long the dome stands, and its rest. */
    public static final int DOME_TICKS = 300;
    /** (3.29.3, Yuval) 27 seconds, from when the dome goes down (its time is up, it breaks, or he lowers it). */
    public static final int DOME_COOLDOWN = 540;
    /** N: how long his witches stay, and the rest after he summons them. */
    public static final int WITCH_TICKS = 1200;
    static final int WITCH_COOLDOWN = 600;
    static final int SUMMON_TICKS = 30;
    /** Sneak + N: the rest after the runes. */
    static final int RUNE_COOLDOWN = 240;
    /** Y: how long a power used on him stays his to take, how long its owner is drained (Agatha: 200), his boost. */
    public static final int SEEN_TICKS = 600;
    public static final int DRAIN_TICKS = 400;
    public static final int EMPOWER_TICKS = 600;
    public static final int MAX_STACKS = 3;
    public static final float BOOST_PER_STACK = 0.3F;
    static final int ABSORB_COOLDOWN = 300;
    static final double ABSORB_RANGE = 32.0;
    /** His armour: netherite's (20 armour, 12 toughness, 0.4 knockback resistance) and the strength of his gauntlets. */
    public static final double ARMOR = 20.0;
    public static final double TOUGHNESS = 12.0;
    public static final double STEADY = 0.4;
    public static final double STRENGTH = 6.0;

    private static final ResourceLocation ARMOR_ID = Enhanced.id("doom_armor");
    private static final ResourceLocation TOUGHNESS_ID = Enhanced.id("doom_toughness");
    private static final ResourceLocation STEADY_ID = Enhanced.id("doom_steady");
    private static final ResourceLocation STRENGTH_ID = Enhanced.id("doom_strength");

    /** Until when each of his timed states lasts (game time). */
    private static final Map<UUID, EnumMap<Live, Long>> UNTIL = new HashMap<>();
    /** His own rests for the Sneak abilities (the HUD's key bars show the plain ones'). */
    private static final Map<UUID, EnumMap<HeroAbility, Long>> RESTS = new HashMap<>();
    /** Doom -> the players whose power was used on him, and when. */
    private static final Map<UUID, Map<UUID, Long>> SEEN = new ConcurrentHashMap<>();
    /** Any caster (the hero, the boss) -> until when his magic is empowered, and by how many absorbed powers. */
    private static final Map<UUID, long[]> EMPOWERED = new ConcurrentHashMap<>();

    private DoomAbilities() {
    }

    // ------------------------------------------------------------------------------------------------------------
    // Keys

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        long now = player.level().getGameTime();
        switch (ability) {
            case 1 -> {
                if (down) {
                    if (alt) {
                        barrage(player, data, now);
                    } else {
                        orbs(player, data, now);
                    }
                }
            }
            case 2 -> {
                if (down) {
                    if (alt) {
                        blade(player, data);
                    } else {
                        PowerTicker.toggleFlight(player);
                    }
                }
            }
            case 3 -> {
                if (down) {
                    if (alt && !Telekinesis.isHolding(player)) {
                        portal(player);
                    } else {
                        Telekinesis.press(player, Telekinesis.Mode.DOOM, false);
                    }
                }
            }
            case 4 -> {
                if (alt && down) {
                    dome(player, data, now);
                } else if (!alt || !down) {
                    shield(player, data, down, now);
                }
            }
            case 5 -> {
                if (down) {
                    if (alt) {
                        runes(player, data, now);
                    } else {
                        witches(player, data, now);
                    }
                }
            }
            case 6 -> {
                if (down) {
                    absorb(player, data, now);
                }
            }
            default -> {
            }
        }
    }

    // ---- R / Sneak + R ----

    static void orbs(ServerPlayer player, PowerData data, long now) {
        if (!data.isReady(HeroAbility.DOOM_ORBS, now)) {
            return;
        }
        data.startCooldown(HeroAbility.DOOM_ORBS, now, ORB_COOLDOWN);
        timed(player, data, Live.DOOM_CASTING, now, CAST_TICKS);
        DoomMagic.orbs(player, DoomMagic.aimed(player, DoomMagic.REACH), ORB_COUNT, ORB_DAMAGE, DoomMagic.DOOM_GREEN);
        pay(player, 1.0F);
    }

    static void barrage(ServerPlayer player, PowerData data, long now) {
        if (!rested(player, HeroAbility.DOOM_BARRAGE, now)) {
            return;
        }
        rest(player, HeroAbility.DOOM_BARRAGE, now, BARRAGE_COOLDOWN);
        timed(player, data, Live.DOOM_BARRAGE, now, DoomMagic.BARRAGE_TICKS + 6);
        DoomMagic.barrage(player, DoomMagic.aimed(player, DoomMagic.REACH), BARRAGE_DAMAGE, DoomMagic.DOOM_GREEN);
        pay(player, 3.0F);
    }

    // ---- Sneak + G: the blade ----

    static void blade(ServerPlayer player, PowerData data) {
        boolean on = !data.is(Live.DOOM_BLADE);
        data.set(Live.DOOM_BLADE, on);
        ServerLevel level = player.serverLevel();
        Vec3 hand = DoomMagic.hand(player);
        // a quick spark of green where the blade leaves his fist (small: in his own first person the fist is right before his eyes)
        level.sendParticles(new EnergyParticleOptions(DoomMagic.DOOM_GREEN, 0.6F), hand.x, hand.y, hand.z, 10, 0.12, 0.12, 0.12, 0.06);
        level.sendParticles(ParticleTypes.SMOKE, hand.x, hand.y, hand.z, 3, 0.08, 0.08, 0.08, 0.01);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                SoundSource.PLAYERS, 0.8F, on ? 1.6F : 1.2F);
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.doom.blade.on" : "message.enhanced.doom.blade.off")
                .withStyle(s -> s.withColor(DoomMagic.DOOM_GREEN)), true);
    }

    /** Whether his blows are the blade's now. */
    public static boolean bladeOn(Player player) {
        PowerData data = Powers.get(player);
        return data.has(HeroAbility.DOOM_BLADE) && data.is(Live.DOOM_BLADE); // (3.34.5: a custom hero's too)
    }

    // ---- Sneak + V: the multiverse ----

    static void portal(ServerPlayer player) {
        if (player.isSpectator()) {
            return;
        }
        UniverseTravel.open(player, UniverseTravel.CHAOS, null);
        timed(player, Powers.get(player), Live.DOOM_CASTING, player.level().getGameTime(), 16);
        DoomMagic.fx(player.serverLevel(), player.getId(), DoomFxPayload.CAST, player.position(), Vec3.ZERO, 30, 1);
    }

    // ---- B / Sneak + B ----

    static void shield(ServerPlayer player, PowerData data, boolean down, long now) {
        if (!down) {
            if (data.chaosShieldActive()) {
                data.setChaosShieldActive(false);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5F, 1.6F);
            }
            return;
        }
        if (data.chaosShieldActive() || !data.isReady(HeroAbility.DOOM_SHIELD, now)) {
            return;
        }
        data.raiseChaosShield(now, SHIELD_WIND_UP, SHIELD_STRENGTH);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.AGATHA_SHIELD_UP.get(), SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    /** Whether his one-way shield is up now. */
    public static boolean shieldUp(Player player) {
        PowerData data = Powers.get(player);
        return data.has(HeroAbility.DOOM_SHIELD) && data.chaosShieldUp(player.level().getGameTime());
    }

    /** Whether the shield faces what comes from {@code from} (it guards the cone round his look). */
    public static boolean facing(Player player, Vec3 from) {
        Vec3 to = from.subtract(player.getEyePosition());
        if (to.lengthSqr() < 1.0E-6) {
            return true;
        }
        Vec3 look = player.getLookAngle();
        return to.normalize().dot(look) >= SHIELD_CONE;
    }

    /** The shield takes a blow of {@code amount}: it shatters when it has taken its strength. */
    static void shieldTakes(ServerPlayer player, PowerData data, float amount, Vec3 at) {
        float left = data.shieldStrength() - amount;
        ServerLevel level = player.serverLevel();
        if (left <= 0.0F) {
            data.setChaosShieldActive(false);
            data.setShieldStrength(0.0F);
            data.startCooldown(HeroAbility.DOOM_SHIELD, level.getGameTime(), SHIELD_BROKEN_COOLDOWN);
            DoomMagic.fx(level, player.getId(), DoomFxPayload.SHIELD_HIT, at, player.getEyePosition(), 1, DoomMagic.DOOM_GREEN);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, 0.5F);
            player.displayClientMessage(Component.translatable("message.enhanced.doom.shield_broken").withStyle(ChatFormatting.RED), true);
            return;
        }
        data.setShieldStrength(left);
        DoomMagic.fx(level, player.getId(), DoomFxPayload.SHIELD_HIT, at, player.getEyePosition(), 0, DoomMagic.DOOM_GREEN);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    static void dome(ServerPlayer player, PowerData data, long now) {
        if (DoomMagic.domeUp(player)) {
            DoomMagic.endDome(player);
            data.set(Live.DOOM_DOME, false);
            rest(player, HeroAbility.DOOM_DOME, now, DOME_COOLDOWN);
            return;
        }
        if (!rested(player, HeroAbility.DOOM_DOME, now)) {
            return;
        }
        rest(player, HeroAbility.DOOM_DOME, now, DOME_TICKS + DOME_COOLDOWN);
        DoomMagic.dome(player, DOME_TICKS);
        data.set(Live.DOOM_DOME, true);
        timed(player, data, Live.DOOM_CASTING, now, 14);
        pay(player, 3.0F);
    }

    // ---- N / Sneak + N ----

    static void witches(ServerPlayer player, PowerData data, long now) {
        if (!data.isReady(HeroAbility.DOOM_WITCHES, now)) {
            return;
        }
        data.startCooldown(HeroAbility.DOOM_WITCHES, now, WITCH_COOLDOWN);
        DoomWitchEntity.dismissOf(player.serverLevel(), player);
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 at = player.position().add(look.scale(2.5));
        for (DoomWitchEntity witch : DoomWitchEntity.spawnTrio(player.serverLevel(), player, at)) {
            witch.setLifetime(WITCH_TICKS);
        }
        timed(player, data, Live.DOOM_SUMMONING, now, SUMMON_TICKS);
        pay(player, 4.0F);
        player.displayClientMessage(Component.translatable("message.enhanced.doom.witches").withStyle(s -> s.withColor(DoomMagic.DOOM_GREEN)), true);
    }

    static void runes(ServerPlayer player, PowerData data, long now) {
        if (!rested(player, HeroAbility.DOOM_RUNES, now)) {
            return;
        }
        rest(player, HeroAbility.DOOM_RUNES, now, RUNE_COOLDOWN);
        Vec3 center = AgathaAbilities.runeCenter(player);
        DoomMagic.runeTrap(player, center, DoomSpellEntity.RUNE_RADIUS, DoomSpellEntity.RUNE_TICKS);
        timed(player, data, Live.DOOM_CASTING, now, 16);
        pay(player, 3.0F);
    }

    // ---- Y: power absorption ----

    /** {@code attacker} used a power on Doom just now: for {@link #SEEN_TICKS} ticks Y may take it. */
    public static void seen(LivingEntity doom, ServerPlayer attacker) {
        if (attacker == doom || Powers.get(attacker).power() == Power.NONE) {
            return;
        }
        SEEN.computeIfAbsent(doom.getUUID(), k -> new ConcurrentHashMap<>()).put(attacker.getUUID(), doom.level().getGameTime());
    }

    /** Whether {@code attacker}'s power was used on Doom in the last {@link #SEEN_TICKS} ticks. */
    public static boolean hasSeen(LivingEntity doom, Player attacker) {
        Map<UUID, Long> seen = SEEN.get(doom.getUUID());
        Long at = seen == null ? null : seen.get(attacker.getUUID());
        return at != null && doom.level().getGameTime() - at <= SEEN_TICKS;
    }

    /** (3.29.3) Whether {@code victim} stands in {@code doom}'s Dark Rune Trap now. */
    public static boolean trapped(LivingEntity doom, LivingEntity victim) {
        DoomSpellEntity runes = DoomSpellEntity.of(doom, DoomSpellEntity.RUNES);
        if (runes == null || runes.level() != victim.level() || victim == doom || !victim.isAlive()) {
            return false;
        }
        double dx = victim.getX() - runes.getX();
        double dz = victim.getZ() - runes.getZ();
        double dy = victim.getY() - runes.getY();
        double r = runes.radius();
        return dx * dx + dz * dz <= r * r && dy > -3.0 && dy < 6.0;
    }

    /** The nearest player with a power in {@code doom}'s rune trap, or null. */
    @Nullable
    static ServerPlayer nearestTrapped(ServerPlayer doom) {
        ServerPlayer best = null;
        double bestD = Double.MAX_VALUE;
        for (ServerPlayer p : doom.serverLevel().players()) {
            if (p != doom && !p.isSpectator() && Powers.get(p).power() != Power.NONE && trapped(doom, p)) {
                double d = p.distanceToSqr(doom);
                if (d < bestD) {
                    bestD = d;
                    best = p;
                }
            }
        }
        return best;
    }

    /**
     * Y: Doom takes the power of the player he looks at, if that power was used on him lately. Returns whether he took it.
     */
    public static boolean absorb(ServerPlayer player, PowerData data, long now) {
        if (!rested(player, HeroAbility.DOOM_ABSORB, now)) {
            long left = RESTS.get(player.getUUID()).get(HeroAbility.DOOM_ABSORB) - now;
            player.displayClientMessage(Component.translatable("message.enhanced.doom.absorb.wait", (left + 19) / 20), true);
            return false;
        }
        // (3.29.3, Yuval) he steals a power only from one caught in his Dark Rune Trap: the one he looks at, or else the
        // nearest one in it
        LivingEntity aimed = DoomMagic.aimed(player, ABSORB_RANGE);
        ServerPlayer victim = aimed instanceof ServerPlayer p && trapped(player, p) ? p : nearestTrapped(player);
        if (victim == null) {
            player.displayClientMessage(Component.translatable(aimed instanceof ServerPlayer p
                    ? "message.enhanced.doom.absorb.unseen" : "message.enhanced.doom.absorb.nothing",
                    aimed == null ? "" : aimed.getDisplayName()), true);
            return false;
        }
        ServerLevel level = player.serverLevel();
        victim.addEffect(new MobEffectInstance(ModEffects.DRAINED, DRAIN_TICKS, 0, false, true, true), player);
        victim.displayClientMessage(Component.translatable("message.enhanced.doom.absorb.you", player.getDisplayName())
                .withStyle(s -> s.withColor(DoomMagic.DOOM_GREEN)), true);
        SEEN.getOrDefault(player.getUUID(), Map.of()).remove(victim.getUUID());
        int stacks = empower(player, EMPOWER_TICKS);
        data.set(Live.DOOM_EMPOWERED, true);
        timed(player, data, Live.DOOM_EMPOWERED, now, EMPOWER_TICKS);
        timed(player, data, Live.DOOM_CASTING, now, 30);
        player.heal(6.0F);
        rest(player, HeroAbility.DOOM_ABSORB, now, ABSORB_COOLDOWN);
        pay(player, 2.0F);
        Vec3 at = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
        DoomMagic.fx(level, player.getId(), DoomFxPayload.DRAIN, at, player.getEyePosition(), victim.getId(), 40);
        level.playSound(null, at.x, at.y, at.z, ModSounds.AGATHA_DRAIN.get(), SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.8F, 0.6F);
        player.displayClientMessage(Component.translatable("message.enhanced.doom.absorb.done", victim.getDisplayName(),
                Powers.get(victim).power().displayName(), stacks).withStyle(s -> s.withColor(DoomMagic.DOOM_GREEN)), true);
        return true;
    }

    /**
     * Empowers a caster's dark magic for {@code ticks} by one more absorbed power (at most {@link #MAX_STACKS}); returns
     * how many he holds now. The court's boss may call it too.
     */
    public static int empower(LivingEntity caster, int ticks) {
        long now = caster.level().getGameTime();
        long[] e = EMPOWERED.get(caster.getUUID());
        int stacks = e != null && e[0] > now ? (int) Math.min(MAX_STACKS, e[1] + 1) : 1;
        EMPOWERED.put(caster.getUUID(), new long[]{now + ticks, stacks});
        return stacks;
    }

    /** How many absorbed powers empower this caster now (0: none). */
    public static int stacks(LivingEntity caster) {
        long[] e = EMPOWERED.get(caster.getUUID());
        return e != null && e[0] > caster.level().getGameTime() ? (int) e[1] : 0;
    }

    /** The factor of a caster's dark magic: 1, more for each power he absorbed lately. */
    public static float boost(LivingEntity caster) {
        return 1.0F + BOOST_PER_STACK * stacks(caster);
    }

    // ------------------------------------------------------------------------------------------------------------
    // Body, tick, end

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean on = data.has(HeroAbility.DOOM_ARMOR);
        setModifier(player, Attributes.ARMOR, ARMOR_ID, ARMOR, on);
        setModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID, TOUGHNESS, on);
        setModifier(player, Attributes.KNOCKBACK_RESISTANCE, STEADY_ID, STEADY, on);
        setModifier(player, Attributes.ATTACK_DAMAGE, STRENGTH_ID, STRENGTH, on);
    }

    static void tick(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        EnumMap<Live, Long> until = UNTIL.get(player.getUUID());
        if (until != null) {
            for (Iterator<Map.Entry<Live, Long>> it = until.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<Live, Long> entry = it.next();
                if (now >= entry.getValue()) {
                    data.set(entry.getKey(), false);
                    it.remove();
                }
            }
        }
        if (data.is(Live.DOOM_EMPOWERED) && stacks(player) == 0) {
            data.set(Live.DOOM_EMPOWERED, false);
        }
        boolean dome = DoomMagic.domeUp(player);
        if (data.is(Live.DOOM_DOME) != dome) {
            data.set(Live.DOOM_DOME, dome);
            if (!dome) {
                rest(player, HeroAbility.DOOM_DOME, now, DOME_COOLDOWN); // (3.29.3) its 27 s start when it goes down
            }
        }
        if (data.chaosShieldActive() && data.has(HeroAbility.DOOM_SHIELD) && now % 20 == 0) {
            pay(player, 0.3F);
        }
        // A player's telekinesis holding him is a power used on him.
        ServerPlayer holder = Telekinesis.holderOf(player);
        if (holder != null) {
            seen(player, holder);
        }
        if (data.is(Live.DOOM_EMPOWERED) && now % 4 == 0) {
            player.serverLevel().sendParticles(new EnergyParticleOptions(DoomMagic.DOOM_GREEN, 0.9F), player.getX(), player.getY() + 1.0,
                    player.getZ(), 2, 0.35, 0.6, 0.35, 0.02);
        }
    }

    static void endAll(ServerPlayer player, PowerData data) {
        for (Live state : new Live[]{Live.DOOM_CASTING, Live.DOOM_BARRAGE, Live.DOOM_DOME, Live.DOOM_BLADE, Live.DOOM_SUMMONING,
                Live.DOOM_EMPOWERED}) {
            data.set(state, false);
        }
        if (data.chaosShieldActive()) {
            data.setChaosShieldActive(false);
        }
        DoomMagic.endDome(player);
        DoomWitchEntity.dismissOf(player.serverLevel(), player);
        setModifier(player, Attributes.ARMOR, ARMOR_ID, 0, false);
        setModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID, 0, false);
        setModifier(player, Attributes.KNOCKBACK_RESISTANCE, STEADY_ID, 0, false);
        setModifier(player, Attributes.ATTACK_DAMAGE, STRENGTH_ID, 0, false);
        forget(player.getUUID());
    }

    static void forget(UUID id) {
        UNTIL.remove(id);
        RESTS.remove(id);
        SEEN.remove(id);
        EMPOWERED.remove(id);
    }

    static void clear() {
        UNTIL.clear();
        RESTS.clear();
        SEEN.clear();
        EMPOWERED.clear();
    }

    // ------------------------------------------------------------------------------------------------------------
    // Shared helpers (the witch's keys use them too)

    static void timed(ServerPlayer player, PowerData data, Live state, long now, int ticks) {
        data.set(state, true);
        UNTIL.computeIfAbsent(player.getUUID(), k -> new EnumMap<>(Live.class)).merge(state, now + ticks, Math::max);
    }

    static boolean rested(ServerPlayer player, HeroAbility ability, long now) {
        EnumMap<HeroAbility, Long> rests = RESTS.get(player.getUUID());
        Long until = rests == null ? null : rests.get(ability);
        return until == null || now >= until || player.isCreative();
    }

    static void rest(ServerPlayer player, HeroAbility ability, long now, int ticks) {
        RESTS.computeIfAbsent(player.getUUID(), k -> new EnumMap<>(HeroAbility.class)).put(ability, now + ticks);
    }

    /** Ticks left of a Sneak ability's rest (for the tests), 0 when ready. */
    public static long restLeft(Player player, HeroAbility ability) {
        EnumMap<HeroAbility, Long> rests = RESTS.get(player.getUUID());
        Long until = rests == null ? null : rests.get(ability);
        return until == null ? 0 : Math.max(0, until - player.level().getGameTime());
    }

    static void pay(ServerPlayer player, float exhaustion) {
        if (!player.isCreative()) {
            player.causeFoodExhaustion(exhaustion);
        }
    }

    private static void setModifier(LivingEntity entity, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean present) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        if (present) {
            if (existing == null || existing.amount() != amount) {
                instance.removeModifier(id);
                instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
            }
        } else if (existing != null) {
            instance.removeModifier(id);
        }
    }

    /** Who is Doctor Doom, or (3.34.5) has any of his abilities: for the events, which ask for each ability themselves. */
    @Nullable
    static ServerPlayer doom(LivingEntity e) {
        return e instanceof ServerPlayer player && Powers.get(player).acts(Power.DOCTOR_DOOM) ? player : null;
    }
}
