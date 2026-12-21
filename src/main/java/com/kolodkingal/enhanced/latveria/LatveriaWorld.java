package com.kolodkingal.enhanced.latveria;

import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.latveria.world.LatveriaPlan;
import com.kolodkingal.enhanced.multiverse.WhatIfPeople;
import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Latveria's life on the server (3.29): the keepers at their food stalls, the Doombots at their posts, the townsfolk in
 * the streets near the players. Everything is made near a player; the townsfolk are gone when nobody is near, the
 * keepers and the guards stay at their places.
 */
public final class LatveriaWorld {
    /** The tag of the ones who keep a place (a stall, a post), and of the townsfolk. */
    public static final String POST = "enhanced_latveria_post";
    public static final String FOLK = "enhanced_latveria_folk";
    /** How near a player must be for the places to be kept; how many townsfolk walk round a player. */
    static final int RANGE = 112;
    static final int FOLK_NEAR = 10;
    static final int FOLK_RANGE = 48;

    private LatveriaWorld() {
    }

    public static void serverTick(MinecraftServer server) {
        ServerLevel level = server.getLevel(Latveria.HOME); // (3.29.3: Latveria is in Earth-828)
        if (level == null || level.players().isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (now % 100 == 0) {
            places(level);
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    folk(level, player);
                }
            }
        }
        if (now % 200 == 50) {
            List<Entity> gone = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if (e instanceof AsgardianEntity npc && npc.role() == Role.LATVERIAN && npc.getTags().contains(FOLK)
                        && level.getNearestPlayer(e, RANGE) == null) {
                    gone.add(e);
                }
            }
            gone.forEach(Entity::discard);
        }
    }

    // ---- the stalls and the posts ----

    /** Every stall's keeper and every guard at his post, near a player. */
    static void places(ServerLevel level) {
        for (int i = 0; i < LatveriaPlan.STALLS.length; i++) {
            LatveriaPlan.Stall stall = LatveriaPlan.STALLS[i];
            keep(level, Role.LATVERIAN_VENDOR, i % LatveriaTalk.VENDORS, Vec3.atBottomCenterOf(Latveria.world(stall.keeper())), stall.facing().toYRot(), POST + "_stall_" + i);
        }
        for (int i = 0; i < LatveriaPlan.POSTS.length; i++) {
            LatveriaPlan.Post post = LatveriaPlan.POSTS[i];
            keep(level, Role.DOOMBOT, 0, Vec3.atBottomCenterOf(Latveria.world(post.at())), post.yaw(), POST + "_guard_" + i);
        }
    }

    /** The one of a place: made if he is not there (and a player is near), brought back if he wandered. */
    @Nullable
    static AsgardianEntity keep(ServerLevel level, Role role, int variant, Vec3 at, float yaw, String tag) {
        BlockPos pos = BlockPos.containing(at);
        if (!level.isLoaded(pos) || level.getNearestPlayer(at.x, at.y, at.z, RANGE, false) == null) {
            return null;
        }
        List<AsgardianEntity> found = level.getEntitiesOfClass(AsgardianEntity.class, new AABB(at, at).inflate(24),
                n -> n.getTags().contains(tag));
        if (!found.isEmpty()) {
            AsgardianEntity npc = found.get(0);
            for (int i = 1; i < found.size(); i++) {
                found.get(i).discard();
            }
            if (npc.position().distanceToSqr(at) > 2.0) {
                npc.moveTo(at.x, at.y, at.z, yaw, 0.0F);
                npc.getNavigation().stop();
            }
            return npc;
        }
        return place(level, role, variant, at, yaw, tag);
    }

    /** A new one of a place, standing there and looking the place's way. */
    public static AsgardianEntity place(ServerLevel level, Role role, int variant, Vec3 at, float yaw, String tag) {
        AsgardianEntity npc;
        if (role.whatIf()) {
            npc = WhatIfPeople.person(level, role, variant, at.x, at.y, at.z, tag);
        } else {
            npc = ModEntities.ASGARDIAN.get().create(level);
            npc.setRole(role, variant);
            npc.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.NATURAL, null);
            npc.addTag(tag);
        }
        npc.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        npc.addTag(POST);
        npc.setPersistenceRequired();
        level.addFreshEntity(npc);
        return npc;
    }

    // ---- the townsfolk ----

    /** Townsfolk in the streets round a player (a few at a time, out of his sight, up to {@link #FOLK_NEAR}). */
    static void folk(ServerLevel level, ServerPlayer player) {
        if (LatveriaPlan.outside(player.getBlockX(), Latveria.planZ(player.getBlockZ())) > 24) {
            return;
        }
        int near = level.getEntitiesOfClass(AsgardianEntity.class, player.getBoundingBox().inflate(FOLK_RANGE),
                n -> n.role() == Role.LATVERIAN).size();
        if (near >= FOLK_NEAR) {
            return;
        }
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = player.getRandom().nextDouble() * Mth.TWO_PI;
            double distance = 12 + player.getRandom().nextDouble() * 28;
            int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
            if (!spot(level, x, z)) {
                continue;
            }
            level.addFreshEntity(WhatIfPeople.person(level, Role.LATVERIAN, x + 0.5, LatveriaPlan.GROUND + 1, z + 0.5, FOLK));
            return;
        }
    }

    /** Whether one can stand on the street at (x, z) (its cobbles, with nothing but snow over them). */
    public static boolean spot(ServerLevel level, int x, int z) {
        BlockPos feet = new BlockPos(x, LatveriaPlan.GROUND + 1, z);
        if (!LatveriaPlan.street(x, Latveria.planZ(z)) || !level.isLoaded(feet)) {
            return false;
        }
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty();
    }

    /** The places' people, the tests' look. */
    public static void placePeople(ServerLevel level) {
        places(level);
    }

    // ---- the stalls' goods ----

    /**
     * What the food stalls sell, for emeralds: apples, bread, baked potatoes, pumpkin pie, cookies, honey, a cake,
     * mutton, a basket for one's own house; and what they buy (wheat, potatoes, carrots), so a stranger can pay.
     */
    public static MerchantOffers stallOffers() {
        MerchantOffers offers = new MerchantOffers();
        offers.add(offer(Items.EMERALD, 1, new ItemStack(Items.APPLE, 6), 12));
        offers.add(offer(Items.EMERALD, 1, new ItemStack(Items.BREAD, 6), 12));
        offers.add(offer(Items.EMERALD, 1, new ItemStack(Items.BAKED_POTATO, 5), 12));
        offers.add(offer(Items.EMERALD, 1, new ItemStack(Items.PUMPKIN_PIE, 3), 8));
        offers.add(offer(Items.EMERALD, 1, new ItemStack(Items.COOKIE, 8), 8));
        offers.add(offer(Items.EMERALD, 1, new ItemStack(Items.COOKED_MUTTON, 4), 8));
        offers.add(offer(Items.EMERALD, 2, new ItemStack(Items.HONEY_BOTTLE, 2), 6));
        offers.add(offer(Items.EMERALD, 3, new ItemStack(Items.CAKE), 4));
        offers.add(offer(Items.EMERALD, 2, new ItemStack(com.kolodkingal.enhanced.registry.ModBlocks.LATVERIA_BASKET.get(), 2), 6));
        offers.add(offer(Items.WHEAT, 12, new ItemStack(Items.EMERALD), 16));
        offers.add(offer(Items.POTATO, 16, new ItemStack(Items.EMERALD), 16));
        offers.add(offer(Items.CARROT, 16, new ItemStack(Items.EMERALD), 16));
        return offers;
    }

    private static MerchantOffer offer(Item cost, int count, ItemStack result, int uses) {
        return new MerchantOffer(new ItemCost(cost, count), java.util.Optional.empty(), result, uses, 0, 0.0F);
    }
}
