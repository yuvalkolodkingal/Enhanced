package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.DoomFxPayload;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A witch of Latveria as a hero (Power.DOOM_WITCH, 3.29): what Doom's Dark Book gives. R: orbs of dark magic (fewer than
 * Doom's); Sneak + R: the barrage (shorter than his); G: flight; V: she takes the shape of the creature or player she
 * looks at (looking at nothing: of an animal, to confuse whoever hunts her); Sneak + V: her own shape again. Her magic is
 * green and black, edged in her suit's colour ({@link DoomWitch#tint}).
 */
public final class DoomWitchAbilities {
    public static final int ORB_COUNT = 5;
    public static final float ORB_DAMAGE = 3.0F;
    static final int ORB_COOLDOWN = 30;
    public static final int BARRAGE_BOLTS = 4;
    public static final float BARRAGE_DAMAGE = 5.0F;
    static final int BARRAGE_COOLDOWN = 140;
    static final double SHIFT_RANGE = 24.0;
    /** The animals she becomes when she looks at nothing. */
    static final EntityType<?>[] ANIMALS = {EntityType.CAT, EntityType.FOX, EntityType.RABBIT, EntityType.WOLF, EntityType.PIG,
            EntityType.CHICKEN, EntityType.SHEEP, EntityType.COW};

    private DoomWitchAbilities() {
    }

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down) {
            return;
        }
        long now = player.level().getGameTime();
        switch (ability) {
            case 1 -> {
                int tint = DoomWitch.tint(player);
                if (alt) {
                    if (!DoomAbilities.rested(player, HeroAbility.WITCH_BARRAGE, now)) {
                        return;
                    }
                    DoomAbilities.rest(player, HeroAbility.WITCH_BARRAGE, now, BARRAGE_COOLDOWN);
                    DoomAbilities.timed(player, data, Live.DOOM_BARRAGE, now, BARRAGE_BOLTS * DoomMagic.BARRAGE_GAP + 12);
                    DoomMagic.barrage(player, DoomMagic.aimed(player, DoomMagic.REACH), BARRAGE_DAMAGE, tint, BARRAGE_BOLTS);
                    DoomAbilities.pay(player, 2.5F);
                } else {
                    if (!data.isReady(HeroAbility.WITCH_ORBS, now)) {
                        return;
                    }
                    data.startCooldown(HeroAbility.WITCH_ORBS, now, ORB_COOLDOWN);
                    DoomAbilities.timed(player, data, Live.DOOM_CASTING, now, ORB_COUNT * DoomMagic.ORB_GAP + 8);
                    DoomMagic.orbs(player, DoomMagic.aimed(player, DoomMagic.REACH), ORB_COUNT, ORB_DAMAGE, tint);
                    DoomAbilities.pay(player, 0.8F);
                }
            }
            case 2 -> {
                if (!alt) {
                    PowerTicker.toggleFlight(player);
                }
            }
            case 3 -> {
                if (alt) {
                    trueForm(player, data);
                } else {
                    shapeshift(player, data);
                }
            }
            default -> {
            }
        }
    }

    /** V: the shape of what she looks at, or of an animal. */
    static void shapeshift(ServerPlayer player, PowerData data) {
        EntityHitResult hit = Raycasts.entity(player, SHIFT_RANGE, 0.3,
                e -> e != player && e.isAlive() && !e.isSpectator() && (e instanceof Mob || e instanceof Player), 1.0F);
        LokiForm form;
        if (hit == null) {
            EntityType<?> animal = ANIMALS[player.getRandom().nextInt(ANIMALS.length)];
            form = LokiForm.creature(animal);
        } else {
            Entity target = hit.getEntity();
            if (target.getType().is(ModTags.SHAPESHIFT_IMMUNE)) {
                player.displayClientMessage(Component.translatable("message.enhanced.shapeshift.cannot", target.getName()), true);
                return;
            }
            form = target instanceof Player other
                    ? LokiForm.player(other.getUUID(), other.getGameProfile().getName())
                    : LokiForm.creature(target.getType());
        }
        if (form.serialize().equals(data.form())) {
            return;
        }
        data.setForm(form.serialize());
        smoke(player);
        player.displayClientMessage(Component.translatable("message.enhanced.shapeshift.into", form.displayName()), true);
    }

    /** Sneak + V: herself again. */
    static void trueForm(ServerPlayer player, PowerData data) {
        if (data.form().isEmpty()) {
            return;
        }
        data.setForm("");
        smoke(player);
        player.displayClientMessage(Component.translatable("message.enhanced.shapeshift.self"), true);
    }

    /** The puff of green-black smoke of a change of shape, edged in her colour. */
    static void smoke(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 at = player.position().add(0, 1.0, 0);
        DoomMagic.fx(level, player.getId(), DoomFxPayload.SMOKE, at, Vec3.ZERO, DoomWitch.tint(player), 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 30, 0.4, 0.8, 0.4, 0.03);
        level.sendParticles(new EnergyParticleOptions(DoomWitch.tint(player), 1.4F), at.x, at.y, at.z, 40, 0.4, 0.8, 0.4, 0.05);
        level.sendParticles(new EnergyParticleOptions(DoomMagic.DOOM_GREEN, 1.0F), at.x, at.y, at.z, 20, 0.3, 0.7, 0.3, 0.04);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    static void endAll(ServerPlayer player, PowerData data) {
        data.set(Live.DOOM_CASTING, false);
        data.set(Live.DOOM_BARRAGE, false);
        if (!data.form().isEmpty()) {
            data.setForm("");
        }
    }

    static void tick(ServerPlayer player, PowerData data) {
        DoomAbilities.tick(player, data);
    }
}
