package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The client side of the Fantastic Four (3.26): what {@link FantasticFxPayload} says happened, drawn in the world (from
 * {@code WorldEffectsRenderer}): Mister Fantastic's arm stretched out to his punch, his neck stretched out with his head at
 * its end (and, for himself, his eyes there), his ball; the Invisible Woman's force waves, the fields round what she holds
 * and the fields she hurls, and the faint edge of her field of invisibility; the Torch's Supernova ring; the Thing's quakes.
 * Who is unseen is decided here too ({@link #hidden}): Sue while invisible, and every player in her field.
 */
public final class FantasticFx {
    private static final int REED_BLUE = 0x2E6FD8;
    private static final int REED_SKIN = 0xE7B897;
    private static final int SUE_BLUE = 0x9FDCFF;
    private static final double DRAW_DISTANCE = 128.0;
    private static final int NOVA_TICKS = 30;
    /** How fast he steers his stretched head (blocks a tick). */
    private static final double HEAD_SPEED = 0.6;
    /** (3.26.1) How far each ball has rolled: player id → {last x, last z, angle, axis x, axis z}. */
    private static final Map<Integer, double[]> ROLL = new HashMap<>();
    /** When each Torch's blast began (the client's time), for its ramp-up. */
    private static final Map<Integer, Float> BLAST_SINCE = new HashMap<>();
    /** Who was invisible last tick (Sue), for the shimmer as she fades out and in. */
    private static final java.util.Set<Integer> UNSEEN = new java.util.HashSet<>();

    /** A moment drawn for a while: kind, who, where, since when, how long. */
    private record Moment(int kind, int entityId, Vec3 a, Vec3 b, int arg, int arg2, long start, int life) {
    }

    private static final List<Moment> MOMENTS = new ArrayList<>();
    /** Reed's heads out: player id → where. */
    private static final Map<Integer, Vec3> HEADS = new HashMap<>();
    /** Sue's fields of invisibility: her id → (center, radius). */
    /** (3.26.3) Sue's force shields: her id to {x, y, z, radius, health, struck at, raised at, last told of}. */
    private static final Map<Integer, double[]> SHIELDS = new java.util.HashMap<>();
    private static final Map<Integer, double[]> FIELDS = new HashMap<>();
    /** Sue's grabs: target id → her id. */
    private static final Map<Integer, Integer> GRABS = new HashMap<>();
    /** Sue's hurled fields: id → moment. */
    private static final Map<Integer, Moment> HURLS = new HashMap<>();

    private static ArmorStand eye;
    /** (MindTour's pictures) The camera stays where it is set while his head is out. */
    public static boolean devOutsideView;

    private FantasticFx() {
    }

    // ---- what the server says ----

    public static void onPayload(FantasticFxPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        switch (p.kind()) {
            case FantasticFxPayload.STRETCH -> {
                MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), p.arg2(), now, Math.max(2, p.arg())));
            }
            case FantasticFxPayload.HEAD -> {
                if (p.arg() == 1) {
                    if (mc.player != null && p.entityId() == mc.player.getId() && HEADS.containsKey(p.entityId())) {
                        return; // (3.26.1: he steers his own head here; the server only follows)
                    }
                    HEADS.put(p.entityId(), p.a());
                    if (mc.level.getEntity(p.entityId()) instanceof Player reed) {
                        ReedFx.headMoved(mc.level, reed, p.a(), now);
                    }
                } else {
                    HEADS.remove(p.entityId());
                    ReedFx.headBack(p.entityId());
                }
            }
            case FantasticFxPayload.PUSH -> {
                MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), 0, now, 22));
                for (int i = 0; i < 70; i++) {
                    Vec3 at = p.a().add(p.b().scale(1.5 + mc.level.random.nextDouble() * p.arg()));
                    mc.level.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, p.b().x * 0.6, p.b().y * 0.6, p.b().z * 0.6);
                }
            }
            case FantasticFxPayload.GRAB -> {
                if (p.arg2() == 1) {
                    GRABS.put(p.arg(), p.entityId());
                } else {
                    GRABS.remove(p.arg());
                }
            }
            case FantasticFxPayload.HURL -> HURLS.put(p.arg(), new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), 0, now, 80));
            case FantasticFxPayload.HURL_END -> {
                HURLS.remove(p.arg());
                MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), Vec3.ZERO, 3, 0, now, 10));
            }
            case FantasticFxPayload.FIELD -> {
                if (p.arg2() == 1) {
                    FIELDS.put(p.entityId(), new double[] {p.a().x, p.a().y, p.a().z, p.arg() / 10.0});
                } else {
                    FIELDS.remove(p.entityId());
                }
            }
            case FantasticFxPayload.SHIELD -> {
                if (p.arg2() > 0) {
                    double[] old = SHIELDS.get(p.entityId());
                    SHIELDS.put(p.entityId(), new double[] {p.a().x, p.a().y, p.a().z, p.arg() / 10.0, p.arg2(),
                            old != null && old[4] > p.arg2() ? now : old != null ? old[5] : -100, old != null ? old[6] : now, now});
                    com.kolodkingal.enhanced.fantastic.SueShield.clientDome(mc.level, p.entityId(), p.a(), p.arg() / 10.0);
                } else {
                    SHIELDS.remove(p.entityId());
                    com.kolodkingal.enhanced.fantastic.SueShield.clientDome(mc.level, p.entityId(), p.a(), 0);
                }
            }
            case FantasticFxPayload.COSMIC -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), Vec3.ZERO, p.arg(), 0, now, 60));
            case FantasticFxPayload.NOVA -> {
                MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), Vec3.ZERO, p.arg(), 0, now, NOVA_TICKS));
                // (3.26.1) the burst: flames thrown out all round, embers and lava sparks
                for (int i = 0; i < 160; i++) {
                    double a = mc.level.random.nextDouble() * Math.PI * 2;
                    double up = (mc.level.random.nextDouble() - 0.3) * 0.5;
                    double speed = 0.5 + mc.level.random.nextDouble() * 0.9;
                    mc.level.addParticle(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, p.a().x, p.a().y + 1.0, p.a().z,
                            Math.cos(a) * speed, up, Math.sin(a) * speed);
                }
            }
            case FantasticFxPayload.SWING, FantasticFxPayload.WRAP, FantasticFxPayload.PULL, FantasticFxPayload.WIND,
                 FantasticFxPayload.IMPACT, FantasticFxPayload.BOUNCE, FantasticFxPayload.FLING -> ReedFx.onPayload(mc, p, now);
            case FantasticFxPayload.QUAKE -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), Vec3.ZERO, p.arg(), p.arg2(), now,
                    p.arg2() == 1 ? 16 : 8));
            default -> {
            }
        }
    }

    // ---- who is unseen ----

    /** Whether this player is not drawn: Sue invisible, or anyone in one of her fields (not to herself in first person). */
    public static boolean hidden(Player player) {
        PowerData data = Powers.get(player);
        if (data.is(Live.SUE_INVISIBLE) || data.is(Live.REED_BALL)) {
            return true;
        }
        if (FIELDS.isEmpty()) {
            return false;
        }
        Vec3 at = player.position().add(0, player.getBbHeight() * 0.5, 0);
        for (double[] f : FIELDS.values()) {
            double dx = at.x - f[0];
            double dy = at.y - f[1];
            double dz = at.z - f[2];
            if (dx * dx + dy * dy + dz * dz <= f[3] * f[3]) {
                return true;
            }
        }
        return false;
    }

    // ---- every tick ----

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            MOMENTS.clear();
            HEADS.clear();
            FIELDS.clear();
            SHIELDS.clear();
            com.kolodkingal.enhanced.fantastic.SueShield.clearClient();
            GRABS.clear();
            HURLS.clear();
            dropEye(mc);
            return;
        }
        carKeys(mc);
        ReedFx.tick(mc);
        rocketCamera(mc);
        long now = mc.level.getGameTime();
        MOMENTS.removeIf(m -> now - m.start() > m.life());
        HURLS.values().removeIf(m -> now - m.start() > m.life());
        // (3.32.1) a force shield the server has said nothing of for three seconds is gone (it came down while we were far away)
        SHIELDS.entrySet().removeIf(s -> {
            boolean gone = Math.abs(now - s.getValue()[7]) > 60;
            if (gone) {
                com.kolodkingal.enhanced.fantastic.SueShield.clientDome(mc.level, s.getKey(), Vec3.ZERO, 0);
            }
            return gone;
        });
        // Sue's fields go with her (3.26.1)
        for (Map.Entry<Integer, double[]> f : FIELDS.entrySet()) {
            if (mc.level.getEntity(f.getKey()) instanceof Player sue) {
                f.getValue()[0] = sue.getX();
                f.getValue()[1] = sue.getY() + sue.getBbHeight() * 0.5;
                f.getValue()[2] = sue.getZ();
            }
        }
        for (Player p : mc.level.players()) {
            PowerData data = Powers.get(p);
            // Sue fades out and in with a shimmer of light
            boolean unseen = data.is(Live.SUE_INVISIBLE);
            if (unseen != UNSEEN.contains(p.getId())) {
                if (unseen) {
                    UNSEEN.add(p.getId());
                } else {
                    UNSEEN.remove(p.getId());
                }
                for (int i = 0; i < 40; i++) {
                    mc.level.addParticle(ParticleTypes.END_ROD, p.getRandomX(0.9), p.getRandomY(), p.getRandomZ(0.9),
                            (mc.level.random.nextDouble() - 0.5) * 0.05, 0.02, (mc.level.random.nextDouble() - 0.5) * 0.05);
                }
            }
            // the Torch's blast throws flames and embers along its stream
            if (data.has(com.kolodkingal.enhanced.custom.HeroAbility.TORCH_BLAST) && data.is(Live.BEAM_FIRING)) {
                Vec3 from = p.getEyePosition();
                Vec3 look = p.getLookAngle();
                // (3.32.1) none beyond the shield that ends it (they drift 3 blocks or so on)
                double far = Mth.clamp(com.kolodkingal.enhanced.ability.FireStops.streamEnd(p, 19.5, 1.0F).distanceTo(from) - 3.0, 1.5, 16.5);
                for (int i = 0; i < 6; i++) {
                    double d = 1.5 + mc.level.random.nextDouble() * (far - 1.5);
                    Vec3 at = from.add(look.scale(d));
                    double spread = 0.1 + d * 0.06;
                    mc.level.addParticle(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME,
                            at.x + (mc.level.random.nextDouble() - 0.5) * spread, at.y + (mc.level.random.nextDouble() - 0.5) * spread,
                            at.z + (mc.level.random.nextDouble() - 0.5) * spread, look.x * 0.3, look.y * 0.3 + 0.02, look.z * 0.3);
                }
            }
        }
        // Reed's eyes go out with his head; he steers it with the movement keys (3.26.1), his body staying put
        Vec3 head = HEADS.get(mc.player.getId());
        if (head != null && Powers.get(mc.player).is(Live.REED_HEAD)) {
            head = steer(mc, head);
            head = ReedFx.shownHead(mc.player, head, now, 1.0F);
            boolean fresh = eye == null;
            if (fresh) {
                eye = new ArmorStand(mc.level, head.x, head.y, head.z);
                eye.setInvisible(true);
                eye.setNoGravity(true);
            }
            // (3.30.1, Yuval: "fix the long neck POV") the camera glides between ticks as the head does (it was set
            // without its last place, so the view jumped 20 times a second)
            double px = eye.getX();
            double py = eye.getY();
            double pz = eye.getZ();
            eye.setPos(head.x, head.y - eye.getEyeHeight(), head.z);
            if (fresh) {
                px = eye.getX();
                py = eye.getY();
                pz = eye.getZ();
            }
            eye.xo = px;
            eye.yo = py;
            eye.zo = pz;
            eye.xOld = px;
            eye.yOld = py;
            eye.zOld = pz;
            turnEye(mc);
            if (mc.getCameraEntity() != eye && !devOutsideView) {
                mc.setCameraEntity(eye);
            }
        } else {
            dropEye(mc);
        }
        // the fire of the Torch, the glow of a grab
        for (Map.Entry<Integer, Integer> grab : GRABS.entrySet()) {
            Entity e = mc.level.getEntity(grab.getKey());
            if (e != null && mc.level.random.nextInt(3) == 0) {
                mc.level.addParticle(ParticleTypes.END_ROD, e.getRandomX(0.8), e.getRandomY(), e.getRandomZ(0.8), 0, 0.01, 0);
            }
        }
    }

    /** One tick of steering his own head: forward and back along his look, sideways, up (jump) and down (sneak). */
    private static Vec3 steer(Minecraft mc, Vec3 head) {
        Vec3 look = mc.player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 right = new Vec3(-flat.z, 0, flat.x);
        Vec3 move = Vec3.ZERO;
        if (mc.screen == null) {
            if (mc.options.keyUp.isDown()) {
                move = move.add(look);
            }
            if (mc.options.keyDown.isDown()) {
                move = move.subtract(look);
            }
            if (mc.options.keyRight.isDown()) {
                move = move.add(right);
            }
            if (mc.options.keyLeft.isDown()) {
                move = move.subtract(right);
            }
            if (mc.options.keyJump.isDown()) {
                move = move.add(0, 1, 0);
            }
            if (mc.options.keyShift.isDown()) {
                move = move.add(0, -1, 0);
            }
        }
        if (move.lengthSqr() < 1.0E-6) {
            return head;
        }
        Vec3 to = head.add(move.normalize().scale(HEAD_SPEED));
        Vec3 eyes = mc.player.getEyePosition();
        if (to.distanceTo(eyes) > com.kolodkingal.enhanced.fantastic.ReedAbilities.HEAD_RANGE) {
            to = eyes.add(to.subtract(eyes).normalize().scale(com.kolodkingal.enhanced.fantastic.ReedAbilities.HEAD_RANGE - 0.01));
        }
        BlockPos pos = BlockPos.containing(to);
        if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
            return head;
        }
        // (3.30.1) the whole head stays clear of blocks (not only its middle), so his view never looks into a wall
        if (!mc.level.noCollision(net.minecraft.world.phys.AABB.ofSize(to, 0.5, 0.5, 0.5))) {
            return head;
        }
        HEADS.put(mc.player.getId(), to);
        ReedFx.headMoved(mc.level, mc.player, to, mc.level.getGameTime());
        com.kolodkingal.enhanced.platform.net.Net.sendToServer(new com.kolodkingal.enhanced.network.FantasticHeadPayload(to.x, to.y, to.z));
        return to;
    }

    /** (3.26.2) The keys of the one driving a car to fly, for the car's own tick on this side. */
    /** The camera he had before the rocket took it (null: the rocket has not). */
    private static net.minecraft.client.CameraType beforeRocket;

    /**
     * (3.27.3, Yuval: easier) Inside the rocket the first-person view saw only its grey hull: while he rides it, the
     * camera stands behind him (the rocket and the sky in view), and goes back to his own when he is out.
     */
    private static void rocketCamera(Minecraft mc) {
        boolean riding = mc.player.getVehicle() instanceof com.kolodkingal.enhanced.fantastic.world.RocketEntity;
        if (riding && beforeRocket == null) {
            beforeRocket = mc.options.getCameraType();
            if (beforeRocket.isFirstPerson()) {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            }
        } else if (!riding && beforeRocket != null) {
            if (mc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_BACK) {
                mc.options.setCameraType(beforeRocket);
            }
            beforeRocket = null;
        }
    }

    private static void carKeys(Minecraft mc) {
        float[] in = com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.CLIENT_INPUT;
        boolean driving = mc.screen == null
                && mc.player.getVehicle() instanceof com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity car && car.parked();
        var o = mc.options;
        in[0] = !driving ? 0 : (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        in[1] = !driving ? 0 : (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
        in[2] = !driving ? 0 : (o.keyJump.isDown() ? 1 : 0) - (o.keySprint.isDown() ? 1 : 0);
        // (3.27.3) his own game flies the car (FlyingCarEntity#flyHere); the server is told the keys and where it is, each tick
        double[] at = com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.drivenHere(mc.player);
        if (at != null) {
            com.kolodkingal.enhanced.platform.net.Net.sendToServer(new com.kolodkingal.enhanced.network.FlyingCarPayload(
                    com.kolodkingal.enhanced.network.FlyingCarPayload.pack((int) in[0], (int) in[1], (int) in[2]), at[0], at[1], at[2], (float) at[3]));
        }
    }


    /** (3.30.1) Whether this client looks out of Reed's stretched-out head now. */
    static boolean headView(Minecraft mc) {
        return eye != null && mc.getCameraEntity() == eye;
    }

    private static void turnEye(Minecraft mc) {
        if (eye == null || mc.player == null) {
            return;
        }
        eye.yRotO = eye.getYRot();
        eye.xRotO = eye.getXRot();
        eye.setYRot(mc.player.getYRot());
        eye.setXRot(mc.player.getXRot());
        eye.setYHeadRot(mc.player.getYRot());
        eye.yHeadRotO = eye.yRotO;
    }

    private static void dropEye(Minecraft mc) {
        if (eye != null) {
            if (mc.getCameraEntity() == eye && mc.player != null) {
                mc.setCameraEntity(mc.player);
            }
            eye = null;
        }
    }

    // ---- drawing ----

    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick, float time) {
        boolean any = ReedFx.any() || !MOMENTS.isEmpty() || !HEADS.isEmpty() || !FIELDS.isEmpty() || !SHIELDS.isEmpty() || !GRABS.isEmpty() || !HURLS.isEmpty();
        List<AbstractClientPlayer> balls = new ArrayList<>();
        List<AbstractClientPlayer> torches = new ArrayList<>();
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if (data.is(Live.REED_BALL)) {
                balls.add(player);
            }
        }
        if (!any && balls.isEmpty() && torches.isEmpty()) {
            return;
        }
        turnEye(mc);
        long now = level.getGameTime();
        float t = now + partialTick;
        VertexConsumer vc = buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL);
        // Reed: his arm (the arm itself, stretched: the model's own right arm is hidden meanwhile), his neck with his own head at its
        // end (the head on his shoulders is hidden), his ball with the 4 on it and his head on top
        List<Object[]> skinHeads = new ArrayList<>();
        List<Object[]> stretched = new ArrayList<>();
        List<Object[]> necks = new ArrayList<>();
        List<Object[]> balled = new ArrayList<>();
        for (Moment m : MOMENTS) {
            if (m.kind() == FantasticFxPayload.STRETCH && level.getEntity(m.entityId()) instanceof AbstractClientPlayer reed) {
                // (3.30, the feeling) out fast to the target (overshooting a hair), a beat there, then a rubbery snap back
                float out = ReedFx.punchOut(t - m.start(), m.life(), m.arg2());
                Vec3 shoulder = shoulder(reed, partialTick);
                Vec3 fist = shoulder.add(m.a().subtract(shoulder).scale(Math.max(0.12F, out)));
                out = Mth.clamp(out, 0, 1);
                float scale = (float) reed.getScale();
                Vec3 sa = shoulder.subtract(camera);
                Vec3 fa = fist.subtract(camera);
                // (3.27.2) his own arm, stretched: smooth, round, in his skin's own colours
                stretched.add(new Object[]{reed, shoulder, fist, out});
            }
        }
        for (Map.Entry<Integer, Vec3> head : HEADS.entrySet()) {
            if (level.getEntity(head.getKey()) instanceof AbstractClientPlayer reed && reed.position().distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                float scale = (float) reed.getScale();
                Vec3 at = ReedFx.shownHead(reed, head.getValue(), t, partialTick);
                float yawH = reed.getYHeadRot() * Mth.DEG_TO_RAD;
                float pitchH = reed.getXRot() * Mth.DEG_TO_RAD;
                Vec3 hf = new Vec3(-Mth.sin(yawH) * Mth.cos(pitchH), -Mth.sin(pitchH), Mth.cos(yawH) * Mth.cos(pitchH));
                Vec3 hr = new Vec3(-Mth.cos(yawH), 0, -Mth.sin(yawH));
                // (3.27.2) one smooth neck of his own skin, round the corners his head went round, into the bottom of his head
                // (3.30.1, Yuval: "fix the long neck POV and the F5 look") looking out of his own head, the neck stops short
                // of his eyes (it filled the view from inside) and the head is not drawn round them; from F5 both show
                boolean ownEyes = mc.getCameraEntity() == eye && reed == mc.player && mc.options.getCameraType().isFirstPerson()
                        && !devOutsideView;
                necks.add(new Object[]{reed, at, hr.cross(hf).normalize(), ownEyes});
                if (!ownEyes) {
                    skinHeads.add(new Object[]{reed, at, reed.getYHeadRot(), reed.getXRot(), scale});
                }
            }
        }
        for (AbstractClientPlayer reed : balls) {
            // (3.27.7, Yuval: his ball's view looks normal) in his own first person the ball round his eyes is not drawn
            if (reed == mc.player && mc.getCameraEntity() == reed && mc.options.getCameraType().isFirstPerson()) {
                continue;
            }
            float scale = (float) reed.getScale();
            float r = BALL_RADIUS * scale;
            Vec3 world = reed.getPosition(partialTick).add(0, r, 0);
            double[] roll = rolled(reed, partialTick, r);
            balled.add(new Object[]{reed, world, r, (float) roll[2], new Vec3(roll[3], 0, roll[4])});
            // (3.27.7, Yuval: no head on the ball) only the ball
        }
        // Sue: her fields of invisibility (only a shimmer at the edge), the grabs, the hurled fields
        for (double[] f : FIELDS.values()) {
            Vec3 c = new Vec3(f[0], f[1], f[2]);
            if (c.distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                EnergyGeometry.veil(pose, vc, c.subtract(camera), (float) f[3], 32, 16, SUE_BLUE, 0.0F,
                        0.08F + 0.03F * Mth.sin(t * 0.1F));
            }
        }
        // (3.26.3) her force shields: a glassy blue dome, brighter where it was just struck, dimmer as it weakens
        for (double[] sh : SHIELDS.values()) {
            Vec3 c = new Vec3(sh[0], sh[1], sh[2]);
            if (c.distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                float life = (float) Mth.clamp(sh[4] / com.kolodkingal.enhanced.fantastic.SueShield.HEALTH, 0.15, 1.0);
                float struck = Mth.clamp(1.0F - (t - (float) sh[5]) / 8.0F, 0, 1);
                float rise = Mth.clamp((t - (float) sh[6]) / 8.0F, 0, 1);
                EnergyGeometry.veil(pose, vc, c.subtract(camera), (float) sh[3] * rise, 40, 24, SUE_BLUE,
                        0.10F + 0.06F * life + 0.25F * struck, 0.55F * life + 0.4F * struck);
            }
        }
        for (Map.Entry<Integer, Integer> grab : GRABS.entrySet()) {
            Entity e = level.getEntity(grab.getKey());
            if (e != null) {
                Vec3 c = e.getPosition(partialTick).add(0, e.getBbHeight() * 0.5, 0).subtract(camera);
                float r = (float) Math.max(e.getBbWidth(), e.getBbHeight()) * 0.75F + 0.2F;
                EnergyGeometry.veil(pose, vc, c, r, 20, 12, SUE_BLUE, 0.12F, 0.55F);
            }
        }
        for (Moment m : HURLS.values()) {
            float age = t - m.start();
            Vec3 c = m.a().add(m.b().scale(age)).subtract(camera);
            EnergyGeometry.veil(pose, vc, c, 1.1F, 16, 10, SUE_BLUE, 0.15F, 0.6F);
        }
        for (Moment m : MOMENTS) {
            float k = Mth.clamp((t - m.start()) / m.life(), 0, 1);
            switch (m.kind()) {
                case FantasticFxPayload.PUSH -> {
                    Vec3 c = m.a().add(m.b().scale(1.5 + k * m.arg())).subtract(camera);
                    EnergyGeometry.ring(pose, vc, c, m.b(), 1.0F + k * m.arg() * 0.5F, 0.35F, 28,
                            EnergyGeometry.argb(SUE_BLUE, 0.6F * (1 - k)));
                }
                case FantasticFxPayload.HURL_END -> EnergyGeometry.veil(pose, vc, m.a().subtract(camera), 1.0F + k * m.arg(), 16, 10,
                        SUE_BLUE, 0.3F * (1 - k), 0.5F * (1 - k));
                case FantasticFxPayload.COSMIC -> {
                    Vec3 c = m.a().subtract(camera);
                    float fade = k < 0.2F ? k * 5 : 1 - (k - 0.2F) / 0.8F;
                    EnergyGeometry.veil(pose, vc, c, m.arg() * (0.4F + k), 24, 16, 0x9A6BFF, 0.12F * fade, 0.5F * fade);
                    EnergyGeometry.veil(pose, vc, c, m.arg() * (0.25F + k * 0.6F), 24, 16, 0x6FD6FF, 0.1F * fade, 0.4F * fade);
                }
                case FantasticFxPayload.QUAKE -> {
                    Vec3 c = m.a().add(0, 0.15, 0).subtract(camera);
                    float r = 0.5F + k * m.arg();
                    EnergyGeometry.ring(pose, vc, c, new Vec3(0, 1, 0), r, m.arg2() == 1 ? 0.8F : 0.4F, 40,
                            EnergyGeometry.argb(0x8A6A4A, 0.7F * (1 - k)));
                }
                default -> {
                }
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_VEIL);
        glow(level, buffers, pose, camera, partialTick, t);
        for (Object[] a : stretched) {
            ReedFx.punchArm(level, buffers, pose, camera, (AbstractClientPlayer) a[0], (Vec3) a[1], (Vec3) a[2], (float) a[3], partialTick);
        }
        for (Object[] n : necks) {
            ReedFx.neck(level, buffers, pose, camera, (AbstractClientPlayer) n[0], (Vec3) n[1], (Vec3) n[2], partialTick, (Boolean) n[3]);
        }
        for (Object[] b : balled) {
            ReedFx.ball(level, buffers, pose, camera, (AbstractClientPlayer) b[0], (Vec3) b[1], (float) b[2], (float) b[3], (Vec3) b[4], t);
        }
        ReedFx.swings(mc, level, buffers, pose, camera, partialTick);
        ReedFx.winds(mc, level, buffers, pose, camera, partialTick);
        for (Object[] h : skinHeads) {
            skinHead(level, buffers, pose, (AbstractClientPlayer) h[0], ((Vec3) h[1]).subtract(camera), (Vec3) h[1], (float) h[2],
                    (float) h[3], (float) h[4]);
        }
    }

    // ---- what glows (drawn additively, light on light) ----

    private static void glow(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, float partialTick, float t) {
        VertexConsumer vc = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        for (Moment m : MOMENTS) {
            float k = Mth.clamp((t - m.start()) / m.life(), 0, 1);
            if (m.kind() == FantasticFxPayload.NOVA) {
                nova(pose, vc, m.a().add(0, 1.0, 0).subtract(camera), m.arg(), k, t);
            } else if (m.kind() == FantasticFxPayload.PUSH) {
                // (3.26.1) the push: a ripple of bent light out of her hand, rings racing ahead of it
                // (3.26.3, Eilon: giant, far and wide) a wall of rings racing out, wider than she is tall at once
                for (int i = 0; i < 5; i++) {
                    float kk = Mth.clamp(k * 1.3F - i * 0.1F, 0, 1);
                    Vec3 c = m.a().add(m.b().scale(1.0 + kk * m.arg())).subtract(camera);
                    EnergyGeometry.ring(pose, vc, c, m.b(), 1.5F + kk * m.arg() * 0.75F, 0.45F - i * 0.06F, 48,
                            EnergyGeometry.argb(SUE_BLUE, 0.6F * (1 - kk)));
                }
            }
        }
        // her grabs: a thread of force from her hand to what she holds, and the sphere's bright edge
        for (Map.Entry<Integer, Integer> grab : GRABS.entrySet()) {
            Entity e = level.getEntity(grab.getKey());
            if (e == null) {
                continue;
            }
            Vec3 c = e.getPosition(partialTick).add(0, e.getBbHeight() * 0.5, 0).subtract(camera);
            float r = (float) Math.max(e.getBbWidth(), e.getBbHeight()) * 0.75F + 0.2F;
            for (int i = 0; i < 3; i++) {
                Vec3 n = new Vec3(Mth.cos(t * 0.05F + i * 2.1F), Mth.sin(t * 0.07F + i), Mth.sin(t * 0.05F + i * 2.1F));
                EnergyGeometry.ring(pose, vc, c, n, r, 0.06F, 32, EnergyGeometry.argb(SUE_BLUE, 0.5F));
            }
            if (level.getEntity(grab.getValue()) instanceof Player sue) {
                Vec3 hand = HandTracker.hand(sue, sue.getMainArm(), partialTick);
                if (hand == null) {
                    hand = sue.getEyePosition(partialTick).add(0, -0.4, 0);
                }
                Vec3 h = hand.subtract(camera);
                EnergyGeometry.ribbon(pose, vc, h, c, 0.12F, r * 0.6F, EnergyGeometry.argb(SUE_BLUE, 0.5F), EnergyGeometry.argb(SUE_BLUE, 0.15F));
                ChargedBeamFx.flareAt(pose, vc, h, 0.18F, new ChargedBeamFx.Colors(0x6FC8FF, 0xE6F6FF, 0x9FDCFF));
            }
        }
        // the hurled fields: a sphere of force with rings trailing behind it
        for (Moment m : HURLS.values()) {
            float age = t - m.start();
            Vec3 c = m.a().add(m.b().scale(age)).subtract(camera);
            for (int i = 1; i <= 4; i++) {
                Vec3 back = c.subtract(m.b().scale(i * 0.6));
                EnergyGeometry.ring(pose, vc, back, m.b(), 1.0F - i * 0.18F, 0.12F, 24, EnergyGeometry.argb(SUE_BLUE, 0.45F - i * 0.09F));
            }
            ChargedBeamFx.flareAt(pose, vc, c, 0.9F, new ChargedBeamFx.Colors(0x4FA8FF, 0xE6F6FF, 0x9FDCFF));
        }
        // her force shields: rings of light turning on the dome
        for (double[] sh : SHIELDS.values()) {
            Vec3 c = new Vec3(sh[0], sh[1], sh[2]);
            if (c.distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                Vec3 cc = c.subtract(camera);
                float r = (float) sh[3] * Mth.clamp((t - (float) sh[6]) / 8.0F, 0, 1);
                for (int i = 0; i < 4; i++) {
                    Vec3 n = new Vec3(Mth.cos(t * 0.02F + i * 1.6F), 0.6F + i * 0.3F, Mth.sin(t * 0.02F + i * 1.6F));
                    EnergyGeometry.ring(pose, vc, cc, n, r, 0.07F, 64, EnergyGeometry.argb(SUE_BLUE, 0.35F));
                }
                EnergyGeometry.ring(pose, vc, cc.add(0, -0.95, 0), new Vec3(0, 1, 0), r * 0.98F, 0.12F, 64,
                        EnergyGeometry.argb(SUE_BLUE, 0.45F));
            }
        }
        // her field of invisibility: two faint rings turning round her, its edge
        for (double[] f : FIELDS.values()) {
            Vec3 c = new Vec3(f[0], f[1], f[2]);
            if (c.distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                Vec3 cc = c.subtract(camera);
                EnergyGeometry.ring(pose, vc, cc.add(0, -0.8, 0), new Vec3(0, 1, 0), (float) f[3], 0.08F, 48,
                        EnergyGeometry.argb(SUE_BLUE, 0.25F + 0.1F * Mth.sin(t * 0.15F)));
                EnergyGeometry.ring(pose, vc, cc, new Vec3(Mth.sin(t * 0.03F), 1, Mth.cos(t * 0.03F)), (float) f[3] * 0.98F, 0.05F, 48,
                        EnergyGeometry.argb(SUE_BLUE, 0.15F));
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_BEAM);
    }

    /**
     * (3.26.1, Yuval: brighter, much more fire) The Supernova: a white-hot flash at its heart, then a wall of flame racing out
     * in a ring (layers of red, orange and yellow, tall tongues licking up from it) and a second, lower ring after it, the
     * heat glowing over all of it and fading as it spreads.
     */
    private static void nova(Matrix4f pose, VertexConsumer vc, Vec3 c, int radius, float k, float t) {
        float fade = 1.0F - k;
        if (k < 0.3F) {
            float flash = 1.0F - k / 0.3F;
            ChargedBeamFx.flareAt(pose, vc, c, 2.5F + 4.0F * k, ChargedBeamFx.FIRE);
            EnergyGeometry.veil(pose, vc, c, 1.5F + 8.0F * k, 20, 12, 0xFFE8A0, 0.5F * flash, 0.4F * flash);
        }
        Vec3 up = new Vec3(0, 1, 0);
        float r = 1.0F + (float) Math.sqrt(k) * radius;
        int[] colours = {0xC82808, 0xFF6A14, 0xFFC040, 0xFFF0B0};
        float[] widths = {3.2F, 2.2F, 1.2F, 0.5F};
        for (int i = 0; i < colours.length; i++) {
            EnergyGeometry.ring(pose, vc, c, up, r, widths[i], 64, EnergyGeometry.argb(colours[i], 0.8F * fade));
        }
        EnergyGeometry.ring(pose, vc, c.add(0, -0.6, 0), up, r * 0.7F, 1.6F, 56, EnergyGeometry.argb(0xFF8A20, 0.6F * fade));
        // the tongues of flame standing up out of the ring
        int tongues = 40;
        for (int i = 0; i < tongues; i++) {
            float a = Mth.TWO_PI * i / tongues + t * 0.02F;
            float h = (1.4F + 1.2F * (0.5F + 0.5F * Mth.sin(t * 0.8F + i * 1.9F))) * fade + 0.3F;
            Vec3 base = c.add(Mth.cos(a) * r, -0.6, Mth.sin(a) * r);
            Vec3 tip = base.add(Mth.cos(a) * 0.4, h, Mth.sin(a) * 0.4);
            EnergyGeometry.ribbon(pose, vc, base, tip, 0.9F, 0.0F, EnergyGeometry.argb(0xFFB030, 0.75F * fade),
                    EnergyGeometry.argb(0xFF3A08, 0.0F));
        }
        // the heat over all of it
        EnergyGeometry.veil(pose, vc, c, r * 0.8F, 24, 12, 0xFF7A20, 0.1F * fade, 0.3F * fade);
    }

    // ---- Reed's ball ----

    static final float BALL_RADIUS = 0.95F;

    /** How far his ball has rolled (by the way it went): {last x, last z, angle, axis x, axis z}. */
    private static double[] rolled(AbstractClientPlayer reed, float partialTick, float radius) {
        Vec3 now = reed.getPosition(partialTick);
        double[] r = ROLL.computeIfAbsent(reed.getId(), k -> {
            float yaw = reed.yBodyRot * Mth.DEG_TO_RAD;
            return new double[]{now.x, now.z, 0, Math.cos(yaw), Math.sin(yaw)};
        });
        double dx = now.x - r[0];
        double dz = now.z - r[1];
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > 1.0E-4 && d < 4.0) {
            // the axis lies across the way he rolls; the angle grows by the way gone over the radius
            r[3] = -dz / d;
            r[4] = dx / d;
            r[2] += d / radius;
        }
        r[0] = now.x;
        r[1] = now.z;
        return r;
    }

    /**
     * His ball (3.26.1, Yuval: bigger, puffed, the 4 on it as it rolls): a shaded blue sphere swelling a little in and out, the
     * black seams of the suit rolling round it, and on both its sides a white ring with the 4 turning with the roll.
     */
    private static void puffyBall(Matrix4f pose, VertexConsumer vc, Vec3 c, float radius, float angle, Vec3 axis, float t) {
        float breathe = 1.0F + 0.03F * Mth.sin(t * 0.25F);
        int rings = 14;
        int segs = 22;
        for (int i = 0; i < rings; i++) {
            float la0 = Mth.PI * i / rings - Mth.HALF_PI;
            float la1 = Mth.PI * (i + 1) / rings - Mth.HALF_PI;
            for (int j = 0; j < segs; j++) {
                float lo0 = Mth.TWO_PI * j / segs;
                float lo1 = Mth.TWO_PI * (j + 1) / segs;
                ballVertex(pose, vc, c, radius * breathe, la0, lo0, t);
                ballVertex(pose, vc, c, radius * breathe, la0, lo1, t);
                ballVertex(pose, vc, c, radius * breathe, la1, lo1, t);
                ballVertex(pose, vc, c, radius * breathe, la1, lo0, t);
            }
        }
        // the seams roll round the axis
        Vec3 ax = axis.normalize();
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 fwd = up.cross(ax).normalize();
        for (int k = 0; k < 2; k++) {
            double a = angle + k * Math.PI / 2;
            Vec3 normal = fwd.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            EnergyGeometry.ring(pose, vc, c, normal, radius * breathe + 0.01F, 0.07F, 28, EnergyGeometry.argb(0x15182A, 1.0F));
        }
        // the 4 on both sides, turning as it rolls
        for (int side = -1; side <= 1; side += 2) {
            Vec3 face = c.add(ax.scale(side * (radius * breathe + 0.02)));
            Vec3 u = fwd.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            Vec3 v = ax.scale(side).cross(u).normalize();
            float e = radius * 0.5F;
            EnergyGeometry.ring(pose, vc, face, ax, e, 0.09F, 24, EnergyGeometry.argb(0xF4F7FF, 1.0F));
            // the 4: its upright, its slanted stroke and its bar
            Vec3 top = face.add(u.scale(e * 0.62)).add(v.scale(e * 0.12));
            Vec3 bottom = face.add(u.scale(-e * 0.7)).add(v.scale(e * 0.12));
            Vec3 left = face.add(u.scale(-e * 0.12)).add(v.scale(-e * 0.42));
            Vec3 bar = face.add(u.scale(-e * 0.12)).add(v.scale(e * 0.36));
            flat(pose, vc, top, bottom, ax, 0.08F, 0xF4F7FF);
            flat(pose, vc, top, left, ax, 0.08F, 0xF4F7FF);
            flat(pose, vc, left, bar, ax, 0.08F, 0xF4F7FF);
        }
    }

    private static void ballVertex(Matrix4f pose, VertexConsumer vc, Vec3 c, float radius, float lat, float lon, float t) {
        float cl = Mth.cos(lat);
        float nx = cl * Mth.cos(lon);
        float ny = Mth.sin(lat);
        float nz = cl * Mth.sin(lon);
        // puffed: the rubber bulges a little between the seams
        float puff = 1.0F + 0.035F * Mth.sin(lon * 4.0F) * Mth.cos(lat * 3.0F);
        float light = 0.62F + 0.38F * Mth.clamp(0.55F * ny + 0.45F * nx * 0.3F + 0.45F, 0.0F, 1.0F);
        float r = ((REED_BLUE >> 16) & 0xFF) / 255F * light;
        float g = ((REED_BLUE >> 8) & 0xFF) / 255F * light;
        float b = (REED_BLUE & 0xFF) / 255F * light;
        vc.addVertex(pose, (float) (c.x + nx * radius * puff), (float) (c.y + ny * radius * puff), (float) (c.z + nz * radius * puff))
                .setColor(r, g, b, 1.0F);
    }

    /** A flat strip from {@code a} to {@code b} lying in the plane facing {@code normal}. */
    private static void flat(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 normal, float width, int rgb) {
        Vec3 d = b.subtract(a);
        Vec3 side = d.cross(normal);
        if (side.lengthSqr() < 1.0E-8) {
            return;
        }
        side = side.normalize().scale(width * 0.5);
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float bl = (rgb & 0xFF) / 255F;
        vertex(pose, vc, a.add(side), r, g, bl, 1.0F);
        vertex(pose, vc, a.subtract(side), r, g, bl, 1.0F);
        vertex(pose, vc, b.subtract(side), r, g, bl, 1.0F);
        vertex(pose, vc, b.add(side), r, g, bl, 1.0F);
    }

    // ---- his own head, drawn where it is ----

    /**
     * The player's head as his skin has it (3.26.1): a cube of the skin's head and hat faces, turned his way, at {@code at}
     * ({@code world} is where that is, for its light). At the end of Reed's neck, and on top of his ball.
     */
    static void skinHead(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, AbstractClientPlayer player, Vec3 at,
                         Vec3 world, float yawDeg, float pitchDeg, float scale) {
        PlayerSkin skin = com.kolodkingal.enhanced.client.SuitSkins.skinFor(player, player.getSkin());
        ResourceLocation texture = skin.texture();
        RenderType type = RenderType.entityTranslucent(texture);
        VertexConsumer vc = buffers.getBuffer(type);
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(world));
        float yaw = yawDeg * Mth.DEG_TO_RAD;
        float pitch = pitchDeg * Mth.DEG_TO_RAD;
        Vec3 f = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
        Vec3 r = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        Vec3 u = r.cross(f).normalize();
        headBox(pose, vc, at, f, r, u, 0.25F * scale, 0, light);
        headBox(pose, vc, at, f, r, u, 0.28F * scale, 32, light);
        buffers.endBatch(type);
    }

    /** One box of the head: its six faces from the skin's 8×8 squares ({@code du} 32 for the hat). */
    private static void headBox(Matrix4f pose, VertexConsumer vc, Vec3 c, Vec3 f, Vec3 r, Vec3 u, float h, int du, int light) {
        // front (faces f): u 8..16 runs from his right to his left
        face(pose, vc, c, f, r.scale(h), u.scale(h), f.scale(h), 8 + du, 8, light);
        // back (faces -f): from his left to his right
        face(pose, vc, c, f.scale(-1), r.scale(-h), u.scale(h), f.scale(-h), 24 + du, 8, light);
        // his right side (faces r): from the back to the front
        face(pose, vc, c, r, f.scale(-h), u.scale(h), r.scale(h), du, 8, light);
        // his left side (faces -r): from the front to the back
        face(pose, vc, c, r.scale(-1), f.scale(h), u.scale(h), r.scale(-h), 16 + du, 8, light);
        // top (faces u): his right to his left, the back at the top of the square
        face(pose, vc, c, u, r.scale(h), f.scale(-h), u.scale(h), 8 + du, 0, light);
        // bottom (faces -u)
        face(pose, vc, c, u.scale(-1), r.scale(h), f.scale(h), u.scale(-h), 16 + du, 0, light);
    }

    /**
     * One face: centre {@code c + out}; {@code left} points to where the square's left edge is, {@code top} to its top edge;
     * the texture square starts at ({@code u0}, {@code v0}) pixels of the 64×64 skin.
     */
    private static void face(Matrix4f pose, VertexConsumer vc, Vec3 c, Vec3 normal, Vec3 left, Vec3 top, Vec3 out, int u0, int v0, int light) {
        Vec3 m = c.add(out);
        float a0 = u0 / 64.0F;
        float a1 = (u0 + 8) / 64.0F;
        float b0 = v0 / 64.0F;
        float b1 = (v0 + 8) / 64.0F;
        skinVertex(pose, vc, m.add(left).add(top), a0, b0, normal, light);
        skinVertex(pose, vc, m.add(left).subtract(top), a0, b1, normal, light);
        skinVertex(pose, vc, m.subtract(left).subtract(top), a1, b1, normal, light);
        skinVertex(pose, vc, m.subtract(left).add(top), a1, b0, normal, light);
    }

    private static void skinVertex(Matrix4f pose, VertexConsumer vc, Vec3 p, float u, float v, Vec3 n, int light) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal((float) n.x, (float) n.y, (float) n.z);
    }

    // ---- the parts of the body that are elsewhere ----

    /** The parts hidden on each model this frame (to give back before the next player is drawn with it). */
    private static final java.util.Map<PlayerModel<?>, boolean[]> HID = new java.util.IdentityHashMap<>();

    /**
     * (3.26.1, Yuval) While Mister Fantastic's arm is stretched out to a punch, the arm on his shoulder is not drawn (it is the
     * one stretched, not a third arm); while his neck is out, the head on his shoulders is not drawn (it is at the neck's end).
     * Called as the model is posed; {@link #giveBackParts} puts them back before the model draws anyone else.
     */
    /** (3.30.1) Whether his right arm is stretched out now (punch, swing, grab, bind, wind-up, far reach). */
    static boolean rightArmOut(Player player) {
        PowerData data = Powers.get(player);
        return data.is(Live.REED_STRETCHING) || data.is(Live.REED_SWINGING) || data.is(Live.REED_WRAPPING) || ReedFx.armOut(player);
    }

    public static void hideParts(PlayerModel<?> model, Player player) {
        PowerData data = Powers.get(player);
        boolean arm = data.is(Live.REED_STRETCHING) || data.is(Live.REED_SWINGING) || data.is(Live.REED_WRAPPING) || ReedFx.armOut(player);
        boolean head = data.is(Live.REED_HEAD);
        if (!arm && !head) {
            return;
        }
        boolean[] was = {model.rightArm.visible, model.rightSleeve.visible, model.head.visible, model.hat.visible, arm, head};
        HID.put(model, was);
        if (arm) {
            model.rightArm.visible = false;
            model.rightSleeve.visible = false;
        }
        if (head) {
            model.head.visible = false;
            model.hat.visible = false;
        }
    }

    public static void giveBackParts(PlayerModel<?> model) {
        boolean[] was = HID.remove(model);
        if (was == null) {
            return;
        }
        if (was[4]) {
            model.rightArm.visible = was[0];
            model.rightSleeve.visible = was[1];
        }
        if (was[5]) {
            model.head.visible = was[2];
            model.hat.visible = was[3];
        }
    }

    // ---- the Human Torch's blast ----

    /**
     * (3.26.1, Yuval: not fire out of nowhere but a great fire out of his hand) The blast: a stream of flame from his hand along
     * his look, widening as it goes, made of layers (a white-yellow heart, orange, a red rim) that waver, with balls of flame
     * rolling along it, a blaze at his hand and a splash of fire where it strikes.
     */
    static void torchBlast(Minecraft mc, AbstractClientPlayer player, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick,
                           float time) {
        Float since = BLAST_SINCE.computeIfAbsent(player.getId(), k -> time);
        float strength = Mth.clamp((time - since) / 4.0F, 0.0F, 1.0F);
        double range = com.kolodkingal.enhanced.EnhancedConfig.SPEC.isLoaded() ? com.kolodkingal.enhanced.config.JimConfig.BEAM_RANGE.get() : 40;
        Vec3 end = com.kolodkingal.enhanced.ability.FireStops.streamEnd(player, range, partialTick); // (3.32.1) it ends at a shield
        boolean first = player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        Vec3 look = player.getViewVector(partialTick);
        Vec3 hand = first ? null : HandTracker.hand(player, player.getMainArm(), partialTick);
        if (hand == null) {
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
            hand = player.getEyePosition(partialTick).add(right.scale(first ? 0.3 : 0.35)).add(0, first ? -0.45 : -0.35, 0)
                    .add(look.scale(first ? 0.6 : 0.4));
        }
        Vec3 a = hand.subtract(camera);
        Vec3 b = end.subtract(camera);
        Vec3 d = b.subtract(a);
        double length = d.length();
        if (length < 0.5) {
            return;
        }
        Vec3 dir = d.normalize();
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 lift = side.cross(dir).normalize();
        float scale = first ? 0.6F : 1.0F;
        int steps = 28;
        long seed = player.getId() * 7349L;
        // the layers of the stream: the rim, the body of the flame, the heart
        int[] colours = {0xD8300A, 0xFF7A18, 0xFFE27A};
        float[] widths = {2.4F, 1.5F, 0.6F};
        float[] alphas = {0.38F, 0.55F, 0.85F};
        for (int layer = 0; layer < 3; layer++) {
            Vec3 prev = a;
            float prevW = 0.12F * scale;
            for (int i = 1; i <= steps; i++) {
                float u = i / (float) steps;
                float wave = Mth.sin(time * 0.9F + u * 9.0F + layer * 1.7F) * 0.12F * u * (float) Math.min(1.0, length / 10.0) * 3.0F;
                float wave2 = Mth.cos(time * 0.7F + u * 7.0F + layer) * 0.1F * u * 3.0F;
                Vec3 q = a.add(d.scale(u)).add(side.scale(wave)).add(lift.scale(wave2 + u * u * 0.3));
                float w = (0.15F + 1.25F * (float) Math.pow(u, 0.65)) * widths[layer] * 0.55F * scale * strength;
                float alphaA = alphas[layer] * strength * (1.0F - 0.35F * (i - 1) / steps);
                float alphaB = alphas[layer] * strength * (1.0F - 0.35F * u);
                EnergyGeometry.ribbon(pose, vc, prev, q, prevW, w, EnergyGeometry.argb(colours[layer], alphaA),
                        EnergyGeometry.argb(colours[layer], alphaB));
                prev = q;
                prevW = w;
            }
        }
        // balls of flame rolling down the stream, swelling as they go
        for (int k = 0; k < 18; k++) {
            float phase = (time * 0.07F + k * 0.137F + (seed % 7) * 0.01F) % 1.0F;
            Vec3 at = a.add(d.scale(phase)).add(side.scale(Mth.sin(k * 2.3F + time * 0.3F) * 0.35 * phase * 2))
                    .add(lift.scale(Mth.cos(k * 1.7F + time * 0.4F) * 0.3 * phase * 2));
            float size = (0.18F + 0.9F * phase) * scale * strength;
            ChargedBeamFx.flareAt(pose, vc, at, size, phase < 0.5F ? ChargedBeamFx.FIRE : new ChargedBeamFx.Colors(0xE04010, 0xFFB040, 0xFF6020));
        }
        // the blaze in his hand and the fire where it strikes
        float flicker = 0.9F + 0.15F * Mth.sin(time * 1.7F);
        ChargedBeamFx.flareAt(pose, vc, a, 0.35F * scale * strength * flicker, ChargedBeamFx.FIRE);
        ChargedBeamFx.flareAt(pose, vc, b, (1.4F + 0.3F * Mth.sin(time * 1.3F)) * strength, ChargedBeamFx.FIRE);
        for (int i = 0; i < 8; i++) {
            float ang = i * 0.785F + time * 0.2F;
            Vec3 tip = b.add(side.scale(Mth.cos(ang) * 1.2)).add(lift.scale(Mth.sin(ang) * 1.2 + 0.6)).subtract(dir.scale(0.6));
            EnergyGeometry.ribbon(pose, vc, b, tip, 0.5F * strength, 0.0F, EnergyGeometry.argb(0xFFC040, 0.7F * strength),
                    EnergyGeometry.argb(0xFF3A08, 0.0F));
        }
    }

    static void torchBlastOff(int playerId) {
        BLAST_SINCE.remove(playerId);
    }

    /** His right shoulder, as the body turns. */
    static Vec3 shoulder(AbstractClientPlayer player, float partialTick) {
        Vec3 tracked = HandTracker.shoulder(player, HumanoidArm.RIGHT, partialTick);
        if (tracked != null) {
            return tracked.add(0, -0.12 * player.getScale(), 0);
        }
        float yaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 base = player.getPosition(partialTick).add(0, player.getBbHeight() * 0.75, 0);
        double scale = player.getScale();
        return base.add(-Mth.cos(yaw) * 0.35 * scale, 0, -Mth.sin(yaw) * 0.35 * scale);
    }

    /** An eight-sided tube from {@code a} to {@code b}. */
    static void tube(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, float radius, int rgb, float alpha) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1.0E-6) {
            return;
        }
        d = d.normalize();
        Vec3 n = d.cross(Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 m = d.cross(n).normalize();
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float bl = (rgb & 0xFF) / 255F;
        int sides = 8;
        for (int i = 0; i < sides; i++) {
            double a0 = Math.PI * 2 * i / sides;
            double a1 = Math.PI * 2 * (i + 1) / sides;
            Vec3 o0 = n.scale(Math.cos(a0) * radius).add(m.scale(Math.sin(a0) * radius));
            Vec3 o1 = n.scale(Math.cos(a1) * radius).add(m.scale(Math.sin(a1) * radius));
            float shade = 0.75F + 0.25F * (float) Math.cos(a0);
            vertex(pose, vc, a.add(o0), r * shade, g * shade, bl * shade, alpha);
            vertex(pose, vc, a.add(o1), r * shade, g * shade, bl * shade, alpha);
            vertex(pose, vc, b.add(o1), r * shade, g * shade, bl * shade, alpha);
            vertex(pose, vc, b.add(o0), r * shade, g * shade, bl * shade, alpha);
        }
    }

    /** A cube of half-size {@code h} round {@code c} (his head at the end of his neck). */
    static void cube(Matrix4f pose, VertexConsumer vc, Vec3 c, float h, int rgb, float alpha) {
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float b = (rgb & 0xFF) / 255F;
        double x0 = c.x - h, x1 = c.x + h, y0 = c.y - h, y1 = c.y + h, z0 = c.z - h, z1 = c.z + h;
        double[][][] faces = {
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}},
                {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}},
                {{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}},
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}},
                {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}},
                {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}}};
        float[] shades = {0.6F, 1.0F, 0.8F, 0.8F, 0.7F, 0.7F};
        for (int f = 0; f < faces.length; f++) {
            for (double[] v : faces[f]) {
                vc.addVertex(pose, (float) v[0], (float) v[1], (float) v[2]).setColor(r * shades[f], g * shades[f], b * shades[f], alpha);
            }
        }
    }

    private static void vertex(Matrix4f pose, VertexConsumer vc, Vec3 p, float r, float g, float b, float a) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
    }

    /** Clears everything on leaving a world. */
    public static void clear() {
        MOMENTS.clear();
        HEADS.clear();
        FIELDS.clear();
        SHIELDS.clear();
        com.kolodkingal.enhanced.fantastic.SueShield.clearClient();
        GRABS.clear();
        HURLS.clear();
        ROLL.clear();
        BLAST_SINCE.clear();
        UNSEEN.clear();
        HID.clear();
        ReedFx.clear();
        eye = null;
    }

    static Iterator<Moment> moments() {
        return MOMENTS.iterator();
    }
}
