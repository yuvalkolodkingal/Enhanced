package com.kolodkingal.enhanced.multiverse;

import com.kolodkingal.enhanced.ability.Demiurge;
import com.kolodkingal.enhanced.multiverse.made.MadeUniverses;
import com.kolodkingal.enhanced.multiverse.made.UniverseRules;
import com.kolodkingal.enhanced.network.UniverseScreenPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.hex.HexManager;
import com.kolodkingal.enhanced.stones.SpaceRealms;
import com.kolodkingal.enhanced.strange.SlingPortalEntity;
import com.kolodkingal.enhanced.strange.SlingPortals;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The ways between the universes (3.19), each opening the Multiverse screen ({@link UniverseScreenPayload}) with seven
 * universes: 616, 10005, 2149, the series' three What Ifs (the Gamma Bomb, Hydra, Ultron) and a random universe. The
 * random universe is a new one each time, unless the player holds an item renamed (at an anvil) with a number or any
 * words, or types a name on the screen (3.19.1): then it is the universe those words name, a world made from them as the
 * books of the game's April Fools update made their dimensions ({@link Multiverse#named}, {@link UniverseRecipe}).
 * <ul>
 *     <li>{@link #DREAM}, the Darkhold's Dream Walking (Sneak + use, looking straight down): the reader sleeps here and wakes there;</li>
 *     <li>{@link #RING}, the Sling Ring of a cosmic hero of the Ultimate versions (Billy the Demiurge, Cosmic Spider-Man;
 *     Sneak + use, looking straight down): a pair of portals to the other universe, open for a while for anyone to cross;</li>
 *     <li>{@link #BRIDGE}, Reed Richards' Multiverse Bridge ({@link MultiverseBridge}): its ring sends whoever stands in
 *     it and stays open for a while.</li>
 * </ul>
 * One lands on safe ground: in 616, 10005 and 2149 at the same place as where one left (they are the same Earth),
 * coming from elsewhere where one last was there (else the spawn, or a street near the Citadel in the two cities); in a
 * random universe in the middle of its land.
 */
public final class UniverseTravel {
    public static final int DREAM = 0;
    public static final int RING = 1;
    public static final int BRIDGE = 2;
    /**
     * (3.27.2) Wanda's and Billy's own magic (the Scarlet Witch, Ultimate Wanda in her witch's menu, Billy, Billy the
     * Demiurge): Sneak + V looking straight down, with nothing in their grip. A pair of portals in their colour, as the
     * cosmic Sling Ring's, with no ring.
     */
    public static final int CHAOS = 3;

    /** Looking down at least this far (degrees) turns the Darkhold's and the ring's Sneak + use to the multiverse. */
    public static final float LOOK_DOWN = 80.0F;
    /** How long an open screen waits for its answer (ticks). */
    static final int PICKER_TICKS = 1200;
    /** The colour of Reed's bridge and the ring's portals to other universes. */
    public static final int BRIDGE_BLUE = 0x3FA9FF;

    /** A screen the server opened: how, the universes it shows, until when, and the bridge (or null). */
    private record Pending(int mode, List<Integer> universes, long until, @Nullable BlockPos bridge) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    /** Player -> universe -> where he last stood there (the way back to a universe from far away). */
    private static final Map<UUID, Map<Integer, BlockPos>> LAST = new HashMap<>();

    private UniverseTravel() {
    }

    /** Whether the player looks up far enough to reach for the multiverse. */
    public static boolean looksDown(Player player) {
        return player.getXRot() >= LOOK_DOWN;
    }

    /** Whether the player is a cosmic hero of the Ultimate versions, whose Sling Ring reaches other universes. */
    public static boolean cosmic(Player player) {
        // (3.19: Ultimate Wanda too)
        return Demiurge.is(player) || com.kolodkingal.enhanced.ability.CosmicSpider.isCosmic(player)
                || com.kolodkingal.enhanced.ability.UltimateWanda.is(player);
    }

    // ---- the screen ----

    /** Opens the Multiverse screen for the player ({@code bridge}: the bridge's core, for {@link #BRIDGE}). */
    public static void open(ServerPlayer player, int mode, @Nullable BlockPos bridge) {
        int here = Multiverse.universeAt(player.level(), player.blockPosition());
        int whatIf = named(player);
        if (whatIf == 0 || whatIf == here) {
            do {
                whatIf = Multiverse.fold(player.getRandom().nextInt(Multiverse.CELLS) + 1L);
            } while (whatIf == here);
        }
        List<Integer> universes = new ArrayList<>(Multiverse.DESTINATIONS);
        universes.add(whatIf);
        // (3.38) and the universes he made himself, the newest first (the older ones by their names)
        MadeUniverses.of(player.getUUID(), false).stream().limit(UniverseScreenPayload.MAX_MADE)
                .forEach(made -> universes.add(made.universe()));
        List<UniverseScreenPayload.UniverseOption> options = new ArrayList<>();
        for (int universe : universes) {
            String reason = reasonAgainst(player, universe);
            options.add(new UniverseScreenPayload.UniverseOption(universe, reason == null, reason == null ? "" : reason));
        }
        PENDING.put(player.getUUID(), new Pending(mode, universes, player.level().getGameTime() + PICKER_TICKS, bridge));
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_AMBIENT,
                SoundSource.PLAYERS, 0.8F, 1.6F);
        Net.sendToPlayer(player, new UniverseScreenPayload(mode, options));
    }

    /** The universe a renamed item in either hand names, or 0. */
    static int named(Player player) {
        for (ItemStack stack : new ItemStack[]{player.getOffhandItem(), player.getMainHandItem()}) {
            if (!stack.isEmpty() && stack.has(DataComponents.CUSTOM_NAME)) {
                String words = stack.getHoverName().getString();
                if (!words.isBlank()) {
                    return Multiverse.named(words);
                }
            }
        }
        return 0;
    }

    /** Why the universe cannot be chosen now (a lang key), or null. */
    @Nullable
    static String reasonAgainst(ServerPlayer player, int universe) {
        int here = Multiverse.universeAt(player.level(), player.blockPosition());
        // (3.47: a made universe whose maker gave it other land: from the old land one may go to the new)
        boolean oldLand = MadeUniverses.isNumber(universe) && Multiverse.levelOf(player.server, universe) != player.level();
        if (universe == here && !oldLand) {
            return "message.enhanced.multiverse.here";
        }
        return Multiverse.levelOf(player.server, universe) == null ? "message.enhanced.multiverse.no_world" : null;
    }

    /** The player chose the universe of index {@code index} on the screen. The server asks everything again. */
    public static void choose(ServerPlayer player, int index) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null || player.level().getGameTime() > pending.until() || index < 0
                || index >= pending.universes().size() || player.isSpectator()) {
            return;
        }
        go(player, pending, pending.universes().get(index));
    }

    /**
     * (3.19.1) The player typed a name on the screen: the universe those words name ({@link Multiverse#named}), a world
     * made from them as 20w14&infin; made one from the words of a book.
     */
    public static void chooseNamed(ServerPlayer player, String words) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null || player.level().getGameTime() > pending.until() || words.isBlank() || player.isSpectator()) {
            return;
        }
        // (3.38) a universe someone made is reached by its name
        MadeUniverses.Made made = MadeUniverses.named(words, player.getUUID());
        go(player, pending, made != null ? made.universe() : Multiverse.named(words));
    }

    private static void go(ServerPlayer player, Pending pending, int universe) {
        String reason = reasonAgainst(player, universe);
        if (reason != null) {
            player.displayClientMessage(Component.translatable(reason), true);
            return;
        }
        switch (pending.mode()) {
            case DREAM -> dreamWalk(player, universe);
            case RING -> ring(player, universe);
            case CHAOS -> chaos(player, universe);
            case BRIDGE -> {
                if (pending.bridge() != null) {
                    MultiverseBridge.start(player, pending.bridge(), universe);
                }
            }
            default -> {
            }
        }
    }

    // ---- the journeys ----

    /** Where one lands in a universe: the level, the feet, the way one faces. Null if there is no safe ground. */
    @Nullable
    public static SpaceRealms.Arrival arrival(ServerPlayer player, int universe) {
        ServerLevel level = Multiverse.levelOf(player.server, universe);
        if (level == null) {
            return null;
        }
        int here = Multiverse.universeAt(player.level(), player.blockPosition());
        boolean sameEarth = (here == Multiverse.MAIN || here == Multiverse.XMEN || here == Multiverse.ZOMBIES)
                && (universe == Multiverse.MAIN || universe == Multiverse.XMEN || universe == Multiverse.ZOMBIES)
                && player.level().dimension() != Level.NETHER
                && player.level().dimension() != Level.END
                && (player.level().dimension() == Level.OVERWORLD || Multiverse.isUniverseDimension(player.level().dimension()));
        if (universe == Multiverse.LATVERIA) {
            // (3.29) Latveria: one arrives under the arch of the city gate, looking down the avenue at the castle
            // (3.29.3: in Earth-828, far south of the Baxter Building).
            BlockPos arrival = com.kolodkingal.enhanced.latveria.Latveria.world(com.kolodkingal.enhanced.latveria.world.LatveriaPlan.ARRIVAL);
            Vec3 gate = Vec3.atBottomCenterOf(arrival);
            level.getChunk(arrival);
            return new SpaceRealms.Arrival(level, gate, com.kolodkingal.enhanced.latveria.world.LatveriaPlan.ARRIVAL_YAW);
        }
        if (level.dimension() == MadeUniverses.ASGARD_KEY) {
            return new SpaceRealms.Arrival(level, MadeUniverses.city(universe), 180.0F);
        }
        BlockPos around;
        if (MadeUniverses.isNumber(universe)) {
            // (3.38) the first time its middle, always the same place; then where he last was
            around = LAST.getOrDefault(player.getUUID(), Map.of()).getOrDefault(universe, MadeUniverses.centre(universe));
        } else if (Multiverse.isWhatIf(universe)) {
            BlockPos centre = Multiverse.centreOf(universe);
            around = centre.offset(player.getRandom().nextInt(129) - 64, 0, player.getRandom().nextInt(129) - 64);
        } else if (sameEarth) {
            around = player.blockPosition();
        } else {
            BlockPos last = LAST.getOrDefault(player.getUUID(), Map.of()).get(universe);
            if (last != null) {
                around = last;
            } else if (universe == Multiverse.HYDRA || universe == Multiverse.ULTRON) {
                around = CityChunkGenerator.ARRIVAL;
            } else if (universe == Multiverse.FANTASTIC) {
                around = com.kolodkingal.enhanced.fantastic.world.Baxter.ARRIVAL;
            } else if (universe == Multiverse.MAIN) {
                return SpaceRealms.overworld(player);
            } else {
                ServerLevel overworld = player.server.overworld();
                around = overworld.getSharedSpawnPos();
            }
        }
        // Over an ocean there is no ground: find land first from the generator's noise alone (no chunk is made for
        // it), then make only the chunks round that one spot.
        if (level.dimension() == Multiverse.CAVES_KEY || level.dimension() == Multiverse.HOLLOW_KEY) {
            // One great cave, or a hollow world: the floor under its roof, not the roof.
            Vec3 floor = SpaceRealms.floorNear(level, player, around, level.dimension() == Multiverse.HOLLOW_KEY ? 12 : 24);
            if (floor == null && level.dimension() == Multiverse.HOLLOW_KEY) {
                floor = landing(level, around.atY(72));
            }
            return floor == null ? null : new SpaceRealms.Arrival(level, floor, player.getYRot());
        }
        BlockPos land = land(level, around);
        boolean islands = level.dimension() == Multiverse.VOID_KEY || level.dimension() == MadeUniverses.END_KEY;
        Vec3 spot = SpaceRealms.surfaceNear(level, player, land, land.equals(around) && !islands ? 24 : 8);
        if (spot == null && !land.equals(around) && !islands) {
            spot = SpaceRealms.surfaceNear(level, player, around, 8);
        }
        if (spot == null && (Multiverse.isRandomDimension(level.dimension()) || MadeUniverses.isDimension(level.dimension()))) {
            // Islands over the void with none near, or a hollow world without a floor: a landing of the land's own stone.
            spot = landing(level, around.atY(islands ? 70 : Math.max(level.getSeaLevel() + 8, 72)));
        }
        if (spot == null) {
            // (3.27.5) The X-Men universe's large biomes (and 2149, 828, the cities): a whole ocean where one stood, wider
            // than the first search. Look much further for land, and else stand on a landing on the sea, never nothing.
            BlockPos far = land(level, around, FAR_LAND_SEARCH, FAR_LAND_STEP);
            if (!far.equals(around)) {
                spot = SpaceRealms.surfaceNear(level, player, far, 16);
            }
            if (spot == null) {
                spot = landing(level, around.atY(level.getSeaLevel() + 1));
            }
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("No ground near {} in universe {}: arriving at {}", around, universe, spot);
        }
        return spot == null ? null : new SpaceRealms.Arrival(level, spot, player.getYRot());
    }

    /**
     * (3.19.1) A landing where a random universe has no ground to arrive on: a round floor of its stone, five blocks
     * across, with room above it. Returns where to stand.
     */
    static Vec3 landing(ServerLevel level, BlockPos at) {
        net.minecraft.world.level.block.state.BlockState stone = Multiverse.isRandomDimension(level.dimension())
                ? UniverseRecipe.of(Multiverse.universeAt(level, at)).stone() : null;
        if (stone == null || !stone.isCollisionShapeFullBlock(level, at)) {
            stone = net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState();
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz > 5) {
                    continue;
                }
                level.setBlock(at.offset(dx, -1, dz), stone, 3);
                for (int dy = 0; dy < 3; dy++) {
                    level.setBlock(at.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        return Vec3.atBottomCenterOf(at);
    }

    /** How far (blocks) the search for land goes out, and how far apart the columns it looks at are. */
    static final int LAND_SEARCH = 768;
    static final int LAND_STEP = 32;

    /**
     * The nearest column round {@code around} whose land, as the generator would make it, stands above the sea: read
     * from the noise, without making a chunk. {@code around} itself if it is land, or if no land is near.
     */
    static BlockPos land(ServerLevel level, BlockPos around) {
        return land(level, around, LAND_SEARCH, LAND_STEP);
    }

    /** (3.27.5) The far search for land, when the near one found none (large biomes have oceans thousands of blocks wide). */
    static final int FAR_LAND_SEARCH = 6144;
    static final int FAR_LAND_STEP = 128;

    static BlockPos land(ServerLevel level, BlockPos around, int search, int step) {
        net.minecraft.world.level.chunk.ChunkGenerator generator = level.getChunkSource().getGenerator();
        net.minecraft.world.level.levelgen.RandomState random = level.getChunkSource().randomState();
        int sea = generator.getSeaLevel();
        for (int r = 0; r <= search; r += step) {
            int steps = r == 0 ? 1 : Math.max(8, (int) (Mth.TWO_PI * r / step));
            for (int i = 0; i < steps; i++) {
                double angle = i * Mth.TWO_PI / steps;
                int x = around.getX() + Mth.floor(Math.cos(angle) * r);
                int z = around.getZ() + Mth.floor(Math.sin(angle) * r);
                int top = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                if (top > sea) {
                    return new BlockPos(x, around.getY(), z);
                }
            }
        }
        return around;
    }

    /** Takes the player (alone) to the universe, with a swirl at both ends. Returns whether he went. */
    public static boolean send(ServerPlayer player, int universe, @Nullable SpaceRealms.Arrival given, int color) {
        SpaceRealms.Arrival arrival = given != null ? given : arrival(player, universe);
        if (arrival == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.stones.space.no_ground"), true);
            return false;
        }
        if (!HexManager.onTeleport(arrival.level(), player, arrival.spot())) {
            return false;
        }
        remember(player);
        ServerLevel from = player.serverLevel();
        swirl(from, player.position(), color);
        player.stopRiding();
        Vec3 spot = arrival.spot();
        player.teleportTo(arrival.level(), spot.x, spot.y, spot.z, arrival.yaw(), player.getXRot());
        if (player.level() != arrival.level()) {
            return false; // (a gate refused it)
        }
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, false, false, true));
        swirl(arrival.level(), spot, color);
        arrival.level().playSound(null, spot.x, spot.y, spot.z, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.35F, 1.4F);
        welcome(player, universe);
        return true;
    }

    /** Says where he is now, in the middle of his screen and in chat. */
    public static void welcome(ServerPlayer player, int universe) {
        player.displayClientMessage(Component.translatable("message.enhanced.multiverse.arrived", Multiverse.name(universe))
                .withStyle(ChatFormatting.AQUA), false);
        MultiverseEvents.announced(player, universe);
    }

    /** The Darkhold's Dream Walking: he falls asleep here and wakes in the other universe, dizzy for a moment. */
    static void dreamWalk(ServerPlayer player, int universe) {
        if (!com.kolodkingal.enhanced.darkhold.DarkholdBook.holds(player)) {
            return;
        }
        if (send(player, universe, null, 0x9B30FF)) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, false, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false, true));
            player.displayClientMessage(Component.translatable("message.enhanced.multiverse.dream_walk")
                    .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC), true);
        }
    }

    /** The cosmic Sling Ring: a pair of portals, the near one before him and the far one in the other universe. */
    static void ring(ServerPlayer player, int universe) {
        if (!cosmic(player)) {
            return;
        }
        portals(player, universe, Demiurge.is(player) ? Demiurge.BLUE : BRIDGE_BLUE);
    }

    /** (3.34.5) A custom hero's card of Wanda's or Billy's chaos portal, or null. */
    @org.jetbrains.annotations.Nullable
    static com.kolodkingal.enhanced.custom.HeroAbility chaosCard(Player player) {
        com.kolodkingal.enhanced.power.PowerData data = com.kolodkingal.enhanced.power.Powers.get(player);
        if (data.power() != com.kolodkingal.enhanced.power.Power.CUSTOM) {
            return null;
        }
        return data.has(com.kolodkingal.enhanced.custom.HeroAbility.WANDA_CHAOS_PORTAL) ? com.kolodkingal.enhanced.custom.HeroAbility.WANDA_CHAOS_PORTAL
                : data.has(com.kolodkingal.enhanced.custom.HeroAbility.BILLY_CHAOS_PORTAL) ? com.kolodkingal.enhanced.custom.HeroAbility.BILLY_CHAOS_PORTAL : null;
    }

    /**
     * (3.38) Whether the player can make universes of his own (and summon people into them): Wanda or Billy, any form of
     * them, or a custom hero with their chaos portal. Not Doctor Doom, whose portal is only a way.
     */
    public static boolean makesUniverses(Player player) {
        com.kolodkingal.enhanced.power.Power power = com.kolodkingal.enhanced.power.Powers.power(player);
        return power == com.kolodkingal.enhanced.power.Power.SCARLET_WITCH || power == com.kolodkingal.enhanced.power.Power.BILLY
                || chaosCard(player) != null;
    }

    /** Player -> when he may make the next universe (game time): the button is not a flood of worlds. */
    private static final Map<UUID, Long> MAKING = new HashMap<>();
    private static final int MAKE_PAUSE = 60;

    /**
     * (3.38) "Create World": a universe by the rules the player chose, his own, and a pair of portals to it. Returns it, or
     * null when he may not make one.
     */
    @Nullable
    public static MadeUniverses.Made make(ServerPlayer player, UniverseRules rules) {
        long now = player.level().getGameTime();
        Long next = MAKING.get(player.getUUID());
        if (!makesUniverses(player) || player.isSpectator() || next != null && now < next && next - now <= MAKE_PAUSE) {
            return null;
        }
        MAKING.put(player.getUUID(), now + MAKE_PAUSE);
        UniverseRules sane = rules.sane();
        if (player.server.getLevel(MadeUniverses.KEYS.get(sane.style())) == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.multiverse.no_world"), true);
            return null;
        }
        MadeUniverses.Made made = MadeUniverses.add(player, sane);
        if (made == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.made_universe.too_many", MadeUniverses.EACH), true);
            return null;
        }
        PENDING.remove(player.getUUID());
        player.displayClientMessage(Component.translatable("message.enhanced.made_universe.made", Component.literal(made.rules().name()))
                .withStyle(ChatFormatting.AQUA), false);
        portals(player, made.universe(), chaosColor(player));
        return made;
    }

    /**
     * (3.47) "Save changes": a universe of the player's own by the rules he chose now. All of them hold at once, but for the
     * land there is already: the riches are of the land that is made from now on, and another style is other land, so for
     * one who stands in the old land a pair of portals to the new one opens. Returns the universe, or null when he may not.
     */
    @Nullable
    public static MadeUniverses.Made edit(ServerPlayer player, int universe, UniverseRules rules) {
        MadeUniverses.Made old = MadeUniverses.of(universe, false);
        if (old == null || !makesUniverses(player) || player.isSpectator()) {
            return null;
        }
        UniverseRules sane = rules.sane();
        if (player.server.getLevel(MadeUniverses.KEYS.get(sane.style())) == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.multiverse.no_world"), true);
            return null;
        }
        if (sane.style() == UniverseRules.END && old.rules().style() != UniverseRules.END && MadeUniverses.noIslands(universe)) {
            // (one made before 3.47, where the End would be nothing but void)
            player.displayClientMessage(Component.translatable("message.enhanced.made_universe.no_islands"), false);
            return null;
        }
        boolean inside = MadeUniverses.inOwn(player) && Multiverse.universeAt(player.level(), player.blockPosition()) == universe;
        MadeUniverses.Made made = MadeUniverses.edit(player, universe, sane);
        if (made == null) {
            return null;
        }
        PENDING.remove(player.getUUID());
        com.kolodkingal.enhanced.multiverse.made.MadeLife.changed(player.server, universe);
        boolean moved = inside && Multiverse.levelOf(player.server, universe) != player.level();
        // (no portal: there is no room for one where he stands)
        String told = !moved ? "edited" : portals(player, universe, chaosColor(player)) ? "edited_land" : "edited_land_far";
        player.displayClientMessage(Component.translatable("message.enhanced.made_universe." + told, Component.literal(made.rules().name()))
                .withStyle(ChatFormatting.AQUA), false);
        return made;
    }

    /**
     * Whether the player is Wanda or Billy (any form of them), whose own magic opens portals to other universes (3.29: or
     * Doctor Doom, whose Sneak + V opens them in his green; 3.34.4: or anyone else with his portal, {@link #doomsPortal}).
     */
    public static boolean chaosWitch(Player player) {
        if (chaosCard(player) != null) {
            return true;
        }
        com.kolodkingal.enhanced.power.PowerData data = com.kolodkingal.enhanced.power.Powers.get(player);
        return data.power() == com.kolodkingal.enhanced.power.Power.SCARLET_WITCH
                || data.power() == com.kolodkingal.enhanced.power.Power.BILLY
                || doomsPortal(player);
    }

    /**
     * (3.34.4) Whether the player has Doctor Doom's Multiverse Portal: Doom himself, a custom hero who picked it, or Rogue
     * with Doom's power. (Only Doom was asked for before: for the others the screen opened, and the choice did nothing.)
     */
    static boolean doomsPortal(Player player) {
        return com.kolodkingal.enhanced.power.Powers.get(player).has(com.kolodkingal.enhanced.custom.HeroAbility.DOOM_PORTAL);
    }

    /** The colour of a witch's own portals: Ultimate Wanda's red, the Scarlet Witch's, the Demiurge's blue, Billy's. */
    public static int chaosColor(Player player) {
        com.kolodkingal.enhanced.power.PowerData data = com.kolodkingal.enhanced.power.Powers.get(player);
        if (com.kolodkingal.enhanced.ability.UltimateWanda.is(player)) {
            return com.kolodkingal.enhanced.nexus.WandaPortals.TINT;
        }
        com.kolodkingal.enhanced.custom.HeroAbility card = chaosCard(player);
        if (card != null) {
            return com.kolodkingal.enhanced.custom.AbilityColors.color(player, card, card.hero.color);
        }
        if (Demiurge.is(player)) {
            return Demiurge.BLUE;
        }
        if (data.power() == com.kolodkingal.enhanced.power.Power.BILLY) {
            return com.kolodkingal.enhanced.power.Power.BILLY.color;
        }
        if (doomsPortal(player)) { // (3.29: his green; 3.34.4: or the colour a custom hero chose for it)
            return com.kolodkingal.enhanced.custom.AbilityColors.color(player, com.kolodkingal.enhanced.custom.HeroAbility.DOOM_PORTAL,
                    com.kolodkingal.enhanced.doom.DoomMagic.DOOM_GREEN);
        }
        return com.kolodkingal.enhanced.power.Power.SCARLET_WITCH.color;
    }

    /**
     * (3.27.2) Sneak + V looking down, for Wanda or Billy with nothing in their grip: the Multiverse screen of their own
     * magic. Returns whether it opened (else the key is their telekinesis, as ever).
     */
    public static boolean chaosKey(ServerPlayer player) {
        // (3.38) looking straight up instead, in a universe of one's own: whom to summon there
        if (player.getXRot() <= -LOOK_DOWN && com.kolodkingal.enhanced.multiverse.made.Summons.can(player)
                && !com.kolodkingal.enhanced.ability.Telekinesis.isHolding(player)) {
            Net.sendToPlayer(player, new com.kolodkingal.enhanced.network.SummonScreenPayload());
            return true;
        }
        if (!chaosWitch(player) || !looksDown(player) || player.isSpectator()
                || com.kolodkingal.enhanced.ability.Telekinesis.isHolding(player)) {
            return false;
        }
        open(player, CHAOS, null);
        return true;
    }

    /** Wanda's and Billy's own portals to the universe. */
    static void chaos(ServerPlayer player, int universe) {
        if (!chaosWitch(player)) {
            return;
        }
        int color = chaosColor(player);
        if (doomsPortal(player)) {
            // (3.29.5, Yuval) his portals are the tear that opened before him while he chose, not a Sling Ring
            color |= SlingPortalEntity.TEAR;
        }
        portals(player, universe, color);
    }

    /** A pair of portals, the near one before the player and the far one in the other universe, in {@code color}. Whether they opened. */
    static boolean portals(ServerPlayer player, int universe, int color) {
        ServerLevel here = player.serverLevel();
        Vec3 near = SlingPortals.nearFeet(player);
        if (!SlingPortals.roomFor(here, near)) {
            player.displayClientMessage(Component.translatable("message.enhanced.multiverse.no_room"), true);
            return false;
        }
        SpaceRealms.Arrival arrival = arrival(player, universe);
        if (arrival == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.stones.space.no_ground"), true);
            return false;
        }
        remember(player);
        Vec3 far = arrival.spot().add(Vec3.directionFromRotation(0.0F, arrival.yaw()).scale(SlingPortals.NEAR));
        if (!SlingPortals.roomFor(arrival.level(), far)) {
            far = arrival.spot();
        }
        SlingPortals.open(player, here, near, player.getYRot(), arrival.level(), far, arrival.yaw() + 180.0F, color);
        player.displayClientMessage(Component.translatable("message.enhanced.multiverse.ring_open", Multiverse.name(universe))
                .withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    // ---- bookkeeping ----

    /** Remembers where the player stands in his universe (the way back there). */
    public static void remember(ServerPlayer player) {
        Level level = player.level();
        if (level.dimension() == Level.OVERWORLD || Multiverse.isUniverseDimension(level.dimension())) {
            LAST.computeIfAbsent(player.getUUID(), k -> new HashMap<>())
                    .put(Multiverse.universeAt(level, player.blockPosition()), player.blockPosition());
        }
    }

    /** Old screens lapse. */
    static void tick(ServerPlayer player) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending != null && player.level().getGameTime() > pending.until()) {
            PENDING.remove(player.getUUID());
        }
    }

    /** The way of the player's open screen ({@link #DREAM}, {@link #RING}, {@link #BRIDGE}, {@link #CHAOS}), or -1. */
    public static int pendingMode(Player player) {
        Pending pending = PENDING.get(player.getUUID());
        return pending == null ? -1 : pending.mode();
    }

    static void forget(Player player) {
        PENDING.remove(player.getUUID());
        MAKING.remove(player.getUUID());
    }

    /** A rising spiral of light round someone who goes or comes. */
    static void swirl(ServerLevel level, Vec3 at, int color) {
        for (int i = 0; i < 40; i++) {
            double t = i / 40.0;
            double angle = t * Mth.TWO_PI * 3;
            double radius = 1.1 - t * 0.5;
            level.sendParticles(ParticleTypes.PORTAL, at.x + Math.cos(angle) * radius, at.y + t * 2.2,
                    at.z + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.2);
        }
        level.sendParticles(new com.kolodkingal.enhanced.particle.EnergyParticleOptions(color, 1.6F), at.x, at.y + 1.0, at.z,
                30, 0.35, 0.7, 0.35, 0.1);
    }
}
