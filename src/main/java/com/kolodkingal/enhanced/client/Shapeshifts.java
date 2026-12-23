package com.kolodkingal.enhanced.client;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.LokiAbilities;
import com.kolodkingal.enhanced.client.render.ScaleFlip;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.TriState;
import com.kolodkingal.enhanced.platform.event.Side;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.platform.event.client.RenderNameTagEvent;
import com.kolodkingal.enhanced.platform.event.client.RenderPlayerEvent;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * How everyone sees Loki: in a creature's shape, the creature is drawn in place of his body (his position, his turn of
 * the head, his walk), with no name tag; in another player's shape he wears that player's skin and shows their name.
 * In first person nothing changes. While he hides behind his duplicates, nothing of him is drawn at all.
 */
@Subscriber(side = Side.CLIENT)
public final class Shapeshifts {
    /** The creature body drawn for each shapeshifted Loki (by player entity id). Never added to the level. */
    private static final Map<Integer, LivingEntity> BODIES = new HashMap<>();
    /** Creature types whose renderer failed with a stand-in body: Loki is drawn as himself instead. */
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();
    /** Guards against two Lokis wearing each other's faces. */
    private static int copying;

    @Subscribe(priority = Priority.HIGH)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (LokiAbilities.isHidden(player) || com.kolodkingal.enhanced.client.render.FantasticFx.hidden(player)) {
            // (3.27.7, Yuval) thermal vision sees the hidden by their heat (Sue invisible, those in her field, a hidden Loki):
            // drawn, and their warm shape drawn over them (Reed in his ball stays a ball)
            if (!(ThermalVision.on(Minecraft.getInstance()) && !com.kolodkingal.enhanced.power.Powers.get(player)
                    .is(com.kolodkingal.enhanced.power.Live.REED_BALL))) {
                event.setCanceled(true);
                return;
            }
        }
        if (shownAs != null) {
            return; // (one of the two shapes of a change being drawn: drawAs)
        }
        // (3.33) Mystique changing: her scales turn over from the one shape into the other.
        if (ScaleFlip.draw(player, event.getPartialTick(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight())) {
            event.setCanceled(true);
            return;
        }
        LivingEntity body = body(player);
        if (body != null && drawBody(player, body, event.getPartialTick(), event.getPoseStack(), event.getMultiBufferSource(),
                event.getPackedLight())) {
            event.setCanceled(true);
        }
    }

    /** Draws the creature in the player's place; false if its renderer can't. */
    private static boolean drawBody(Player player, LivingEntity body, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                    int light) {
        follow(player, body);
        pose.pushPose();
        try {
            swimPose(body, partialTick, pose);
            ShapeMoves.pose(body, partialTick, pose);
            render(body, Mth.lerp(partialTick, player.yRotO, player.getYRot()), partialTick, pose, buffers, light);
        } catch (RuntimeException e) {
            Enhanced.LOGGER.warn("Couldn't draw Loki as {}; drawing him as himself", EntityType.getKey(body.getType()), e);
            BROKEN.add(body.getType());
            BODIES.remove(player.getId());
            return false;
        } finally {
            pose.popPose();
        }
        return true;
    }

    private static void render(LivingEntity body, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body);
        renderer.render(body, yaw, partialTick, pose, buffers, light);
    }

    // ---- a change of shape (3.33): ScaleFlip draws the old shape and the new one ----

    /** The shape the player is drawn in now instead of the one in their data ({@link #drawAs}); null: the data's. */
    @Nullable
    private static String shownAs;

    /**
     * Draws the player in the shape {@code form} ("" for themselves) with their feet at 0, 0, 0: a creature's on
     * {@code body} (null: the one they are drawn with), a player's or their own with the player's own renderer.
     */
    public static boolean drawAs(Player player, String form, @Nullable LivingEntity body, float partialTick, MultiBufferSource buffers,
                                 int light) {
        LokiForm shape = LokiForm.parse(form).orElse(null);
        shownAs = form;
        try {
            if (shape != null && !shape.isPlayer()) {
                LivingEntity creature = body != null && body.getType() == shape.type() ? body : body(player);
                if (creature != null) {
                    return drawBody(player, creature, partialTick, new PoseStack(), buffers, light);
                }
            }
            render(player, Mth.lerp(partialTick, player.yRotO, player.getYRot()), partialTick, new PoseStack(), buffers, light);
            return true;
        } catch (RuntimeException e) {
            Enhanced.LOGGER.warn("Couldn't draw the change of shape from or to {}", form, e);
            return false;
        } finally {
            shownAs = null;
        }
    }

    /** The creature this player was last drawn as, or null. */
    @Nullable
    public static LivingEntity lastBody(Player player) {
        return BODIES.get(player.getId());
    }

    private static String form(PowerData data) {
        return shownAs != null ? shownAs : data.form();
    }

    // ---- the creature's own movements (3.33) ----

    /** Creatures whose own tick failed on a stand-in body: they only walk. */
    private static final Set<EntityType<?>> STILL = new HashSet<>();
    /** Monsters that move by themselves too; the other monsters' ticks do more than move them. */
    private static final Set<EntityType<?>> LIVELY = Set.of(EntityType.GUARDIAN, EntityType.PHANTOM, EntityType.BLAZE, EntityType.SLIME,
            EntityType.MAGMA_CUBE, EntityType.HOGLIN, EntityType.ZOGLIN, EntityType.RAVAGER, EntityType.IRON_GOLEM);
    /** How each creature in water swims (one a stand-in body). */
    private static final Map<LivingEntity, Swim> SWIMS = new WeakHashMap<>();

    /** The way a swimmer heads and tips, eased, this tick and the one before. */
    private static final class Swim {
        float yaw;
        float yawO;
        float pitch;
        float pitchO;
        float lift;
        float liftO;
        boolean wet;
    }

    private static boolean lively(LivingEntity body) {
        EntityType<?> type = body.getType();
        MobCategory kind = type.getCategory();
        return !STILL.contains(type) && EntityType.getKey(type).getNamespace().equals("minecraft")
                && (kind != MobCategory.MONSTER && kind != MobCategory.MISC || LIVELY.contains(type) || body instanceof AbstractHorse);
    }

    /** A creature of the water: it swims with its whole body, nose first. */
    private static boolean swims(EntityType<?> type) {
        return switch (type.getCategory()) {
            case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> true;
            default -> type == EntityType.TURTLE || type == EntityType.FROG || type == EntityType.TADPOLE || type == EntityType.GUARDIAN
                    || type == EntityType.ELDER_GUARDIAN;
        };
    }

    /** Of those, the ones whose model does not tip by itself when it swims up or down. */
    private static boolean tipped(EntityType<?> type) {
        return type.getCategory() == MobCategory.WATER_AMBIENT || type == EntityType.TURTLE || type == EntityType.FROG
                || type == EntityType.TADPOLE;
    }

    /**
     * One client tick of a stand-in body. (3.33, Yuval: "all shapeshifting to fish fix that it actually looks like you're
     * swimming") It was only ever placed, never ticked, so it did not know it was in water: a fish lay on its side and
     * flopped, a squid's arms and a bat's wings were stiff. Now an animal ticks in the player's place (silently, touching
     * nothing), and a creature of the water turns and tips the way the player swims.
     */
    public static void animate(Player player, LivingEntity body) {
        EntityType<?> type = body.getType();
        Vec3 way = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
        body.tickCount = player.tickCount; // (its movements are timed by it)
        boolean paced = false;
        if (lively(body)) {
            follow(player, body);
            ShapeMoves.tick(player, body, way);
            body.noPhysics = true;
            body.setSilent(true);
            body.setDeltaMovement(way);
            body.setAirSupply(body.getMaxAirSupply());
            try {
                body.tick();
                paced = true; // (it walks at its own pace: a camel strides, a dashing one does not)
            } catch (RuntimeException e) {
                Enhanced.LOGGER.warn("Couldn't move the shape of {} by itself", EntityType.getKey(type), e);
                STILL.add(type);
            }
            follow(player, body);
            body.setDeltaMovement(way);
        }
        if (!paced) {
            body.walkAnimation.update(player.walkAnimation.speed(), 1.0F);
        }
        if (swims(type)) {
            swim(player, body, way);
        }
    }

    private static void swim(Player player, LivingEntity body, Vec3 way) {
        boolean wet = player.isInWater();
        Swim s = SWIMS.get(body);
        if (s == null || !s.wet && wet) {
            s = new Swim();
            s.yaw = s.yawO = player.yBodyRot;
            SWIMS.put(body, s);
        }
        s.wet = wet;
        if (!wet) {
            return;
        }
        double level = way.horizontalDistance();
        double speed = way.length();
        float yaw = level > 0.03 ? (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F : player.getYRot();
        float pitch = speed > 0.03 ? (float) -(Mth.atan2(way.y, level) * Mth.RAD_TO_DEG) : 0.0F;
        s.yawO = s.yaw;
        s.yaw += Mth.wrapDegrees(yaw - s.yaw) * 0.35F;
        s.pitchO = s.pitch;
        s.pitch += (Mth.clamp(pitch, -75.0F, 75.0F) - s.pitch) * 0.25F;
        s.liftO = s.lift;
        s.lift += (Math.max(0.0F, (player.getBbHeight() - body.getBbHeight()) * 0.5F) - s.lift) * 0.3F;
        if (speed > 0.12 && player.getRandom().nextInt(3) == 0) {
            // bubbles from the beat of its tail
            Vec3 tail = player.position().subtract(way.normalize().scale(0.4 + body.getBbWidth() * 0.5));
            player.level().addParticle(ParticleTypes.BUBBLE, tail.x, tail.y + s.lift + body.getBbHeight() * 0.5, tail.z, 0.0, 0.02, 0.0);
        }
    }

    /** Puts a swimmer in the middle of the player, turned and tipped the way it swims. */
    private static void swimPose(LivingEntity body, float partialTick, PoseStack pose) {
        Swim s = SWIMS.get(body);
        if (s == null || !s.wet) {
            return;
        }
        body.yBodyRot = s.yaw;
        body.yBodyRotO = s.yaw - Mth.wrapDegrees(s.yaw - s.yawO);
        body.yHeadRot = body.yBodyRot;
        body.yHeadRotO = body.yBodyRotO;
        boolean tipped = tipped(body.getType());
        body.setXRot(tipped ? 0.0F : s.pitch);
        body.xRotO = tipped ? 0.0F : s.pitchO;
        pose.translate(0.0F, Mth.lerp(partialTick, s.liftO, s.lift), 0.0F);
        if (tipped) {
            float yaw = Mth.lerp(partialTick, body.yBodyRotO, body.yBodyRot);
            float middle = body.getBbHeight() * 0.5F;
            pose.translate(0.0F, middle, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, s.pitchO, s.pitch)));
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.translate(0.0F, -middle, 0.0F);
        }
    }

    /** A copied player's name over Loki's head; none over an animal's (3.34.2, Yuval: "so you look like a normal animal"). */
    @Subscribe
    public static void onRenderNameTag(RenderNameTagEvent event) {
        if (event.getEntity() instanceof Player player) {
            LokiForm form = playerForm(player);
            if (form != null) {
                event.setContent(Component.literal(form.name()));
            } else if (body(player) != null) {
                event.setCanRender(TriState.FALSE);
            }
        }
    }

    /** Keeps each creature body walking in step with its Loki; called every client tick. */
    public static void tick(ClientLevel level) {
        ScaleFlip.tick(level); // (first: it keeps the body of the shape before)
        BODIES.entrySet().removeIf(e -> !(level.getEntity(e.getKey()) instanceof Player player)
                || e.getValue().level() != level || body(player) != e.getValue());
        for (Map.Entry<Integer, LivingEntity> e : BODIES.entrySet()) {
            Player player = (Player) level.getEntity(e.getKey());
            animate(player, e.getValue());
        }
    }

    public static void clear() {
        BODIES.clear();
        SWIMS.clear();
        ShapeMoves.clear();
        ScaleFlip.clear();
    }

    /** The name Loki shows: a copied player's, or his own. */
    public static Component shownName(Player player) {
        LokiForm form = playerForm(player);
        return form != null ? Component.literal(form.name()) : player.getDisplayName();
    }

    /**
     * Whether Loki's tricks change the skin this player is drawn with: Loki, or (3.4) a custom hero with his Shapeshift
     * or his Frost Giant form (which paints whatever skin the custom hero wears).
     */
    public static boolean changesSkin(Player player) {
        PowerData data = Powers.get(player);
        return data.has(HeroAbility.LOKI_SHAPESHIFT) || data.has(HeroAbility.LOKI_FROST_GIANT)
                || data.has(HeroAbility.WITCH_SHAPESHIFT) // (3.29: a witch of Latveria's change of shape)
                || data.has(HeroAbility.MYSTIQUE_SHAPESHIFT); // (3.32: and Mystique's)
    }

    /**
     * The skin of the player Loki copied, or null if he isn't in a player's shape (or it is his own first-person
     * view, which never changes): their current skin if they are nearby, otherwise the skin they joined with.
     */
    @Nullable
    public static PlayerSkin copiedSkin(AbstractClientPlayer loki) {
        LokiForm form = playerForm(loki);
        Minecraft mc = Minecraft.getInstance();
        if (form == null || (loki == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())) {
            return null;
        }
        if (copying == 0 && mc.level != null && mc.level.getPlayerByUUID(form.player()) instanceof AbstractClientPlayer other && other != loki) {
            copying++;
            try {
                return other.getSkin();
            } finally {
                copying--;
            }
        }
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(form.player());
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(form.player());
    }

    @Nullable
    private static LokiForm playerForm(Player player) {
        PowerData data = Powers.get(player);
        if (!data.has(HeroAbility.LOKI_SHAPESHIFT) && !data.has(HeroAbility.WITCH_SHAPESHIFT)
                && !data.has(HeroAbility.MYSTIQUE_SHAPESHIFT) || form(data).isEmpty()) {
            return null;
        }
        return LokiForm.parse(form(data)).filter(LokiForm::isPlayer).orElse(null);
    }

    /** The creature body to draw for this player, made the first time it's needed; null to draw the player. */
    @Nullable
    private static LivingEntity body(Player player) {
        PowerData data = Powers.get(player);
        // (3.3: a custom hero's Shapeshifting "creature" takes a shape the same way.)
        // (3.29: and a witch of Latveria's, Power.DOOM_WITCH; 3.32: and Mystique's, also when Rogue has absorbed her power)
        LokiForm form = (data.power() == Power.LOKI || data.power() == Power.CUSTOM || data.power() == Power.DOOM_WITCH
                || data.has(HeroAbility.MYSTIQUE_SHAPESHIFT))
                && !form(data).isEmpty() ? LokiForm.parse(form(data)).orElse(null) : null;
        if (form == null || form.isPlayer() || BROKEN.contains(form.type())) {
            return null;
        }
        LivingEntity body = BODIES.get(player.getId());
        if (body != null && body.getType() == form.type() && body.level() == player.level()) {
            return body;
        }
        Entity created = form.type().create(player.level());
        if (!(created instanceof LivingEntity living)) {
            BROKEN.add(form.type());
            return null;
        }
        BODIES.put(player.getId(), living);
        return living;
    }

    /** Puts the creature where Loki is, turned and moving as he is, holding what he holds. */
    private static void follow(Player player, LivingEntity body) {
        body.setPos(player.getX(), player.getY(), player.getZ());
        body.xo = player.xo;
        body.yo = player.yo;
        body.zo = player.zo;
        body.xOld = player.xOld;
        body.yOld = player.yOld;
        body.zOld = player.zOld;
        body.setYRot(player.getYRot());
        body.yRotO = player.yRotO;
        body.setXRot(player.getXRot());
        body.xRotO = player.xRotO;
        body.yBodyRot = player.yBodyRot;
        body.yBodyRotO = player.yBodyRotO;
        body.yHeadRot = player.yHeadRot;
        body.yHeadRotO = player.yHeadRotO;
        body.setOnGround(player.onGround());
        body.setInvisible(player.isInvisible());
        body.setSharedFlagOnFire(player.isOnFire());
        body.attackAnim = player.attackAnim;
        body.oAttackAnim = player.oAttackAnim;
        body.hurtTime = player.hurtTime;
        body.hurtDuration = player.hurtDuration;
        body.deathTime = player.deathTime;
        body.setItemSlot(EquipmentSlot.MAINHAND, player.getMainHandItem());
        body.setItemSlot(EquipmentSlot.OFFHAND, player.getOffhandItem());
    }

    private Shapeshifts() {
    }
}
