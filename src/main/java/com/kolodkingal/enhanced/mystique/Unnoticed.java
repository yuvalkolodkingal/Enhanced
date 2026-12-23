package com.kolodkingal.enhanced.mystique;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mystique in an animal's shape (3.33) is only an animal to everyone: no creature, monster or boss goes after her until
 * she attacks it. One she attacks knows her until she changes her shape again; striking one of the mod's own people or
 * bosses gives her away to all of them around, since an army fights as one.
 *
 * <p>Asked by the targeting event ({@code CommonEvents.onChangeTarget}), by vanilla's own searches
 * ({@code mixin.TargetingConditionsMixin}, {@code mixin.WardenMixin}) and by the mod's bosses, who choose for themselves.
 */
public final class Unnoticed {
    private static final double CALMS = 64.0;
    private static final double ARMY = 96.0;

    /** Who knows her in the shape she is in now, by her id. */
    private static final Map<UUID, Set<UUID>> KNOWN_TO = new ConcurrentHashMap<>();

    /** Whether the creature takes this one for an animal, and so leaves her alone. Server side. */
    public static boolean by(@Nullable Entity creature, @Nullable Entity target) {
        if (!(target instanceof ServerPlayer player) || !(creature instanceof Mob)) {
            return false;
        }
        PowerData data = Powers.get(player);
        return looksAnimal(data) && !KNOWN_TO.getOrDefault(player.getUUID(), Set.of()).contains(creature.getUUID());
    }

    /** Whether an attacker's own blow (its body, not a shot or a blast that happens to reach her) must not land. */
    static boolean spares(DamageSource source, Player player) {
        return source.getEntity() != null && source.getEntity() == source.getDirectEntity() && by(source.getEntity(), player);
    }

    /** The mod's own beings are people: a shape of theirs hides her only from their own kind. */
    private static boolean looksAnimal(PowerData data) {
        return MystiqueAbilities.inCreatureShape(data)
                && LokiForm.of(data).filter(form -> !ours(form.type())).isPresent();
    }

    private static boolean ours(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(Enhanced.MODID);
    }

    /** She attacked it: it knows her now. */
    public static void attacked(ServerPlayer player, Entity victim) {
        if (!(victim instanceof Mob) || !looksAnimal(Powers.get(player))) {
            return;
        }
        Set<UUID> known = KNOWN_TO.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
        if (known.add(victim.getUUID()) && ours(victim.getType()) && victim.level() instanceof ServerLevel level) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(ARMY), mob -> ours(mob.getType()))) {
                known.add(mob.getUUID());
            }
        }
    }

    /** Her shape changed: nobody knows the new one, and those who were after her lose her. */
    static void changed(ServerPlayer player, PowerData data) {
        KNOWN_TO.remove(player.getUUID());
        if (!looksAnimal(data)) {
            return;
        }
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(CALMS))) {
            if (mob.getTarget() == player) {
                mob.setTarget(null);
            }
            if (mob.getLastHurtByMob() == player) {
                mob.setLastHurtByMob(null); // (or it would come for her again for the old blow)
            }
            if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                    && mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }

    static void forget(UUID player) {
        KNOWN_TO.remove(player);
    }

    /** For {@code CommonEvents}: a blow at anyone. Returns whether it must not land. */
    public static boolean onBlow(LivingEntity victim, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            attacked(attacker, victim);
        }
        return victim instanceof Player player && spares(source, player);
    }

    private Unnoticed() {
    }
}
