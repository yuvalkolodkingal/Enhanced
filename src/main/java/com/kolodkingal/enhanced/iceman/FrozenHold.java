package com.kolodkingal.enhanced.iceman;

import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.network.IcemanFxPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModEffects;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * (3.21.2) What holds a creature frozen in Iceman's ice, every tick of the {@code frozen} effect (on the server): it stays
 * where it was frozen, and as it was. It cannot walk, jump (a rabbit's or a slime's own leap included) or be carried along;
 * it can only fall, if it was frozen in the air. It keeps the way it faced. (Striking and using things is refused by the
 * effect's rules in {@code ThanosEvents}.)
 *
 * <p>A hero with superpowers (Thor, the Hulk, anyone with a power) is still held, but his powers answer: every ability he
 * uses goes into the ice round him ({@link #strike}) instead of out into the world, and when he has thrown enough at it
 * ({@code freezeBreakHealth}, about 30) it breaks and he is free. Those without powers wait for it to melt.
 */
public final class FrozenHold {
    /** Where and how each frozen creature was frozen, and what is left of its ice. */
    private static final class Anchor {
        double x;
        double y;
        double z;
        final float yRot;
        final float xRot;
        final float head;
        final float body;
        long seen;
        float ice;

        Anchor(LivingEntity e, long now) {
            x = e.getX();
            y = e.getY();
            z = e.getZ();
            yRot = e.getYRot();
            xRot = e.getXRot();
            head = e.getYHeadRot();
            body = e.yBodyRot;
            seen = now;
            ice = IcemanConfig.FREEZE_BREAK_HEALTH.get().floatValue();
        }
    }

    private static final Map<LivingEntity, Anchor> HELD = new WeakHashMap<>();

    /** A player may drift this far (blocks) from where he was frozen before he is put back (his client holds him too). */
    private static final double PLAYER_SLACK = 0.3;

    private FrozenHold() {
    }

    /** One tick of the frozen effect: back where it was frozen, still, facing as it did. */
    public static void hold(LivingEntity e) {
        if (!(e.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        Anchor a = HELD.get(e);
        if (a == null || now - a.seen > 2) {
            a = new Anchor(e, now);
            HELD.put(e, a);
        }
        a.seen = now;
        // (3.23.1, Yuval: fire melts ice) in fire or lava, its ice melts at once; a hero whose body burns (the Human Torch
        // flaming, the Phoenix ablaze) melts his from inside, a part every half second. (Not the sun's burning of the
        // undead: the ice keeps the sun off them.)
        if (e.isInLava() || inFire(e)) {
            melt(e);
            return;
        }
        if (now % 10 == 0 && burns(e)) {
            strike(e, HEAT_MELT);
            if (!e.hasEffect(ModEffects.FROZEN)) {
                return;
            }
        }
        // it may fall (frozen in the air), never rise
        if (e.getY() < a.y) {
            a.y = e.getY();
        }
        Vec3 v = e.getDeltaMovement();
        e.setDeltaMovement(0, Math.min(0.0, v.y), 0);
        e.setJumping(false);
        e.setSprinting(false);
        double drift = Math.max(Math.abs(e.getX() - a.x), Math.abs(e.getZ() - a.z));
        boolean rose = e.getY() > a.y + 0.01;
        if (e instanceof ServerPlayer player) {
            if (drift > PLAYER_SLACK || e.getY() > a.y + 0.5) {
                player.teleportTo(level, a.x, a.y, a.z, player.getYRot(), player.getXRot());
            }
            return;
        }
        if (drift > 0.001 || rose) {
            e.setPos(a.x, Math.min(e.getY(), a.y), a.z);
            e.hurtMarked = true;
        }
        e.setYRot(a.yRot);
        e.setXRot(a.xRot);
        e.setYHeadRot(a.head);
        e.yBodyRot = a.body;
        if (e instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.getMoveControl().setWantedPosition(a.x, a.y, a.z, 0.0);
        }
    }

    /**
     * After a held creature's own tick: whatever its tick did (a rabbit's or a slime's leap, a push of its AI) is undone
     * at once, so it does not hop and snap back.
     */
    public static void afterTick(net.minecraft.world.entity.Entity e) {
        if (e instanceof LivingEntity l && !(l instanceof Player) && !l.level().isClientSide() && HELD.containsKey(l)
                && l.hasEffect(ModEffects.FROZEN)) {
            hold(l);
        }
    }

    /** Whether this player has superpowers: his abilities answer while he is frozen, into the ice. */
    public static boolean powered(Player player) {
        return Powers.get(player).power() != Power.NONE;
    }

    /** What is left of the ice round this creature (0 if it is not held). */
    public static float iceLeft(LivingEntity e) {
        Anchor a = HELD.get(e);
        return a == null ? 0.0F : a.ice;
    }

    /**
     * An ability key of a frozen player. A hero with superpowers throws it at the ice round him (it breaks a part, {@code
     * freezeBreakHit}); one without has nothing to throw. Either way the ability does not go out into the world.
     *
     * @return true: the key is taken (always, while he is frozen)
     */
    public static boolean key(ServerPlayer player) {
        if (powered(player)) {
            strike(player, IcemanConfig.FREEZE_BREAK_HIT.get().floatValue());
        }
        return true;
    }

    /** A frozen hero throws {@code amount} of power at the ice round him: it cracks, and at nothing it breaks. */
    public static void strike(LivingEntity e, float amount) {
        if (!e.hasEffect(ModEffects.FROZEN) || !(e.level() instanceof ServerLevel level) || amount <= 0.0F) {
            return;
        }
        Anchor a = HELD.get(e);
        if (a == null) {
            a = new Anchor(e, level.getGameTime());
            HELD.put(e, a);
        }
        a.ice -= amount;
        double y = e.getY() + e.getBbHeight() * 0.5;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), e.getX(), y, e.getZ(),
                a.ice > 0.0F ? 14 : 50, e.getBbWidth() * 0.5, e.getBbHeight() * 0.4, e.getBbWidth() * 0.5, 0.15);
        if (a.ice > 0.0F) {
            level.playSound(null, e.getX(), y, e.getZ(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 1.2F, 0.6F);
            if (e instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("message.enhanced.iceman.ice_cracks",
                        Mth.ceil(a.ice), Mth.ceil(IcemanConfig.FREEZE_BREAK_HEALTH.get())), true);
            }
            return;
        }
        breakFree(e);
    }

    /** The ice round this creature breaks: it is free. */
    public static void breakFree(LivingEntity e) {
        HELD.remove(e);
        e.removeEffect(ModEffects.FROZEN);
        if (e.level() instanceof ServerLevel level) {
            double y = e.getY() + e.getBbHeight() * 0.5;
            level.playSound(null, e.getX(), y, e.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.6F, 0.7F);
            // (the ice round it is gone for everyone: frozen for no more ticks)
            Net.sendToPlayersNear(level, null, e.getX(), e.getY(), e.getZ(), 96, new IcemanFxPayload(IcemanFxPayload.FREEZE,
                    e.getId(), e.position(), e.position(), 0, 0));
            Vec3 at = new Vec3(e.getX(), y, e.getZ());
            Net.sendToPlayersNear(level, null, at.x, at.y, at.z, 96, new IcemanFxPayload(IcemanFxPayload.SHATTER, e.getId(), at, at, 0,
                    (int) Math.round(Math.max(1.0, e.getBbHeight()) * 10.0)));
        }
        if (e instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("message.enhanced.iceman.ice_breaks"), true);
        }
    }

    /** What a burning hero's heat melts of the ice round him every half second (the ice is {@code freezeBreakHealth}). */
    public static final float HEAT_MELT = 5.0F;

    /** Whether the creature stands in fire (a fire, soul fire or a lit campfire in its box). */
    static boolean inFire(LivingEntity e) {
        net.minecraft.world.phys.AABB box = e.getBoundingBox().deflate(0.001);
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(
                net.minecraft.core.BlockPos.containing(box.minX, box.minY, box.minZ),
                net.minecraft.core.BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (IceWorks.hot(e.level().getBlockState(pos)) && !e.level().getBlockState(pos).is(Blocks.MAGMA_BLOCK)) {
                return true;
            }
        }
        return false;
    }

    /** Whether this creature's own body burns: the Human Torch flaming, the Phoenix ablaze. */
    public static boolean burns(LivingEntity e) {
        if (!(e instanceof Player p)) {
            return false;
        }
        PowerData data = Powers.get(p);
        return data.is(com.kolodkingal.enhanced.power.Live.JIM_FLAMING) || data.is(com.kolodkingal.enhanced.power.Live.PHOENIX_BLAZE);
    }

    /** (3.23.1) Fire melts the ice round this creature: it is free, in a hiss of steam. */
    public static void melt(LivingEntity e) {
        if (!e.hasEffect(ModEffects.FROZEN)) {
            return;
        }
        breakFree(e);
        if (e.level() instanceof ServerLevel level) {
            double y = e.getY() + e.getBbHeight() * 0.5;
            level.playSound(null, e.getX(), y, e.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.CLOUD, e.getX(), y, e.getZ(), 16, e.getBbWidth() * 0.5, e.getBbHeight() * 0.4,
                    e.getBbWidth() * 0.5, 0.03);
        }
    }

    /** A new freeze: the creature is held from where it is now, with its ice whole. */
    public static void fresh(LivingEntity e) {
        HELD.remove(e);
    }

    public static void clear() {
        HELD.clear();
    }
}
