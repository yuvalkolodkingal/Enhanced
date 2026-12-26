package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.network.NightcrawlerFxPayload;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * How Nightcrawler acts (3.24), on the client: his moves' payloads ({@link NightcrawlerFxPayload}) start his gestures
 * ({@link NightcrawlerGestures}), lay the dark blue smoke of his "bamf" where he leaves and where he comes out, and
 * time the swings of his tail ({@link NightcrawlerLayer} asks {@link #whip}, {@link #kick}, {@link #bamf}); on a wall
 * he crawls up on all fours. Here, not in {@link NightcrawlerClient}: the server loads that one.
 */
public final class NightcrawlerActing {
    /** How long the tail's lash, a kick and the landing out of the smoke last for the tail (ticks). */
    static final int WHIP_TICKS = 12;
    static final int KICK_TICKS = 11;
    static final int BAMF_TICKS = 16;

    /** Per player id: when his last lash began (game time) and how (bit 0: from the side, bit 1: with a weapon). */
    private static final Map<Integer, long[]> WHIP = new HashMap<>();
    private static final Map<Integer, long[]> KICK = new HashMap<>();
    private static final Map<Integer, Long> BAMF = new HashMap<>();

    /** (3.38.3) Per player id: when the tail's spear was levelled, when that was last told, and when it came down (0: still up). */
    private static final Map<Integer, long[]> LANCE = new HashMap<>();
    /** The spear comes up, and down, in this many ticks; and it is down if not told of for this long. */
    static final float LANCE_EASE = 5.0F;
    static final int LANCE_FORGET = 30;

    private static final Vector3f[] SMOKE = {
            new Vector3f(0.06F, 0.07F, 0.24F), new Vector3f(0.09F, 0.12F, 0.36F), new Vector3f(0.11F, 0.05F, 0.22F),
            new Vector3f(0.04F, 0.05F, 0.12F), new Vector3f(0.16F, 0.20F, 0.50F)};

    private NightcrawlerActing() {
    }

    // ---- the payloads ----

    public static void onPayload(NightcrawlerFxPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        Entity entity = level.getEntity(payload.entityId());
        AbstractClientPlayer player = entity instanceof AbstractClientPlayer p ? p : null;
        boolean fx = !EnhancedClientConfig.reducedMotion();
        switch (payload.kind()) {
            case NightcrawlerFxPayload.BAMF -> {
                bamfSmoke(level, payload.a(), payload.arg(), true);
                bamfSmoke(level, payload.b(), payload.arg(), fx);
                if (player != null) {
                    BAMF.put(player.getId(), now);
                }
            }
            case NightcrawlerFxPayload.WHIP -> {
                if (player != null) {
                    WHIP.put(player.getId(), new long[]{now, payload.arg()});
                }
            }
            case NightcrawlerFxPayload.KICK -> {
                if (player != null) {
                    KICK.put(player.getId(), new long[]{now, payload.arg()});
                }
            }
            case NightcrawlerFxPayload.LANCE -> {
                if (player != null) {
                    long[] l = LANCE.get(player.getId());
                    if (payload.arg() == 0) {
                        if (l != null && l[2] == 0) {
                            l[2] = now;
                        }
                    } else if (l == null || l[2] != 0 || now - l[1] > LANCE_FORGET) {
                        LANCE.put(player.getId(), new long[]{now, now, 0});
                    } else {
                        l[1] = now;
                    }
                }
            }
            case NightcrawlerFxPayload.MARK -> markRing(level, payload.a());
            case NightcrawlerFxPayload.GRAB -> grabSwirl(level, payload.a());
            case NightcrawlerFxPayload.SHADOW -> wisp(level, payload.a());
            default -> {
            }
        }
        if (player == null) {
            return;
        }
        GestureId id = NightcrawlerGestures.gestureOf(payload.kind(), payload.arg());
        HeroAnimState s = id == null ? null : HeroAnimator.peek(player);
        if (s != null) {
            HeroAnimator.start(s, id, 0.0F, player.tickCount);
        }
    }

    /**
     * The bamf: a burst of dark blue and violet smoke the size of his body, thrown out from where he was and rolling up,
     * a few black puffs of soot through it and grey smoke left hanging a moment. {@code people}: more smoke for the
     * people he took along.
     */
    static void bamfSmoke(ClientLevel level, Vec3 at, int people, boolean full) {
        RandomSource r = level.random;
        int n = (full ? 70 : 40) + 18 * Math.min(people, 6);
        double wide = 0.55 + 0.25 * Math.min(people, 4);
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double h = r.nextDouble();
            double rad = wide * Math.sqrt(r.nextDouble()) * (0.6 + 0.6 * Math.sin(h * Math.PI));
            double x = at.x + Math.cos(a) * rad;
            double y = at.y + 0.1 + h * 1.9;
            double z = at.z + Math.sin(a) * rad;
            double out = 0.04 + r.nextDouble() * 0.09;
            float size = 1.4F + r.nextFloat() * 1.8F;
            level.addParticle(new DustParticleOptions(SMOKE[r.nextInt(SMOKE.length)], size), x, y, z,
                    Math.cos(a) * out, 0.01 + r.nextDouble() * 0.04, Math.sin(a) * out);
        }
        for (int i = 0; i < (full ? 16 : 8); i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            level.addParticle(ParticleTypes.LARGE_SMOKE, at.x + Math.cos(a) * 0.3, at.y + 0.3 + r.nextDouble() * 1.4,
                    at.z + Math.sin(a) * 0.3, Math.cos(a) * 0.04, 0.02 + r.nextDouble() * 0.03, Math.sin(a) * 0.04);
        }
        for (int i = 0; i < (full ? 10 : 5); i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            level.addParticle(ParticleTypes.SQUID_INK, at.x, at.y + 0.5 + r.nextDouble() * 1.2, at.z,
                    Math.cos(a) * 0.12, 0.02, Math.sin(a) * 0.12);
        }
        for (int i = 0; i < 6; i++) {
            level.addParticle(ParticleTypes.SMOKE, at.x + (r.nextDouble() - 0.5) * 0.6, at.y + 1.8, at.z + (r.nextDouble() - 0.5) * 0.6,
                    0.0, 0.03, 0.0);
        }
    }

    /** A place marked: a ring of dark blue smoke round his feet, sinking into the ground. */
    static void markRing(ClientLevel level, Vec3 at) {
        for (int i = 0; i < 28; i++) {
            double a = Math.PI * 2.0 * i / 28;
            level.addParticle(new DustParticleOptions(SMOKE[i % SMOKE.length], 1.6F), at.x + Math.cos(a) * 0.9, at.y + 0.08,
                    at.z + Math.sin(a) * 0.9, -Math.cos(a) * 0.02, 0.0, -Math.sin(a) * 0.02);
        }
    }

    /** He takes the people near him: the smoke spirals in round them before the bamf. */
    static void grabSwirl(ClientLevel level, Vec3 at) {
        for (int i = 0; i < 40; i++) {
            double a = Math.PI * 4.0 * i / 40;
            double rad = 3.2 - 2.6 * i / 40.0;
            level.addParticle(new DustParticleOptions(SMOKE[i % SMOKE.length], 1.8F), at.x + Math.cos(a) * rad,
                    at.y + 0.2 + 1.4 * i / 40.0, at.z + Math.sin(a) * rad, -Math.cos(a) * 0.06, 0.01, -Math.sin(a) * 0.06);
        }
    }

    /** Into the dark or out of it: a wisp of smoke round him. */
    static void wisp(ClientLevel level, Vec3 at) {
        RandomSource r = level.random;
        for (int i = 0; i < 12; i++) {
            level.addParticle(new DustParticleOptions(SMOKE[r.nextInt(SMOKE.length)], 1.2F), at.x + (r.nextDouble() - 0.5) * 0.8,
                    at.y + r.nextDouble() * 1.8, at.z + (r.nextDouble() - 0.5) * 0.8, 0.0, 0.02, 0.0);
        }
    }

    // ---- the timing of the tail ----

    /** How far (0-1) into a lash of the tail the player is (negative: none); {@code out[0]} gets how (the payload's arg). */
    static float whip(Player player, float pt, int[] out) {
        long[] w = WHIP.get(player.getId());
        if (w == null) {
            return -1.0F;
        }
        float t = (player.level().getGameTime() - w[0] + pt) / WHIP_TICKS;
        out[0] = (int) w[1];
        return t < 0.0F || t >= 1.0F ? -1.0F : t;
    }

    /** (3.38.3) How far (0-1) the tail's spear is levelled over his shoulder. */
    static float lance(Player player, float pt) {
        long[] l = LANCE.get(player.getId());
        if (l == null) {
            return 0.0F;
        }
        float now = player.level().getGameTime() + pt;
        long end = l[2] != 0 ? l[2] : l[1] + LANCE_FORGET;
        float up = Mth.clamp((now - l[0]) / LANCE_EASE, 0.0F, 1.0F);
        float down = Mth.clamp(1.0F - (now - end) / LANCE_EASE, 0.0F, 1.0F);
        return AnimMath.Ease.S.apply(Math.min(up, down));
    }

    /** How far (0-1) into a kick he is (negative: none). */
    static float kick(Player player, float pt) {
        long[] k = KICK.get(player.getId());
        if (k == null) {
            return -1.0F;
        }
        float t = (player.level().getGameTime() - k[0] + pt) / KICK_TICKS;
        return t < 0.0F || t >= 1.0F ? -1.0F : t;
    }

    /** How far (0-1) out of the smoke of his last bamf he is (negative: long since). */
    static float bamf(Player player, float pt) {
        Long b = BAMF.get(player.getId());
        if (b == null) {
            return -1.0F;
        }
        float t = (player.level().getGameTime() - b + pt) / BAMF_TICKS;
        return t < 0.0F || t >= 1.0F ? -1.0F : t;
    }

    static void clear() {
        WHIP.clear();
        KICK.clear();
        LANCE.clear();
        BAMF.clear();
    }

    // ---- the climb: on all fours on the wall, flat to the ceiling (3.28: ClimbPoses) ----

    /** Whether he clings to a wall now (off the ground, the climb on, a wall beside him, not under a ceiling). */
    static boolean climbing(Player p, PowerData data) {
        return ClimbPoses.onWall(p, data);
    }

    /** (3.28) Whether he lies flat against a ceiling now. */
    static boolean onCeiling(Player p, PowerData data) {
        return ClimbPoses.onCeiling(p, data);
    }

    static void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on) {
        ClimbPoses.stanceTargets(s, p, data, on);
    }

    static void advance(HeroAnimState s, AbstractClientPlayer p, float dt, boolean snap) {
        ClimbPoses.advance(s, p, dt, snap, ClimbPoses.Style.NIGHTCRAWLER);
    }

    static void aimed(PoseContext c) {
        ClimbPoses.aimed(c, ClimbPoses.Style.NIGHTCRAWLER);
    }

    /** Pressed close to the wall. */
    static float lean(HeroAnimState st) {
        return ClimbPoses.lean(st, ClimbPoses.Style.NIGHTCRAWLER);
    }

    static void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset main, FirstPersonArms.Offset off) {
        ClimbPoses.firstPerson(s, player, main, off);
    }
}
