package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.boss.BossFights;
import com.kolodkingal.enhanced.doom.DoomWitchEntity;
import com.kolodkingal.enhanced.entity.LokiIllusionEntity;
import com.kolodkingal.enhanced.falcon.RedwingEntity;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModTags;
import com.kolodkingal.enhanced.strange.AstralBodyEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;

/**
 * Who an attack that hits everything in an area may hurt: the Phoenix Burst, Apocalypse's Sand Wave and Sandstorm, the
 * Titan and Gravity Slams, Ultron's Overcharge, a tornado. Each of them asks {@link #mayHurt} for every creature in reach.
 *
 * <p>The rule: never what a wall keeps out (3.3: {@link Shelters#keepsOut}), the caster, a Creative or Spectator player, an armour
 * stand, a teammate, the caster's own pets, an
 * ally some rule names ({@link #addAllyRule}: a creature the Phoenix has taken over) or, for a boss, its own minions
 * (the creatures of one boss fight spare each other). A player only if PvP is on and the caster may harm them. Hostile
 * creatures always, and so is anything that is going after the caster or their team, and the bosses and their
 * minions. Every other creature (villagers, golems, animals) too when a player attacks (3.29.7: a hero's powers reach
 * everything, as his fist does), except what is his own (a horse he tamed, the mount under him, his summons) and what
 * belongs to a player he may not harm. A boss's attack hurts them only where it says so.
 *
 * <p>What <em>chooses</em> its victims by itself (a drone on guard, a missile looking for a new target) asks {@link #mayHunt}
 * instead, so a helper never goes for a village nobody told it to attack.
 */
public final class AreaTargets {
    private static final List<BiPredicate<LivingEntity, LivingEntity>> ALLIES = new CopyOnWriteArrayList<>();

    /**
     * Adds a rule that names an ally of the caster: {@code rule.test(owner, target)} true means the area attack spares
     * the target. Heroes register theirs once, when the mod loads.
     */
    public static void addAllyRule(BiPredicate<LivingEntity, LivingEntity> rule) {
        ALLIES.add(rule);
    }

    /**
     * Whether an area attack of {@code owner} may hurt {@code target}.
     *
     * @param hurtsPassives whether the attack hurts every creature that is neither hostile nor after the caster (villagers,
     *                      animals, golems, pets), whoever makes it; a player's attack does without it too, but then
     *                      spares his own creatures and those of a player he may not harm
     */
    public static boolean mayHurt(LivingEntity owner, LivingEntity target, boolean hurtsPassives) {
        return reachable(owner, target)
                && (hurtsPassives || isFoe(owner, target) || owner instanceof Player player && !belongsToFriend(player, target));
    }

    /**
     * Whether something that picks its victims by itself may pick {@code target} for {@code owner}: only what
     * {@link #mayHurt} allows and that is a foe (a player, a hostile creature, one going after him or his team, a boss).
     */
    public static boolean mayHunt(LivingEntity owner, LivingEntity target) {
        return reachable(owner, target) && isFoe(owner, target);
    }

    /** Whether nothing forbids the attack outright: a wall, a team, a pet, a fight's side, PvP. */
    private static boolean reachable(LivingEntity owner, LivingEntity target) {
        if (target == owner || target instanceof ArmorStand) {
            return false;
        }
        // (Not Sue's force shield: a blow at whoever is in it strikes the dome and wears it down.)
        if (Shelters.hexAgainst(owner.level(), owner, Shelters.middle(owner), Shelters.middle(target)) != null
                || Shelters.wardAgainst(owner.level(), owner, Shelters.middle(owner), Shelters.middle(target), false) != null) {
            return false; // 3.3: behind the wall of a Hex that keeps the caster out, or a ward against a monster's or boss's attack
        }
        if (target instanceof Player player) {
            if (player.isCreative() || player.isSpectator()) {
                return false;
            }
            if (owner instanceof Player attacker) {
                MinecraftServer server = player.getServer();
                return server != null && server.isPvpAllowed() && attacker.canHarmPlayer(player);
            }
            return true;
        }
        if (owner.isAlliedTo(target) || (target instanceof TamableAnimal pet && pet.isOwnedBy(owner))) {
            return false;
        }
        if (BossFights.sameFight(owner, target)) {
            return false; // a boss's slam spares its own minions
        }
        for (BiPredicate<LivingEntity, LivingEntity> ally : ALLIES) {
            if (ally.test(owner, target)) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code target} is hostile, a boss or its minion, a player, or going after {@code owner} or their team. */
    public static boolean isFoe(LivingEntity owner, LivingEntity target) {
        if (target instanceof Player || target instanceof Enemy || target.getType().is(ModTags.BOSSES) || target.getType().is(ModTags.BOSS_MINIONS)) {
            return true;
        }
        if (target instanceof Mob mob) {
            LivingEntity goal = mob.getTarget();
            if (goal != null && (goal == owner || owner.isAlliedTo(goal))) {
                return true;
            }
        }
        return false;
    }

    /** Whether the creature is the attacker's own (or under him), or belongs to a player he may not harm. */
    private static boolean belongsToFriend(Player attacker, LivingEntity target) {
        if (attacker.isPassengerOfSameVehicle(target)) {
            return true; // the horse he rides, and whoever rides with him
        }
        UUID owner = ownerOf(target);
        if (owner == null) {
            return false;
        }
        if (owner.equals(attacker.getUUID())) {
            return true;
        }
        MinecraftServer server = attacker.getServer();
        if (server == null || !server.isPvpAllowed()) {
            return true;
        }
        Player other = server.getPlayerList().getPlayer(owner);
        return other != null && !attacker.canHarmPlayer(other);
    }

    /** The player a creature belongs to (a tamed pet or horse, a hero's drone, double, witch, summons or left body), or null. */
    @Nullable
    public static UUID ownerOf(LivingEntity creature) {
        if (creature instanceof OwnableEntity pet) {
            return pet.getOwnerUUID();
        }
        if (creature instanceof LokiIllusionEntity illusion) {
            return illusion.ownerId();
        }
        if (creature instanceof DoomWitchEntity witch) {
            return witch.ownerId();
        }
        if (creature instanceof RedwingEntity drone) {
            return drone.ownerId();
        }
        if (creature instanceof AstralBodyEntity body) {
            return body.owner();
        }
        return creature instanceof AsgardianEntity summoned ? summoned.owner() : null;
    }

    private AreaTargets() {
    }
}
