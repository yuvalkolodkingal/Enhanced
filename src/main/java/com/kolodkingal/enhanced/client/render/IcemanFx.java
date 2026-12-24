package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.iceman.IceSlideEntity;
import com.kolodkingal.enhanced.iceman.IcemanAbilities;
import com.kolodkingal.enhanced.network.IcemanFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What Iceman's power looks like (3.21): the Freeze Ray streaming white-blue cold from both his hands; a block of clear ice
 * round every creature he froze ({@link IcemanFxPayload#FREEZE}); the Ice Eruption ({@link IcemanFxPayload#ERUPTION}): one
 * cluster after another of great jagged crystals of ice bursting up out of the ground, standing, then shattering; his great
 * shield, a curved wall of thick ice before him; and his dome of ice. The ice is the game's own ice texture, tinted and
 * see-through, with a white glow on its edges. Drawn from {@link WorldEffectsRenderer}; ticked by {@link IcemanClient}.
 */
public final class IcemanFx {
    private static final ResourceLocation ICE = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/ice.png");
    private static final double MAX_DISTANCE = 160.0;
    private static final int GROW_TICKS = 4;
    private static final int SHATTER_TICKS = 8;

    private record Frozen(int entityId, long until) {
    }

    /** One cluster of crystals of an eruption (or of the ice slide's edges): standing {@code life} ticks, then shattering. */
    private record Spike(Vec3 at, float size, long rise, long seed, int life) {
    }

    private static final Map<Integer, Frozen> FROZEN = new HashMap<>();
    private static final List<Spike> SPIKES = new ArrayList<>();
    /** The ice arrows in flight (or stuck), by entity id: drawn as shards of ice. */
    private static final Map<Integer, Long> ARROWS = new HashMap<>();
    /** The way each ice arrow last flew (a stuck arrow keeps pointing that way). */
    private static final Map<Integer, Vec3> ARROW_DIR = new HashMap<>();
    /** How high over his ice each sliding Iceman is (blocks, his size taken out), by entity id: his body is drawn down onto it. */
    private static final Map<Integer, Float> SLIDE_GAP = new HashMap<>();
    private static final int SLIDE_SPIKE_LIFE = 24;
    /** (3.24.1) How far off the pieces of an ice slide are drawn. */
    private static final double SLIDE_DRAW_DISTANCE = 96.0;
    /** (3.21.2) His HUD, as the server last told it: what is left of his shield or dome, its full strength, when the giant ends. */
    private static float hudShield;
    private static float hudShieldMax;
    private static long hudGiantUntil;
    /** (3.21.2) How each frozen creature stood when it was frozen (body, head, yaw, pitch, swing), by entity id: it stays so. */
    private static final Map<Integer, float[]> POSE = new HashMap<>();

    private IcemanFx() {
    }

    public static void add(IcemanFxPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        switch (p.kind()) {
            case IcemanFxPayload.FREEZE -> FROZEN.put(p.entityId(), new Frozen(p.entityId(), now + p.ticks()));
            case IcemanFxPayload.ERUPTION -> {
                Vec3 dir = p.b().subtract(p.a());
                double length = dir.length();
                if (length < 1.0E-3) {
                    return;
                }
                dir = dir.scale(1.0 / length);
                float size = Math.max(1.0F, p.ticks() / 10.0F);
                double speed = IcemanAbilities.ERUPTION_SPEED * Math.max(1.0, size * 0.75);
                RandomSource r = RandomSource.create(p.extra());
                for (double d = 1.0; d <= length + 1.0E-3 && SPIKES.size() < 400; d += 1.0) {
                    Vec3 at = p.a().add(dir.scale(d));
                    BlockPos ground = IcemanAbilities.groundAt(level, at, 3, 6);
                    double y = ground == null ? at.y : ground.getY() + 1.0;
                    // a little to either side of the line, so it is a jagged wall of ice and not a fence
                    Vec3 side = new Vec3(-dir.z, 0, dir.x).scale((r.nextDouble() - 0.5) * 0.8 * size);
                    float grow = 0.75F + r.nextFloat() * 0.5F;
                    // (the spikes further along are a little taller: the wave builds up)
                    float s = size * grow * (float) (0.8 + 0.4 * Math.min(1.0, d / Math.max(1.0, length)));
                    SPIKES.add(new Spike(new Vec3(at.x, y, at.z).add(side), s, now + (long) Math.ceil((d - 1.0) / speed), r.nextLong(),
                            IcemanAbilities.SPIKE_TICKS));
                }
            }
            case IcemanFxPayload.SHATTER -> {
                RandomSource r = level.random;
                double radius = p.extra() / 10.0;
                for (int i = 0; i < 60; i++) {
                    Vec3 dir = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
                    Vec3 at = p.a().add(dir.scale(radius * r.nextDouble()));
                    level.addParticle(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, dir.x * 0.3, dir.y * 0.3, dir.z * 0.3);
                }
            }
            case IcemanFxPayload.ARROW -> ARROWS.put(p.entityId(), now + p.ticks());
            case IcemanFxPayload.HUD -> {
                hudShield = (float) p.a().x;
                hudShieldMax = (float) p.a().y;
                hudGiantUntil = (long) p.a().z;
            }
            default -> {
            }
        }
    }

    /**
     * While Iceman slides (his flight) and walks forward, he glides straight along where he looks: up it, down it, as on a
     * ramp of ice (the server lays the ice under him). (Here, not in {@link IcemanClient}: the server loads that one.)
     */
    static void slide(Minecraft mc) {
        net.minecraft.client.player.LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }
        PowerData data = Powers.get(player);
        if (!com.kolodkingal.enhanced.iceman.IcemanAbilities.slides(data) || !player.getAbilities().flying || player.zza <= 0.0F) {
            return;
        }
        double speed = IcemanClient.slideBlocksPerTick(EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.SLIDE_SPEED.get() : 0.08, player.getScale());
        if (player.isSprinting()) {
            speed *= 1.4;
        }
        player.setDeltaMovement(player.getLookAngle().scale(speed));
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        FROZEN.values().removeIf(f -> now >= f.until || level.getEntity(f.entityId) == null);
        holdPoses(mc, level);
        RandomSource random = level.random;
        for (Iterator<Spike> it = SPIKES.iterator(); it.hasNext(); ) {
            Spike s = it.next();
            long age = now - s.rise;
            if (age > s.life + SHATTER_TICKS) {
                it.remove();
                continue;
            }
            if (age == 0) {
                // it bursts out of the ground in a spray of ice and snow
                for (int i = 0; i < 8 * s.size; i++) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                            s.at.x + (random.nextDouble() - 0.5) * s.size, s.at.y + 0.1, s.at.z + (random.nextDouble() - 0.5) * s.size,
                            (random.nextDouble() - 0.5) * 0.4, 0.3 + random.nextDouble() * 0.4, (random.nextDouble() - 0.5) * 0.4);
                }
            } else if (age == s.life) {
                // and shatters
                for (int i = 0; i < 10 * s.size; i++) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()),
                            s.at.x + (random.nextDouble() - 0.5) * s.size, s.at.y + random.nextDouble() * 2.5 * s.size,
                            s.at.z + (random.nextDouble() - 0.5) * s.size, 0, 0, 0);
                }
            } else if (age > 0 && age < s.life && random.nextInt(6) == 0) {
                level.addParticle(ParticleTypes.SNOWFLAKE, s.at.x + (random.nextDouble() - 0.5) * s.size,
                        s.at.y + random.nextDouble() * 3.0 * s.size, s.at.z + (random.nextDouble() - 0.5) * s.size, 0, -0.02, 0);
            }
        }
        // the ice arrows: a trail of snow behind each
        ARROWS.entrySet().removeIf(e -> now >= e.getValue() || level.getEntity(e.getKey()) == null);
        ARROW_DIR.keySet().retainAll(ARROWS.keySet());
        for (int id : ARROWS.keySet()) {
            Entity arrow = level.getEntity(id);
            Vec3 move = arrow == null ? Vec3.ZERO : arrow.position().subtract(arrow.xo, arrow.yo, arrow.zo);
            if (move.lengthSqr() > 0.01) {
                ARROW_DIR.put(id, move.normalize());
                level.addParticle(ParticleTypes.SNOWFLAKE, arrow.getX(), arrow.getY(), arrow.getZ(), 0, 0, 0);
            }
        }
        // the ice slide: his body drawn down onto his ice, and crystals of ice bursting from the edges of his stair
        SLIDE_GAP.clear();
        for (AbstractClientPlayer player : level.players()) {
            if (!com.kolodkingal.enhanced.iceman.IcemanAbilities.slides(Powers.get(player)) || !(player.getAbilities().flying
                    || Powers.get(player).flying())) {
                continue;
            }
            float gap = gapUnder(level, player);
            SLIDE_GAP.put(player.getId(), gap / Math.max(0.1F, player.getScale()));
            if (sliding(player) && player.tickCount % 2 == 0 && SPIKES.size() < 400) {
                Vec3 move = player.position().subtract(player.xo, player.yo, player.zo);
                Vec3 flat = new Vec3(move.x, 0, move.z);
                flat = flat.lengthSqr() < 1.0E-4 ? player.getLookAngle().multiply(1, 0, 1) : flat;
                flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : flat.normalize();
                Vec3 side = new Vec3(-flat.z, 0, flat.x);
                double edge = IcemanAbilities.slideRadius(player) + 0.6;
                Vec3 foot = player.position().add(0, -gap, 0).subtract(flat.scale(0.8 * player.getScale()));
                int sign = random.nextBoolean() ? 1 : -1;
                float size = 0.3F * Math.max(1.0F, player.getScale() * 0.5F) * (0.7F + random.nextFloat() * 0.6F);
                SPIKES.add(new Spike(foot.add(side.scale(sign * edge)), size, now, random.nextLong(), SLIDE_SPIKE_LIFE));
            }
        }
        // (3.24.1) a new piece of an ice slide grows out in a spray of frost
        if (mc.player != null) {
            for (IceSlideEntity piece : level.getEntitiesOfClass(IceSlideEntity.class, mc.player.getBoundingBox().inflate(48.0))) {
                if (piece.tickCount == 1) {
                    double w = piece.width() * 0.4;
                    for (int i = 0; i < 3; i++) {
                        level.addParticle(ParticleTypes.SNOWFLAKE, piece.getX() + (random.nextDouble() - 0.5) * 2.0 * w, piece.top(),
                                piece.getZ() + (random.nextDouble() - 0.5) * 2.0 * w, 0, 0.04, 0);
                    }
                }
            }
        }
        // the Freeze Ray's cold: snow drifting along it
        for (AbstractClientPlayer player : level.players()) {
            if (Powers.get(player).is(Live.ICEMAN_RAY)) {
                Vec3 eye = player.getEyePosition();
                Vec3 to = target(player, 1.0F);
                for (int i = 0; i < 3; i++) {
                    Vec3 at = eye.lerp(to, random.nextDouble()).add(player.getLookAngle().scale(0.4));
                    level.addParticle(ParticleTypes.SNOWFLAKE, at.x, at.y - 0.25, at.z, (random.nextDouble() - 0.5) * 0.05, 0,
                            (random.nextDouble() - 0.5) * 0.05);
                }
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.ITEM_SNOWBALL, to.x, to.y, to.z, 0, 0.05, 0);
                }
            }
        }
    }

    public static void clear() {
        FROZEN.clear();
        POSE.clear();
        hudShield = 0.0F;
        hudShieldMax = 0.0F;
        hudGiantUntil = 0L;
        SPIKES.clear();
        ARROWS.clear();
        ARROW_DIR.clear();
        SLIDE_GAP.clear();
    }

    /**
     * (3.21.2) Iceman's HUD line for an ability: B (4) shows what his shield or dome can still stop before it shatters
     * ("32/50", green, then yellow and red as it wears), and V (3) the seconds the giant has left; otherwise the cooldown.
     */
    @org.jetbrains.annotations.Nullable
    public static net.minecraft.network.chat.Component hudStatus(net.minecraft.client.player.LocalPlayer player, PowerData data, int ability,
                                                                 long now) {
        if (ability == 4 && (data.is(Live.ICEMAN_SHIELD) || data.is(Live.ICEMAN_DOME)) && hudShieldMax > 0.0F) {
            float share = hudShield / hudShieldMax;
            net.minecraft.ChatFormatting colour = share > 0.5F ? net.minecraft.ChatFormatting.GREEN
                    : share > 0.25F ? net.minecraft.ChatFormatting.YELLOW : net.minecraft.ChatFormatting.RED;
            return net.minecraft.network.chat.Component.translatable("hud.enhanced.iceman.shield", Mth.ceil(hudShield), Mth.ceil(hudShieldMax))
                    .withStyle(colour);
        }
        if (ability == 3 && data.is(Live.ICEMAN_GIANT) && hudGiantUntil > 0L) {
            long left = Math.max(0L, hudGiantUntil - now);
            return net.minecraft.network.chat.Component.translatable("hud.enhanced.iceman.giant", (left + 19) / 20)
                    .withStyle(left < 200 ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.AQUA);
        }
        return com.kolodkingal.enhanced.client.PowerHud.cooldown(data, ability, now);
    }

    /** (3.21.2) The HUD's numbers, for the tests and the tour: shield left, its full strength, the giant's end. */
    public static float[] hudValues() {
        return new float[]{hudShield, hudShieldMax, hudGiantUntil};
    }

    /**
     * (3.21.2) Every frozen creature stays as it was frozen: its body, head and arms do not move (its legs stop mid-stride,
     * a swing stops where it was). The local player still looks round with his eyes (the camera); his body stays.
     */
    private static void holdPoses(Minecraft mc, ClientLevel level) {
        POSE.keySet().removeIf(id -> !frozenNow(level, id));
        java.util.Set<Integer> ids = new java.util.HashSet<>(FROZEN.keySet());
        if (mc.player != null && mc.player.hasEffect(com.kolodkingal.enhanced.registry.ModEffects.FROZEN)) {
            ids.add(mc.player.getId());
        }
        for (int id : ids) {
            if (!(level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity e)) {
                continue;
            }
            float[] p = POSE.computeIfAbsent(id, k -> new float[]{e.yBodyRot, e.getYHeadRot(), e.getYRot(), e.getXRot(), swingOf(e)});
            e.yBodyRot = p[0];
            e.yBodyRotO = p[0];
            e.swinging = false; e.attackAnim = p[4]; e.oAttackAnim = p[4]; // (26.3: a swing is its own animation there)
            e.walkAnimation.setSpeed(0.0F);
            if (e == mc.player) {
                // he cannot walk or leap out of it, only fall
                e.setDeltaMovement(0, Math.min(0.0, e.getDeltaMovement().y), 0);
                e.setSprinting(false);
                continue;
            }
            e.setYHeadRot(p[1]);
            e.yHeadRotO = p[1];
            e.setYRot(p[2]);
            e.yRotO = p[2];
            e.setXRot(p[3]);
            e.xRotO = p[3];
        }
    }

    private static float swingOf(net.minecraft.world.entity.LivingEntity e) {
        return e.attackAnim;
    }

    private static boolean frozenNow(ClientLevel level, int id) {
        if (FROZEN.containsKey(id)) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getId() == id && mc.player.hasEffect(com.kolodkingal.enhanced.registry.ModEffects.FROZEN);
    }

    /** Whether this Iceman is sliding along now (moving, not hovering in place). */
    public static boolean sliding(AbstractClientPlayer player) {
        return player.position().subtract(player.xo, player.yo, player.zo).lengthSqr() > 0.06 * 0.06;
    }

    /** How far (blocks, his size taken out) his body is drawn down onto the ice of his slide: 0 if he is on it. */
    public static float slideGap(int entityId) {
        return SLIDE_GAP.getOrDefault(entityId, 0.0F);
    }

    /** How high his feet are over the first solid thing below them (0 to 1.5 blocks; 0 if nothing is that near). */
    private static float gapUnder(ClientLevel level, Player player) {
        double y = player.getY();
        // (3.24.1) his slide's ice first: a piece of it right under his feet
        double best = Double.MAX_VALUE;
        for (IceSlideEntity piece : level.getEntitiesOfClass(IceSlideEntity.class, player.getBoundingBox().expandTowards(0, -1.5, 0))) {
            double gap = y - piece.top();
            if (gap >= -0.05 && gap < best) {
                best = gap;
            }
        }
        if (best <= 1.5) {
            return (float) Math.max(0.0, best);
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int k = 0; k <= 2; k++) {
            pos.set(Mth.floor(player.getX()), Mth.floor(y - 1.0E-3) - k, Mth.floor(player.getZ()));
            net.minecraft.world.phys.shapes.VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                double gap = y - (pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y));
                return gap >= 0.0 && gap <= 1.5 ? (float) gap : 0.0F;
            }
        }
        return 0.0F;
    }

    /** How many spikes of the Ice Eruption the client has now (for the dev tour). */
    public static int spikeCount() {
        return SPIKES.size();
    }

    /** Whether the client has this creature frozen in ice (for tests and the renderer). */
    public static boolean isFrozen(int entityId) {
        return FROZEN.containsKey(entityId);
    }

    private static Vec3 target(AbstractClientPlayer player, float partialTick) {
        double range = (EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.RAY_RANGE.get() : 7.0)
                * (1.0 + (player.getScale() > 1.5F ? (EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.GIANT_POWER.get() : 2.5) - 1.0 : 0.0));
        return Raycasts.any(player, range, e -> e != player && WandaAbilities.BEAM_TARGET.test(e), partialTick).getLocation();
    }

    // ---- drawing ----

    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick, float time) {
        List<IceSlideEntity> pieces = level.getEntitiesOfClass(IceSlideEntity.class, new AABB(camera, camera).inflate(SLIDE_DRAW_DISTANCE));
        boolean any = !FROZEN.isEmpty() || !SPIKES.isEmpty() || !ARROWS.isEmpty() || !pieces.isEmpty();
        if (!any) {
            for (AbstractClientPlayer player : level.players()) {
                PowerData data = Powers.get(player);
                if (data.is(Live.ICEMAN_RAY) || data.is(Live.ICEMAN_SHIELD) || data.is(Live.ICEMAN_DOME)) {
                    any = true;
                    break;
                }
            }
        }
        if (!any) {
            return;
        }
        long now = level.getGameTime();
        // 1: the ice (see-through, textured)
        VertexConsumer ice = buffers.getBuffer(SandRenderTypes.textured(ICE));
        for (Frozen f : FROZEN.values()) {
            Entity e = level.getEntity(f.entityId);
            if (e != null && e.position().distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                float melt = Mth.clamp((f.until - now - partialTick) / 10.0F, 0.0F, 1.0F);
                AABB box = e.getBoundingBox().move(e.getPosition(partialTick).subtract(e.position())).inflate(0.18, 0.12, 0.18);
                cube(pose, ice, box.move(-camera.x, -camera.y, -camera.z), 0xCFEFFF, 0.55F * melt);
            }
        }
        for (Spike s : SPIKES) {
            if (s.at.distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                spike(pose, ice, s, now, partialTick, camera, false);
            }
        }
        arrows(level, pose, ice, camera, partialTick, false);
        for (IceSlideEntity piece : pieces) {
            slidePiece(pose, ice, piece, partialTick, camera, time, false);
        }
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if (data.is(Live.ICEMAN_SHIELD)) {
                wall(pose, ice, player, partialTick, camera, time, false);
            }
            if (data.is(Live.ICEMAN_DOME)) {
                domeCrystals(pose, ice, player, partialTick, camera, time, false);
            }
        }
        buffers.endBatch(SandRenderTypes.textured(ICE));
        // 2: the glow (additive): the ray, and the bright edges of the ice
        VertexConsumer glow = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        for (Spike s : SPIKES) {
            if (s.at.distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                spike(pose, glow, s, now, partialTick, camera, true);
            }
        }
        arrows(level, pose, glow, camera, partialTick, true);
        for (IceSlideEntity piece : pieces) {
            slidePiece(pose, glow, piece, partialTick, camera, time, true);
        }
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if (data.is(Live.ICEMAN_RAY)) {
                ray(mc, player, pose, glow, camera, partialTick, time);
            }
            if (data.is(Live.ICEMAN_SHIELD)) {
                wall(pose, glow, player, partialTick, camera, time, true);
            }
            if (data.is(Live.ICEMAN_DOME)) {
                domeCrystals(pose, glow, player, partialTick, camera, time, true);
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_BEAM);
    }

    /** The Freeze Ray: a stream of white-blue cold from each of his hands to what he looks at, swirling. */
    private static void ray(Minecraft mc, AbstractClientPlayer player, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float time) {
        Vec3 target = target(player, partialTick);
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick);
        boolean firstPerson = mc.options.getCameraType().isFirstPerson() && player == mc.getCameraEntity();
        long seed = player.getId() * 104729L;
        float phase = time / BeamRenderer.SHAPE_TICKS;
        float w = Math.max(1.0F, player.getScale() * 0.5F);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 hand = StormFx.handOf(mc, player, side > 0 ? HumanoidArm.RIGHT : HumanoidArm.LEFT, eye, look, firstPerson, partialTick);
            Vec3 a = hand.subtract(camera);
            Vec3 b = target.subtract(camera);
            double length = a.distanceTo(b);
            if (length < 0.05) {
                continue;
            }
            float flicker = 0.85F + 0.15F * Mth.sin(time * 2.3F + side);
            List<Vec3> path = EnergyGeometry.flowingPath(a, b, Math.min(0.25, length * 0.03), seed + side * 13L, phase);
            EnergyGeometry.polyline(pose, vc, path, 0.42F * w, EnergyGeometry.argb(0x5FB8FF, 0.22F * flicker));
            EnergyGeometry.polyline(pose, vc, path, 0.2F * w, EnergyGeometry.argb(0xA8DEFF, 0.6F * flicker));
            EnergyGeometry.polyline(pose, vc, path, 0.07F * w, EnergyGeometry.argb(0xF4FCFF, 0.95F));
            // the cold spirals round the stream
            List<Vec3> spiral = new ArrayList<>();
            Vec3 dir = b.subtract(a).normalize();
            Vec3 u = dir.cross(new Vec3(0, 1, 0));
            u = u.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : u.normalize();
            Vec3 v = dir.cross(u).normalize();
            int steps = Math.max(8, (int) (length * 4));
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) steps;
                double angle = t * length * 3.0 - time * 0.6 + side;
                double rad = 0.12 * w * (0.4 + t);
                spiral.add(a.add(dir.scale(t * length)).add(u.scale(Math.cos(angle) * rad)).add(v.scale(Math.sin(angle) * rad)));
            }
            EnergyGeometry.polyline(pose, vc, spiral, 0.05F * w, EnergyGeometry.argb(0xDDF4FF, 0.7F));
            if (!firstPerson) {
                // (not in first person: there the hands are right before the eye, and the ring would fill the view)
                EnergyGeometry.ring(pose, vc, a, a.scale(-1), 0.14F * w, 0.1F * w, 12, EnergyGeometry.argb(0xEAF8FF, 0.8F * flicker));
            }
        }
        // a burst of frost where it strikes
        Vec3 b = target.subtract(camera);
        EnergyGeometry.ring(pose, vc, b, look.scale(-1), 0.5F * w, 0.25F * w, 16, EnergyGeometry.argb(0xBFE8FF, 0.45F));
    }

    /**
     * One cluster of the Ice Eruption: three to five jagged crystals of ice, leaning out from one point, each a hexagonal
     * prism with a pointed top. They burst up in {@link #GROW_TICKS} ticks (overshooting a little), stand, then sink and
     * fade as they shatter. {@code glow}: only their bright white edges, for the additive pass.
     */
    private static void spike(Matrix4f pose, VertexConsumer vc, Spike s, long now, float partialTick, Vec3 camera, boolean glow) {
        float age = now - s.rise + partialTick;
        if (age < 0.0F) {
            return;
        }
        float grow = age < GROW_TICKS ? AnimMath.ss(0.0F, 1.0F, age / GROW_TICKS) * 1.12F
                : age < GROW_TICKS + 3 ? Mth.lerp((age - GROW_TICKS) / 3.0F, 1.12F, 1.0F) : 1.0F;
        float fade = age < s.life ? 1.0F : Mth.clamp(1.0F - (age - s.life) / SHATTER_TICKS, 0.0F, 1.0F);
        if (fade <= 0.0F) {
            return;
        }
        RandomSource r = RandomSource.create(s.seed);
        int n = 3 + r.nextInt(3);
        Vec3 base = s.at.subtract(camera);
        for (int i = 0; i < n; i++) {
            double tiltDir = r.nextDouble() * Math.PI * 2.0;
            double tilt = i == 0 ? r.nextDouble() * 0.2 : 0.25 + r.nextDouble() * 0.45;
            double height = s.size * (i == 0 ? 2.6 + r.nextDouble() * 1.2 : 1.2 + r.nextDouble() * 1.4) * grow;
            double radius = s.size * (i == 0 ? 0.42 : 0.22 + r.nextDouble() * 0.15);
            Vec3 axis = new Vec3(Math.sin(tilt) * Math.cos(tiltDir), Math.cos(tilt), Math.sin(tilt) * Math.sin(tiltDir));
            Vec3 foot = base.add(axis.x * 0.15 * s.size - axis.x * 0.4, -0.35 * s.size, axis.z * 0.15 * s.size - axis.z * 0.4);
            // (sinking into the ground as it shatters)
            foot = foot.add(0, -(1.0F - fade) * height * 0.5, 0);
            crystal(pose, vc, foot, axis, radius * (0.6 + 0.4 * fade), height, r.nextDouble() * Math.PI, fade, glow);
        }
    }

    /** A hexagonal crystal from {@code foot} along {@code axis}: six faces up to its shoulder, then a point. */
    private static void crystal(Matrix4f pose, VertexConsumer vc, Vec3 foot, Vec3 axis, double radius, double height, double roll,
                                float fade, boolean glow) {
        Vec3 u = axis.cross(new Vec3(0, 0, 1));
        u = u.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : u.normalize();
        Vec3 v = axis.cross(u).normalize();
        double shoulder = height * 0.72;
        Vec3 top = foot.add(axis.scale(height));
        Vec3[] low = new Vec3[6];
        Vec3[] high = new Vec3[6];
        for (int k = 0; k < 6; k++) {
            double a = roll + k * Math.PI / 3.0;
            Vec3 off = u.scale(Math.cos(a) * radius).add(v.scale(Math.sin(a) * radius));
            low[k] = foot.add(off);
            high[k] = foot.add(axis.scale(shoulder)).add(off.scale(0.92));
        }
        if (glow) {
            int edge = EnergyGeometry.argb(0xEAF8FF, 0.45F * fade);
            for (int k = 0; k < 6; k += 2) {
                EnergyGeometry.ribbon(pose, vc, low[k], high[k], (float) (radius * 0.12), edge, edge);
                EnergyGeometry.ribbon(pose, vc, high[k], top, (float) (radius * 0.12), edge, EnergyGeometry.argb(0xFFFFFF, 0.7F * fade));
            }
            return;
        }
        for (int k = 0; k < 6; k++) {
            int k1 = (k + 1) % 6;
            // the faces darker towards the foot, lighter at the point: deep ice
            float shade = 0.75F + 0.25F * (float) Math.abs(Math.cos(roll + k));
            texQuad(pose, vc, low[k], low[k1], high[k1], high[k], 0.0F, 1.0F, 0.0F, (float) (shoulder / 2.0), 0.62F * shade, 0.84F * shade, 1.0F,
                    0.78F * fade);
            texQuad(pose, vc, high[k], high[k1], top, top, 0.0F, 1.0F, 0.0F, 0.6F, 0.85F, 0.95F, 1.0F, 0.85F * fade);
        }
    }

    /**
     * (3.24.1) One piece of his ice slide: a sheet of clear ice tilted along his way, a little longer than the gap to the
     * next piece so the slide is one ribbon of ice, with small crystals jutting from its edges. It grows out from under
     * his feet ({@link IceSlideEntity#GROW_TICKS}: from a sliver to its full width, the crystals bursting up), shimmers,
     * and in its last second cracks (bright cracks run over it, it sags and clouds over) before it shatters.
     */
    private static void slidePiece(Matrix4f pose, VertexConsumer vc, IceSlideEntity piece, float partialTick, Vec3 camera, float time,
                                   boolean glow) {
        float age = piece.tickCount + partialTick;
        int life = Math.max(1, piece.life());
        float size = piece.size();
        float grow = age < IceSlideEntity.GROW_TICKS ? AnimMath.ss(0.0F, 1.0F, age / IceSlideEntity.GROW_TICKS) : 1.0F;
        float crack = Mth.clamp((age - (life - IceSlideEntity.CRACK_TICKS)) / IceSlideEntity.CRACK_TICKS, 0.0F, 1.0F);
        float fade = 1.0F - 0.5F * crack * crack;
        float yaw = piece.getYRot() * Mth.DEG_TO_RAD;
        float pitch = piece.getXRot() * Mth.DEG_TO_RAD;
        Vec3 f = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
        Vec3 s = new Vec3(-f.z, 0, f.x);
        s = s.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : s.normalize();
        Vec3 up = s.cross(f);
        if (up.y < 0) {
            up = up.scale(-1);
        }
        RandomSource r = RandomSource.create(piece.getId() * 7919L);
        // (it sags a little as it cracks)
        Vec3 c = new Vec3(piece.getX(), piece.top(), piece.getZ()).subtract(camera).add(0, -0.12 * crack * size, 0);
        double half = piece.width() * 0.5 * (0.15 + 0.85 * grow);
        double length = IcemanAbilities.SLIDE_SPACING * size * 1.8 * (0.4 + 0.6 * grow);
        double thick = IceSlideEntity.THICK * size;
        Vec3 fl = f.scale(length * 0.5);
        Vec3 sw = s.scale(half);
        Vec3 a = c.subtract(fl).subtract(sw);
        Vec3 b = c.subtract(fl).add(sw);
        Vec3 d = c.add(fl).add(sw);
        Vec3 e = c.add(fl).subtract(sw);
        Vec3 down = up.scale(-thick);
        if (glow) {
            int edge = EnergyGeometry.argb(0xEAF8FF, (0.35F + 0.1F * Mth.sin(time * 0.2F + piece.getId())) * fade);
            EnergyGeometry.ribbon(pose, vc, a, e, (float) (0.05 * size), edge, edge);
            EnergyGeometry.ribbon(pose, vc, b, d, (float) (0.05 * size), edge, edge);
            if (crack > 0.0F) {
                // the cracks: bright jagged lines running over it, more of them as it goes
                int n = 1 + (int) (crack * 4);
                int line = EnergyGeometry.argb(0xFFFFFF, 0.8F * crack);
                for (int k = 0; k < n; k++) {
                    Vec3 p = c.add(s.scale((r.nextDouble() - 0.5) * half * 1.6)).add(f.scale((r.nextDouble() - 0.5) * length * 0.8)).add(up.scale(0.01));
                    for (int j = 0; j < 3; j++) {
                        Vec3 q = p.add(s.scale((r.nextDouble() - 0.5) * 0.7 * size)).add(f.scale((r.nextDouble() - 0.5) * 0.7 * size));
                        EnergyGeometry.ribbon(pose, vc, p, q, (float) (0.025 * size), line, line);
                        p = q;
                    }
                }
            }
        } else {
            float shimmer = 0.06F * Mth.sin(time * 0.15F + piece.getId() * 0.7F);
            float alpha = (0.55F + shimmer) * fade;
            float cloud = 1.0F - 0.25F * crack; // (it clouds over, whiter, as it cracks)
            float u = (float) (half * 2.0 / Math.max(1.0F, size));
            float v = (float) (length / Math.max(1.0F, size));
            texQuad(pose, vc, a, b, d, e, 0.0F, u, 0.0F, v, 0.68F * cloud + 0.3F * crack, 0.86F, 1.0F, alpha);
            texQuad(pose, vc, e.add(down), d.add(down), b.add(down), a.add(down), 0.0F, u, 0.0F, v, 0.55F, 0.75F, 0.95F, alpha * 0.8F);
            texQuad(pose, vc, a.add(down), e.add(down), e, a, 0.0F, v, 0.0F, 0.3F, 0.6F, 0.8F, 1.0F, alpha);
            texQuad(pose, vc, d.add(down), b.add(down), b, d, 0.0F, v, 0.0F, 0.3F, 0.6F, 0.8F, 1.0F, alpha);
        }
        // a crystal or two jutting from its edges, bursting up as it grows, shrinking as it cracks
        int crystals = 1 + r.nextInt(2);
        for (int k = 0; k < crystals; k++) {
            int sign = r.nextBoolean() ? 1 : -1;
            Vec3 foot = c.add(s.scale(sign * half * 0.95)).add(f.scale((r.nextDouble() - 0.5) * length * 0.6)).add(up.scale(-thick * 0.5));
            Vec3 axis = up.add(s.scale(sign * (0.35 + 0.4 * r.nextDouble()))).add(f.scale(-0.3 * r.nextDouble())).normalize();
            double height = size * (0.35 + 0.45 * r.nextDouble()) * grow * (1.0 - 0.6 * crack);
            crystal(pose, vc, foot, axis, size * (0.08 + 0.06 * r.nextDouble()), height, r.nextDouble() * Math.PI, fade, glow);
        }
    }

    /** Each ice arrow: a shard of clear ice, pointed the way it flies. */
    private static void arrows(ClientLevel level, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, boolean glow) {
        for (int id : ARROWS.keySet()) {
            Entity arrow = level.getEntity(id);
            if (arrow == null || arrow.position().distanceToSqr(camera) > MAX_DISTANCE * MAX_DISTANCE) {
                continue;
            }
            Vec3 dir = ARROW_DIR.getOrDefault(id, arrow.getDeltaMovement().lengthSqr() > 1.0E-4 ? arrow.getDeltaMovement().normalize()
                    : new Vec3(0, -1, 0));
            Vec3 at = arrow.getPosition(partialTick).subtract(camera);
            crystal(pose, vc, at.subtract(dir.scale(0.55)), dir, 0.075, 0.95, id * 0.7, 1.0F, glow);
        }
    }

    /**
     * His great shield: a curved wall of ice before him, as tall as two of him, facing where he looks. It is built as the
     * Ice Eruption's ice is: a row of great hexagonal crystals packed side by side, each its own height and leaning a little,
     * smaller ones jutting out before them, over a thinner sheet of ice that closes the gaps. {@code glow}: only the bright
     * edges of the crystals, for the additive pass.
     */
    private static void wall(Matrix4f pose, VertexConsumer vc, AbstractClientPlayer player, float partialTick, Vec3 camera, float time,
                             boolean glow) {
        float yaw = Mth.lerp(partialTick, player.yRotO, player.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 face = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 side = new Vec3(-face.z, 0, face.x);
        Vec3 feet = player.getPosition(partialTick).subtract(camera);
        double dist = IcemanAbilities.shieldDistance(player);
        double half = IcemanAbilities.shieldHalfWidth(player);
        double height = IcemanAbilities.shieldHeight(player);
        double thick = 0.25 * player.getScale();
        int columns = 9;
        double spacing = 2.0 * half / columns;
        float shimmer = 0.06F * Mth.sin(time * 0.15F);
        for (int i = 0; i < columns; i++) {
            double s0 = -half + spacing * i;
            double s1 = s0 + spacing;
            double sm = (s0 + s1) * 0.5;
            // curved: the ends bend back towards him
            double d0 = dist - 0.35 * (s0 * s0) / half;
            double d1 = dist - 0.35 * (s1 * s1) / half;
            double dm = dist - 0.35 * (sm * sm) / half;
            RandomSource r = RandomSource.create(player.getId() * 31L + i);
            double h = height * (0.78 + 0.22 * r.nextDouble());
            if (!glow) {
                // the sheet of ice behind the crystals, lower than them
                Vec3 a = feet.add(face.scale(d0 - thick)).add(side.scale(s0)).add(0, -0.3, 0);
                Vec3 b = feet.add(face.scale(d1 - thick)).add(side.scale(s1)).add(0, -0.3, 0);
                Vec3 up = new Vec3(0, h * 0.8, 0);
                texQuad(pose, vc, a, b, b.add(up), a.add(up), (float) (i / 2.0), (float) ((i + 1) / 2.0), 0.0F, (float) (h / 2.0),
                        0.7F, 0.88F, 1.0F, 0.32F + shimmer);
            }
            // the great crystal of the column, leaning a little out and to a side
            Vec3 foot = feet.add(face.scale(dm)).add(side.scale(sm)).add(0, -0.4 * player.getScale(), 0);
            Vec3 axis = new Vec3(0, 1, 0).add(face.scale(0.08 + 0.1 * r.nextDouble())).add(side.scale((r.nextDouble() - 0.5) * 0.25)).normalize();
            crystal(pose, vc, foot, axis, spacing * 0.62, h + 0.4 * player.getScale(), r.nextDouble() * Math.PI, 1.0F, glow);
            // and one or two smaller ones jutting out before it
            int small = 1 + r.nextInt(2);
            for (int k = 0; k < small; k++) {
                double along = (r.nextDouble() - 0.5) * spacing;
                Vec3 f2 = foot.add(face.scale(0.15 * player.getScale())).add(side.scale(along));
                Vec3 ax2 = new Vec3(0, 1, 0).add(face.scale(0.35 + 0.35 * r.nextDouble())).add(side.scale((r.nextDouble() - 0.5) * 0.6)).normalize();
                crystal(pose, vc, f2, ax2, spacing * (0.25 + 0.15 * r.nextDouble()), h * (0.3 + 0.3 * r.nextDouble()),
                        r.nextDouble() * Math.PI, 1.0F, glow);
            }
        }
    }

    /**
     * His dome (3.21.2: all of it ice, no energy): a closed ring of great crystals packed side by side where the dome stands,
     * each leaning in towards him so their points close over his head, as the Ice Eruption's ice; over a band of thinner ice
     * that fills the gaps between their feet, and with smaller crystals jutting out round the foot. {@code glow}: only the
     * bright edges of the crystals, for the additive pass.
     */
    private static void domeCrystals(Matrix4f pose, VertexConsumer vc, AbstractClientPlayer player, float partialTick, Vec3 camera,
                                     float time, boolean glow) {
        double radius = IcemanAbilities.domeRadius(player);
        double scale = player.getScale();
        Vec3 feet = player.getPosition(partialTick).subtract(camera).add(0, -0.35 * scale, 0);
        int n = Math.max(12, (int) Math.ceil(radius * Math.PI * 2.0 / (0.85 * scale)));
        double spacing = radius * Math.PI * 2.0 / n;
        float shimmer = 0.05F * Mth.sin(time * 0.15F);
        RandomSource r = RandomSource.create(player.getId() * 977L);
        for (int i = 0; i < n; i++) {
            double a = (i + 0.5) / n * Math.PI * 2.0;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 along = new Vec3(-out.z, 0, out.x);
            if (!glow) {
                // the band of ice between the feet of the crystals: a ring with no gaps
                double a0 = (double) i / n * Math.PI * 2.0;
                double a1 = (double) (i + 1) / n * Math.PI * 2.0;
                Vec3 p0 = feet.add(Math.cos(a0) * radius, 0, Math.sin(a0) * radius);
                Vec3 p1 = feet.add(Math.cos(a1) * radius, 0, Math.sin(a1) * radius);
                double band = radius * 0.75;
                Vec3 in0 = new Vec3(-Math.cos(a0), 0, -Math.sin(a0)).scale(band * 0.3);
                Vec3 in1 = new Vec3(-Math.cos(a1), 0, -Math.sin(a1)).scale(band * 0.3);
                texQuad(pose, vc, p0, p1, p1.add(in1).add(0, band, 0), p0.add(in0).add(0, band, 0), (float) (i / 2.0),
                        (float) ((i + 1) / 2.0), 0.0F, (float) (band / 2.0), 0.7F, 0.88F, 1.0F, 0.34F + shimmer);
            }
            // the great crystal, leaning in so that the ring closes over him
            double height = radius * (1.15 + 0.3 * r.nextDouble());
            double lean = 0.5 + 0.15 * r.nextDouble();
            Vec3 axis = new Vec3(0, 1, 0).add(out.scale(-lean)).add(along.scale((r.nextDouble() - 0.5) * 0.15)).normalize();
            Vec3 foot = feet.add(out.scale(radius * (0.98 + r.nextDouble() * 0.04)));
            crystal(pose, vc, foot, axis, spacing * 0.62, height, r.nextDouble() * Math.PI, 1.0F, glow);
            // and a smaller one jutting out from its foot
            Vec3 f2 = foot.add(out.scale(0.2 * scale)).add(along.scale((r.nextDouble() - 0.5) * spacing));
            Vec3 ax2 = new Vec3(0, 1, 0).add(out.scale(0.35 + r.nextDouble() * 0.4)).normalize();
            double size = scale * (0.6 + r.nextDouble() * 0.5);
            crystal(pose, vc, f2, ax2, 0.24 * size, (0.9 + r.nextDouble() * 1.0) * size, r.nextDouble() * Math.PI, 1.0F, glow);
        }
    }

    /** A see-through cube of ice (a frozen creature's). */
    private static void cube(Matrix4f pose, VertexConsumer vc, AABB b, int rgb, float alpha) {
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float bl = (rgb & 0xFF) / 255F;
        Vec3[] c = {new Vec3(b.minX, b.minY, b.minZ), new Vec3(b.maxX, b.minY, b.minZ), new Vec3(b.maxX, b.minY, b.maxZ),
                new Vec3(b.minX, b.minY, b.maxZ), new Vec3(b.minX, b.maxY, b.minZ), new Vec3(b.maxX, b.maxY, b.minZ),
                new Vec3(b.maxX, b.maxY, b.maxZ), new Vec3(b.minX, b.maxY, b.maxZ)};
        float w = (float) b.getXsize();
        float h = (float) b.getYsize();
        float d = (float) b.getZsize();
        texQuad(pose, vc, c[0], c[1], c[5], c[4], 0, w, 0, h, r, g, bl, alpha);
        texQuad(pose, vc, c[1], c[2], c[6], c[5], 0, d, 0, h, r, g, bl, alpha);
        texQuad(pose, vc, c[2], c[3], c[7], c[6], 0, w, 0, h, r, g, bl, alpha);
        texQuad(pose, vc, c[3], c[0], c[4], c[7], 0, d, 0, h, r, g, bl, alpha);
        texQuad(pose, vc, c[4], c[5], c[6], c[7], 0, w, 0, d, r, g, bl, alpha * 1.1F);
        texQuad(pose, vc, c[0], c[1], c[2], c[3], 0, w, 0, d, r, g, bl, alpha);
    }

    private static void texQuad(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1, float v0, float v1,
                                float r, float g, float bl, float alpha) {
        float al = Mth.clamp(alpha, 0.0F, 1.0F);
        vc.addVertex(pose, (float) a.x, (float) a.y, (float) a.z).setUv(u0, v1).setColor(r, g, bl, al);
        vc.addVertex(pose, (float) b.x, (float) b.y, (float) b.z).setUv(u1, v1).setColor(r, g, bl, al);
        vc.addVertex(pose, (float) c.x, (float) c.y, (float) c.z).setUv(u1, v0).setColor(r, g, bl, al);
        vc.addVertex(pose, (float) d.x, (float) d.y, (float) d.z).setUv(u0, v0).setColor(r, g, bl, al);
    }

    // ---- thermal vision (here, not in IcemanClient: the server loads that one) ----

    /**
     * Whether the local player's thermal vision shows this creature through the walls: every living thing in range, if that is
     * the style chosen in the settings (3.35.1); a thermal camera (the default) sees no heat through a wall.
     */
    public static boolean thermalReveals(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (!(entity instanceof LivingEntity) || entity instanceof net.minecraft.world.entity.decoration.ArmorStand
                || entity == mc.player || !entity.isAlive() || !com.kolodkingal.enhanced.client.ThermalVision.throughWalls(mc)) {
            return false;
        }
        double range = EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.THERMAL_RANGE.get() : 48;
        return entity.distanceToSqr(mc.player) <= range * range;
    }

    /** Warm creatures glow orange and red; the cold ones (the undead, the creatures of snow) blue. */
    public static int thermalColor(Entity entity) {
        if (entity.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)
                || entity.getType() == net.minecraft.world.entity.EntityType.SNOW_GOLEM
                || entity.getType() == net.minecraft.world.entity.EntityType.STRAY) {
            return 0x4FA8FF;
        }
        if (entity instanceof Player) {
            return 0xFF4A1A;
        }
        return entity instanceof net.minecraft.world.entity.monster.Enemy ? 0xFF7A1E : 0xFFC23A;
    }
}
