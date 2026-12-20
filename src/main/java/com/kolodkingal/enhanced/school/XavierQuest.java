package com.kolodkingal.enhanced.school;

import com.kolodkingal.enhanced.asgard.AsgardProgress;
import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue;
import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue.Ctx;
import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue.Option;
import com.kolodkingal.enhanced.asgard.npc.AsgardTalk;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The old Professor X of the Mutant School (3.25.0, asked by Yuval): he sits in his wheelchair behind the desk of the
 * study ({@link #SEAT}, where the template had a spruce chair) and asks whoever talks to him to be the X-Men's missing
 * scientist. Who says yes is to bring him {@link #NEEDED} potions of different kinds, each at the strongest it is brewed
 * ({@link #strongest}: the II of a potion that has one, else its long one, else the potion itself); who brings them
 * becomes Beast, and the Professor welcomes him.
 *
 * <p>He is an {@code enhanced:asgardian} of {@link Role#XAVIER} on the Asgardians' talk system (lines {@code
 * npc.enhanced.xavier.*}, answers {@code npc.enhanced.option.xavier_*}). A player's tick near a school ({@link #tick})
 * seats him there if he is not, and brings him back to his chair if he was moved. The quest is kept with the player's
 * Asgard progress ({@link AsgardProgress#XAVIER_ASKED}, {@link AsgardProgress#XAVIER_JOINED}).
 */
public final class XavierQuest {
    /** His chair in the school's template (unturned): behind the study's desk, facing it (west). */
    public static final BlockPos SEAT = new BlockPos(12, 7, 20);
    /** How many different potions he asks for. */
    public static final int NEEDED = 10;
    /** The tag of the Professor of the study. */
    public static final String TAG = "enhanced_study_professor";
    /** How near a school a player must be for its Professor to be seated (blocks, flat). */
    static final int RANGE = 64;
    /** How often a player's tick looks (ticks). */
    static final int PERIOD = 100;

    /** The potions that are brewed strong (II): their strong one is their strongest. */
    static final Set<String> HAS_STRONG = Set.of("swiftness", "slowness", "leaping", "strength", "healing", "harming",
            "poison", "regeneration", "turtle_master");
    /** The potions that are brewed long but never strong: their long one is their strongest. */
    static final Set<String> HAS_LONG = Set.of("night_vision", "invisibility", "fire_resistance", "water_breathing",
            "slow_falling", "weakness");
    /** The potions with no effect: they are no kind of potion here. */
    static final Set<String> NO_EFFECT = Set.of("water", "mundane", "thick", "awkward");

    private static boolean registered;

    private XavierQuest() {
    }

    // ---- the potions ----

    /** The potion of a drinkable, splash or lingering potion, or null. */
    @Nullable
    static String potionId(ItemStack stack) {
        if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION) && !stack.is(Items.LINGERING_POTION)) {
            return null;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return null;
        }
        Optional<Holder<Potion>> potion = contents.potion();
        if (potion.isEmpty()) {
            return null;
        }
        String name = potion.get().getRegisteredName();
        int colon = name.indexOf(':');
        return colon >= 0 ? name.substring(colon + 1) : name;
    }

    /** The kind of a potion ({@code strong_swiftness} and {@code long_swiftness} are both {@code swiftness}). */
    static String kind(String potion) {
        if (potion.startsWith("strong_")) {
            return potion.substring("strong_".length());
        }
        if (potion.startsWith("long_")) {
            return potion.substring("long_".length());
        }
        return potion;
    }

    /** Whether {@code potion} is its kind at the strongest it is brewed (and a kind with an effect at all). */
    public static boolean strongest(String potion) {
        String kind = kind(potion);
        if (NO_EFFECT.contains(kind)) {
            return false;
        }
        if (potion.startsWith("strong_")) {
            return true;
        }
        if (potion.startsWith("long_")) {
            return !HAS_STRONG.contains(kind);
        }
        return !HAS_STRONG.contains(kind) && !HAS_LONG.contains(kind);
    }

    /** The slot of one strongest potion of each kind the player carries, in inventory order. */
    static Map<String, Integer> found(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        Map<String, Integer> found = new LinkedHashMap<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            String potion = potionId(inventory.getItem(slot));
            if (potion != null && strongest(potion)) {
                found.putIfAbsent(kind(potion), slot);
            }
        }
        return found;
    }

    /** How many of the potions he asked for the player carries (at most {@link #NEEDED}). */
    public static int count(ServerPlayer player) {
        return Math.min(NEEDED, found(player).size());
    }

    /** Takes one potion of each of {@link #NEEDED} kinds from the player; false (nothing taken) if he lacks them. */
    static boolean take(ServerPlayer player) {
        Map<String, Integer> found = found(player);
        if (found.size() < NEEDED) {
            return false;
        }
        int taken = 0;
        for (int slot : found.values()) {
            if (taken++ >= NEEDED) {
                break;
            }
            player.getInventory().removeItem(slot, 1);
        }
        return true;
    }

    // ---- the quest ----

    static AsgardProgress progress(ServerPlayer player) {
        return ModAttachments.ASGARD.get(player);
    }

    static boolean asked(Ctx ctx) {
        return progress(ctx.player()).has(AsgardProgress.XAVIER_ASKED);
    }

    static boolean joined(Ctx ctx) {
        return progress(ctx.player()).has(AsgardProgress.XAVIER_JOINED);
    }

    /** He said yes: he is to bring the potions. */
    static void accept(Ctx ctx) {
        ModAttachments.ASGARD.set(ctx.player(), progress(ctx.player()).with(AsgardProgress.XAVIER_ASKED));
        AsgardTalk.show(ctx, "quest");
    }

    /** He hands over the potions: he becomes Beast and is welcomed (or is told he still lacks some). */
    static void deliver(Ctx ctx) {
        ServerPlayer player = ctx.player();
        if (!take(player)) {
            AsgardTalk.show(ctx, "not_yet");
            return;
        }
        ModAttachments.ASGARD.set(player, progress(player).with(AsgardProgress.XAVIER_JOINED));
        if (!Powers.is(player, Power.BEAST)) {
            Powers.awaken(player, Power.BEAST);
        }
        if (ctx.speaker().level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 1.0F, 0.8F);
        }
        AsgardTalk.show(ctx, "welcome");
    }

    /** Registers what he says (once; at common setup, and by the tests). */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        Role role = Role.XAVIER;
        Option yes = new Option("xavier_yes", AsgardDialogue.ALWAYS, XavierQuest::accept);
        Option no = Option.to("xavier_no", "maybe");
        Option which = Option.to("xavier_which", "which");
        Option onMyWay = Option.close("xavier_on_my_way");
        Option here = new Option("xavier_here", ctx -> count(ctx.player()) >= NEEDED, XavierQuest::deliver);
        Option notYet = Option.close("xavier_not_yet");
        Option thanks = Option.close("xavier_thanks");
        Option bye = Option.close("xavier_bye");
        AsgardDialogue.node(role, "mission").when(ctx -> !asked(ctx) && !joined(ctx)).priority(1)
                .option(yes).option(no).register();
        AsgardDialogue.node(role, "maybe").option(yes).option(bye).register();
        AsgardDialogue.node(role, "quest").option(which).option(onMyWay).register();
        AsgardDialogue.node(role, "which").option(onMyWay).register();
        AsgardDialogue.node(role, "waiting").when(ctx -> asked(ctx) && !joined(ctx)).priority(5)
                .args(ctx -> List.of(String.valueOf(count(ctx.player())), String.valueOf(NEEDED)))
                .option(here).option(which).option(notYet).register();
        AsgardDialogue.node(role, "not_yet").args(ctx -> List.of(String.valueOf(count(ctx.player())), String.valueOf(NEEDED)))
                .option(which).option(notYet).register();
        AsgardDialogue.node(role, "welcome").option(thanks).register();
        AsgardDialogue.node(role, "joined").when(XavierQuest::joined).priority(10).option(bye).register();
    }

    // ---- his chair ----

    /** Where he sits in the school at {@code site} (the middle of the chair's block, on its floor). */
    public static BlockPos seat(LabSite site) {
        return site.school(SEAT);
    }

    /** The way he faces (the desk's, turned as the school was), as a yaw. */
    static float yaw(LabSite site) {
        return site.turn(Direction.WEST).toYRot();
    }

    /** The Professor of the school at {@code site}, or null if he is not there. */
    @Nullable
    public static AsgardianEntity professor(ServerLevel level, LabSite site) {
        BlockPos seat = seat(site);
        List<AsgardianEntity> near = level.getEntitiesOfClass(AsgardianEntity.class, new AABB(seat).inflate(24.0),
                npc -> npc.isAlive() && npc.role() == Role.XAVIER);
        return near.isEmpty() ? null : near.get(0);
    }

    /**
     * Seats the Professor in the study of the school at {@code site}, if he is not there yet; brings him back to his
     * chair if he was moved. Returns him.
     */
    public static AsgardianEntity seatAt(ServerLevel level, LabSite site) {
        BlockPos seat = seat(site);
        AsgardianEntity npc = professor(level, site);
        if (npc != null) {
            if (npc.position().distanceToSqr(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5) > 0.25) {
                npc.moveTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, yaw(site), 0.0F);
                npc.getNavigation().stop();
            }
            return npc;
        }
        // The template's chair makes room for his wheelchair (only the school's own chair: a player's block stays).
        if (level.getBlockState(seat).is(Blocks.SPRUCE_STAIRS)) {
            level.setBlock(seat, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        npc = ModEntities.ASGARDIAN.get().create(level);
        npc.setRole(Role.XAVIER, 0);
        npc.moveTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, yaw(site), 0.0F);
        npc.setYHeadRot(yaw(site));
        npc.setYBodyRot(yaw(site));
        npc.finalizeSpawn(level, level.getCurrentDifficultyAt(seat), MobSpawnType.NATURAL, null);
        npc.addTag(TAG);
        npc.setPersistenceRequired();
        level.addFreshEntity(npc);
        return npc;
    }

    /** Every {@link #PERIOD} ticks of a player in the Overworld: the Professors of the schools near him are seated. */
    public static void tick(ServerPlayer player) {
        if ((player.tickCount + player.getId()) % PERIOD != 0 || player.isSpectator()
                || !SchoolLabs.schoolLevel(player.level().dimension())) {
            return;
        }
        ServerLevel level = player.serverLevel();
        // (3.26.2) The schools near him are found here too, not only by the lab builder (which waits on its config and
        // its own radius): a school with no record had no Professor.
        SchoolLabs store = SchoolLabs.get(level);
        for (long start : LabBuilder.startsNear(level, player.blockPosition(), RANGE)) {
            if (store.byKey(start) == null) {
                LabBuilder.resolve(level, store, start);
            }
        }
        for (SchoolLabs.Lab lab : store.all()) {
            LabSite site = lab.site();
            BlockPos seat = seat(site);
            double dx = seat.getX() - player.getX();
            double dz = seat.getZ() - player.getZ();
            if (dx * dx + dz * dz > (double) RANGE * RANGE || !level.isLoaded(seat)
                    || !level.getChunkSource().hasChunk(seat.getX() >> 4, seat.getZ() >> 4)) {
                continue;
            }
            // Only a school that stands (its study's floor): not a record of a school whose blocks are gone.
            if (level.getBlockState(seat.below()).isAir()) {
                continue;
            }
            seatAt(level, site);
        }
    }
}
