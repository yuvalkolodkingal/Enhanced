package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.ability.BeamFire;
import com.kolodkingal.enhanced.ability.FireStops;
import com.kolodkingal.enhanced.ability.Telepathy;
import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.network.SentryFxPayload;
import com.kolodkingal.enhanced.platform.event.LivingDamageEvent;
import com.kolodkingal.enhanced.platform.event.PlayerInteractEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.ServerTickEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModTags;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Sentry's full potential (3.44, Eilon): only a telepath can take the limits off his mind. A telepath sneaks and
 * right-clicks him with an empty hand and holds his mind for {@link #LINK_TICKS}; the old Professor X does it too, when the
 * Sentry sneaks and right-clicks him. From then on, without any end of time:
 * <ul>
 * <li>he glows golden-orange, far around him, and has all of his powers;</li>
 * <li>he is twice as strong, faster on foot and in the air, takes half of what hurts him, and nothing of any fire;</li>
 * <li>each of his blows sets the enemy on fire;</li>
 * <li>the Sun Beam is a giant beam of the sun ({@link #giantBeam}), the Sun Gaze turns the land to magma, lava and fire
 * ({@code SentryAbilities.melt}), and his telekinesis tears a whole hill out of the ground ({@link SentryHill}).</li>
 * </ul>
 * If anybody hurts the telepath who freed him, the Void takes him at once, and he is not free again until a telepath frees him
 * again. The same telepath can also lock it again with the same touch. Saved with him ({@code PowerData.VoidMeter}).
 */
@Subscriber
public final class SentryPotential {
    /** What his strength, his feet and his flight are multiplied with. */
    public static final double STRENGTH = 2.0;
    public static final double SPEED = 1.6;
    public static final float FLIGHT = 1.6F;
    /** How much of what hurts him still does. */
    public static final float TAKES = 0.5F;
    /** What his blows burn for (seconds). */
    public static final int BURN = 8;

    /** The telepath holds his mind so long: three seconds. */
    public static final int LINK_TICKS = 60;
    private static final double LINK_RANGE = 8.0;

    /** His look at his full potential: magma, lava pools in it, and fire, so far round. */
    static final int MAGMA_RADIUS = 7;
    static final int LAVA_RADIUS = 5;
    static final int FIRE_RADIUS = 10;

    /** The giant beam: how far, how wide, and what each of its ten rays does. */
    public static final double BEAM_RANGE = 64.0;
    public static final double BEAM_WIDTH = 1.6;
    public static final float BEAM_DAMAGE = 5.0F;

    /** A telepath in a Sentry's mind. */
    private record Link(UUID telepath, UUID sentry, long since, boolean frees) {
    }

    /** By the Sentry. */
    private static final Map<UUID, Link> LINKS = new HashMap<>();

    /** Whether this player has his full potential now. */
    public static boolean has(Player player) {
        return Powers.get(player).fullPotential();
    }

    // ---- the telepath ----

    /** Whether this creature can free him: a telepath hero, or the old Professor X. */
    static boolean frees(Entity e) {
        return Telepathy.isTelepath(e) || e instanceof AsgardianEntity npc && npc.role() == Role.XAVIER;
    }

    @Subscribe(priority = Priority.NORMAL)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (event.isCanceled() || event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()
                || !player.getMainHandItem().isEmpty()) {
            return;
        }
        Entity target = event.getTarget();
        LivingEntity telepath;
        Player sentry;
        if (target instanceof Player other && SentryVoid.carries(Powers.get(other)) && Telepathy.isTelepath(player)) {
            telepath = player;
            sentry = other;
        } else if (target instanceof AsgardianEntity npc && npc.role() == Role.XAVIER && SentryVoid.carries(Powers.get(player))) {
            telepath = npc;
            sentry = player;
        } else {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (sentry instanceof ServerPlayer hero) {
            touch(telepath, hero);
        }
    }

    /** The telepath reaches for his mind: to free it, or (who freed it) to lock it again. */
    public static void touch(LivingEntity telepath, ServerPlayer sentry) {
        PowerData data = Powers.get(sentry);
        if (!frees(telepath) || !SentryVoid.carries(data) || !sentry.isAlive() || telepath == sentry || LINKS.containsKey(sentry.getUUID())) {
            return;
        }
        if (Telepathy.isShielded(telepath, sentry)) {
            tell(telepath, "message.enhanced.sentry.mind_shut", sentry);
            return;
        }
        if (data.isVoid()) { // (first he must be himself again)
            if (!SentryVoid.calm(telepath, sentry)) {
                SentryVoid.release(sentry, data);
            }
            return;
        }
        boolean free = !data.fullPotential();
        if (!free && !data.freedBy().equals(telepath.getStringUUID())) {
            tell(telepath, "message.enhanced.sentry.already_free", sentry);
            return;
        }
        LINKS.put(sentry.getUUID(), new Link(telepath.getUUID(), sentry.getUUID(), sentry.level().getGameTime(), free));
        tell(telepath, free ? "message.enhanced.sentry.freeing" : "message.enhanced.sentry.locking", sentry);
        tell(sentry, free ? "message.enhanced.sentry.being_freed" : "message.enhanced.sentry.being_locked", telepath);
        SentryAbilities.sound(sentry, SoundEvents.BEACON_POWER_SELECT, 1.0F, 0.7F);
    }

    private static void tell(LivingEntity who, String key, Entity about) {
        if (who instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable(key, about.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
        }
    }

    @Subscribe
    public static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<Link> it = new ArrayList<>(LINKS.values()).iterator(); it.hasNext(); ) {
            link(event.getServer(), it.next());
        }
    }

    private static void link(MinecraftServer server, Link link) {
        ServerPlayer sentry = server.getPlayerList().getPlayer(link.sentry);
        Entity mind = sentry == null ? null : sentry.serverLevel().getEntity(link.telepath);
        if (!(mind instanceof LivingEntity telepath) || !telepath.isAlive() || !sentry.isAlive() || !frees(telepath)
                || !SentryVoid.carries(Powers.get(sentry)) || SentryVoid.has(sentry) || telepath.distanceTo(sentry) > LINK_RANGE
                || !telepath.hasLineOfSight(sentry)) {
            LINKS.remove(link.sentry);
            if (sentry != null) {
                tell(sentry, "message.enhanced.sentry.link_broken", sentry);
            }
            if (mind instanceof LivingEntity telepath) {
                tell(telepath, "message.enhanced.sentry.link_broken", telepath);
            }
            return;
        }
        long t = sentry.level().getGameTime() - link.since;
        if (t < LINK_TICKS) {
            if (t % 2 == 0) { // (motes from the one mind to the other)
                Vec3 from = telepath.getEyePosition();
                Vec3 at = from.lerp(sentry.getEyePosition(), t % 20 / 20.0);
                sentry.serverLevel().sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.1, at.z, 1, 0.03, 0.03, 0.03, 0.0);
                Vec3 head = sentry.getEyePosition();
                sentry.serverLevel().sendParticles(ParticleTypes.ENCHANT, head.x, head.y + 0.4, head.z, 4, 0.3, 0.2, 0.3, 0.5);
            }
            return;
        }
        LINKS.remove(link.sentry);
        if (link.frees) {
            free(telepath, sentry);
        } else {
            lose(sentry, Powers.get(sentry));
            tell(telepath, "message.enhanced.sentry.locked_other", sentry);
            tell(sentry, "message.enhanced.sentry.locked", telepath);
            SentryAbilities.sound(sentry, SoundEvents.BEACON_DEACTIVATE, 1.0F, 1.0F);
        }
    }

    /** The limits fall from his mind: he has his full potential. */
    public static void free(LivingEntity telepath, ServerPlayer sentry) {
        PowerData data = Powers.get(sentry);
        if (!SentryVoid.carries(data) || data.isVoid()) {
            return;
        }
        data.setFreedBy(telepath.getStringUUID());
        sentry.clearFire();
        SentryAbilities.fx(sentry, SentryFxPayload.FREED, telepath.getId(), sentry.position());
        SentryAbilities.sound(sentry, SoundEvents.BEACON_ACTIVATE, 1.6F, 0.7F);
        SentryAbilities.sound(sentry, SoundEvents.FIRECHARGE_USE, 1.4F, 0.6F);
        sentry.connection.send(new ClientboundSetTitlesAnimationPacket(8, 60, 16));
        sentry.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.enhanced.sentry.free_title")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
        sentry.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.enhanced.sentry.free_subtitle",
                telepath.getDisplayName()).withStyle(ChatFormatting.YELLOW)));
        tell(telepath, "message.enhanced.sentry.freed_other", sentry);
    }

    /** He has it no more (nothing else happens to him). */
    static void lose(ServerPlayer player, PowerData data) {
        if (data.fullPotential()) {
            data.setFreedBy("");
            SentryHill.drop(player);
        }
    }

    static void onDeath(ServerPlayer player) {
        LINKS.remove(player.getUUID());
        lose(player, Powers.get(player));
    }

    static void everyPlayerTick(ServerPlayer player, PowerData data) {
        if (!data.fullPotential()) {
            return;
        }
        if (!SentryVoid.carries(data)) {
            lose(player, data);
        } else if (player.getRemainingFireTicks() > 0) {
            player.clearFire();
        }
    }

    static void clear() {
        LINKS.clear();
    }

    // ---- what hurts the telepath, and whom his blows burn ----

    /** Somebody hurt the telepath who freed him: the Void takes him at once. And whatever he strikes burns. */
    @Subscribe
    public static void onHurt(LivingDamageEvent.Post event) {
        LivingEntity hurt = event.getEntity();
        if (event.getNewDamage() <= 0.0F || !(hurt.level() instanceof ServerLevel level)) {
            return;
        }
        Entity by = event.getSource().getEntity();
        if (by == null) {
            return;
        }
        if (by != hurt) {
            String id = hurt.getStringUUID();
            List<ServerPlayer> his = level.getServer().getPlayerList().getPlayers().stream()
                    .filter(p -> p != hurt && Powers.get(p).fullPotential() && Powers.get(p).freedBy().equals(id)).toList();
            for (ServerPlayer sentry : his) {
                PowerData data = Powers.get(sentry);
                lose(sentry, data);
                sentry.displayClientMessage(Component.translatable("message.enhanced.sentry.telepath_hurt", hurt.getDisplayName())
                        .withStyle(ChatFormatting.DARK_RED), false);
                if (!com.kolodkingal.enhanced.road.RoadTrials.isInside(sentry)) {
                    SentryVoid.take(sentry, data);
                }
            }
        }
        if (by instanceof ServerPlayer sentry && by != hurt && event.getSource().getDirectEntity() == by
                && event.getSource().is(ModTags.MELEE_BLOWS) && has(sentry)) {
            FireStops.burn(hurt, true, BURN);
            level.sendParticles(ParticleTypes.FLAME, hurt.getX(), hurt.getY(0.6), hurt.getZ(), 14, 0.3, 0.4, 0.3, 0.06);
        }
    }

    // ---- the giant beam ----

    /** One ray of it: everyone in its way is hurt, blinded and set on fire, up to the first wall; and there the ground burns. */
    static void giantBeam(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eyes = player.getEyePosition();
        Vec3 end = level.clip(new ClipContext(eyes, eyes.add(player.getLookAngle().scale(BEAM_RANGE)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getLocation();
        WandaAbilities.ShieldStop wall = WandaAbilities.shieldAcross(level, player, eyes, end, 1.0F);
        if (wall != null) {
            WandaAbilities.pay(wall, player, BEAM_DAMAGE);
            end = wall.point();
        }
        SentryAbilities.fx(player, SentryFxPayload.GIANT_BEAM, -1, end);
        SentryAbilities.sound(player, SoundEvents.BLAZE_SHOOT, 1.6F, 0.5F + 0.1F * level.random.nextFloat());
        Vec3 to = end;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eyes, to).inflate(BEAM_WIDTH),
                e -> SentryAbilities.victim(player, e) && (e.getBoundingBox().inflate(BEAM_WIDTH).contains(eyes)
                        || e.getBoundingBox().inflate(BEAM_WIDTH).clip(eyes, to).isPresent()))) {
            // (it is wide: a wall that his eyes do not see past still covers who stands behind it)
            if (!sees(level, player, eyes, e) || FireStops.heldUp(e, eyes) || Shelters.stops(player, eyes, e, BEAM_DAMAGE)) {
                continue;
            }
            boolean landed = StonePowers.hurt(level, player, e, ModDamageTypes.SUN_GAZE, BEAM_DAMAGE, null);
            FireStops.burn(e, landed, BURN);
            if (landed) {
                e.addEffect(new MobEffectInstance(ModEffects.SUN_BLIND, SentryAbilities.BLIND_TICKS, 0, false, false, true), player);
            }
        }
        if (wall != null) {
            return;
        }
        BlockPos at = BlockPos.containing(to);
        for (int i = 0; i < 8; i++) {
            BlockPos cell = at.offset(level.random.nextInt(7) - 3, 2, level.random.nextInt(7) - 3);
            for (int down = 0; down < 5; down++, cell = cell.below()) {
                if (level.isEmptyBlock(cell) && !level.isEmptyBlock(cell.below())) {
                    BeamFire.place(player, level, cell);
                    break;
                }
            }
        }
    }

    private static boolean sees(ServerLevel level, ServerPlayer player, Vec3 eyes, LivingEntity e) {
        return level.clip(new ClipContext(eyes, Shelters.middle(e), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType()
                == net.minecraft.world.phys.HitResult.Type.MISS || player.hasLineOfSight(e);
    }

    // ---- the lava ----

    /** Whether lava would lie still here: solid ground under it and on its four sides (or lava already), and open above. */
    static boolean holdsLava(ServerLevel level, BlockPos pos) {
        if (!level.isEmptyBlock(pos.above()) && !level.getBlockState(pos.above()).canBeReplaced()) {
            return false;
        }
        for (Direction d : Direction.values()) {
            if (d == Direction.UP) {
                continue;
            }
            BlockPos beside = pos.relative(d);
            if (!level.getBlockState(beside).isCollisionShapeFullBlock(level, beside)
                    && !level.getBlockState(beside).is(net.minecraft.world.level.block.Blocks.LAVA)) {
                return false;
            }
        }
        return true;
    }

    private SentryPotential() {
    }
}
