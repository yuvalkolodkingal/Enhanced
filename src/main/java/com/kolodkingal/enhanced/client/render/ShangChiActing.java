package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.client.PowerHud;
import com.kolodkingal.enhanced.network.RingLeapPayload;
import com.kolodkingal.enhanced.network.RingsFxPayload;
import com.kolodkingal.enhanced.network.RingsPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.shangchi.RingPool;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities.Act;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * How Shang-Chi acts (3.36), on the client: what the server says of the Ten Rings ({@link RingsPayload}, {@link RingsFxPayload})
 * kept for each player, the gestures it starts, the stances of the shield and the vortex, his leap off the air, and the HUD.
 * Here, not in {@link ShangChiClient}: the server loads that one.
 */
public final class ShangChiActing {
    /** How long the rings on the arm shine after a blow (ticks). */
    private static final int GLOW_TICKS = 10;
    private static final double LEAP_UP = 0.56;
    private static final int LEAP_REST = 5;

    /** What is known of one player's rings. */
    static final class View {
        int main = RingPool.PER_ARM;
        int off = RingPool.PER_ARM;
        /** The rings seen on each arm: it follows the count, a ring at a time, at the last tick and at this one. */
        float mainShown = RingPool.PER_ARM;
        float offShown = RingPool.PER_ARM;
        float mainBefore = RingPool.PER_ARM;
        float offBefore = RingPool.PER_ARM;
        Act act = Act.NONE;
        int target = -1;
        long since;
        boolean steps;
        /** How long the vortex had been spun when he closed his fist (ticks). */
        float spun;
        long struck = Long.MIN_VALUE / 2;
        long heard;

        int count() {
            return main + off;
        }
    }

    private static final Map<Integer, View> VIEWS = new HashMap<>();
    private static final View FULL = new View();

    /** The local player's leap: whether jump was down, how long he has been in the air, the ticks until the next one. */
    private static boolean jumpWas;
    private static int airTicks;
    private static int leapRest;

    private ShangChiActing() {
    }

    /** The player's rings (all ten on his arms when the server has said nothing yet). */
    static View view(Player player) {
        return VIEWS.getOrDefault(player.getId(), FULL);
    }

    /** How many rings are on his arms now. */
    public static int count(Player player) {
        return view(player).count();
    }

    /** How many are on his main arm (or the other one). */
    public static int count(Player player, boolean main) {
        View v = view(player);
        return main ? v.main : v.off;
    }

    // ---- the payloads ----

    public static void onState(RingsPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        View v = VIEWS.computeIfAbsent(p.playerId(), id -> new View());
        Act act = p.act() >= 0 && p.act() < Act.VALUES.length ? Act.VALUES[p.act()] : Act.NONE;
        boolean begins = act != v.act;
        if (begins && act == Act.VORTEX_CRUSH) {
            v.spun = Math.max(0.0F, p.since() - v.since);
        }
        v.main = p.main();
        v.off = p.off();
        v.act = act;
        v.target = p.targetId();
        v.since = p.since();
        v.steps = p.steps();
        v.heard = level.getGameTime();
        if (begins && level.getEntity(p.playerId()) instanceof AbstractClientPlayer player) {
            GestureId id = switch (act) {
                case LASH -> GestureId.SC_WHIP;
                case VORTEX_FLY -> GestureId.SC_LAUNCH;
                case VORTEX_CRUSH -> GestureId.SC_CRUSH;
                default -> null;
            };
            play(player, id);
        }
    }

    public static void onFx(RingsFxPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        ShangChiFx.add(level, p);
        if (level.getEntity(p.entityId()) instanceof AbstractClientPlayer player) {
            if (p.kind() == RingsFxPayload.PUNCH) {
                VIEWS.computeIfAbsent(player.getId(), id -> new View()).struck = level.getGameTime();
            }
            play(player, ShangChiGestures.gestureOf(p.kind()));
        }
    }

    private static void play(AbstractClientPlayer player, @Nullable GestureId id) {
        HeroAnimState s = id == null ? null : HeroAnimator.peek(player);
        if (s != null) {
            HeroAnimator.start(s, id, 0.0F, player.tickCount);
        }
    }

    // ---- every tick ----

    static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) {
            return;
        }
        long now = level.getGameTime();
        VIEWS.values().removeIf(v -> Math.abs(now - v.heard) > 100);
        for (View v : VIEWS.values()) {
            v.mainBefore = v.mainShown;
            v.offBefore = v.offShown;
            // (they leave at once and come back one after another)
            v.mainShown = v.main < v.mainShown ? v.main : Math.min(v.main, v.mainShown + 0.5F);
            v.offShown = v.off < v.offShown ? v.off : Math.min(v.off, v.offShown + 0.5F);
        }
        ShangChiFx.tick(level);
        LocalPlayer player = mc.player;
        if (player != null) {
            leap(mc, player);
        }
    }

    /** Jump pressed in the air while he walks on the Rings: he leaps off a ring that grows under his feet. */
    private static void leap(Minecraft mc, LocalPlayer player) {
        boolean jump = mc.screen == null && mc.options.keyJump.isDown();
        boolean pressed = jump && !jumpWas;
        jumpWas = jump;
        airTicks = player.onGround() ? 0 : airTicks + 1;
        leapRest = Math.max(0, leapRest - 1);
        if (!pressed || airTicks < 3 || leapRest > 0 || !view(player).steps || !player.isAlive() || player.getAbilities().mayfly
                || player.isInWater() || player.isInLava() || player.isPassenger() || player.isFallFlying() || player.onClimbable()
                || player.isShiftKeyDown() || !ShangChiAbilities.wears(Powers.get(player))) {
            return;
        }
        leapRest = LEAP_REST;
        Vec3 v = player.getDeltaMovement();
        Vec3 push = Vec3.ZERO;
        if (player.isSprinting()) {
            float yaw = player.getYRot() * Mth.DEG_TO_RAD;
            push = new Vec3(-Mth.sin(yaw) * 0.2, 0.0, Mth.cos(yaw) * 0.2);
        }
        player.setDeltaMovement(v.x + push.x, LEAP_UP, v.z + push.z);
        player.resetFallDistance();
        Net.sendToServer(new RingLeapPayload());
    }

    static void clear() {
        VIEWS.clear();
        ShangChiFx.clear();
        jumpWas = false;
        airTicks = 0;
    }

    // ---- the rings on the arms ----

    /** How many rings to draw on the arm this frame (the last one of them growing in). */
    static float shown(Player player, boolean main, float pt) {
        View v = view(player);
        return main ? Mth.lerp(pt, v.mainBefore, v.mainShown) : Mth.lerp(pt, v.offBefore, v.offShown);
    }

    /** How brightly the rings on the arms shine this frame (0-1). */
    static float glow(Player player, float pt) {
        float t = player.level().getGameTime() - view(player).struck + pt;
        return t < 0.0F || t >= GLOW_TICKS ? 0.0F : 1.0F - t / GLOW_TICKS;
    }

    // ---- the body ----

    static void stanceTargets(AbstractClientPlayer p, boolean[] on) {
        Act act = view(p).act;
        on[Stance.SHANG_SHIELD.ordinal()] = act == Act.SHIELD;
        on[Stance.SHANG_VORTEX.ordinal()] = act == Act.VORTEX_SPIN;
        on[Stance.BEAM_HAND.ordinal()] |= act == Act.CATCH; // (the arm held out along the taut whip)
    }

    /** How far his hands have gone round (radians): faster and faster, with the rings. */
    private static float circle(@Nullable Entity player) {
        if (!(player instanceof Player p)) {
            return 0.0F;
        }
        float t = Math.max(0.0F, p.level().getGameTime() - view(p).since);
        return 0.22F * t + 0.0028F * t * t;
    }

    static void aimed(PoseContext c) {
        float w = c.st.stance(Stance.SHANG_SHIELD);
        if (w > 0.001F) {
            // Both palms out before him, the rings spinning off them, his weight low against the air he pushes.
            c.aim(true, Gestures.Target.LOOK, 0, -12, 0, w);
            c.aim(false, Gestures.Target.LOOK, 0, 12, 0, w);
            c.tremble(true, 2.0F, 2.3F, w);
            c.tremble(false, 2.0F, 2.3F, w);
            c.leg(true, 22, 6, w);
            c.leg(false, -26, -6, w);
            c.occupy(true, w);
            c.occupy(false, w);
        }
        w = c.st.stance(Stance.SHANG_VORTEX);
        if (w > 0.001F) {
            // Ta Lo's chi: the hands go round each other in wide circles before him, one up as the other is down.
            Minecraft mc = Minecraft.getInstance();
            float a = circle(mc.level == null ? null : mc.level.getEntity(c.st.entityId));
            float up = 30.0F * Mth.sin(a);
            float side = 26.0F * Mth.cos(a);
            c.aim(true, Gestures.Target.LOOK, up, -4 + side, 0, w);
            c.aim(false, Gestures.Target.LOOK, -up, 4 + side, 0, w);
            c.leg(true, 14, 14, w);
            c.leg(false, -20, -14, w);
            c.occupy(true, w);
            c.occupy(false, w);
        }
    }

    // ---- first person ----

    static void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset m, FirstPersonArms.Offset o) {
        float w = s.stance(Stance.SHANG_SHIELD);
        if (w > 0.001F) {
            m.add(w, -0.12F, 0.18F, 0.24F, -34, 8, 0);
            o.add(w, -0.12F, 0.18F, 0.24F, -34, 8, 0);
        }
        w = s.stance(Stance.SHANG_VORTEX);
        if (w > 0.001F) {
            float a = circle(player);
            m.add(w, -0.12F + 0.14F * Mth.cos(a), 0.22F + 0.14F * Mth.sin(a), 0.22F, -40, 6, 0);
            // (the off hand's x is mirrored: +x is outward for both)
            o.add(w, -0.12F - 0.14F * Mth.cos(a), 0.22F - 0.14F * Mth.sin(a), 0.22F, -40, 6, 0);
        }
        for (HeroAnimState.Slot slot : s.slots) {
            if (!slot.active || slot.weight <= 0.001F) {
                continue;
            }
            float g = slot.weight;
            float t = slot.t;
            switch (slot.id) {
                case SC_SHOT, SC_LAUNCH -> {
                    float at = slot.id == GestureId.SC_SHOT ? 0.0F : 3.0F;
                    float back = ss(at, at + 1.0F, t) * (1.0F - ss(at + 1.0F, at + 3.0F, t));
                    float out = ss(at + 1.0F, at + 3.0F, t);
                    float dy = 0.04F * back + 0.16F * out + (at > 0.0F ? 0.3F * (1.0F - out) : 0.0F);
                    m.add(g, -0.08F * out, dy, -0.16F * back + 0.36F * out, -32 * out, 6, 0);
                    o.add(g, -0.08F * out, dy, -0.16F * back + 0.36F * out, -32 * out, 6, 0);
                }
                case SC_PUNCH -> {
                    float out = ss(0.0F, 2.0F, t);
                    m.add(g, -0.14F * out, 0.10F * out, 0.46F * out, -24 * out, 8, 0);
                }
                case SC_WHIP, SC_HURL -> {
                    float u = ss(1.0F, 6.0F, t);
                    m.add(g, Mth.lerp(u, 0.24F, -0.42F), Mth.lerp(u, 0.36F, 0.08F), Mth.lerp(u, -0.06F, 0.26F), Mth.lerp(u, -60, -18), Mth.lerp(u, -20, 34), 0);
                }
                case SC_CRUSH -> {
                    float in = ss(0.0F, 5.0F, t) * (1.0F - ss(7.0F, 10.0F, t));
                    float open = ss(7.0F, 10.0F, t);
                    float dx = -0.12F - 0.16F * in + 0.24F * open;
                    m.add(g, dx, 0.22F - 0.06F * open, 0.22F - 0.24F * in, -40 - 14 * in, 6 + 22 * in - 20 * open, 0);
                    o.add(g, dx, 0.22F - 0.06F * open, 0.22F - 0.24F * in, -40 - 14 * in, 6 + 22 * in - 20 * open, 0);
                }
                default -> {
                }
            }
        }
    }

    /** A smooth step from {@code a} to {@code b}. */
    private static float ss(float a, float b, float t) {
        float k = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    // ---- the HUD ----

    /** What a power says after its name: that it runs, how long it rests, or (red) that too few rings are on his arms. */
    @Nullable
    static Component hudStatus(LocalPlayer player, PowerData data, int ability, long now) {
        View v = view(player);
        boolean active = switch (ability) {
            case 2 -> v.steps;
            case 3 -> v.act == Act.LASH || v.act == Act.CATCH;
            case 4 -> v.act == Act.SHIELD;
            case 5 -> v.act == Act.VORTEX_FLY || v.act == Act.VORTEX_SPIN || v.act == Act.VORTEX_CRUSH;
            default -> false;
        };
        if (active) {
            return Component.translatable("hud.enhanced.on").withStyle(ChatFormatting.GREEN);
        }
        int need = switch (ability) {
            case 1 -> ShangChiAbilities.SHOT_RINGS;
            case 2 -> ShangChiAbilities.STEP_RINGS;
            case 3 -> ShangChiAbilities.WHIP_RINGS;
            case 4 -> ShangChiAbilities.SHIELD_RINGS;
            case 5 -> ShangChiAbilities.VORTEX_RINGS;
            default -> 0;
        };
        if (v.count() < need) {
            return Component.translatable("hud.enhanced.shang_chi.rings", v.count(), need).withStyle(ChatFormatting.RED);
        }
        return PowerHud.cooldown(data, ability, now);
    }
}
