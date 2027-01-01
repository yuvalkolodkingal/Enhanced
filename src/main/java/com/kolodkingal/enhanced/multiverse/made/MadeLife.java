package com.kolodkingal.enhanced.multiverse.made;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.MultiverseEvents;
import com.kolodkingal.enhanced.platform.event.ItemTossEvent;
import com.kolodkingal.enhanced.platform.event.PlayerEvent;
import com.kolodkingal.enhanced.platform.event.ServerStartedEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.stones.SpaceRealms;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Life by a made universe's rules (3.38): who may be in it, how things fall in it, how fast its plants grow and its herds
 * fill, and how strong its maker is there.
 */
@Subscriber
public final class MadeLife {
    /** The modifiers of a universe without gravity. */
    static final ResourceLocation WEIGHTLESS = Enhanced.id("made_weightless");
    /** What is left of the gravity (none at all, and nobody would ever come down), and how much higher a jump starts. */
    static final double GRAVITY_LEFT = 0.04;
    static final double JUMP = 0.8;
    /** The tag of a thing that floats because its universe has no gravity, and of an item a player just threw. */
    static final String FLOATS = "enhanced_weightless";
    static final String TOSSED = "enhanced_tossed";
    /** An arrow or a snowball that hit nothing falls after this long (ticks), or it would hang there for ever. */
    static final int FLIGHT = 200;

    /** What the maker's blows do in his own universe, and what blows do to him there. */
    public static final float MIGHT = 2.0F;
    public static final float TOUGH = 0.5F;

    /** The animals a rich universe is stocked with, where they are let in. */
    private static final List<EntityType<? extends Animal>> HERDS = List.of(EntityType.COW, EntityType.SHEEP, EntityType.PIG,
            EntityType.CHICKEN, EntityType.RABBIT, EntityType.HORSE, EntityType.GOAT);
    private static final int HERD_RANGE = 48;
    private static final int GROW_RANGE = 32;
    private static final int GROW_HEIGHT = 8;

    private MadeLife() {
    }

    // ---- the world and its players ----

    @Subscribe
    public static void onServerStarted(ServerStartedEvent event) {
        MadeUniverses.open(event.getServer());
    }

    @Subscribe
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MadeUniverses.everything().forEach(part -> Net.sendToPlayer(player, part));
        }
    }

    /** From {@code MultiverseEvents}, as the server stops. */
    public static void stopped() {
        MadeUniverses.close();
    }

    /** From {@code MultiverseEvents}, every second of a living player. */
    public static void everySecond(ServerPlayer player) {
        UniverseRules rules = MadeUniverses.rulesAt(player);
        physics(player, rules);
        if (rules == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!rules.gravity()) {
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(96.0),
                    shot -> shot.tickCount > FLIGHT && shot.getTags().contains(FLOATS))) {
                falls(shot);
            }
        }
        if (rules.resources() > UniverseRules.USUAL && !player.isSpectator()) {
            grow(level, player.blockPosition(), rules.resources());
            if (player.tickCount % 200 == 0) {
                stock(level, player, rules);
            }
        }
    }

    // ---- who may be here ----

    /** From {@code MultiverseEvents}: an entity joins a level. Whether its universe keeps it out. */
    public static boolean joins(Entity entity, Level level) {
        if (!MadeUniverses.isDimension(level.dimension())) {
            // (it came here from a universe without gravity: it falls again)
            if (entity instanceof Mob mob) {
                physics(mob, null);
            } else if (entity.getTags().contains(FLOATS)) {
                falls(entity);
            }
            return false;
        }
        UniverseRules rules = MadeUniverses.rulesAt(entity);
        if (rules == null) {
            return false;
        }
        if (entity instanceof Mob mob) {
            if (keptOut(mob, rules)) {
                return true;
            }
            physics(mob, rules);
        } else if (!rules.gravity()) {
            floats(entity);
        } else if (entity.getTags().contains(FLOATS)) {
            falls(entity);
        }
        return false;
    }

    /**
     * (3.47) The maker changed the rules of a universe: who and what is there now lives by them at once. (What is asleep in
     * chunks nobody is near does as it wakes: it joins its level anew.)
     */
    public static void changed(MinecraftServer server, int universe) {
        for (ResourceKey<Level> key : MadeUniverses.KEYS) {
            ServerLevel level = server.getLevel(key);
            if (level == null) {
                continue;
            }
            List<Entity> there = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (Multiverse.universeAt(level, entity.blockPosition()) == universe) {
                    there.add(entity);
                }
            }
            for (Entity entity : there) {
                if (entity instanceof ServerPlayer player) {
                    physics(player, MadeUniverses.rulesAt(player));
                } else if (joins(entity, level)) {
                    entity.discard();
                }
            }
        }
    }

    /**
     * Whether the rules keep the creature out: its kind is one the maker left out, or a monster in a universe without
     * them. Never one that was summoned here, a pet, or one with a name; and the mod's own monsters come only when some
     * power or thing calls them, so they come.
     */
    static boolean keptOut(Mob mob, UniverseRules rules) {
        EntityType<?> type = mob.getType();
        boolean monster = type.getCategory() == MobCategory.MONSTER && !Enhanced.MODID.equals(EntityType.getKey(type).getNamespace());
        if (!rules.bans(type) && (rules.monsters() || !monster)) {
            return false;
        }
        return !mob.hasCustomName() && !mob.getTags().contains(Summons.SUMMONED)
                && !(mob instanceof TamableAnimal pet && pet.isTame()) && !(mob instanceof AbstractHorse horse && horse.isTamed());
    }

    // ---- without gravity ----

    /** The weight of the universe on a player or a creature ({@code rules} null: outside the made universes). */
    static void physics(LivingEntity entity, @Nullable UniverseRules rules) {
        boolean weightless = rules != null && !rules.gravity();
        MultiverseEvents.modifier(entity, Attributes.GRAVITY, WEIGHTLESS, weightless ? GRAVITY_LEFT - 1.0 : 0.0);
        MultiverseEvents.modifier(entity, Attributes.SAFE_FALL_DISTANCE, WEIGHTLESS, weightless ? 1000.0 : 0.0);
        if (entity instanceof Player) {
            MultiverseEvents.modifier(entity, Attributes.JUMP_STRENGTH, WEIGHTLESS, weightless ? JUMP : 0.0);
        }
    }

    /** What a player throws floats away from his hand; what falls out of a block or a chest hangs about where it was. */
    @Subscribe
    public static void onToss(ItemTossEvent event) {
        UniverseRules rules = event.getPlayer().level().isClientSide() ? null : MadeUniverses.rulesAt(event.getPlayer());
        if (rules != null && !rules.gravity()) {
            event.getEntity().addTag(TOSSED);
        }
    }

    /** An item, an arrow or anything thrown stays up in the air. */
    private static void floats(Entity entity) {
        boolean item = entity instanceof ItemEntity;
        boolean thrown = entity instanceof Projectile && !(entity instanceof FishingHook)
                && !Enhanced.MODID.equals(EntityType.getKey(entity.getType()).getNamespace());
        if (!item && !thrown || entity.isNoGravity()) {
            return;
        }
        entity.setNoGravity(true);
        entity.addTag(FLOATS);
        if (item) {
            entity.setDeltaMovement(entity.getDeltaMovement().scale(entity.getTags().contains(TOSSED) ? 0.5 : 0.15));
            entity.removeTag(TOSSED);
        }
    }

    private static void falls(Entity entity) {
        entity.setNoGravity(false);
        entity.removeTag(FLOATS);
    }

    // ---- the resources ----

    /**
     * Plants near the player grow faster, by as many more random ticks of the game's as the level is over the usual (once
     * more for every level: six times as fast at the richest).
     */
    static void grow(ServerLevel level, BlockPos around, int resources) {
        RandomSource random = level.getRandom();
        int side = GROW_RANGE * 2 + 1;
        int picks = side * side * (GROW_HEIGHT * 2 + 1) * 60 / 4096 * (resources - UniverseRules.USUAL);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < picks; i++) {
            pos.set(around.getX() + random.nextInt(side) - GROW_RANGE, around.getY() + random.nextInt(GROW_HEIGHT * 2 + 1) - GROW_HEIGHT,
                    around.getZ() + random.nextInt(side) - GROW_RANGE);
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isRandomlyTicking() && grows(state)) {
                state.randomTick(level, pos.immutable(), random);
            }
        }
    }

    private static boolean grows(BlockState state) {
        return state.getBlock() instanceof BonemealableBlock && !state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SUGAR_CANE)
                || state.is(Blocks.CACTUS) || state.is(Blocks.NETHER_WART) || state.is(Blocks.CHORUS_FLOWER);
    }

    /** A rich universe keeps herds near a player: a few animals at a time, out of his way, up to its level's number. */
    static void stock(ServerLevel level, ServerPlayer player, UniverseRules rules) {
        List<EntityType<? extends Animal>> kinds = new ArrayList<>(HERDS);
        kinds.removeIf(rules::bans);
        int most = (rules.resources() - UniverseRules.USUAL) * 4;
        if (kinds.isEmpty() || level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(HERD_RANGE)).size() >= most) {
            return;
        }
        RandomSource random = player.getRandom();
        double angle = random.nextDouble() * Mth.TWO_PI;
        double distance = 20.0 + random.nextDouble() * 20.0;
        int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
        int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
        EntityType<? extends Animal> kind = kinds.get(random.nextInt(kinds.size()));
        for (int i = 0; i < 3; i++) {
            BlockPos column = new BlockPos(x + random.nextInt(5) - 2, 0, z + random.nextInt(5) - 2);
            if (!level.isLoaded(column)) {
                continue;
            }
            BlockPos feet = column.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()));
            Animal animal = SpaceRealms.safe(level, feet) ? kind.create(level) : null;
            if (animal != null) {
                animal.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
                animal.finalizeSpawn(level, level.getCurrentDifficultyAt(feet), MobSpawnType.NATURAL, null);
                level.addFreshEntity(animal);
            }
        }
    }

    // ---- the maker ----

    /** From {@code CommonEvents}: a blow's damage, with the might of a maker in his own universe. */
    public static float blow(LivingEntity struck, DamageSource source, float amount) {
        if (!MadeUniverses.isDimension(struck.level().dimension())) {
            return amount;
        }
        if (source.getEntity() instanceof ServerPlayer maker && maker != struck && MadeUniverses.inOwn(maker)) {
            amount *= MIGHT;
        }
        if (struck instanceof ServerPlayer maker && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && MadeUniverses.inOwn(maker)) {
            amount *= TOUGH;
        }
        return amount;
    }
}
