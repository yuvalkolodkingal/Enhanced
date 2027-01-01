package com.kolodkingal.enhanced.client.dev;

import com.kolodkingal.enhanced.mind.MindBuilder;
import com.kolodkingal.enhanced.mind.MindPaintings;
import com.kolodkingal.enhanced.mind.MindProgress;
import com.kolodkingal.enhanced.mind.MindQuest;
import com.kolodkingal.enhanced.mind.MindRealm;
import com.kolodkingal.enhanced.mind.MindTalk;
import com.kolodkingal.enhanced.platform.event.Side;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.platform.event.client.ClientTickEvent;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModItems;
import com.kolodkingal.enhanced.registry.ModBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A development tool (3.12, {@code -Denhanced.mindtour=true}): makes a flat creative world, walks through Vision's mind
 * floor by floor, plays its talks, then wakes Nano Ultron at a Horton manor and makes Ultron nanotech, saving a
 * screenshot at each step ({@code run/screenshots/m*.png}), and quits.
 */
@Subscriber(side = Side.CLIENT)
public final class MindTour {
    private static final boolean ENABLED = Boolean.getBoolean("enhanced.mindtour");

    private record Step(int delay, Runnable action) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static boolean asked;
    private static boolean scripted;
    private static int settle;
    private static int wait;
    private static int index;

    private MindTour() {
    }

    @Subscribe
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (!asked && mc.screen instanceof TitleScreen && !"net2809".equals(System.getProperty("enhanced.mindtour.mode"))) {
                asked = true;
                mc.options.renderDistance().set(6);
                mc.options.chatOpacity().set(0.0);
                LevelSettings settings = new LevelSettings("mindtour", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(),
                        WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("mindtour", settings, new WorldOptions(4242L, true, false),
                        access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value()
                                .createWorldDimensions(), mc.screen);
            }
            return;
        }
        if (settle++ < 100) {
            return;
        }
        if (!scripted) {
            scripted = true;
            // (-Denhanced.mindtour.clean=true: no HUD, for pictures to share)
            mc.options.hideGui = Boolean.getBoolean("enhanced.mindtour.clean");
            script();
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (index >= STEPS.size()) {
            mc.stop();
            return;
        }
        Step step = STEPS.get(index++);
        step.action().run();
        wait = step.delay();
    }

    private static void server(Consumer<ServerPlayer> action, int delay) {
        STEPS.add(new Step(delay, () -> {
            Minecraft mc = Minecraft.getInstance();
            var server = mc.getSingleplayerServer();
            if (server != null && mc.player != null) {
                java.util.UUID id = mc.player.getUUID();
                server.execute(() -> {
                    ServerPlayer p = server.getPlayerList().getPlayer(id);
                    if (p != null) {
                        try {
                            action.accept(p);
                        } catch (RuntimeException e) {
                            com.kolodkingal.enhanced.Enhanced.LOGGER.error("Mind tour step failed", e);
                        }
                    }
                });
            }
        }));
    }

    /** Puts him on the ground (in the open air) at this x and z. */
    private static void surface(ServerPlayer p, double x, double z) {
        p.teleportTo(x, p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x),
                (int) Math.floor(z)), z);
    }

    private static void client(Runnable action, int delay) {
        STEPS.add(new Step(delay, action));
    }

    private static void shot(String name, int delay) {
        STEPS.add(new Step(delay, () -> {
            Minecraft mc = Minecraft.getInstance();
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), msg -> {
            });
        }));
    }

    private static void camera(CameraType type) {
        STEPS.add(new Step(2, () -> Minecraft.getInstance().options.setCameraType(type)));
    }

    /** (3.26.1) A camera standing beside him (dx, dz from him, looking at him), or back to his own eyes with null. */
    private static void sideCamera(double dx, double dy, double dz, float yaw, float pitch) {
        server(p -> {
            p.level().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, p.getBoundingBox().inflate(30))
                    .forEach(net.minecraft.world.entity.Entity::discard);
            net.minecraft.world.entity.decoration.ArmorStand cam = new net.minecraft.world.entity.decoration.ArmorStand(p.level(),
                    p.getX() + dx, p.getY() + dy, p.getZ() + dz);
            cam.setInvisible(true);
            cam.setNoGravity(true);
            cam.setYRot(yaw);
            cam.setYHeadRot(yaw);
            cam.setXRot(pitch);
            p.level().addFreshEntity(cam);
        }, 8);
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON); // (3.29) through the stand's eyes, not from behind it
            mc.level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, mc.player.getBoundingBox().inflate(30))
                    .stream().findFirst().ifPresent(mc::setCameraEntity);
        }, 4);
    }

    private static void ownCamera() {
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setCameraEntity(mc.player);
            mc.options.hideGui = false;
        }, 2);
    }

    /**
     * (3.27.3) Yuval's Mister Fantastic and Human Torch: the arm and neck in the skin's own colours, smooth, the neck round a
     * wall and into his head, the ball, the swing on a pillar, the grab and the bind; the Torch's body of fire; thermal vision.
     */
    /** Stops (or starts again) the world's clock, for a still picture of a moment. */
    private static void freeze(boolean on) {
        server(p -> p.getServer().tickRateManager().setFrozen(on), 2);
    }

    /** Points his eyes at {@code at}. */
    private static void aim(ServerPlayer p, Vec3 at) {
        Vec3 d = at.subtract(p.getEyePosition());
        p.setYRot((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F);
        p.setXRot((float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG));
        p.setYHeadRot(p.getYRot());
        float yaw = p.getYRot();
        float pitch = p.getXRot();
        // (his own client turns him: the turn is set there too)
        Minecraft.getInstance().execute(() -> {
            var me = Minecraft.getInstance().player;
            if (me != null) {
                me.setYRot(yaw);
                me.setXRot(pitch);
                me.yRotO = yaw;
                me.xRotO = pitch;
                me.setYHeadRot(yaw);
            }
        });
    }

    /** Turns him (his own client) to a yaw and pitch. */
    private static void turn(ServerPlayer p, float yaw, float pitch) {
        aim(p, p.getEyePosition().add(Vec3.directionFromRotation(pitch, yaw)));
    }

    /** (3.30) The Human Torch and Jim Hammond flying flat out: their flames from behind, the side and ahead. */
    private static void torch300() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        for (String who : new String[]{"torch", "jim"}) {
            server(p -> {
                p.setGameMode(GameType.CREATIVE);
                { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); level.setWeatherParameters(24000, 0, false, false); }
                if (who.equals("torch")) {
                    Powers.awaken(p, Power.HUMAN_TORCH, "first_steps", false);
                } else {
                    Powers.awaken(p, Power.JIM_HAMMOND);
                }
                p.teleportTo(p.getX(), p.getY() + 12.0, p.getZ());
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.setYRot(-90.0F);
                p.setXRot(0.0F);
            }, 30);
            client(() -> {
                Minecraft mc = Minecraft.getInstance();
                mc.player.setYRot(-90.0F);
                mc.player.setXRot(0.0F);
                mc.options.hideGui = true;
                mc.options.keySprint.setDown(true);
                mc.options.keyUp.setDown(true);
            }, 30);
            camera(CameraType.THIRD_PERSON_BACK);
            shot(who + "01_flat_behind", 6);
            client(() -> Minecraft.getInstance().player.setXRot(25.0F), 4);
            shot(who + "02_dive_behind", 6);
            client(() -> Minecraft.getInstance().player.setXRot(0.0F), 4);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot(who + "03_flat_front", 6);
            camera(CameraType.THIRD_PERSON_BACK);
            client(() -> Minecraft.getInstance().player.setYRot(-50.0F), 3);
            shot(who + "04_flat_turning", 3);
            client(() -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.keySprint.setDown(false);
                mc.options.keyUp.setDown(false);
                mc.player.setYRot(-90.0F);
            }, 30);
            shot(who + "05_hover", 4);
        }
        ownCamera();
    }

    /** (3.30.1, Yuval: "fix the long neck and long arm POVs, and the F5 look") his own view of his stretched neck and arm. */
    private static void reedPov(net.minecraft.core.BlockPos[] base, int[] zombie) {
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; }, 1);
        camera(CameraType.FIRST_PERSON);
        // the punch from his own eyes: wound up, flying, landed
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 24);
        shot("v01_wind_up_first", 4);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 1);
        freeze(true);
        shot("v02_punch_first", 6);
        freeze(false);
        shot("v03_punch_first_landed", 2);
        camera(CameraType.THIRD_PERSON_BACK);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 30);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 1);
        freeze(true);
        shot("v04_punch_f5", 6);
        freeze(false);
        camera(CameraType.FIRST_PERSON);
        // the far reach, mining a log from his eyes
        server(p -> aim(p, Vec3.atCenterOf(base[0].offset(4, 1, 7))), 20);
        client(() -> Minecraft.getInstance().options.keyAttack.setDown(true), 10);
        shot("v05_reach_first", 4);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("v06_reach_f5", 4);
        client(() -> Minecraft.getInstance().options.keyAttack.setDown(false), 10);
        camera(CameraType.FIRST_PERSON);
        // the neck out: his view from his head, then F5 behind and in front of his head
        server(p -> {
            if (p.level().getEntity(zombie[0]) instanceof net.minecraft.world.entity.Entity z) {
                aim(p, z.position().add(0, 1.2, 0));
            }
        }, 10);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 10);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 14);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 4);
        shot("v07_neck_first", 4);
        client(() -> Minecraft.getInstance().player.setXRot(55.0F), 4);
        shot("v08_neck_first_look_down", 4);
        client(() -> Minecraft.getInstance().player.setYRot(Minecraft.getInstance().player.getYRot() + 160.0F), 4);
        shot("v09_neck_first_look_back", 4);
        client(() -> {
            Minecraft.getInstance().player.setYRot(Minecraft.getInstance().player.getYRot() - 160.0F);
            Minecraft.getInstance().player.setXRot(10.0F);
        }, 4);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("v10_neck_f5_back", 6);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("v11_neck_f5_front", 6);
        camera(CameraType.FIRST_PERSON);
        client(() -> Minecraft.getInstance().options.keyLeft.setDown(true), 6);
        client(() -> Minecraft.getInstance().options.keyLeft.setDown(false), 2);
        shot("v12_neck_first_moved", 4);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 20);
        shot("v13_neck_back_first", 4);
    }

    /** (3.34.3) Mister Fantastic's swing down an avenue of pillars, and a grapple to a pillar's top; where he gets to. */
    private static void swing343() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        final net.minecraft.core.BlockPos[] base = new net.minecraft.core.BlockPos[1];
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); level.setWeatherParameters(24000, 0, false, false); }
            Powers.awaken(p, Power.MISTER_FANTASTIC, "first_steps", false);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20000, 4, true, false));
            surface(p, p.getX() - 80, p.getZ());
            base[0] = p.blockPosition();
            for (int x = -8; x <= 8; x++) {
                for (int z = -4; z <= 90; z++) {
                    p.level().setBlockAndUpdate(base[0].offset(x, -1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y <= 20; y++) {
                        boolean pillar = (x == -5 || x == 5) && z > 4 && z % 10 == 5 && y <= 14;
                        p.level().setBlockAndUpdate(base[0].offset(x, y, z), pillar
                                ? net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()
                                : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                }
            }
            p.teleportTo(base[0].getX() + 0.5, base[0].getY(), base[0].getZ() + 0.5);
            turn(p, 0.0F, -20.0F);
        }, 60);
        camera(CameraType.THIRD_PERSON_BACK);
        // the swing: B held, forward held, for four seconds
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false), 1);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 1);
        for (int i = 0; i < 8; i++) {
            final int k = i;
            client(() -> {
                var me = Minecraft.getInstance().player;
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("swing343 swing t{} z {} y {} speed {} swinging {}", k * 10,
                        String.format("%.1f", me.getZ() - base[0].getZ()), String.format("%.1f", me.getY() - base[0].getY()),
                        String.format("%.2f", me.getDeltaMovement().length()), com.kolodkingal.enhanced.client.render.ReedFx.swinging());
            }, 10);
            if (i == 0 || i == 1 || i == 3 || i == 5) {
                shot("s0" + i + "_swing", 1);
            }
        }
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 1);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, false, false), 40);
        // the grapple: a tap of B at a pillar's top
        server(p -> {
            p.teleportTo(base[0].getX() + 0.5, base[0].getY(), base[0].getZ() + 0.5);
            aim(p, Vec3.atCenterOf(base[0].offset(5, 13, 25)));
        }, 20);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false), 2);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, false, false), 1);
        for (int i = 0; i < 5; i++) {
            final int k = i;
            client(() -> {
                var me = Minecraft.getInstance().player;
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("swing343 grapple t{} pos {} {} {}", k * 6,
                        String.format("%.1f", me.getX() - base[0].getX()), String.format("%.1f", me.getY() - base[0].getY()),
                        String.format("%.1f", me.getZ() - base[0].getZ()));
            }, 6);
            if (i == 0) {
                shot("g01_grapple", 1);
            }
        }
        shot("g02_grapple_end", 10);
        // the ball landing (squash) and its new colours
        server(p -> {
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false);
            p.teleportTo(base[0].getX() + 0.5, base[0].getY() + 6, base[0].getZ() + 0.5);
        }, 4);
        sideCamera(4.0, 1.0, 3.0, 125.0F, 10.0F);
        shot("b01_ball_falls", 6);
        shot("b02_ball_lands", 1);
        shot("b03_ball_lands", 1);
        ownCamera();
        // (3.34.3, Yuval: "Spider-Man's web assist doesn't work") Spider-Man in mid-air among the pillars presses G
        server(p -> {
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, false, false);
            Powers.awaken(p, Power.SPIDER_MAN);
            p.teleportTo(base[0].getX() + 0.5, base[0].getY() + 8, base[0].getZ() + 0.5);
            turn(p, 0.0F, -5.0F);
        }, 40);
        for (int i = 0; i < 2; i++) {
            final boolean sky = i == 1;
            server(p -> {
                p.teleportTo(base[0].getX() + 0.5, base[0].getY() + 8, base[0].getZ() + (sky ? -60.5 : 0.5));
                p.setDeltaMovement(0, 0.3, 0.3);
                p.hurtMarked = true;
            }, 3);
            client(() -> {
                var me = Minecraft.getInstance().player;
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("swing343 spider before {} onGround {} assistOn {} preview {}", sky ? "sky" : "pillars",
                        me.onGround(), com.kolodkingal.enhanced.client.SpiderMotion.assistOn(), com.kolodkingal.enhanced.client.SpiderMotion.preview());
                try {
                    java.lang.reflect.Method m = com.kolodkingal.enhanced.client.SpiderMotion.class.getDeclaredMethod("pressedKey",
                            com.mojang.blaze3d.platform.InputConstants.Key.class);
                    m.setAccessible(true);
                    m.invoke(null, com.kolodkingal.enhanced.client.KeyBindings.ability(2).getDefaultKey());
                } catch (ReflectiveOperationException e) {
                    com.kolodkingal.enhanced.Enhanced.LOGGER.info("swing343 spider press failed", e);
                }
                com.kolodkingal.enhanced.client.KeyBindings.ability(2).setDown(true);
            }, 1);
            for (int t = 0; t < 4; t++) {
                final int k = t;
                client(() -> {
                    var me = Minecraft.getInstance().player;
                    com.kolodkingal.enhanced.Enhanced.LOGGER.info("swing343 spider {} t{} mode {} assisted {} y {} speed {}", sky ? "sky" : "pillars", k * 5,
                            com.kolodkingal.enhanced.client.SpiderMotion.mode(), com.kolodkingal.enhanced.client.SpiderMotion.assisted(),
                            String.format("%.1f", me.getY() - base[0].getY()), String.format("%.2f", me.getDeltaMovement().length()));
                }, 5);
                if (t == 1) {
                    shot(sky ? "w02_assist_sky" : "w01_assist_pillars", 1);
                }
            }
            client(() -> com.kolodkingal.enhanced.client.KeyBindings.ability(2).setDown(false), 20);
        }
    }

    /** (3.30) Mister Fantastic's feel: the wound-up punch, the far reach, the bounce, the glide, the ball, the throw. */
    private static void reed300() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        final net.minecraft.core.BlockPos[] base = new net.minecraft.core.BlockPos[1];
        final int[] zombie = new int[1];
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); level.setWeatherParameters(24000, 0, false, false); }
            Powers.awaken(p, Power.MISTER_FANTASTIC, "first_steps", false);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20000, 4, true, false));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20000, 2, true, false));
            surface(p, p.getX() + 60, p.getZ());
            base[0] = p.blockPosition();
            for (int x = -12; x <= 12; x++) {
                for (int z = -6; z <= 24; z++) {
                    p.level().setBlockAndUpdate(base[0].offset(x, -1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y <= 40; y++) {
                        p.level().setBlockAndUpdate(base[0].offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                }
            }
            // a wall to the east (the ball bounces off it) and a block to mine far off
            for (int z = -2; z <= 6; z++) {
                for (int y = 0; y <= 2; y++) {
                    p.level().setBlockAndUpdate(base[0].offset(-9, y, z), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
            p.level().setBlockAndUpdate(base[0].offset(4, 1, 7), net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState());
            p.teleportTo(base[0].getX() + 0.5, base[0].getY(), base[0].getZ() + 0.5);
            net.minecraft.world.entity.monster.Husk z = net.minecraft.world.entity.EntityType.HUSK.create(p.level());
            z.moveTo(base[0].getX() + 0.5, base[0].getY(), base[0].getZ() + 14.5, 180, 0);
            z.setNoAi(true);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
            z.setHealth(500);
            z.setPersistenceRequired();
            p.level().addFreshEntity(z);
            zombie[0] = z.getId();
            aim(p, z.position().add(0, 1.2, 0));
        }, 40);
        if (Boolean.getBoolean("enhanced.mindtour.pov")) {
            reedPov(base, zombie);
            return;
        }
        // the neck: out ahead, from every side (the world stands still for the pictures)
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 10);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 12);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 1);
        client(() -> Minecraft.getInstance().options.keyRight.setDown(true), 6);
        client(() -> Minecraft.getInstance().options.keyRight.setDown(false), 1);
        client(() -> com.kolodkingal.enhanced.client.render.FantasticFx.devOutsideView = true, 10);
        freeze(true);
        sideCamera(4.0, 1.8, 2.0, 120.0F, 15.0F);
        shot("n01_neck_side", 10);
        sideCamera(-3.0, 2.5, -3.0, -45.0F, 20.0F);
        shot("n02_neck_behind", 10);
        sideCamera(1.0, 5.0, 3.0, 160.0F, 55.0F);
        shot("n03_neck_above", 10);
        sideCamera(1.6, 2.3, 2.6, 150.0F, 25.0F);
        shot("n04_neck_collar", 10);
        freeze(false);
        client(() -> com.kolodkingal.enhanced.client.render.FantasticFx.devOutsideView = false, 2);
        ownCamera();
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 10);
        server(p -> {
            if (p.level().getEntity(zombie[0]) instanceof net.minecraft.world.entity.Entity z) {
                aim(p, z.position().add(0, 1.2, 0));
            }
        }, 10);
        // the wind-up: R held, his arm drawn back and trembling
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 24);
        freeze(true);
        sideCamera(7.0, 1.6, 6.0, 90.0F, 5.0F);
        shot("p01_wind_up", 10);
        sideCamera(2.2, 1.5, 0.8, 110.0F, 15.0F);
        shot("p01b_wind_up_close", 10);
        sideCamera(7.0, 1.6, 6.0, 90.0F, 5.0F);
        freeze(false);
        // let go: the fist flies, lands, and snaps back
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 1);
        freeze(true);
        shot("p02_fist_flies", 10);
        sideCamera(1.8, 1.6, -0.8, 40.0F, 10.0F);
        shot("p02b_arm_from_shoulder", 10);
        sideCamera(-2.5, 1.8, 1.0, -110.0F, 10.0F);
        shot("p02c_arm_other_side", 10);
        sideCamera(7.0, 1.6, 6.0, 90.0F, 5.0F);
        freeze(false);
        shot("p03_fist_lands", 2);
        shot("p04_snap_back", 4);
        ownCamera();
        if (Boolean.getBoolean("enhanced.mindtour.punchonly")) {
            return;
        }
        // the far reach: he mines a log 8 blocks off, his arm stretched to it
        server(p -> aim(p, Vec3.atCenterOf(base[0].offset(4, 1, 7))), 30);
        camera(CameraType.THIRD_PERSON_BACK);
        client(() -> Minecraft.getInstance().options.keyAttack.setDown(true), 4);
        shot("r01_reach_mining", 12);
        client(() -> Minecraft.getInstance().options.keyAttack.setDown(false), 2);
        // the bounce: dropped from 14 blocks, he bounces back up, squashed then stretched
        server(p -> {
            p.teleportTo(base[0].getX() + 0.5, base[0].getY() + 14, base[0].getZ() - 3.5);
            p.setXRot(10.0F);
            turn(p, 0.0F, 10.0F);
        }, 10);
        sideCamera(6.0, -10.0, 0.0, 90.0F, -5.0F);
        shot("b01_falling", 20);
        shot("b02", 6);
        shot("b03", 3);
        shot("b04", 3);
        shot("b05", 3);
        shot("b06", 4);
        shot("b07", 6);
        ownCamera();
        // the glide: from high up, jump held: spread out like a parachute
        server(p -> {
            p.teleportTo(base[0].getX() + 0.5, base[0].getY() + 36, base[0].getZ() - 3.5);
            turn(p, 0.0F, 20.0F);
        }, 30);
        camera(CameraType.THIRD_PERSON_BACK);
        client(() -> Minecraft.getInstance().options.keyJump.setDown(true), 8);
        shot("g01_glide_back", 12);
        sideCamera(5.0, -1.5, 3.0, 120.0F, -15.0F);
        shot("g02_glide_side", 1);
        ownCamera();
        camera(CameraType.THIRD_PERSON_BACK);
        shot("g03_glide_later", 20);
        client(() -> Minecraft.getInstance().options.keyJump.setDown(false), 2);
        // the ball: rolled hard at the wall, it bounces back off it
        server(p -> {
            p.teleportTo(base[0].getX() + 0.5, base[0].getY(), base[0].getZ() + 2.5);
            turn(p, 90.0F, 15.0F);
        }, 40);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false), 10);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 2);
        shot("c01_ball_rolls", 10);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 6);
        shot("c02_ball_off_wall", 2);
        shot("c03_ball_rolls_on", 6);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false), 20);
        // the bind and the throw
        server(p -> {
            p.teleportTo(base[0].getX() + 0.5, base[0].getY(), base[0].getZ() + 0.5);
            if (p.level().getEntity(zombie[0]) instanceof net.minecraft.world.entity.Entity old) {
                old.discard();
            }
            // a fresh one (a creature with no will of its own cannot be thrown: it does not move at all)
            net.minecraft.world.entity.monster.Husk z = net.minecraft.world.entity.EntityType.HUSK.create(p.level());
            z.moveTo(base[0].getX() + 0.5, base[0].getY(), base[0].getZ() + 8.5, 180, 0);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
            z.setHealth(500);
            z.setPersistenceRequired();
            p.level().addFreshEntity(z);
            zombie[0] = z.getId();
            aim(p, z.position().add(0, 1.0, 0));
        }, 20);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 10);
        sideCamera(9.0, 3.0, 4.0, 90.0F, 10.0F);
        shot("f01_bound", 10);
        server(p -> {
            turn(p, 60.0F, -15.0F);
        }, 4);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 3);
        shot("f02_thrown", 3);
        shot("f03_flying", 5);
        shot("f04_landed", 25);
        ownCamera();
    }

    private static void reed273() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.CREATIVE);
            { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); }
            Powers.awaken(p, Power.MISTER_FANTASTIC, "first_steps", false);
            surface(p, p.getX(), p.getZ());
            p.setYRot(0.0F);
            p.setXRot(0.0F);
            // a wall ahead (the neck goes round it) and a tall pillar further on (to swing on)
            net.minecraft.core.BlockPos base = p.blockPosition();
            for (int y = 0; y < 4; y++) {
                for (int x = -3; x <= 1; x++) {
                    p.level().setBlockAndUpdate(base.offset(x, y, 4), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
            for (int y = 0; y < 14; y++) {
                for (int x = 0; x < 2; x++) {
                    for (int z = 0; z < 2; z++) {
                        p.level().setBlockAndUpdate(base.offset(x - 8, y, 14 + z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                    }
                }
            }
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }, 40);
        // the punch: his own arm, long, seen from beside him
        sideCamera(5.0, 0.6, 3.0, 120.0F, 5.0F);
        camera(CameraType.FIRST_PERSON);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 3);
        shot("a01_punch_side", 2);
        sideCamera(1.6, 1.4, 1.2, 150.0F, 15.0F);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 20);
        shot("a02_punch_close", 2);
        // the neck: out, up, round the end of the wall, into the bottom of his head
        client(() -> com.kolodkingal.enhanced.client.render.FantasticFx.devOutsideView = true, 1);
        server(p -> {
            p.setXRot(-5.0F);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false);
        }, 25);
        sideCamera(6.0, 2.0, 2.0, 110.0F, 15.0F);
        shot("a03_neck_out_side", 5);
        client(() -> Minecraft.getInstance().options.keyRight.setDown(true), 12);
        client(() -> Minecraft.getInstance().options.keyRight.setDown(false), 2);
        client(() -> Minecraft.getInstance().options.keyDown.setDown(true), 3);
        client(() -> Minecraft.getInstance().options.keyDown.setDown(false), 2);
        sideCamera(4.0, 6.0, -3.0, 30.0F, 45.0F);
        shot("a04_neck_round_wall_above", 5);
        sideCamera(-5.0, 1.6, 5.0, -135.0F, 5.0F);
        shot("a05_neck_round_wall_side", 5);
        client(() -> com.kolodkingal.enhanced.client.render.FantasticFx.devOutsideView = false, 2);
        ownCamera();
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 10);
        // the neck close, short, up: where it goes into his head
        client(() -> com.kolodkingal.enhanced.client.render.FantasticFx.devOutsideView = true, 1);
        server(p -> {
            p.setXRot(-80.0F);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false);
        }, 2);
        client(() -> Minecraft.getInstance().options.keyDown.setDown(true), 22);
        client(() -> Minecraft.getInstance().options.keyDown.setDown(false), 2);
        server(p -> p.setXRot(0.0F), 10);
        sideCamera(2.5, 3.0, 2.5, 135.0F, 20.0F);
        shot("a06_neck_into_head", 5);
        client(() -> com.kolodkingal.enhanced.client.render.FantasticFx.devOutsideView = false, 2);
        ownCamera();
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 10);
        // the ball
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false), 10);
        sideCamera(3.5, 1.0, 1.0, 100.0F, 12.0F);
        shot("a07_ball_side", 5);
        sideCamera(0.5, 1.4, 3.5, 175.0F, 15.0F);
        shot("a08_ball_front", 5);
        ownCamera();
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false), 10);
        // the swing: on the pillar, from beside and behind
        server(p -> {
            Vec3 top = Vec3.atCenterOf(p.blockPosition().offset(-8, 12, 14));
            Vec3 d = top.subtract(p.getEyePosition());
            p.setYRot((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F);
            p.setXRot((float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG));
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false);
        }, 6);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("a09_swing_back", 4);
        shot("a10_swing_back_later", 8);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, false, false), 30);
        camera(CameraType.FIRST_PERSON);
        // the grab and the bind, on a pig
        server(p -> {
            surface(p, p.getX() + 30, p.getZ());
            p.setYRot(0.0F);
            p.setXRot(10.0F);
            net.minecraft.world.entity.Mob pig = net.minecraft.world.entity.EntityType.PIG.create(p.level());
            int pigY = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(p.getX()), (int) Math.floor(p.getZ() + 7));
            pig.moveTo(p.getX(), pigY, p.getZ() + 7, 0, 0);
            Vec3 at = new Vec3(p.getX(), pigY + 0.5, p.getZ() + 7).subtract(p.getEyePosition());
            p.setXRot((float) -(Mth.atan2(at.y, Math.sqrt(at.x * at.x + at.z * at.z)) * Mth.RAD_TO_DEG));
            pig.setNoAi(true);
            p.level().addFreshEntity(pig);
        }, 20);
        ownCamera();
        camera(CameraType.THIRD_PERSON_BACK);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, true), 2);
        shot("a11_grab", 2);
        shot("a12_grab_drag", 6);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 8);
        shot("a13_bind", 5);
        sideCamera(3.0, 1.2, 5.0, 150.0F, 15.0F);
        shot("a14_bind_close", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 10);
        ownCamera();
        // the Torch: his body of fire
        server(p -> {
            Powers.awaken(p, Power.HUMAN_TORCH, "first_steps", false);
            p.teleportTo(p.getX(), p.getY() + 3.0, p.getZ());
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.setXRot(0.0F);
        }, 30);
        sideCamera(0.0, 0.8, 2.6, 180.0F, 5.0F);
        shot("t01_fire_body_front", 10);
        sideCamera(2.4, 0.8, 0.0, 90.0F, 5.0F);
        shot("t02_fire_body_side", 5);
        ownCamera();
        // thermal vision, among animals, a villager, a fire and lava
        server(p -> {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            surface(p, p.getX() + 30, p.getZ());
            p.setYRot(0.0F);
            p.setXRot(8.0F);
            // a flat clearing for the picture (no hill between him and the animals)
            net.minecraft.core.BlockPos base = p.blockPosition();
            for (int x = -8; x <= 8; x++) {
                for (int z = -3; z <= 14; z++) {
                    p.level().setBlockAndUpdate(base.offset(x, -1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y <= 6; y++) {
                        p.level().setBlockAndUpdate(base.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                }
            }
            net.minecraft.world.entity.EntityType<?>[] types = {net.minecraft.world.entity.EntityType.COW, net.minecraft.world.entity.EntityType.VILLAGER,
                    net.minecraft.world.entity.EntityType.PIG, net.minecraft.world.entity.EntityType.ZOMBIE, net.minecraft.world.entity.EntityType.SHEEP,
                    net.minecraft.world.entity.EntityType.SNOW_GOLEM, net.minecraft.world.entity.EntityType.CREEPER, net.minecraft.world.entity.EntityType.STRAY};
            for (int i = 0; i < types.length; i++) {
                net.minecraft.world.entity.Entity e = types[i].create(p.level());
                e.moveTo(p.getX() - 5 + i * 1.5, p.getY(), p.getZ() + 7 + (i % 2) * 2, 180, 0);
                if (e instanceof net.minecraft.world.entity.Mob m) {
                    m.setNoAi(true);
                }
                p.level().addFreshEntity(e);
            }
            // an invisible villager: thermal vision sees it by its heat
            net.minecraft.world.entity.Entity ghost = net.minecraft.world.entity.EntityType.VILLAGER.create(p.level());
            ghost.moveTo(p.getX() + 5, p.getY(), p.getZ() + 9, 180, 0);
            if (ghost instanceof net.minecraft.world.entity.Mob gm) {
                gm.setNoAi(true);
                gm.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 6000));
            }
            p.level().addFreshEntity(ghost);
            net.minecraft.core.BlockPos fire = p.blockPosition().offset(3, 0, 5);
            p.level().setBlockAndUpdate(fire.below(), net.minecraft.world.level.block.Blocks.NETHERRACK.defaultBlockState());
            p.level().setBlockAndUpdate(fire, net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());
            p.level().setBlockAndUpdate(p.blockPosition().offset(-3, -1, 5), net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState());
            // (3.28.9) cold things: snow, ice and a pool of water
            for (int x = -7; x <= -5; x++) {
                p.level().setBlockAndUpdate(p.blockPosition().offset(x, 0, 4), net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState());
                p.level().setBlockAndUpdate(p.blockPosition().offset(x + 11, 0, 4), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState());
                for (int z = 2; z <= 3; z++) {
                    p.level().setBlockAndUpdate(p.blockPosition().offset(x + 5, -1, z), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
                }
            }
        }, 30);
        shot("t03_normal_view", 10);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true), 10);
        shot("t04_thermal", 10);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("t05_thermal_back", 10);
        // (3.28.9) the Torch flames on: the hottest thing in sight
        server(p -> {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false);
        }, 2);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 20);
        shot("t06_thermal_flame_on", 2);
        server(p -> {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }, 10);
        camera(CameraType.FIRST_PERSON);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true), 10);
    }

    /** (3.26.1) Yuval's fixes to the Fantastic Four: Reed's arm, head and ball, the Torch's blast, body and nova, Sue's field. */
    /** (3.26.3) Sue's six-wave push and her shield; H.E.R.B.I.E. at home, heating a meal. */
    private static void check2613() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); }
            Powers.awaken(p, Power.INVISIBLE_WOMAN, "first_steps", false);
            surface(p, p.getX(), p.getZ());
            p.setYRot(0.0F);
            p.setXRot(0.0F);
            for (int i = 0; i < 6; i++) {
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.serverLevel());
                z.moveTo(p.getX() - 4 + i * 1.6, p.getY(), p.getZ() + 8 + i, 180.0F, 0.0F);
                z.setNoAi(true);
                p.serverLevel().addFreshEntity(z);
            }
        }, 40);
        camera(CameraType.THIRD_PERSON_BACK);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false), 5);
        shot("u01_push_wave1", 4);
        shot("u02_push_wave2", 10);
        shot("u03_push_wave4", 20);
        server(p -> {
            p.setYRot(0.0F);
            for (int i = 0; i < 2; i++) {
                var v = net.minecraft.world.entity.EntityType.VILLAGER.create(p.serverLevel());
                v.moveTo(p.getX() + (i == 0 ? 2.5 : -2.5), p.getY(), p.getZ() + 1, 0.0F, 0.0F);
                v.setNoAi(true);
                p.serverLevel().addFreshEntity(v);
            }
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false);
        }, 70);
        sideCamera(9.0, 3.0, 9.0, 135.0F, 15.0F);
        shot("u04_shield_side", 15);
        server(p -> {
            var arrow = net.minecraft.world.entity.EntityType.ARROW.create(p.serverLevel());
            arrow.moveTo(p.getX(), p.getY() + 1.5, p.getZ() + 12, 0, 0);
            arrow.setDeltaMovement(0, 0, -2.0);
            p.serverLevel().addFreshEntity(arrow);
        }, 2);
        shot("u05_shield_hit", 6);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
        shot("u06_shield_inside", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 5);
        // H.E.R.B.I.E. at home in the Baxter Building
        server(p -> {
            net.minecraft.server.level.ServerLevel f4 = p.getServer().getLevel(com.kolodkingal.enhanced.multiverse.Multiverse.FANTASTIC_KEY);
            net.minecraft.world.phys.Vec3 h = com.kolodkingal.enhanced.fantastic.world.Baxter.herbieSpot();
            p.teleportTo(f4, h.x, h.y, h.z - 3.5, 0.0F, 15.0F);
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BEEF, 3));
        }, 10);
        shot("u07_baxter_home", 140);
        server(p -> {
            var list = p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.asgard.npc.AsgardianEntity.class,
                    p.getBoundingBox().inflate(30), e -> e.role() == com.kolodkingal.enhanced.asgard.npc.Role.HERBIE);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2613 herbie {}", list);
            if (!list.isEmpty()) {
                var h = list.get(0);
                p.teleportTo(p.serverLevel(), h.getX(), h.getY(), h.getZ() - 3.0, 0.0F, 10.0F);
                com.kolodkingal.enhanced.asgard.npc.AsgardTalk.begin(p, h);
            }
        }, 5);
        shot("u08_herbie_hello", 30);
        client(() -> Minecraft.getInstance().setScreen(null), 2);
        server(p -> {
            var list = p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.asgard.npc.AsgardianEntity.class,
                    p.getBoundingBox().inflate(30), e -> e.role() == com.kolodkingal.enhanced.asgard.npc.Role.HERBIE);
            if (!list.isEmpty()) {
                com.kolodkingal.enhanced.asgard.npc.AsgardTalk.end(p);
                com.kolodkingal.enhanced.fantastic.world.HerbieKitchen.order(p, list.get(0));
            }
        }, 2);
        sideCamera(3.0, 1.5, 0.5, 100.0F, 10.0F);
        shot("u09_herbie_heating", 30);
        shot("u10_herbie_brings", 40);
        server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2613 cooked beef {}",
                p.getInventory().countItem(net.minecraft.world.item.Items.COOKED_BEEF)), 2);
    }

    private static final net.minecraft.world.phys.Vec3[] RING_AT = new net.minecraft.world.phys.Vec3[2];

    /** (3.27.5) Opens Billy's or Wanda's own Multiverse screen (Sneak + V looking down). */
    private static void chaosScreen(String name) {
        server(p -> {
            p.setXRot(90.0F);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, true);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, false, true);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2705 {} pending {} in {}", name,
                    com.kolodkingal.enhanced.multiverse.UniverseTravel.pendingMode(p), p.level().dimension().location());
        }, 20);
        shot(name, 40);
    }

    /** (3.27.5) Picks universe {@code index} on the open screen, then walks him through the near portal. */
    private static void chaosGo(int index, String name) {
        server(p -> {
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0.0F, 10.0F);
            p.setYRot(0.0F);
            p.setXRot(10.0F);
            com.kolodkingal.enhanced.multiverse.UniverseTravel.choose(p, index);
        }, 2);
        client(() -> Minecraft.getInstance().setScreen(null), 2);
        shot(name + "_portal", 30);
        client(() -> { }, 80);
        server(p -> {
            var rings = p.level().getEntitiesOfClass(com.kolodkingal.enhanced.strange.SlingPortalEntity.class, p.getBoundingBox().inflate(8));
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2705 {} rings near {}", name, rings.size());
            if (!rings.isEmpty()) {
                var r = rings.get(0);
                RING_AT[0] = r.center();
                RING_AT[1] = r.normal();
                net.minecraft.world.phys.Vec3 a = r.center().add(r.normal().scale(1.2));
                p.teleportTo(a.x, a.y - 0.9, a.z);
            }
        }, 2);
        server(p -> {
            if (RING_AT[0] != null && p.position().distanceTo(RING_AT[0]) < 4.0) {
                net.minecraft.world.phys.Vec3 b = RING_AT[0].subtract(RING_AT[1].scale(0.4));
                p.teleportTo(b.x, b.y - 0.9, b.z);
            }
            RING_AT[0] = null;
        }, 3);
        server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2705 {} now in {} at {}", name,
                p.level().dimension().location(), p.blockPosition()), 80);
        shot(name + "_arrived", 40);
    }

    /**
     * (3.27.5) -Denhanced.mindtour.mode=check2705: Billy's own Multiverse screen, his portal to the X-Men universe and
     * through it, then to Earth-828 and the screen from there; Ultimate Wanda's red screen and the Scarlet Witch's own.
     */
    private static void check2705() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.getAbilities().mayfly = true;
            com.kolodkingal.enhanced.power.Powers.setPower(p, com.kolodkingal.enhanced.power.Power.BILLY);
        }, 20);
        chaosScreen("b01_billy_screen");
        chaosGo(1, "b02_billy_xmen");
        chaosScreen("b03_billy_screen_in_xmen");
        chaosGo(3, "b04_billy_828");
        chaosScreen("b05_billy_screen_in_828");
        chaosGo(0, "b06_billy_616");
        server(p -> {
            com.kolodkingal.enhanced.power.Powers.setPower(p, com.kolodkingal.enhanced.power.Power.SCARLET_WITCH);
            com.kolodkingal.enhanced.ultimate.Ultimate.grant(p, true);
        }, 20);
        chaosScreen("w01_wanda_screen");
        client(() -> Minecraft.getInstance().setScreen(null), 2);
        server(p -> {
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, false, true);
        }, 20);
        server(p -> {
            var data = com.kolodkingal.enhanced.power.Powers.get(p);
            for (int i = 0; i < 3 && !com.kolodkingal.enhanced.ability.UltimateWanda.multiverseMenu(data); i++) {
                com.kolodkingal.enhanced.ability.UltimateWanda.onLookKey(p, data, 1);
            }
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2705 ultimate {} multiverse menu {}",
                    com.kolodkingal.enhanced.ability.UltimateWanda.is(data), com.kolodkingal.enhanced.ability.UltimateWanda.multiverseMenu(data));
        }, 40);
        client(com.kolodkingal.enhanced.client.strange.SlingRingScreen::openWanda, 20);
        shot("w02_ultimate_wanda_red_screen", 30);
        client(() -> Minecraft.getInstance().setScreen(null), 2);
        client(() -> Minecraft.getInstance().stop(), 40);
    }

    /** (3.29) Where the doom tour stands Doctor Doom to cast: inside Latveria's north gate, looking south up the avenue. */
    private static final double DOOM_X = 0.5;
    private static final double DOOM_Z = -112.5;

    /** (3.29) To Latveria, at (x, y, z) looking (yaw, pitch). */
    private static void latveria(double x, double y, double z, float yaw, float pitch) {
        server(p -> {
            ServerLevel lat = p.getServer().getLevel(com.kolodkingal.enhanced.latveria.Latveria.HOME);
            if (lat != null) {
                p.teleportTo(lat, x, y, z + com.kolodkingal.enhanced.latveria.Latveria.DZ, yaw, pitch);
            }
        }, 4);
    }

    /** (3.29) Doom presses a key (Sneak with {@code alt}). */
    private static void doomKey(int key, boolean alt, boolean down, int delay) {
        server(p -> {
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, key, down, alt);
        }, delay);
    }

    /** (3.29.5) -Denhanced.mindtour.mode=reed2905: Reed's greeting offers Latveria; the city's end; the Multiverse screen. */
    private static void reed2905() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.CREATIVE);
            ServerLevel f4 = p.getServer().getLevel(com.kolodkingal.enhanced.multiverse.Multiverse.FANTASTIC_KEY);
            Vec3 reed = com.kolodkingal.enhanced.fantastic.world.Baxter.reedSpot();
            p.teleportTo(f4, reed.x - 2.5, reed.y, reed.z, 270.0F, 10.0F);
        }, 10);
        client(() -> {}, 300);
        server(p -> {
            for (com.kolodkingal.enhanced.asgard.npc.AsgardianEntity npc : p.serverLevel().getEntitiesOfClass(
                    com.kolodkingal.enhanced.asgard.npc.AsgardianEntity.class, p.getBoundingBox().inflate(30))) {
                if (npc.role() == com.kolodkingal.enhanced.asgard.npc.Role.REED) {
                    p.teleportTo(p.serverLevel(), npc.getX() - 2.0, npc.getY(), npc.getZ(), 270.0F, 10.0F);
                    boolean opened = com.kolodkingal.enhanced.asgard.npc.AsgardTalk.begin(p, npc);
                    com.kolodkingal.enhanced.Enhanced.LOGGER.info("Reed tour: talk {} at {} offers {}", opened,
                            com.kolodkingal.enhanced.asgard.npc.AsgardTalk.currentNode(p), com.kolodkingal.enhanced.asgard.npc.AsgardTalk.offered(p));
                    break;
                }
            }
        }, 40);
        shot("r01_reed_hello", 120);
        server(p -> {
            for (com.kolodkingal.enhanced.asgard.npc.AsgardianEntity npc : p.serverLevel().getEntitiesOfClass(
                    com.kolodkingal.enhanced.asgard.npc.AsgardianEntity.class, p.getBoundingBox().inflate(30))) {
                if (npc.role() == com.kolodkingal.enhanced.asgard.npc.Role.REED) {
                    com.kolodkingal.enhanced.asgard.npc.AsgardTalk.tryChoose(p, npc.getId(), "reed_latveria");
                }
            }
        }, 30);
        shot("r02_reed_latveria", 140);
        STEPS.add(new Step(10, () -> Minecraft.getInstance().setScreen(null)));
        server(p -> com.kolodkingal.enhanced.asgard.npc.AsgardTalk.end(p), 5);
        server(p -> {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(p.serverLevel(), 0.5, 190, com.kolodkingal.enhanced.latveria.Latveria.EDGE - 160.5, 0.0F, 28.0F);
        }, 10);
        client(() -> {}, 400);
        shot("r03_city_end_south", 60);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            Powers.awaken(p, Power.DOCTOR_DOOM);
        }, 10);
        server(p -> com.kolodkingal.enhanced.multiverse.UniverseTravel.open(p, com.kolodkingal.enhanced.multiverse.UniverseTravel.CHAOS, null), 20);
        shot("r04_multiverse_screen", 20);
        STEPS.add(new Step(10, () -> Minecraft.getInstance().setScreen(null)));
    }

    /**
     * (3.45) -Denhanced.mindtour.mode=oxe: O.X.E.'s laboratory where this world's own generation put it: from outside, the
     * lobby's hologram, every kind of laboratory, a file, the top floor with the golden serum, and its case taken from.
     */
    private static void oxe() {
        BlockPos[] at = {null};
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.fov().set(80);
            mc.options.renderDistance().set(8);
            mc.options.hideGui = true;
        }, 1);
        server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(3000);
            level.setWeatherParameters(100000, 0, false, false);
            net.minecraft.world.level.ChunkPos chunk = com.kolodkingal.enhanced.oxe.OxeSites.chosen();
            var structures = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            var holder = structures.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                    com.kolodkingal.enhanced.Enhanced.id("oxe_lab")));
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(holder),
                    p.blockPosition(), 100, false);
            var start = level.getChunk(chunk.getMiddleBlockX() >> 4, chunk.getMiddleBlockZ() >> 4).getStartForStructure(holder.value());
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("OXE spawn {} chosen {} located {} box {}", level.getSharedSpawnPos(), chunk,
                    found == null ? null : found.getFirst(), start == null ? null : start.getBoundingBox());
            if (start != null) {
                var box = start.getBoundingBox();
                at[0] = new BlockPos(box.minX() + 30, box.minY() + 45, box.minZ() + 15);
            }
        }, 20);
        oxeView(at, "x01_front", 26, 44, -58, -2, 30, 0, 260);
        oxeView(at, "x02_front_low", 3, 1, -17, 0, 11, -6, 60);
        oxeView(at, "x02_front_right", -40, 34, -48, 0, 30, 0, 60);
        oxeView(at, "x03_side", -52, 30, -30, 0, 24, 0, 60);
        oxeView(at, "x04_lobby", 0, 1, -7, 0, 2.5, -2, 60);
        oxeView(at, "x05_lobby_side", 11, 2, -2, 0, 2, -3, 30);
        for (int floor = 1; floor <= (Boolean.getBoolean("enhanced.mindtour.short") ? 0 : 4); floor++) {
            int y = 7 + 5 * (floor - 1);
            oxeView(at, "x1" + floor + "_hall", 4, y + 0.2, 0, -1, y + 1.4, -4, 40);
            oxeView(at, "x1" + floor + "_west", -7.5, y + 0.6, 0.5, -12, y + 0.8, floor == 1 ? -4 : 5, 30);
            oxeView(at, "x1" + floor + "_east", 7.5, y + 0.6, 0.5, 12, y + 0.8, floor == 3 ? -3 : 5, 30);
        }
        oxeView(at, "x20_operating_aisle", -10.5, 7.2, 5.5, -10.5, 8.2, -4, 30);
        oxeView(at, "x21_stairs", 0, 12.2, 5, -4, 13, 5, 30);
        oxeView(at, "x30_vault", 0, 53.6, 1, 0, 53.4, -2, 40);
        oxeView(at, "x31_vault_wide", 9, 54.4, 0.5, -2, 53, -3, 30);
        server(p -> {
            p.teleportTo(at[0].getX() + 0.5, at[0].getY() + 52.5, at[0].getZ() - 0.2);
            com.kolodkingal.enhanced.tower.Armoury.takeFromCase(p.serverLevel(), at[0].offset(0, 53, -2), p);
        }, 8);
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
        }, 1);
        shot("x32_taken", 20);
        client(() -> Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.BookViewScreen(
                net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.kolodkingal.enhanced.oxe.OxeDocuments.file(1)))), 10);
        shot("x33_file", 5);
        client(() -> Minecraft.getInstance().setScreen(null), 5);
        server(p -> p.getMainHandItem().finishUsingItem(p.serverLevel(), p), 30);
        shot("x34_sentry", 5);
    }

    /** Stands him at a place of the laboratory, seen from its origin, looking at another. */
    private static void oxeView(BlockPos[] at, String name, double x, double y, double z, double lx, double ly, double lz, int settle) {
        server(p -> {
            Vec3 o = Vec3.atBottomCenterOf(at[0]);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(o.x + x, o.y + y, o.z + z);
            aim(p, o.add(lx, ly, lz));
        }, settle);
        shot(name, 3);
    }

    /**
     * (3.46) -Denhanced.mindtour.mode=holograms: rows of holograms of heroes, suits, symbols and a picture of one's own, by
     * night and by day, every page of their menu, and tech cases with the Infinity Stones.
     */
    private static void holograms() {
        BlockPos[] o = {null};
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.fov().set(70);
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.guiScale().set(3);
            //#if <26.3
            mc.getWindow().setWindowed(1600, 900);
            mc.resizeDisplay();
            //#endif
        }, 20);
        server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(14500);
            level.setWeatherParameters(100000, 0, false, false);
            o[0] = new BlockPos(p.getBlockX(), 180, p.getBlockZ());
            for (BlockPos at : BlockPos.betweenClosed(o[0].offset(-16, -1, -6), o[0].offset(16, -1, 22))) {
                level.setBlock(at, net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
            }
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(o[0].getX() + 0.5, 181.0, o[0].getZ() - 4.5);
            String[][] rows = {
                    {"iron_man/mark_85", "scarlet_witch/", "thor/", "spider_man/", "captain_america/", "sentry/", "doctor_strange/"},
                    {"hulk/", "thing/", "human_torch/", "storm/", "mystique/", "nightcrawler/", "thanos/"}};
            for (int row = 0; row < 2; row++) {
                for (int i = 0; i < 7; i++) {
                    String name = rows[row][i];
                    if (name.endsWith("/")) {
                        name += com.kolodkingal.enhanced.hologram.HologramLooks.of(Power.byName(name.substring(0, name.length() - 1))).get(0).id();
                    }
                    hologram(level, o[0].offset(-9 + i * 3, 0, 3 + row * 5), name, 100 + row * 20, -1);
                }
            }
            hologram(level, o[0].offset(-6, 0, 17), "iron_man/hulkbuster", 150, -1);
            hologram(level, o[0].offset(6, 0, 17), "symbol/avengers", 350, -1);
            hologram(level, o[0].offset(0, 0, 17), "symbol/hydra", 300, 0xFF3030);
        }, 80);
        String[] times = {"night", "day"};
        for (int i = Boolean.getBoolean("enhanced.mindtour.svg") ? 1 : 0; i < 2; i++) {
            int time = i == 0 ? 14500 : 5000;
            server(p -> {
                ServerLevel level = p.serverLevel();
                level.setDayTime(time);
            }, 20);
            hologramView(o, "h0" + i + "_all_" + times[i], 0, 4.0, -7, 0, 2, 8);
            hologramView(o, "h1" + i + "_front_" + times[i], -3, 0.3, -1.5, -3, 1.2, 4);
            hologramView(o, "h2" + i + "_big_" + times[i], 0, 3, 10.5, 0, 4, 17);
        }
        server(p -> {
            p.teleportTo(o[0].getX() + 0.5, 181.0, o[0].getZ() + 0.5);
            aim(p, Vec3.atCenterOf(o[0].offset(0, 1, 3)));
        }, 20);
        BlockPos[] at = {null};
        client(() -> {
            at[0] = o[0].offset(0, 0, 3);
            Minecraft.getInstance().setScreen(new com.kolodkingal.enhanced.client.hologram.HologramScreen(at[0],
                    new com.kolodkingal.enhanced.hologram.HologramShow("iron_man/hulkbuster", 100, -1, com.kolodkingal.enhanced.hologram.PixelPicture.EMPTY)));
        }, 20);
        shot("h30_menu_heroes", 5);
        client(() -> Minecraft.getInstance().setScreen(new com.kolodkingal.enhanced.client.hologram.HologramScreen(at[0],
                new com.kolodkingal.enhanced.hologram.HologramShow("symbol/shield", 100, -1, com.kolodkingal.enhanced.hologram.PixelPicture.EMPTY))), 20);
        shot("h31_menu_symbols", 5);
        client(() -> {
            try {
                java.nio.file.Path file = com.kolodkingal.enhanced.client.hologram.HologramFiles.dir().resolve("rocket.svg");
                java.nio.file.Files.createDirectories(file.getParent());
                java.nio.file.Files.writeString(file, "<svg viewBox='0 0 100 100'><defs><linearGradient id='g' x2='0' y2='1'><stop offset='0' stop-color='#ff4d6d'/>"
                        + "<stop offset='1' stop-color='#7b2ff7'/></linearGradient></defs><path d='M50 4C72 20 74 52 66 74H34C26 52 28 20 50 4z' fill='url(#g)'/>"
                        + "<circle cx='50' cy='38' r='10' fill='#9be8ff' stroke='#fff' stroke-width='4'/><path d='M33 56 16 78l17-3zM67 56l17 22-17-3z' fill='#ffd23f'/>"
                        + "<path d='M40 78h20L50 98z' fill='#ff9f1c'/></svg>");
                Minecraft.getInstance().screen.onFilesDrop(List.of(file));
            } catch (java.io.IOException e) {
                com.kolodkingal.enhanced.Enhanced.LOGGER.error("no drawing", e);
            }
        }, 20);
        shot("h32_menu_mine", 5);
        press("screen.enhanced.hologram.own_colors");
        client(() -> Minecraft.getInstance().setScreen(null), 20);
        hologramView(o, "h33_svg_in_the_world", 0, 0.3, -0.5, 0, 1.2, 3);
        hologramView(o, "h34_svg_near", 0, 0.3, 1.3, 0, 1.2, 3);
        hologramView(o, "h35_svg_far", 0, 5, -14, 0, 1.2, 3);
        hologramView(o, "h36_back", 0, 0.3, -0.5, 0, 1.2, 3);
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level.getBlockEntity(at[0]) instanceof com.kolodkingal.enhanced.hologram.HologramMakerBlockEntity maker) {
                mc.setScreen(new com.kolodkingal.enhanced.client.hologram.HologramScreen(at[0], maker.show()));
            }
        }, 10);
        press("screen.enhanced.hologram.pixelated", net.minecraft.network.chat.Component.translatable("options.off"));
        shot("h37_menu_pixelated", 5);
        client(() -> Minecraft.getInstance().setScreen(null), 20);
        hologramView(o, "h38_pixelated_in_the_world", 0, 0.3, -0.5, 0, 1.2, 3);
        server(p -> {
            ServerLevel level = p.serverLevel();
            net.minecraft.world.item.Item[] things = {ModItems.MIND_STONE.get(), ModItems.POWER_STONE.get(), ModItems.SPACE_STONE.get(),
                    ModItems.REALITY_STONE.get(), ModItems.SOUL_STONE.get(), ModItems.TIME_STONE.get()};
            for (int i = 0; i < 6; i++) {
                BlockPos box = o[0].offset(-3 + i, 0, 1);
                level.setBlock(box, net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
                level.setBlock(box.above(), ModBlocks.TECH_CASE.get().defaultBlockState(), 2);
                if (level.getBlockEntity(box.above()) instanceof com.kolodkingal.enhanced.block.TechCaseBlockEntity shown) {
                    com.kolodkingal.enhanced.tower.Armoury.putInCase(level, box.above(), shown, p, new ItemStack(things[i]));
                }
            }
        }, 60);
        hologramView(o, "h40_stones_on_display", -0.5, 0.4, -2.2, -0.5, 1.5, 1);
    }

    private static void hologram(ServerLevel level, BlockPos at, String shown, int size, int tint) {
        level.setBlock(at, ModBlocks.HOLOGRAM_MAKER.get().defaultBlockState(), 2);
        var show = new com.kolodkingal.enhanced.hologram.HologramShow(shown, size, tint, com.kolodkingal.enhanced.hologram.PixelPicture.EMPTY).checked();
        if (show != null && level.getBlockEntity(at) instanceof com.kolodkingal.enhanced.hologram.HologramMakerBlockEntity maker) {
            maker.setShow(show);
        } else {
            com.kolodkingal.enhanced.Enhanced.LOGGER.error("no hologram of {}", shown);
        }
    }

    private static void hologramView(BlockPos[] o, String name, double x, double y, double z, double lx, double ly, double lz) {
        server(p -> {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(o[0].getX() + 0.5 + x, o[0].getY() + y, o[0].getZ() + 0.5 + z);
            aim(p, new Vec3(o[0].getX() + 0.5 + lx, o[0].getY() + ly, o[0].getZ() + 0.5 + lz));
        }, 20);
        shot(name, 3);
    }

    /** (3.38.3) -Denhanced.mindtour.mode=fixes3383: the cosmic Spider-Man's portal, then the spear levelled on Nightcrawler's tail. */
    private static void fixes3383() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            ServerLevel level = p.serverLevel();
            level.setDayTime(4000);
            surface(p, p.getX(), p.getZ());
            p.setYRot(0.0F);
            p.setXRot(0.0F);
            Powers.awaken(p, Power.SPIDER_MAN);
        }, 60);
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; }, 1);
        for (int night = 0; night < 2; night++) {
            int at = night;
            int time = night == 0 ? 4000 : 15000;
            server(p -> {
                ServerLevel level = p.serverLevel();
                level.setDayTime(time);
                Vec3 near = new Vec3(p.getX(), p.getY(), p.getZ() + 3.0);
                Vec3 far = new Vec3(p.getX() + 8.0, p.getY(), p.getZ() + 3.0);
                com.kolodkingal.enhanced.strange.SlingPortals.open(p, level, near, 0.0F, level, far, 180.0F,
                        com.kolodkingal.enhanced.ability.CosmicSpider.PORTAL_TINT);
            }, 4);
            ownCamera();
            camera(CameraType.FIRST_PERSON);
            shot("c" + at + "1_opening", 3);
            shot("c" + at + "2_open", 25);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("c" + at + "3_behind", 10);
            sideCamera(3.0, 0.4, 0.0, 53.0F, 4.0F);
            shot("c" + at + "4_side", 10);
            ownCamera();
            server(p -> com.kolodkingal.enhanced.strange.SlingPortals.closeOwnedBy(p.server, p.getUUID()), 30);
        }
        server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(4000);
            Powers.awaken(p, Power.NIGHTCRAWLER);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TRIDENT));
        }, 20);
        server(p -> {
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, true);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, false, true);
        }, 20);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("n1_tail_spear_at_rest", 10);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 22);
        shot("n2_levelled_behind", 5);
        sideCamera(3.0, 0.4, 0.0, 90.0F, 4.0F);
        shot("n3_levelled_side", 5);
        ownCamera();
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("n4_levelled_front", 5);
        camera(CameraType.FIRST_PERSON);
        shot("n5_levelled_first_person", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, false, false), 10);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("n6_let_go", 10);
    }

    /** (3.29.5) -Denhanced.mindtour.mode=tear2905: Doom's portals to another universe, his tear in space and time. */
    private static void tear2905() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            Powers.awaken(p, Power.DOCTOR_DOOM);
            { net.minecraft.server.level.ServerLevel level = p.serverLevel(); level.setDayTime(4000); }
        }, 10);
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; }, 1);
        latveria(DOOM_X, 81, DOOM_Z, 0.0F, 0.0F);
        client(() -> {}, 300);
        server(p -> {
            { net.minecraft.server.level.ServerLevel level = p.serverLevel(); level.setDayTime(4000); }
            Vec3 near = new Vec3(p.getX(), p.getY(), p.getZ() + 3.0);
            Vec3 far = new Vec3(p.getX() + 8.0, p.getY(), p.getZ() + 3.0);
            com.kolodkingal.enhanced.strange.SlingPortals.open(p, p.serverLevel(), near, 0.0F, p.serverLevel(), far, 180.0F,
                    com.kolodkingal.enhanced.doom.DoomMagic.DOOM_GREEN | com.kolodkingal.enhanced.strange.SlingPortalEntity.TEAR);
        }, 4);
        shot("t01_tear_opening", 3);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("t02_tear_behind_doom", 20);
        sideCamera(4.0, 0.4, 0.0, 53.0F, 4.0F);
        shot("t03_tear_side", 10);
        sideCamera(1.5, 0.6, 6.5, 160.0F, 6.0F);
        shot("t04_tear_front", 10);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
        shot("t05_tear_first_person", 10);
    }

    /**
     * (3.29) -Denhanced.mindtour.mode=doom: Latveria (the gate, the town, Castle Doom, the throne hall, the tapestry), then
     * Doctor Doom's cape and every one of his powers, and his witch.
     */
    /**
     * (3.34.6) -Denhanced.mindtour.mode=witchorbs: the Ethereal Orb by night and by day, with the orbs of Doctor
     * Doom's witch to compare it with.
     */
    private static void witchOrbs() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            ServerLevel level = p.serverLevel();
            level.setDayTime(13500);
            surface(p, p.getX(), p.getZ());
            p.setYRot(0.0F);
            p.setXRot(0.0F);
        }, 40);
        client(() -> {
            Minecraft.getInstance().player.setYRot(0.0F);
            Minecraft.getInstance().player.setXRot(0.0F);
        }, 5);
        // the flying orbs, seen from the side
        server(p -> Powers.awaken(p, Power.DOOM_WITCH), 20);
        sideCamera(5.0, 0.6, 6.0, 90.0F, 5.0F);
        witchKey(1, true);
        for (int i = 0; i < 5; i++) {
            shot("o1_doom_witch_orbs_" + i, 3);
        }
        witchKey(1, false);
        server(p -> {
            Powers.setPower(p, Power.NONE);
            net.minecraft.world.item.Item book = com.kolodkingal.enhanced.registry.ModItems.BOOK_OF_ETHEREAL_WITCHCRAFT.get();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(book));
            book.use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
            p.getInventory().clearContent();
        }, 60);
        server(p -> com.kolodkingal.enhanced.spellbook.WitchLevels.setLevel(p, com.kolodkingal.enhanced.spellbook.Spellbook.ETHEREAL.id, 5), 5);
        for (String when : new String[]{"night", "day"}) {
            server(p -> {
                ServerLevel level = p.serverLevel();
                int time = "day".equals(when) ? 6000 : 13500;
                level.setDayTime(time);
            }, 80);
            witchKey(3, true);
            for (int i = 0; i < 6; i++) {
                shot("o2_ethereal_orb_" + when + "_" + i, 2);
            }
            witchKey(3, false);
        }
        client(() -> {}, 60);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
    }

    private static void witchKey(int ability, boolean down) {
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, ability, down, false), 1);
    }

    private static void doomTour() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            ServerLevel level = p.serverLevel();
            level.setDayTime(4000);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 20 * 600, 0, false, false));
        }, 10);
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; }, 1);
        latveria(0.5, 81, -126.5, 0.0F, -8.0F);
        client(() -> {}, 300);
        server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(4000);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }, 5);
        shot("d01_gate_view", 120);
        // (3.29.3) where Earth-828's city ends in snow, looking south to Latveria's lands
        latveria(0.5, 100, -290.5, 0.0F, 12.0F);
        client(() -> {}, 400);
        shot("d00_city_ends_in_snow", 200);
        latveria(0.5, 120, -420.5, 0.0F, 14.0F);
        shot("d00b_city_and_latveria_far", 200);
        latveria(0.5, 82, -44.5, 0.0F, -38.0F);
        shot("d02_castle_from_north", 200);
        latveria(-30.5, 100, -70.5, -40.0F, 30.0F);
        shot("d03_market_from_above", 200);
        latveria(6.5, 82, -82.5, 20.0F, 5.0F);
        shot("d04_street_level", 120);
        latveria(0.5, 84, -10.5, 0.0F, -6.0F);
        shot("d05_throne_hall", 200);
        latveria(0.5, 88, 1.5, 0.0F, 5.0F);
        shot("d06_doom_on_throne", 60);
        latveria(-4.5, 85.5, -1.5, 90.0F, -4.0F);
        shot("d07_tapestry", 80);
        latveria(3.5, 85.5, -4.0, 270.0F, 6.0F);
        shot("d08_trophies_east", 60);
        latveria(-3.5, 85.5, -4.0, 90.0F, 6.0F);
        shot("d08b_trophies_look_west", 10);
        // ---- Doctor Doom himself ----
        server(p -> {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.setGameMode(GameType.SURVIVAL);
            Powers.awaken(p, Power.DOCTOR_DOOM);
        }, 10);
        latveria(DOOM_X, 81, DOOM_Z, 0.0F, 0.0F);
        server(p -> {
            net.minecraft.world.entity.monster.Husk husk = net.minecraft.world.entity.EntityType.HUSK.create(p.level());
            if (husk != null) {
                husk.moveTo(DOOM_X, 81, DOOM_Z + 10, 180.0F, 0.0F);
                husk.setNoAi(true);
                husk.setPersistenceRequired();
                p.level().addFreshEntity(husk);
            }
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new Vec3(DOOM_X, 82.2, DOOM_Z + 10));
        }, 60);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("e01_doom_front", 60);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("e02_doom_back_cape", 20);
        sideCamera(5.0, 0.6, 0.0, 90.0F, 5.0F);
        shot("e03_doom_side", 20);
        doomKey(1, false, true, 2);
        shot("e04_orbs_a", 6);
        shot("e05_orbs_b", 8);
        doomKey(1, false, false, 1);
        client(() -> {}, 80);
        doomKey(1, true, true, 2);
        shot("e06_barrage_a", 8);
        shot("e07_barrage_b", 10);
        doomKey(1, true, false, 1);
        client(() -> {}, 80);
        sideCamera(4.5, 1.0, 1.2, 90.0F, 4.0F);
        doomKey(2, true, true, 2);
        shot("e08_blade", 45);
        shot("e08b_blade_later", 80);
        doomKey(2, true, false, 1);
        doomKey(4, false, true, 2);
        shot("e09_shield", 20);
        doomKey(4, false, false, 4);
        doomKey(4, true, true, 2);
        shot("e10_dome", 30);
        doomKey(4, true, false, 2);
        sideCamera(0.0, 7.0, -7.0, 0.0F, 42.0F);
        doomKey(5, true, true, 2);
        shot("e11_runes", 30);
        doomKey(5, true, false, 2);
        doomKey(5, false, true, 2);
        shot("e12_witches_arrive", 20);
        shot("e13_witches", 40);
        doomKey(5, false, false, 2);
        sideCamera(5.0, 0.6, 0.0, 90.0F, 5.0F);
        doomKey(3, false, true, 2);
        shot("e14_magic_throw_hold", 30);
        doomKey(3, false, false, 2);
        doomKey(2, false, true, 2);
        doomKey(2, false, false, 2);
        server(p -> p.setDeltaMovement(0.0, 0.6, 0.0), 2);
        shot("e15_flight", 30);
        // (3.29.3) the great shield is a whole sphere, with a floor under him when he flies
        server(p -> {
            p.teleportTo(p.getX(), p.getY() + 22.0, p.getZ());
            p.setDeltaMovement(0.0, 0.0, 0.0);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }, 4);
        server(p -> {
            com.kolodkingal.enhanced.doom.DoomMagic.dome(p, 200);
        }, 4);
        sideCamera(15.0, -5.0, 0.0, 90.0F, -16.0F);
        shot("e15b_dome_flying_from_below", 30);
        ownCamera();
        server(p -> p.level().getEntitiesOfClass(com.kolodkingal.enhanced.doom.DoomWitchEntity.class, p.getBoundingBox().inflate(40))
                .forEach(net.minecraft.world.entity.Entity::discard), 2);
        camera(CameraType.FIRST_PERSON);
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; }, 1);
        doomKey(2, true, true, 2);
        shot("e16_blade_first_person", 45);
        doomKey(2, true, false, 1);
        // ---- his witch ----
        server(p -> Powers.awaken(p, Power.DOOM_WITCH, "purple"), 20);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("f01_witch_purple", 40);
        server(p -> Powers.awaken(p, Power.DOOM_WITCH, "green_bare"), 20);
        shot("f02_witch_green_bare", 40);
        server(p -> Powers.awaken(p, Power.DOOM_WITCH, "orange"), 20);
        shot("f03_witch_orange", 40);
        client(() -> Minecraft.getInstance().stop(), 40);
    }

    /** (3.28.1) The signs the signs2801 tour found round the X-Men universe's school, in the order it shows them. */
    private static final java.util.List<BlockPos> SIGNS = new java.util.ArrayList<>();

    /**
     * (3.28.1) -Denhanced.mindtour.mode=signs2801: the X-Men universe's school once its lower lab is built, and every
     * sign round it from the front (they used to show their translation's raw JSON); then one lab sign is broken the
     * way an older world has it, and shown again once {@link com.kolodkingal.enhanced.world.SignRepair} mended it.
     */
    private static void signs2801() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.CREATIVE);
            net.minecraft.server.level.ServerLevel x = p.getServer().getLevel(com.kolodkingal.enhanced.multiverse.Multiverse.XMEN_KEY);
            if (x == null) {
                return;
            }
            var holder = x.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                    .getHolderOrThrow(com.kolodkingal.enhanced.world.SchoolRepair.SCHOOL);
            var found = x.getChunkSource().getGenerator().findNearestMapStructure(x, net.minecraft.core.HolderSet.direct(holder),
                    BlockPos.ZERO, 100, false);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("SIGNS2801 school found {}", found == null ? null : found.getFirst());
            if (found != null) {
                BlockPos at = found.getFirst();
                SCHOOL_AT[0] = at;
                p.teleportTo(x, at.getX() + 0.5, 200, at.getZ() + 0.5, 0.0F, 60.0F);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
            }
        }, 200);
        for (int i = 0; i < 14; i++) {
            int n = i;
            server(p -> {
                StringBuilder b = new StringBuilder();
                for (var lab : com.kolodkingal.enhanced.school.SchoolLabs.get(p.serverLevel()).all()) {
                    b.append(lab.state()).append('/').append(lab.step()).append("; ");
                    STUDY[0] = lab.site();
                    if (lab.state() == com.kolodkingal.enhanced.school.SchoolLabs.State.DONE) {
                        // close to the lab, so its chunks stay loaded while it is shown
                        BlockPos c = lab.site().box().getCenter();
                        p.teleportTo(p.serverLevel(), c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0.0F, 0.0F);
                    }
                }
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("SIGNS2801 t{} labs {}", n, b);
            }, 100);
        }
        server(p -> {
            SIGNS.clear();
            var level = p.serverLevel();
            BlockPos c = STUDY[0] != null ? STUDY[0].box().getCenter() : p.blockPosition();
            for (int cx = (c.getX() >> 4) - 6; cx <= (c.getX() >> 4) + 6; cx++) {
                for (int cz = (c.getZ() >> 4) - 6; cz <= (c.getZ() >> 4) + 6; cz++) {
                    var chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) {
                        continue;
                    }
                    for (var e : chunk.getBlockEntities().values()) {
                        if (e instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
                            SIGNS.add(sign.getBlockPos());
                            StringBuilder t = new StringBuilder();
                            for (var line : com.kolodkingal.enhanced.compat.SignLines.read(sign, true)) {
                                t.append('[').append(line.getString()).append(']');
                            }
                            com.kolodkingal.enhanced.Enhanced.LOGGER.info("SIGNS2801 sign {} {}", sign.getBlockPos(), t);
                        }
                    }
                }
            }
            SIGNS.sort(java.util.Comparator.comparingInt(BlockPos::getY));
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("SIGNS2801 signs {}", SIGNS.size());
        }, 20);
        for (int i = 0; i < 9; i++) {
            int n = i;
            server(p -> faceSign(p, n), 10);
            shot("s" + (n + 1) + "_sign", 40);
        }
        // a sign as an older world saved it: its lines the raw JSON text
        server(p -> {
            if (SIGNS.isEmpty() || !(p.serverLevel().getBlockEntity(SIGNS.get(0))
                    instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) {
                return;
            }
            net.minecraft.network.chat.Component[] lines = com.kolodkingal.enhanced.compat.SignLines.read(sign, true);
            for (int i = 0; i < lines.length; i++) {
                String key = lines[i].getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr ? tr.getKey() : null;
                lines[i] = net.minecraft.network.chat.Component.literal(key == null ? "\"\"" : "{\"translate\":\"" + key + "\"}");
            }
            com.kolodkingal.enhanced.compat.SignLines.write(sign, true, lines);
            sign.setChanged();
            p.serverLevel().sendBlockUpdated(sign.getBlockPos(), sign.getBlockState(), sign.getBlockState(), 3);
            faceSign(p, 0);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("SIGNS2801 broke {}", sign.getBlockPos());
        }, 10);
        shot("t1_old_world_sign_broken", 100);
        shot("t2_old_world_sign_mended", 20);
        server(p -> {
            if (!SIGNS.isEmpty() && p.serverLevel().getBlockEntity(SIGNS.get(0))
                    instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
                StringBuilder t = new StringBuilder();
                for (var line : com.kolodkingal.enhanced.compat.SignLines.read(sign, true)) {
                    t.append('[').append(line.getString()).append(']');
                }
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("SIGNS2801 mended {} {}", sign.getBlockPos(), t);
            }
        }, 5);
        client(() -> Minecraft.getInstance().stop(), 20);
    }

    /** Puts the player before the n-th sign found, facing its text. */
    private static void faceSign(ServerPlayer p, int n) {
        if (n >= SIGNS.size()) {
            return;
        }
        BlockPos at = SIGNS.get(n);
        var state = p.serverLevel().getBlockState(at);
        net.minecraft.core.Direction facing = state.hasProperty(net.minecraft.world.level.block.WallSignBlock.FACING)
                ? state.getValue(net.minecraft.world.level.block.WallSignBlock.FACING) : net.minecraft.core.Direction.SOUTH;
        double x = at.getX() + 0.5 + facing.getStepX() * 1.8;
        double z = at.getZ() + 0.5 + facing.getStepZ() * 1.8;
        p.teleportTo(p.serverLevel(), x, at.getY() - 1.1, z, facing.getOpposite().toYRot(), 0.0F);
    }

    /**
     * (3.27.3) -Denhanced.mindtour.mode=water2703: ability effects next to water (they were drawn before the water, which
     * was blended over them): Jean Grey on a pillar in a pool, with her telekinesis on a pig in the water and her psionic
     * force field.
     */
    private static void water2703() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            Powers.awaken(p, Power.PHOENIX, "brand_new_day", false);
            int x = (int) Math.floor(p.getX());
            int z = (int) Math.floor(p.getZ());
            int h = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + 6;
            for (int dx = -10; dx <= 10; dx++) {
                for (int dz = -10; dz <= 10; dz++) {
                    for (int dy = -12; dy <= 6; dy++) {
                        BlockPos at = new BlockPos(x + dx, h + dy, z + dz);
                        boolean wall = Math.abs(dx) == 10 || Math.abs(dz) == 10 || dy == -12;
                        p.level().setBlock(at, dy >= 0 ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                                : wall ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()
                                : net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
                    }
                }
            }
            p.level().setBlock(new BlockPos(x, h - 1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            p.teleportTo(x + 0.5, h, z + 0.5);
            p.setYRot(0.0F);
            p.setXRot(-25.0F);
        }, 60);
        server(p -> {
            net.minecraft.world.entity.Mob pig = net.minecraft.world.entity.EntityType.PIG.create(p.level());
            if (pig != null) {
                pig.moveTo(p.getX() + 3.0, p.getY() - 1.0, p.getZ() + 3.0, 180.0F, 0.0F);
                pig.setNoAi(true);
                p.level().addFreshEntity(pig);
            }
        }, 40);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("v01_pool_front", 40);
        server(p -> p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                p.position().add(3.0, -0.5, 3.0)), 10);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 10);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, false, false), 30);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("v02_tk_back", 10);
        server(p -> com.kolodkingal.enhanced.ability.Telekinesis.release(p, true), 10);
        server(p -> {
            p.setYRot(0.0F);
            p.setXRot(-25.0F);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, false, true);
        }, 10);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("v04_shield_front", 25);
        server(p -> p.setXRot(35.0F), 5);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("v05_shield_back", 15);
        camera(CameraType.FIRST_PERSON);
    }

    /**
     * (3.27.1) -Denhanced.mindtour.mode=check2701: the X-Men universe's own school (its lab, secret shelves and the old
     * Professor), Earth-828's rocket (walked onto) and a car to fly (got into by a right-click, driven by the keys),
     * and Magneto in the Doomsday suit with his helmet on.
     */
    private static void check2701() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        // ---- the X-Men universe's school ----
        server(p -> {
            p.setGameMode(GameType.CREATIVE);
            net.minecraft.server.level.ServerLevel x = p.getServer().getLevel(com.kolodkingal.enhanced.multiverse.Multiverse.XMEN_KEY);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 xmen level {}", x);
            if (x == null) {
                return;
            }
            var holder = x.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                    .getHolderOrThrow(com.kolodkingal.enhanced.world.SchoolRepair.SCHOOL);
            var found = x.getChunkSource().getGenerator().findNearestMapStructure(x, net.minecraft.core.HolderSet.direct(holder),
                    BlockPos.ZERO, 100, false);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 school found {}", found == null ? null : found.getFirst());
            if (found != null) {
                BlockPos at = found.getFirst();
                SCHOOL_AT[0] = at;
                p.teleportTo(x, at.getX() + 0.5, 200, at.getZ() + 0.5, 0.0F, 60.0F);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
            }
        }, 200);
        for (int i = 0; i < 12; i++) {
            int n = i;
            server(p -> {
                var level = p.serverLevel();
                var labs = com.kolodkingal.enhanced.school.SchoolLabs.get(level).all();
                StringBuilder b = new StringBuilder();
                for (var lab : labs) {
                    b.append(lab.state()).append('/').append(lab.step()).append('/').append(lab.reason()).append(' ')
                            .append(com.kolodkingal.enhanced.school.XavierQuest.professor(level, lab.site()) != null ? "prof" : "noprof").append("; ");
                    STUDY[0] = lab.site();
                }
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 school t{} dim {} labs {}", n, level.dimension().location(), b);
            }, 100);
        }
        server(p -> {
            if (STUDY[0] != null) {
                var level = p.serverLevel();
                int secret = 0;
                for (BlockPos sp : com.kolodkingal.enhanced.world.SchoolLabPlan.STUDY_SHELVES) {
                    if (level.getBlockState(STUDY[0].school(sp)).is(com.kolodkingal.enhanced.registry.ModBlocks.SECRET_BOOKSHELF.get())) {
                        secret++;
                    }
                }
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 secret shelves {} of {}", secret,
                        com.kolodkingal.enhanced.world.SchoolLabPlan.STUDY_SHELVES.size());
                inStudy(p, -3.0, 0.0, -90.0F, 12.0F);
            }
        }, 20);
        shot("k01_study_professor", 60);
        server(p -> {
            if (STUDY[0] != null) {
                BlockPos shelf = STUDY[0].school(com.kolodkingal.enhanced.world.SchoolLabPlan.STUDY_SHELVES.get(0));
                p.teleportTo(p.serverLevel(), shelf.getX() + 2.5, shelf.getY(), shelf.getZ() + 0.5, 90.0F, 10.0F);
            }
        }, 10);
        shot("k02_secret_shelves", 40);
        // ---- Earth-828: the rocket ----
        server(p -> {
            net.minecraft.server.level.ServerLevel f4 = p.getServer().getLevel(com.kolodkingal.enhanced.multiverse.Multiverse.FANTASTIC_KEY);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(f4, com.kolodkingal.enhanced.fantastic.world.Baxter.PAD_X + 0.5, com.kolodkingal.enhanced.fantastic.world.Baxter.GROUND + 1,
                    com.kolodkingal.enhanced.fantastic.world.Baxter.PAD_Z + 6.5, 180.0F, 0.0F);
        }, 200);
        server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 rockets {}",
                p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.fantastic.world.RocketEntity.class,
                        p.getBoundingBox().inflate(40)).size()), 300);
        shot("k03_rocket_pad", 5);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 25);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 5);
        client(() -> {}, 200);
        for (int i = 0; i < 40; i++) {
            int n = i;
            client(() -> {
                var mc = Minecraft.getInstance();
                var r = mc.player.getVehicle();
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2703 rocket t{} y {} yo {} rider-dy {} cam {}", n, r == null ? null : r.getY(),
                        r == null ? null : r.yo, r == null ? null : mc.player.getY() - r.getY(), mc.options.getCameraType());
            }, 1);
        }
        for (int i = 0; i < 1; i++) {
            int n = i;
            server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 rocket t{} at {} vehicle {}", n, p.position(), p.getVehicle()), 1);
            client(() -> {
                var mc = Minecraft.getInstance();
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 rocket client {} vehicle {} screen {}", mc.player.position(),
                        mc.player.getVehicle(), mc.screen);
            }, 1);
        }
        shot("k04_rocket_flight", 5);
        for (int i = 0; i < 3; i++) {
            int n = i;
            client(() -> {
                var mc = Minecraft.getInstance();
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 rocket late t{} client {} vehicle {} screen {}", n, mc.player.position(),
                        mc.player.getVehicle(), mc.screen);
            }, 60);
        }
        shot("k05_rocket_space", 5);
        client(() -> Minecraft.getInstance().setScreen(null), 5);
        // ---- a car to fly: a right-click, then the keys ----
        server(p -> {
            p.stopRiding();
            p.setGameMode(GameType.CREATIVE);
            com.kolodkingal.enhanced.fantastic.world.CosmicRays.forget(p);
            net.minecraft.server.level.ServerLevel f4 = p.getServer().getLevel(com.kolodkingal.enhanced.multiverse.Multiverse.FANTASTIC_KEY);
            p.teleportTo(f4, 44.5, com.kolodkingal.enhanced.fantastic.world.Baxter.GROUND + 1, 22.5, 90.0F, 20.0F);
            com.kolodkingal.enhanced.fantastic.world.FantasticWorld.placeParkedCars(f4);
        }, 60);
        client(() -> {
            var mc = Minecraft.getInstance();
            var cars = mc.level.getEntitiesOfClass(com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.class,
                    mc.player.getBoundingBox().inflate(30), com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity::parked);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 client parked cars {}", cars.size());
            cars.stream().min(java.util.Comparator.comparingDouble(c -> c.distanceToSqr(mc.player))).ifPresent(car -> {
                double dx = car.getX() - mc.player.getX();
                double dz = car.getZ() - mc.player.getZ();
                double dy = car.getY() + 0.6 - mc.player.getEyeY();
                mc.player.setYRot((float) (Math.atan2(-dx, dz) * 180.0 / Math.PI));
                mc.player.setXRot((float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI));
            });
        }, 5);
        client(() -> {
            var mc = Minecraft.getInstance();
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 aim {}", mc.hitResult == null ? null : mc.hitResult.getType());
            net.minecraft.client.KeyMapping.click(mc.options.keyUse.getDefaultKey());
        }, 10);
        server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2701 car rider {} at {}", p.getVehicle(), p.position()), 5);
        client(() -> {
            Minecraft.getInstance().player.setXRot(-20.0F);
            Minecraft.getInstance().options.keyUp.setDown(true);
        }, 2);
        for (int i = 0; i < 30; i++) {
            int n = i;
            client(() -> {
                var mc = Minecraft.getInstance();
                var car = mc.player.getVehicle();
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2703 drive t{} car {} old {} rider-car {}", n, car == null ? null : car.position(),
                        car == null ? null : new net.minecraft.world.phys.Vec3(car.xo, car.yo, car.zo),
                        car == null ? null : mc.player.position().subtract(car.position()));
            }, 1);
        }
        server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2703 server car {}", p.getVehicle() == null ? null : p.getVehicle().position()), 1);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 2);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("k06_car_flying", 10);
        camera(CameraType.FIRST_PERSON);
        server(p -> p.stopRiding(), 10);
        // ---- Magneto, the Doomsday suit, his helmet on ----
        server(p -> {
            com.kolodkingal.enhanced.power.Powers.awaken(p, com.kolodkingal.enhanced.power.Power.MAGNETO, "doomsday");
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                    new net.minecraft.world.item.ItemStack(com.kolodkingal.enhanced.registry.ModItems.MAGNETO_HELMET.get()));
            p.teleportTo(p.getX(), com.kolodkingal.enhanced.fantastic.world.Baxter.GROUND + 1, p.getZ());
            p.setYRot(0.0F);
            p.setXRot(0.0F);
        }, 20);
        sideCamera(0.0, -0.4, 2.6, 180.0F, 0.0F);
        shot("k07_magneto_doomsday_helmet", 30);
        server(p -> com.kolodkingal.enhanced.power.Powers.awaken(p, com.kolodkingal.enhanced.power.Power.MAGNETO, "suit"), 10);
        shot("k08_magneto_suit_helmet", 30);
        ownCamera();
    }

    /**
     * (3.28.9) -Denhanced.mindtour.mode=net2809, on a server (the game started with --quickPlayMultiplayer, through a
     * proxy that holds each packet back a while): the rocket walked into and flown, then a car driven, counting how often
     * the server's late packets pulled them back on this side (the glitches Yuval saw).
     */
    private static void net2809() {
        client(() -> {
            var mc = Minecraft.getInstance();
            mc.player.connection.sendCommand("gamemode survival");
            mc.player.connection.sendCommand("execute in enhanced:universe_828 run tp @s 16.5 65 51.5 180 0");
        }, 300);
        client(() -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("NET2809 at {} dim {}", Minecraft.getInstance().player.position(),
                Minecraft.getInstance().level.dimension().location()), 200);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 30);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 5);
        client(() -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("NET2809 boarded {}", Minecraft.getInstance().player.getVehicle()), 230);
        for (int i = 0; i < 12; i++) {
            int n = i;
            client(() -> {
                var mc = Minecraft.getInstance();
                var r = mc.player.getVehicle();
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("NET2809 rocket t{} y {} pulledBack {} ignored {}", n, r == null ? null : r.getY(),
                        com.kolodkingal.enhanced.fantastic.world.RocketEntity.pulledBack,
                        com.kolodkingal.enhanced.fantastic.world.RocketEntity.packetsIgnored);
            }, 10);
        }
        shot("n01_rocket_server", 5);
        client(() -> Minecraft.getInstance().setScreen(null), 60);
        client(() -> {
            var mc = Minecraft.getInstance();
            mc.player.connection.sendCommand("gamemode creative");
            mc.player.connection.sendCommand("execute in enhanced:universe_828 run tp @s 44.5 65 22.5 90 20");
        }, 200);
        client(() -> {
            var mc = Minecraft.getInstance();
            var cars = mc.level.getEntitiesOfClass(com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.class,
                    mc.player.getBoundingBox().inflate(30), com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity::parked);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("NET2809 parked cars {}", cars.size());
            cars.stream().min(java.util.Comparator.comparingDouble(c -> c.distanceToSqr(mc.player))).ifPresent(car -> {
                double dx = car.getX() - mc.player.getX();
                double dz = car.getZ() - mc.player.getZ();
                double dy = car.getY() + 0.6 - mc.player.getEyeY();
                mc.player.setYRot((float) (Math.atan2(-dx, dz) * 180.0 / Math.PI));
                mc.player.setXRot((float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI));
            });
        }, 10);
        client(() -> net.minecraft.client.KeyMapping.click(Minecraft.getInstance().options.keyUse.getDefaultKey()), 20);
        client(() -> {
            var mc = Minecraft.getInstance();
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("NET2809 car {}", mc.player.getVehicle());
            mc.player.setYRot(0.0F);
            mc.player.setXRot(-15.0F);
            mc.options.keyUp.setDown(true);
        }, 2);
        for (int i = 0; i < 10; i++) {
            int n = i;
            client(() -> {
                var mc = Minecraft.getInstance();
                mc.player.setYRot(mc.player.getYRot() + 9.0F);
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("NET2809 drive t{} car {} pulledBack {} ignored {}", n,
                        mc.player.getVehicle() == null ? null : mc.player.getVehicle().position(),
                        com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.pulledBack,
                        com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.packetsIgnored);
            }, 10);
        }
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 2);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("n02_car_server", 10);
        client(() -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("NET2809 done rocket {} car {}",
                com.kolodkingal.enhanced.fantastic.world.RocketEntity.pulledBack,
                com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.pulledBack), 20);
    }

    private static final BlockPos[] SCHOOL_AT = new BlockPos[1];

    /** (3.26.2) Does the rocket stand on its pad in Earth-828, and does the old Professor sit in a real school's study? */
    private static void check2612() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.CREATIVE);
            net.minecraft.server.level.ServerLevel f4 = p.getServer().getLevel(com.kolodkingal.enhanced.multiverse.Multiverse.FANTASTIC_KEY);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2612 f4 level {}", f4);
            if (f4 != null) {
                p.teleportTo(f4, com.kolodkingal.enhanced.fantastic.world.Baxter.PAD_X + 0.5, com.kolodkingal.enhanced.fantastic.world.Baxter.GROUND + 3,
                        com.kolodkingal.enhanced.fantastic.world.Baxter.PAD_Z + 30.5, 180.0F, 0.0F);
            }
        }, 40);
        for (int i = 0; i < 6; i++) {
            int n = i;
            server(p -> {
                var level = p.serverLevel();
                var box = new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(200);
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2612 f4 t{} dim {} rockets {} npcs {} loadedPad {}", n, level.dimension().location(),
                        level.getEntitiesOfClass(com.kolodkingal.enhanced.fantastic.world.RocketEntity.class, box).size(),
                        level.getEntitiesOfClass(com.kolodkingal.enhanced.asgard.npc.AsgardianEntity.class, box).size(),
                        level.isLoaded(new BlockPos(com.kolodkingal.enhanced.fantastic.world.Baxter.PAD_X, com.kolodkingal.enhanced.fantastic.world.Baxter.GROUND + 1,
                                com.kolodkingal.enhanced.fantastic.world.Baxter.PAD_Z)));
            }, 100);
        }
        shot("c01_f4_pad", 5);
        // a car to fly: in, forward and up for 2 seconds, out
        server(p -> {
            com.kolodkingal.enhanced.fantastic.world.FantasticWorld.placeParkedCars(p.serverLevel());
            var cars = p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.class,
                    new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(200), com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity::parked);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2612 parked cars {}", cars.size());
            if (!cars.isEmpty()) {
                var car = cars.get(0);
                p.teleportTo(p.serverLevel(), car.getX() + 3, car.getY(), car.getZ(), 90.0F, 10.0F);
                boolean in = p.startRiding(car);
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2612 car at {} rider in {}", car.position(), in);
            }
        }, 40);
        sideCamera(6.0, 2.0, 6.0, 135.0F, 15.0F);
        shot("c02_car_parked", 10);
        client(() -> {
            Minecraft.getInstance().player.setXRot(-15.0F);
            Minecraft.getInstance().options.keyUp.setDown(true);
        }, 2);
        for (int i = 0; i < 5; i++) {
            client(() -> {
                var mc = Minecraft.getInstance();
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2612 client car {} input {}", mc.player.getVehicle() == null ? null
                        : mc.player.getVehicle().position(), java.util.Arrays.toString(com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.CLIENT_INPUT));
            }, 10);
        }
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 2);
        server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2612 after driving car at {} riding {}",
                p.getVehicle() == null ? null : p.getVehicle().position(), p.getVehicle()), 5);
        sideCamera(6.0, 2.0, 6.0, 135.0F, 15.0F);
        shot("c03_car_flying", 5);
        ownCamera();
        camera(CameraType.THIRD_PERSON_BACK);
        shot("c04_car_back", 10);
        camera(CameraType.FIRST_PERSON);
        server(p -> p.stopRiding(), 5);
        server(p -> {
            // a school's mansion as the world makes it, recorded as a found school; the Professor is left to the tick
            net.minecraft.server.level.ServerLevel level = p.getServer().overworld();
            int x = 4000;
            int z = 4000;
            level.getChunk(x >> 4, z >> 4);
            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos origin = new BlockPos(x, ground - 7, z);
            var template = level.getStructureManager().get(com.kolodkingal.enhanced.Enhanced.id("mutant_school/mansion"));
            template.ifPresent(t -> t.placeInWorld(level, origin, origin,
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), level.getRandom(), 2));
            STUDY[0] = new com.kolodkingal.enhanced.school.LabSite(origin, net.minecraft.world.level.block.Rotation.NONE, BlockPos.ZERO);
            com.kolodkingal.enhanced.school.LabBuilder.record(com.kolodkingal.enhanced.school.SchoolLabs.get(level),
                    net.minecraft.world.level.ChunkPos.asLong(x >> 4, z >> 4), STUDY[0]);
            p.teleportTo(level, x, ground + 20, z, 0.0F, 0.0F);
            inStudy(p, -3.0, 0.0, -90.0F, 12.0F);
        }, 20);
        for (int i = 0; i < 6; i++) {
            int n = i;
            server(p -> {
                var level = p.serverLevel();
                BlockPos seat = com.kolodkingal.enhanced.school.XavierQuest.seat(STUDY[0]);
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("CHECK2612 school t{} dim {} labs {} seat {} below {} at {} xavier {}", n,
                        level.dimension().location(), com.kolodkingal.enhanced.school.SchoolLabs.get(level).all().size(), seat,
                        level.getBlockState(seat.below()), level.getBlockState(seat),
                        com.kolodkingal.enhanced.school.XavierQuest.professor(level, STUDY[0]));
            }, 60);
        }
        shot("c02_school", 5);
    }

    private static void fantastic261() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); }
            Powers.awaken(p, Power.MISTER_FANTASTIC, "first_steps", false);
            surface(p, p.getX(), p.getZ());
            p.setYRot(0.0F);
            p.setXRot(0.0F);
        }, 40);
        // Reed's punch from his side: one arm, stretched
        sideCamera(5.0, 0.6, 3.0, 120.0F, 5.0F);
        camera(CameraType.FIRST_PERSON);
        shot("r01_reed_stand_side", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 3);
        shot("r02_punch_out", 1);
        shot("r03_punch_far", 2);
        // his head: out, then steered up and to the side, seen from beside him
        client(() -> com.kolodkingal.enhanced.client.render.FantasticFx.devOutsideView = true, 1);
        server(p -> {
            p.setXRot(-10.0F);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false);
        }, 10);
        sideCamera(7.0, 1.5, 8.0, 140.0F, 10.0F);
        shot("r04_head_out_side", 5);
        client(() -> Minecraft.getInstance().options.keyJump.setDown(true), 10);
        client(() -> Minecraft.getInstance().options.keyJump.setDown(false), 2);
        shot("r05_head_steered_up", 5);
        sideCamera(-4.0, 1.5, 2.0, -110.0F, 5.0F);
        shot("r06_body_without_head", 5);
        client(() -> com.kolodkingal.enhanced.client.render.FantasticFx.devOutsideView = false, 2);
        ownCamera();
        shot("r07_head_own_view", 10);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 10);
        // the ball, rolling
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false), 10);
        sideCamera(4.5, 0.8, 1.0, 100.0F, 10.0F);
        shot("r08_ball_side", 5);
        sideCamera(1.0, 1.2, 4.5, 170.0F, 10.0F);
        shot("r09_ball_front", 5);
        ownCamera();
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 12);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("r10_ball_rolling_back", 3);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("r11_ball_rolling_front", 6);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 3);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false), 10);
        // the Torch: his body of fire in flight, his blast, the nova
        server(p -> {
            Powers.awaken(p, Power.HUMAN_TORCH, "first_steps", false);
            p.teleportTo(p.getX(), p.getY() + 5.0, p.getZ());
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.setXRot(0.0F);
        }, 30);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("t01_flying_front", 10);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("t02_flying_back", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 12);
        shot("t03_blast_back", 3);
        sideCamera(6.0, 0.5, 4.0, 125.0F, 5.0F);
        shot("t04_blast_side", 5);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
        shot("t05_blast_first", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 30);
        server(p -> {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }, 30);
        sideCamera(10.0, 6.0, 10.0, 135.0F, 25.0F);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 3);
        shot("t06_nova_start", 3);
        shot("t07_nova_ring", 6);
        shot("t08_nova_wide", 8);
        ownCamera();
        // Sue: her field goes with her
        server(p -> {
            Powers.awaken(p, Power.INVISIBLE_WOMAN, "first_steps", false);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, true);
        }, 20);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("s01_field", 5);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 20);
        shot("s02_field_walking", 2);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false), 3);
        shot("s03_push", 4);
        camera(CameraType.FIRST_PERSON);
    }

    private static BlockPos o(ServerPlayer p) {
        return MindRealm.origin(MindProgress.of(p).plot());
    }

    /** Puts the player at a place relative to his mind's origin, looking a way. */
    private static void at(int x, int y, int z, float yaw, float pitch, int delay) {
        server(p -> {
            BlockPos at = o(p).offset(x, y, z);
            // (flying, so a view from the air stays where it is put)
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(p.serverLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, pitch);
        }, delay);
    }

    private static void choose(String option, int delay) {
        server(p -> MindTalk.choose(p, option), delay);
    }

    private static final java.util.List<net.minecraft.world.entity.Entity> TOUR = new java.util.ArrayList<>();

    /** (3.19.1) A row of creatures and one of the universe's people in front of the player there; a picture; his talk. */
    private static void whatIf(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key, String name,
                               com.kolodkingal.enhanced.asgard.npc.Role role) {
        server(p -> {
            TOUR.forEach(net.minecraft.world.entity.Entity::discard);
            TOUR.clear();
            net.minecraft.server.level.ServerLevel level = p.getServer().getLevel(key);
            int x = key == com.kolodkingal.enhanced.multiverse.Multiverse.HYDRA_KEY ? 99 : 8;
            int z = key == com.kolodkingal.enhanced.multiverse.Multiverse.HYDRA_KEY ? 3 : 8;
            level.getChunk(x >> 4, z >> 4);
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            level.setDayTime(6000);
            p.teleportTo(level, x + 0.5, y + 2.5, z - 7.5, 0.0F, 15.0F);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }, 60);
        server(p -> {
            net.minecraft.server.level.ServerLevel level = p.serverLevel();
            java.util.List<net.minecraft.world.entity.EntityType<?>> kinds = java.util.List.of(net.minecraft.world.entity.EntityType.COW,
                    net.minecraft.world.entity.EntityType.PIG, net.minecraft.world.entity.EntityType.SHEEP, net.minecraft.world.entity.EntityType.CHICKEN,
                    net.minecraft.world.entity.EntityType.WOLF, net.minecraft.world.entity.EntityType.CREEPER, net.minecraft.world.entity.EntityType.VILLAGER);
            double x0 = p.getX() - 6.0;
            int floor = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p.getX()), (int) Math.floor(p.getZ()) + 6);
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = 2; dz <= 10; dz++) {
                    BlockPos at = BlockPos.containing(p.getX() + dx, floor - 1, p.getZ() + dz);
                    level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    for (int up = 0; up < 6; up++) {
                        level.setBlockAndUpdate(at.above(1 + up), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                }
            }
            for (int i = 0; i < kinds.size(); i++) {
                net.minecraft.world.entity.Entity e = kinds.get(i).create(level);
                if (e instanceof net.minecraft.world.entity.Mob mob) {
                    double x = x0 + i * 2.0;
                    mob.moveTo(x, floor, p.getZ() + 6.0, 180.0F, 0.0F);
                    mob.setYHeadRot(180.0F);
                    mob.setNoAi(true);
                    level.addFreshEntity(mob);
                    TOUR.add(mob);
                }
            }
            com.kolodkingal.enhanced.asgard.npc.AsgardianEntity person = com.kolodkingal.enhanced.multiverse.WhatIfPeople.person(level, role,
                    p.getX() + 7.0, floor, p.getZ() + 3.5, null);
            person.setYRot(180.0F);
            level.addFreshEntity(person);
            TOUR.add(person);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("What If tour: {} creatures in {}", TOUR.size(), level.dimension().location());
        }, 80);
        shot(name, 10);
        server(p -> {
            for (net.minecraft.world.entity.Entity e : TOUR) {
                if (e instanceof com.kolodkingal.enhanced.asgard.npc.AsgardianEntity npc) {
                    p.teleportTo(p.serverLevel(), npc.getX(), npc.getY(), npc.getZ() - 2.5, 0.0F, 10.0F);
                    boolean opened = com.kolodkingal.enhanced.asgard.npc.AsgardTalk.begin(p, npc);
                    com.kolodkingal.enhanced.Enhanced.LOGGER.info("What If tour: talk opened {} at {}", opened,
                            com.kolodkingal.enhanced.asgard.npc.AsgardTalk.currentNode(p));
                }
            }
        }, 60);
        shot(name.replace("1_", "2_").replace("3_", "4_").replace("5_", "6_") + "_talk", 10);
        STEPS.add(new Step(10, () -> Minecraft.getInstance().setScreen(null)));
    }

    private static final BlockPos[] BUNKER = new BlockPos[1];

    /** (3.19.1) A bunker of a universe, as the land built it: the transit, the bunker from the air, its hall, a resident's talk. */
    private static void bunker(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key, int universe, String name) {
        server(p -> {
            TOUR.forEach(net.minecraft.world.entity.Entity::discard);
            TOUR.clear();
            BUNKER[0] = null;
            net.minecraft.server.level.ServerLevel level = p.getServer().getLevel(key);
            for (int cell = 0; cell < 6 && BUNKER[0] == null; cell++) {
                int cx = cell % 3 - 1;
                int cz = cell / 3;
                BlockPos site = com.kolodkingal.enhanced.multiverse.Bunkers.site(level.getSeed(), universe, cx, cz);
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        level.getChunk((site.getX() >> 4) + x, (site.getZ() >> 4) + z);
                    }
                }
                BlockPos lodestone = com.kolodkingal.enhanced.multiverse.Bunkers.find(level, site.offset(0, 0, -8));
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("Bunker tour: cell {},{} site {} lodestone {}", cx, cz, site, lodestone);
                if (lodestone != null) {
                    BUNKER[0] = lodestone;
                    if (!level.getBlockState(lodestone.below()).is(net.minecraft.world.level.block.Blocks.CHISELED_STONE_BRICKS)) {
                        TOUR.addAll(com.kolodkingal.enhanced.multiverse.Bunkers.populate(level, lodestone, universe,
                                com.kolodkingal.enhanced.multiverse.Bunkers.siteSeed(level.getSeed(), universe, cx, cz)));
                    }
                }
            }
            BlockPos at = BUNKER[0] == null ? p.blockPosition() : BUNKER[0];
            level.setDayTime(5000);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(level, at.getX() + 0.5, at.getY() + 26.0, at.getZ() + 8 + 48.0, 180.0F, 28.0F);
        }, 60);
        shot(name, 200);
        STEPS.add(new Step(2, () -> com.kolodkingal.enhanced.client.world.UniverseTransit.play(universe)));
        shot(name + "_transit", 4);
        shot(name + "_transit2", 12);
        shot(name + "_transit3", 14);
        server(p -> {
            if (BUNKER[0] != null) {
                BlockPos l = BUNKER[0];
                p.teleportTo(p.serverLevel(), l.getX() + 0.5, l.getY() + 31.0, l.getZ() + 8 + 4.0, 180.0F, 70.0F);
            }
        }, 40);
        shot(name + "_top", 40);
        server(p -> {
            if (BUNKER[0] != null) {
                BlockPos l = BUNKER[0];
                p.teleportTo(p.serverLevel(), l.getX() + 0.5, l.getY() + 1.0, l.getZ() + 4.5, 180.0F, 5.0F);
            }
        }, 40);
        shot(name + "_hall", 40);
        server(p -> {
            for (net.minecraft.world.entity.Entity e : p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.asgard.npc.AsgardianEntity.class,
                    p.getBoundingBox().inflate(24.0))) {
                if (e instanceof com.kolodkingal.enhanced.asgard.npc.AsgardianEntity npc) {
                    p.teleportTo(p.serverLevel(), npc.getX(), npc.getY(), npc.getZ() + 2.5, 180.0F, 10.0F);
                    boolean opened = com.kolodkingal.enhanced.asgard.npc.AsgardTalk.begin(p, npc);
                    com.kolodkingal.enhanced.Enhanced.LOGGER.info("Bunker tour: talk opened {} at {}", opened,
                            com.kolodkingal.enhanced.asgard.npc.AsgardTalk.currentNode(p));
                    break;
                }
            }
        }, 40);
        shot(name + "_talk", 10);
        STEPS.add(new Step(10, () -> Minecraft.getInstance().setScreen(null)));
    }

    /** (3.25.0) The study's School: where the tour put a mansion, for the old Professor X's quest. */
    private static final com.kolodkingal.enhanced.school.LabSite[] STUDY = new com.kolodkingal.enhanced.school.LabSite[1];

    /** Puts the player in the study of the tour's mansion, at (dx, dz) from the Professor's chair, looking a way. */
    private static void inStudy(ServerPlayer p, double dx, double dz, float yaw, float pitch) {
        if (STUDY[0] != null) {
            BlockPos seat = com.kolodkingal.enhanced.school.XavierQuest.seat(STUDY[0]);
            p.teleportTo(p.serverLevel(), seat.getX() + 0.5 + dx, seat.getY(), seat.getZ() + 0.5 + dz, yaw, pitch);
        }
    }

    /**
     * (3.25.0) -Denhanced.mindtour.mode=xavier: a Mutant School's mansion, the old Professor X in his wheelchair in its
     * study, his mission, the ten potions, and the player becoming Beast.
     */
    private static void xavierQuest() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            net.minecraft.server.level.ServerLevel level = p.serverLevel();
            level.setDayTime(6000);
            com.kolodkingal.enhanced.registry.ModAttachments.ASGARD.set(p, com.kolodkingal.enhanced.asgard.AsgardProgress.EMPTY);
            int x = (int) Math.floor(p.getX()) + 40;
            int z = (int) Math.floor(p.getZ());
            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos origin = new BlockPos(x, ground - 7, z);
            var template = level.getStructureManager().get(com.kolodkingal.enhanced.Enhanced.id("mutant_school/mansion"));
            if (template.isPresent()) {
                template.get().placeInWorld(level, origin, origin,
                        new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), level.getRandom(), 2);
            }
            STUDY[0] = new com.kolodkingal.enhanced.school.LabSite(origin, net.minecraft.world.level.block.Rotation.NONE, BlockPos.ZERO);
            com.kolodkingal.enhanced.school.XavierQuest.seatAt(level, STUDY[0]);
            inStudy(p, -3.0, 0.0, -90.0F, 12.0F);
        }, 80);
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; }, 2);
        shot("x01_study_front", 30);
        server(p -> inStudy(p, 0.0, -2.6, 0.0F, 25.0F), 30);
        shot("x02_chair_side", 5);
        server(p -> inStudy(p, 2.3, 1.6, 125.0F, 22.0F), 30);
        shot("x03_chair_back", 5);
        server(p -> inStudy(p, -1.8, -0.9, -60.0F, 20.0F), 30);
        shot("x04_chair_close", 5);
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; }, 2);
        server(p -> {
            inStudy(p, -2.0, 0.0, -90.0F, 15.0F);
            var npc = com.kolodkingal.enhanced.school.XavierQuest.professor(p.serverLevel(), STUDY[0]);
            if (npc != null) {
                com.kolodkingal.enhanced.asgard.npc.AsgardTalk.begin(p, npc);
            }
        }, 160);
        shot("x05_mission", 5);
        server(p -> {
            var npc = com.kolodkingal.enhanced.school.XavierQuest.professor(p.serverLevel(), STUDY[0]);
            if (npc != null) {
                com.kolodkingal.enhanced.asgard.npc.AsgardTalk.tryChoose(p, npc.getId(), "xavier_yes");
            }
        }, 220);
        shot("x06_quest", 5);
        server(p -> {
            com.kolodkingal.enhanced.asgard.npc.AsgardTalk.end(p);
            java.util.List<net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion>> ten = java.util.List.of(
                    net.minecraft.world.item.alchemy.Potions.STRONG_SWIFTNESS, net.minecraft.world.item.alchemy.Potions.STRONG_STRENGTH,
                    net.minecraft.world.item.alchemy.Potions.STRONG_HEALING, net.minecraft.world.item.alchemy.Potions.STRONG_HARMING,
                    net.minecraft.world.item.alchemy.Potions.STRONG_POISON, net.minecraft.world.item.alchemy.Potions.STRONG_REGENERATION,
                    net.minecraft.world.item.alchemy.Potions.STRONG_LEAPING, net.minecraft.world.item.alchemy.Potions.LONG_FIRE_RESISTANCE,
                    net.minecraft.world.item.alchemy.Potions.LONG_INVISIBILITY, net.minecraft.world.item.alchemy.Potions.LONG_NIGHT_VISION);
            p.getInventory().clearContent();
            for (var potion : ten) {
                p.getInventory().add(net.minecraft.world.item.alchemy.PotionContents.createItemStack(net.minecraft.world.item.Items.POTION, potion));
            }
        }, 20);
        client(() -> Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player)), 20);
        shot("x07_ten_potions", 10);
        client(() -> Minecraft.getInstance().setScreen(null), 5);
        server(p -> {
            var npc = com.kolodkingal.enhanced.school.XavierQuest.professor(p.serverLevel(), STUDY[0]);
            if (npc != null) {
                com.kolodkingal.enhanced.asgard.npc.AsgardTalk.begin(p, npc);
            }
        }, 180);
        shot("x08_waiting", 5);
        server(p -> {
            var npc = com.kolodkingal.enhanced.school.XavierQuest.professor(p.serverLevel(), STUDY[0]);
            if (npc != null) {
                com.kolodkingal.enhanced.asgard.npc.AsgardTalk.tryChoose(p, npc.getId(), "xavier_here");
            }
        }, 70);
        shot("x09_welcome_beast", 5);
        client(() -> Minecraft.getInstance().setScreen(null), 5);
        server(p -> {
            com.kolodkingal.enhanced.asgard.npc.AsgardTalk.end(p);
            inStudy(p, -5.5, -1.0, -70.0F, 10.0F);
        }, 30);
        camera(CameraType.THIRD_PERSON_FRONT);
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; }, 2);
        shot("x10_beast", 20);
        camera(CameraType.FIRST_PERSON);
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; }, 2);
    }

    /**
     * (3.31) -Denhanced.mindtour.mode=gambit: Gambit from the front, a card, a sword and a block charged, thrown and
     * exploding, his staff plain, charged and guarding, and his touch on a creature and a wall.
     */
    private static void gambit() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(4000);
            BlockPos.betweenClosed(-8, 149, -8, 8, 149, 24).forEach(b -> level.setBlockAndUpdate(b,
                    net.minecraft.world.level.block.Blocks.GRAY_CONCRETE.defaultBlockState()));
            BlockPos.betweenClosed(-5, 150, 14, 5, 154, 14).forEach(b -> level.setBlockAndUpdate(b,
                    net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()));
            p.setGameMode(GameType.SURVIVAL);
            Powers.awaken(p, Power.GAMBIT);
            p.teleportTo(0.5, 150, 0.5);
            aim(p, new Vec3(0.5, 151.5, 14.0));
        }, 100);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("g01_front", 20);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("g02_back", 20);
        gambitThrow(new net.minecraft.world.item.ItemStack(com.kolodkingal.enhanced.registry.ModItems.PLAYING_CARD.get(), 64), "g1_card", 6, 5);
        gambitThrow(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD), "g2_sword", 18, 6);
        gambitThrow(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOOKSHELF, 8), "g3_block", 36, 7);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
        server(p -> p.getInventory().clearContent(), 5);
        gambitKey(2);
        shot("g40_staff_first_person", 20);
        client(() -> Minecraft.getInstance().options.keyUse.setDown(true), 12);
        shot("g41_guard_first_person", 4);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("g42_guard_front", 10);
        client(() -> Minecraft.getInstance().options.keyUse.setDown(false), 10);
        shot("g43_staff_front", 10);
        gambitKey(4);
        shot("g44_charged_front", 20);
        camera(CameraType.FIRST_PERSON);
        shot("g45_charged_first_person", 10);
        server(p -> {
            net.minecraft.world.entity.monster.Husk husk = net.minecraft.world.entity.EntityType.HUSK.create(p.level());
            if (husk != null) {
                husk.moveTo(0.5, 150, 3.5, 180.0F, 0.0F);
                husk.setNoAi(true);
                p.level().addFreshEntity(husk);
            }
        }, 20);
        gambitKey(3);
        shot("g50_touch_creature", 6);
        shot("g51_touch_blast", 2);
        client(() -> { }, 80);
        server(p -> {
            p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(30))
                    .forEach(net.minecraft.world.entity.Entity::discard);
            p.teleportTo(-3.5, 150, 10.5);
            aim(p, new Vec3(-3.5, 151.6, 14.0));
        }, 20);
        gambitKey(3);
        client(() -> { }, 45);
        shot("g52_touch_wall", 14);
        shot("g53_wall_blast", 30);
        shot("g54_wall_after", 5);
    }

    private static void gambitKey(int key) {
        server(p -> {
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, key, true);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, key, false);
        }, 1);
    }

    /** He charges the thing (seen from his side and by himself) and throws it at the wall. */
    private static void gambitThrow(net.minecraft.world.item.ItemStack thing, String name, int charge, int flight) {
        sideCamera(4.0, 0.4, 2.5, 100.0F, 5.0F);
        server(p -> {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, thing.copy());
            aim(p, new Vec3(0.5, 151.5, 14.0));
        }, 10);
        gambitKey(1);
        client(() -> { }, charge);
        shot(name + "_charge", 4);
        shot(name + "_throw", 2);
        shot(name + "_flight", flight);
        client(() -> { }, 60);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
        server(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, thing.copy()), 10);
        gambitKey(1);
        client(() -> { }, charge);
        shot(name + "_own_eyes", 5);
        shot(name + "_own_eyes_flight", flight);
        shot(name + "_own_eyes_blast", 60);
    }

    /**
     * (3.32) -Denhanced.mindtour.mode=mystique: her three looks from the front and the back, the change itself,
     * her wings, the shapes of the water swimming (3.33), random animals, and the shape of the villager she looks at.
     */
    private static void mystique() {
        client(() -> Minecraft.getInstance().options.fov().set(60), 1);
        server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(4000);
            BlockPos.betweenClosed(-8, 149, -8, 8, 149, 24).forEach(b -> level.setBlockAndUpdate(b,
                    net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState()));
            p.setGameMode(GameType.SURVIVAL);
            Powers.awaken(p, Power.MYSTIQUE);
            p.teleportTo(0.5, 150, 0.5);
            aim(p, new Vec3(0.5, 151.5, 14.0));
        }, 100);
        for (String look : new String[]{"doomsday", "classic", "film"}) {
            server(p -> Powers.setVariant(p, com.kolodkingal.enhanced.power.Variants.get(Power.MYSTIQUE, look)), 20);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("m1_" + look + "_front", 10);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("m2_" + look + "_back", 10);
        }
        camera(CameraType.THIRD_PERSON_FRONT);
        // (3.33: her scales turning over, herself to a wolf, a wolf to a horse, and a horse to herself)
        mystiqueFlip("wolf", net.minecraft.world.entity.EntityType.WOLF);
        mystiqueFlip("horse", net.minecraft.world.entity.EntityType.HORSE);
        mystiqueFlip("self", null);
        // her wings: growing, folded behind her, open in the air
        camera(CameraType.THIRD_PERSON_BACK);
        mystiqueWings();
        for (int i = 0; i < 5; i++) {
            shot("m7_wings_grow_" + i, i == 0 ? 3 : 4);
        }
        client(() -> Minecraft.getInstance().player.setYBodyRot(Minecraft.getInstance().player.getYRot()), 3);
        shot("m7_wings_ground", 30);
        client(() -> {
            Minecraft.getInstance().player.jumpFromGround();
        }, 4);
        client(() -> {
            Minecraft.getInstance().player.getAbilities().flying = true;
            Minecraft.getInstance().player.onUpdateAbilities();
            Minecraft.getInstance().options.keyJump.setDown(true);
        }, 12);
        client(() -> Minecraft.getInstance().options.keyJump.setDown(false), 10);
        for (int i = 0; i < 4; i++) {
            shot("m7_wings_air_" + i, 5);
        }
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("m7_wings_air_front", 10);
        client(() -> Minecraft.getInstance().player.getAbilities().flying = false, 1);
        mystiqueWings();
        client(() -> { }, 40);
        // every shape of the water, swimming to the left of the picture
        server(p -> {
            ServerLevel level = p.serverLevel();
            BlockPos.betweenClosed(-21, 159, -11, 21, 166, 11).forEach(b -> level.setBlock(b,
                    net.minecraft.world.level.block.Blocks.SANDSTONE.defaultBlockState(), 2));
            BlockPos.betweenClosed(-20, 160, -10, 20, 166, 10).forEach(b -> level.setBlock(b,
                    net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2));
        }, 40);
        camera(CameraType.THIRD_PERSON_BACK);
        for (var fish : new net.minecraft.world.entity.EntityType<?>[]{net.minecraft.world.entity.EntityType.COD,
                net.minecraft.world.entity.EntityType.TROPICAL_FISH, net.minecraft.world.entity.EntityType.DOLPHIN,
                net.minecraft.world.entity.EntityType.AXOLOTL, net.minecraft.world.entity.EntityType.SQUID}) {
            String name = net.minecraft.world.entity.EntityType.getKey(fish).getPath();
            server(p -> {
                Powers.get(p).setForm(com.kolodkingal.enhanced.power.LokiForm.creature(fish).serialize());
                p.teleportTo(p.serverLevel(), -8.5, 162.5, -4.5, 0.0F, 5.0F);
            }, 45);
            shot("m8_" + name + "_still", 2);
            client(() -> Minecraft.getInstance().options.keyLeft.setDown(true), 14);
            shot("m8_" + name + "_swims_1", 3);
            shot("m8_" + name + "_swims_2", 3);
            client(() -> {
                Minecraft.getInstance().options.keyLeft.setDown(false);
                Minecraft.getInstance().options.keyUp.setDown(true);
            }, 10);
            shot("m8_" + name + "_away", 2);
            client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 2);
        }
        server(p -> {
            Powers.get(p).setForm("");
            p.teleportTo(p.serverLevel(), 0.5, 150, 0.5, 0.0F, 0.0F);
        }, 60);
        camera(CameraType.THIRD_PERSON_FRONT);
        for (int i = 0; i < 4; i++) {
            mystiqueKey(false);
            shot("m3_animal_" + i, 45);
        }
        server(p -> {
            var villager = net.minecraft.world.entity.EntityType.VILLAGER.create(p.level());
            if (villager != null) {
                villager.moveTo(1.5, 150, 5.5, 180.0F, 0.0F);
                villager.setNoAi(true);
                p.level().addFreshEntity(villager);
                aim(p, new Vec3(1.5, 151.0, 5.5));
            }
        }, 20);
        mystiqueKey(true);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("m4_copies_villager", 40);
        server(p -> aim(p, new Vec3(-20.0, 175.0, 0.5)), 10);
        mystiqueKey(true);
        shot("m5_herself_again", 6);
    }

    /**
     * (3.34.2) -Denhanced.mindtour.mode=animals: Mystique as each animal from the side: walking, jumping, striking and sneaking
     * on the spot, and those with wings in the air; last her name over herself and over a rabbit (nothing).
     */
    private static void animals() {
        client(() -> Minecraft.getInstance().options.fov().set(50), 1);
        server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(4000);
            BlockPos.betweenClosed(-12, 219, -12, 24, 219, 16).forEach(b -> level.setBlockAndUpdate(b,
                    net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState()));
            p.setGameMode(GameType.CREATIVE);
            Powers.awaken(p, Power.MYSTIQUE);
            p.teleportTo(p.serverLevel(), 0.5, 220, 0.5, 0.0F, 0.0F);
        }, 100);
        client(() -> { }, 40);
        gambitCamera(-6.0, 0.0, 1.2, 0.0, 0.9, 1.2);
        //#if <1.21.11
        client(() -> Minecraft.getInstance().getEntityRenderDispatcher().setRenderHitBoxes(true), 1);
        //#endif
        for (String name : new String[]{"rabbit", "camel", "horse", "frog", "fox", "slime", "goat", "wolf", "cat", "panda", "polar_bear",
                "armadillo", "sheep", "sniffer", "axolotl", "iron_golem", "llama"}) {
            animal(name);
            for (int i = 0; i < 5; i++) {
                animalStep(0.13, 3);
                shot("a_" + name + "_1walk_" + i, 0);
            }
            animalStand();
            client(() -> Minecraft.getInstance().player.jumpFromGround(), 6);
            for (int i = 0; i < 4; i++) {
                animalStep(0.1, 3);
                shot("a_" + name + "_2jump_" + i, 0);
            }
            animalStand();
            client(() -> { }, 25);
            client(() -> Minecraft.getInstance().player.swing(net.minecraft.world.InteractionHand.MAIN_HAND), 1);
            shot("a_" + name + "_3strike_0", 4);
            shot("a_" + name + "_3strike_1", 4);
            client(() -> Minecraft.getInstance().options.keyShift.setDown(true), 10);
            shot("a_" + name + "_4sneak_0", 22);
            shot("a_" + name + "_4sneak_1", 40);
            client(() -> Minecraft.getInstance().options.keyShift.setDown(false), 1);
        }
        for (String name : new String[]{"bat", "parrot", "bee", "phantom", "chicken", "allay"}) {
            animal(name);
            client(() -> {
                Minecraft.getInstance().player.getAbilities().flying = true;
                Minecraft.getInstance().player.setPos(0.5, 221.0, 0.5);
            }, 2);
            for (int i = 0; i < 6; i++) {
                animalStep(0.1, 2);
                shot("a_" + name + "_5fly_" + i, 0);
            }
            client(() -> Minecraft.getInstance().player.getAbilities().flying = false, 1);
        }
        client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; }, 1);
        animal("rabbit");
        shot("b_name_rabbit", 5);
        server(MindTour::logLocator, 1);
        server(p -> Powers.get(p).setForm(""), 5);
        client(() -> { }, 60);
        shot("b_name_herself", 40);
        server(MindTour::logLocator, 1);
    }

    /** Whether the other players' locator bars show her (1.21.11 and later). */
    private static void logLocator(ServerPlayer p) {
        //#if >=1.21.11
        //$$ com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mind tour: as '{}' on the locator bar: {}", Powers.get(p).form(), p.isTransmittingWaypoint());
        //#endif
    }

    private static void animal(String name) {
        server(p -> Powers.get(p).setForm(com.kolodkingal.enhanced.power.LokiForm.creature(EntityType.byString(name).orElseThrow())
                .serialize()), 1);
        animalStand();
        client(() -> { }, 30);
        client(() -> {
            var me = Minecraft.getInstance().player;
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mind tour: {} is {} wide and {} high, eyes at {}", name, me.getBbWidth(), me.getBbHeight(),
                    me.getEyeHeight());
        }, 1);
    }

    /** Back to the middle, facing the right of the picture. */
    private static void animalStand() {
        client(() -> {
            var me = Minecraft.getInstance().player;
            me.setDeltaMovement(Vec3.ZERO);
            me.moveTo(0.5, 220.0, 0.5, 0.0F, 0.0F);
            me.setYHeadRot(0.0F);
            me.setYBodyRot(0.0F);
        }, 1);
    }

    /** So many ticks onwards (its own keys don't move a player that another's eyes look at). */
    private static void animalStep(double speed, int ticks) {
        for (int i = 0; i < ticks; i++) {
            client(() -> {
                var me = Minecraft.getInstance().player;
                me.setDeltaMovement(0.0, me.getDeltaMovement().y, speed);
            }, 1);
        }
    }

    /** The change into the creature (or herself), a picture every few ticks. */
    private static void mystiqueFlip(String name, net.minecraft.world.entity.EntityType<?> type) {
        server(p -> Powers.get(p).setForm(type == null ? "" : com.kolodkingal.enhanced.power.LokiForm.creature(type).serialize()), 1);
        for (int i = 0; i < 10; i++) {
            shot("m6_" + name + "_" + i, 3);
        }
        client(() -> { }, 20);
    }

    private static void mystiqueWings() {
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true), 1);
    }

    private static void mystiqueKey(boolean sneak) {
        server(p -> {
            p.setShiftKeyDown(sneak);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false);
            p.setShiftKeyDown(false);
        }, 1);
    }

    /**
     * (3.34) -Denhanced.mindtour.mode=gambit: pictures of Gambit's powers to share, in a street of the Thieves' Guild at
     * dusk, the world slowed down for each: both looks, the cards, a sword and a block thrown, the staff, its guard and
     * its charge, and the touch on an assassin and on a wall.
     */
    private static void gambitPowers() {
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.fov().set(50);
            mc.options.gamma().set(1.0);
            mc.options.hideGui = true;
        }, 1);
        var card = new net.minecraft.world.item.ItemStack[1];
        server(p -> card[0] = new net.minecraft.world.item.ItemStack(com.kolodkingal.enhanced.registry.ModItems.PLAYING_CARD.get(), 64), 10);
        for (String look : new String[]{"classic", "comics"}) {
            gambitStage(look, 0, 0.5, 8.5, 180.0F, () -> net.minecraft.world.item.ItemStack.EMPTY);
            gambitKey(2, true, 20);
            gambitCamera(-0.8, -0.3, -2.7, 0.1, 1.15, 0.0);
            gambitBurst("g0_" + look + "_staff", 2, 6);
            gambitKey(2, true, 10);
            server(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, card[0].copy()), 5);
            gambitKey(1, true, 0);
            gambitBurst("g1_" + look + "_card_charge", 8, 1);
            gambitKey(1, false, 40);
        }
        // the cards: one after another at three assassins
        gambitStage("classic", 3, -1.5, 8.5, -90.0F, () -> card[0].copy());
        gambitCamera(-2.4, 0.3, -1.7, 5.0, 0.9, 0.5);
        gambitKey(1, true, 0);
        gambitBurst("g2_cards_behind", 34, 1);
        gambitKey(1, false, 30);
        gambitStage("comics", 3, -1.5, 8.5, -90.0F, () -> card[0].copy());
        gambitCamera(4.2, -0.2, -4.4, 2.5, 1.2, 0.0);
        gambitKey(1, true, 0);
        gambitBurst("g3_cards_side", 30, 1);
        gambitKey(1, false, 30);
        // a sword, then a block of iron
        gambitStage("comics", 2, -1.5, 8.5, -90.0F, () -> new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        gambitCamera(3.6, -0.3, -4.6, 2.6, 1.2, 0.0);
        gambitKey(1, true, 22);
        gambitBurst("g4_sword_full", 2, 2);
        gambitKey(1, false, 0);
        gambitBurst("g4_sword_thrown", 20, 1);
        gambitStage("classic", 3, -1.5, 8.5, -90.0F, () -> new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.AMETHYST_BLOCK));
        gambitCamera(-2.4, 0.5, -1.9, 5.0, 0.9, 0.5);
        gambitKey(1, true, 42);
        gambitBurst("g5_block_full", 2, 2);
        gambitKey(1, false, 0);
        gambitBurst("g5_block_thrown", 24, 1);
        // the staff: on guard, then in his energy and swung
        gambitStage("comics", 0, 0.5, 8.5, 180.0F, () -> net.minecraft.world.item.ItemStack.EMPTY);
        gambitKey(2, true, 20);
        client(() -> Minecraft.getInstance().options.keyUse.setDown(true), 8);
        gambitCamera(-1.3, -0.3, -2.5, 0.0, 1.15, 0.0);
        gambitBurst("g6_guard", 3, 4);
        client(() -> Minecraft.getInstance().options.keyUse.setDown(false), 5);
        gambitStage("classic", 2, 1.8, 8.5, -90.0F, () -> net.minecraft.world.item.ItemStack.EMPTY);
        gambitKey(2, true, 10);
        gambitKey(4, true, 20);
        gambitCamera(2.0, -0.2, -3.5, 1.1, 1.1, 0.0);
        gambitBurst("g7_charged_staff", 3, 3);
        server(p -> {
            p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.gambit.guild.GuildGuardEntity.class, p.getBoundingBox().inflate(3.5))
                    .stream().findFirst().ifPresent(p::attack);
        }, 0);
        gambitBurst("g7_charged_staff_blow", 14, 1);
        // the touch: on an assassin, and on a wall
        gambitStage("classic", 1, 2.6, 8.5, -90.0F, () -> net.minecraft.world.item.ItemStack.EMPTY);
        gambitCamera(1.9, -0.2, -3.7, 1.0, 1.2, 0.0);
        gambitKey(3, true, 0);
        gambitBurst("g8_touch", 18, 1);
        gambitStage("comics", 0, -2.5, 8.5, -90.0F, () -> net.minecraft.world.item.ItemStack.EMPTY);
        server(p -> {
            for (BlockPos b : BlockPos.betweenClosed(0, 150, 5, 1, 154, 12)) {
                p.serverLevel().setBlockAndUpdate(b, ((b.getX() * 7 + b.getY() * 3 + b.getZ() * 5) % 4 == 0
                        ? net.minecraft.world.level.block.Blocks.CRACKED_STONE_BRICKS : net.minecraft.world.level.block.Blocks.STONE_BRICKS).defaultBlockState());
            }
        }, 20);
        gambitCamera(-2.0, 0.2, -4.2, 1.5, 1.3, 0.0);
        gambitKey(3, true, 0);
        gambitBurst("g9_wall", 38, 2);
    }

    /** The street made new, him in it in this look with this in his hand, and so many assassins eight blocks before him. */
    private static void gambitStage(String look, int foes, double x, double z, float yaw,
                                    java.util.function.Supplier<net.minecraft.world.item.ItemStack> held) {
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setCameraEntity(mc.player);
        }, 1);
        server(p -> {
            ServerLevel level = p.serverLevel();
            p.getServer().tickRateManager().setTickRate(20.0F);
            level.setDayTime(11600);
            level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(-30, 140, -20, 30, 175, 50),
                    e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
            BlockPos.betweenClosed(-22, 150, -8, 22, 158, 13).forEach(b -> level.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2));
            BlockPos.betweenClosed(-22, 149, -8, 22, 149, 13).forEach(b -> level.setBlock(b, (Math.floorMod(b.getX() * 31 + b.getZ() * 17, 5) == 0
                    ? net.minecraft.world.level.block.Blocks.ANDESITE : Math.floorMod(b.getX() * 13 + b.getZ() * 7, 3) == 0
                    ? net.minecraft.world.level.block.Blocks.COBBLESTONE : net.minecraft.world.level.block.Blocks.STONE_BRICKS).defaultBlockState(), 2));
            BlockPos.betweenClosed(-22, 148, -8, 22, 148, 13).forEach(b -> level.setBlock(b, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2));
            BlockPos corner = new BlockPos(-12, 143, 12);
            level.getStructureManager().getOrCreate(com.kolodkingal.enhanced.Enhanced.id("gambit/thieves_guild")).placeInWorld(level, corner, corner,
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setIgnoreEntities(true), level.random, 2);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.getInventory().clearContent();
            if (Powers.power(p) != Power.GAMBIT) {
                Powers.awaken(p, Power.GAMBIT);
            }
            Powers.setVariant(p, com.kolodkingal.enhanced.power.Variants.get(Power.GAMBIT, look));
            p.getInventory().clearContent();
            p.teleportTo(level, x, 150, z, yaw, 0.0F);
            for (int i = 0; i < foes; i++) {
                var foe = com.kolodkingal.enhanced.registry.ModEntities.ASSASSINS_GUILD_GUARD.get().create(level);
                if (foe != null) {
                    foe.moveTo(4.5 + (i == 0 ? 0.0 : 1.2), 150, z + (i == 0 ? 0.0 : i == 1 ? 1.7 : -1.5), 90.0F, 0.0F);
                    foe.setYHeadRot(90.0F);
                    foe.setYBodyRot(90.0F);
                    foe.goalSelector.removeAllGoals(goal -> true);
                    foe.targetSelector.removeAllGoals(goal -> true);
                    level.addFreshEntity(foe);
                }
            }
        }, 60);
        server(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held.get()), 5);
        client(() -> {
            var me = Minecraft.getInstance().player;
            me.setYRot(yaw);
            me.setXRot(0.0F);
            me.setYHeadRot(yaw);
            me.setYBodyRot(yaw);
        }, 10);
    }

    /**
     * (3.36) -Denhanced.mindtour.mode=shangchi: his three looks with the Ten Rings on his arms, then each of his powers from
     * the side in slow motion and with his own eyes.
     */
    private static void shangChi() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        for (String look : new String[]{"mcu", "doomsday", "comics"}) {
            shangStage(look, 0);
            gambitCamera(2.6, -0.4, 0.9, 0.0, 1.05, 0.0);
            shot("s0_" + look + "_front", 4);
            gambitCamera(-2.4, -0.3, -1.2, 0.0, 1.05, 0.0);
            shot("s0_" + look + "_back", 4);
        }
        shangStage("mcu", 3);
        gambitCamera(3.2, 0.2, -5.0, 3.0, 1.1, 0.0);
        gambitKey(1, true, 0);
        gambitBurst("s1_shot", 24, 1);
        shangOwnEyes("mcu", 3);
        gambitKey(1, true, 0);
        gambitBurst("s1_own_shot", 14, 1);

        shangStage("doomsday", 2);
        gambitCamera(-2.6, 0.6, -3.4, 3.4, 1.1, 0.0);
        gambitKey(3, true, 0);
        gambitBurst("s2_whip", 18, 1);
        shangOwnEyes("doomsday", 2);
        gambitKey(3, true, 0);
        gambitBurst("s2_own_whip", 14, 1);

        shangStage("comics", 1);
        gambitCamera(2.0, 0.4, -4.6, 2.4, 1.1, 0.0);
        server(p -> {
            p.setShiftKeyDown(true);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true);
            p.setShiftKeyDown(false);
        }, 0);
        gambitBurst("s3_catch", 10, 2);
        gambitKey(3, true, 0);
        gambitBurst("s3_hurl", 10, 1);

        shangStage("mcu", 3);
        gambitCamera(-3.0, 0.8, -3.6, 3.0, 1.0, 0.0);
        gambitKey(4, true, 0);
        gambitBurst("s4_shield", 14, 1);
        gambitKey(4, false, 20);
        shangOwnEyes("mcu", 3);
        gambitKey(4, true, 0);
        gambitBurst("s4_own_shield", 8, 2);
        gambitKey(4, false, 20);

        shangStage("mcu", 1);
        gambitCamera(3.0, 0.6, -6.0, 3.6, 1.2, 0.0);
        gambitKey(5, true, 0);
        gambitBurst("s5_vortex_fly", 10, 1);
        gambitBurst("s5_vortex_spin", 12, 5);
        gambitBurst("s5_vortex_boom", 24, 1);
        shangOwnEyes("mcu", 1);
        gambitKey(5, true, 30);
        gambitBurst("s5_own_vortex", 5, 3);

        shangStage("comics", 1);
        server(p -> p.teleportTo(2.4, 150, 5.5), 6);
        gambitCamera(0.9, 0.1, -2.9, 0.9, 1.1, 0.0);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(4.0)).forEach(p::attack);
        }, 0);
        gambitBurst("s6_punch", 10, 1);

        // walking and leaping on the Rings, over nothing
        shangStage("mcu", 0);
        server(p -> {
            BlockPos.betweenClosed(-2, 149, -8, 22, 149, 13).forEach(b -> p.serverLevel().setBlock(b,
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2));
            BlockPos.betweenClosed(-2, 148, -8, 22, 148, 13).forEach(b -> p.serverLevel().setBlock(b,
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2));
            p.setGameMode(GameType.SURVIVAL);
        }, 5);
        gambitKey(2, true, 8);
        client(() -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player), 1);
        camera(CameraType.THIRD_PERSON_BACK);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 1);
        for (int i = 0; i < 14; i++) {
            shot(String.format(java.util.Locale.ROOT, "s7_walk_%02d", i), 3);
        }
        for (int i = 0; i < 10; i++) {
            client(() -> Minecraft.getInstance().options.keyJump.setDown(true), 2);
            client(() -> Minecraft.getInstance().options.keyJump.setDown(false), 3);
            shot(String.format(java.util.Locale.ROOT, "s7_leap_%02d", i), 4);
        }
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 10);
        shot("s7_stand", 5);
        camera(CameraType.FIRST_PERSON);
        client(() -> Minecraft.getInstance().player.setXRot(50.0F), 5);
        shot("s7_own_stand", 5);
    }

    /**
     * (3.38) -Denhanced.mindtour.mode=worlds: Wanda's Multiverse screen, the maker's screen page by page (each page is
     * reached by a click on its button), a universe of each style by day and at night, and the people summoned into one.
     */
    private static void worlds() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.getAbilities().mayfly = true;
            com.kolodkingal.enhanced.power.Powers.setPower(p, com.kolodkingal.enhanced.power.Power.SCARLET_WITCH);
        }, 20);
        chaosScreen("a1_screen");
        client(com.kolodkingal.enhanced.client.screen.UniverseMakerScreen::open, 10);
        shot("a2_rules", 4);
        press("screen.enhanced.universe_maker.style.asgard");
        press("screen.enhanced.universe_maker.gravity.on");
        shot("a3_rules_asgard", 4);
        press("screen.enhanced.universe_maker.page.sky");
        client(() -> {
            var screen = Minecraft.getInstance().screen;
            screen.mouseClicked(screen.width / 2.0 - 150.0, 75.0, 0);
        }, 5);
        shot("a4_sky", 4);
        press("screen.enhanced.universe_maker.page.creatures");
        client(() -> {
            var screen = Minecraft.getInstance().screen;
            screen.mouseClicked(screen.width / 2.0, 80.0, 0);
        }, 10);
        shot("a5_creatures", 4);
        client(() -> Minecraft.getInstance().screen.mouseScrolled(100.0, 100.0, 0.0, -1.0), 10);
        shot("a6_creatures", 4);
        client(() -> Minecraft.getInstance().setScreen(null), 2);
        int[][] looks = {{0, 0xE53935, 0x43A047, 0xD81B60}, {1, 0x8E24AA, 0x00ACC1, 0xFDD835}, {2, 0xFB8C00, 0xFFFFFF, 0x3FA9F5},
                {3, 0x00ACC1, 0xE53935, 0xA5E887}};
        String[] names = {"normal", "nether", "end", "asgard"};
        if (Boolean.getBoolean("enhanced.mindtour.edit")) {
            editWorlds();
            return;
        }
        for (int[] look : looks) {
            int style = look[0];
            server(p -> {
                var made = com.kolodkingal.enhanced.multiverse.made.MadeUniverses.add(p, com.kolodkingal.enhanced.multiverse.made.UniverseRules.DEFAULT
                        .withStyle(style).withResources(10).withGravity(style != 0).withColours(look[1], look[2], look[3]).withName("World " + names[style]));
                var arrival = com.kolodkingal.enhanced.multiverse.UniverseTravel.arrival(p, made.universe());
                p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack().withSuppressedOutput(), "time set 1500");
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.teleportTo(arrival.level(), arrival.spot().x, arrival.spot().y + (style == 3 ? 12.0 : 5.0), arrival.spot().z, style == 3 ? 180.0F : -90.0F, -8.0F);
            }, 200);
            shot("b" + style + "_" + names[style] + "_day", 4);
            server(p -> p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack().withSuppressedOutput(), "time set 13800"), 40);
            shot("b" + style + "_" + names[style] + "_night", 4);
            if (style == 3) {
                server(p -> {
                    p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack().withSuppressedOutput(), "time set 4000");
                    BlockPos centre = com.kolodkingal.enhanced.multiverse.made.MadeUniverses.centre(
                            com.kolodkingal.enhanced.multiverse.Multiverse.universeAt(p.level(), p.blockPosition()));
                    p.connection.teleport(centre.getX() + 90.0, 150.0, centre.getZ() + 90.0, 135.0F, 20.0F);
                }, 260);
                shot("b3_asgard_city", 4);
            }
            if (style == 0) {
                server(p -> {
                    p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack().withSuppressedOutput(), "time set 4000");
                    p.setXRot(35.0F);
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), 35.0F);
                }, 20);
                client(com.kolodkingal.enhanced.client.screen.SummonScreen::open, 20);
                shot("c1_summon", 4);
                client(() -> Minecraft.getInstance().screen.mouseScrolled(100.0, 100.0, 0.0, -1.0), 10);
                shot("c2_summon", 4);
                client(() -> Minecraft.getInstance().setScreen(null), 2);
                server(p -> {
                    for (int kind : new int[]{0, 1, 10, 11, 12, 13}) {
                        com.kolodkingal.enhanced.multiverse.made.Summons.choose(p, kind, false);
                    }
                    for (int i = 0; i < 8; i++) {
                        p.drop(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND), true, true);
                    }
                }, 40);
                shot("c3_summoned", 4);
                chaosScreen("c4_screen_in_own");
                client(() -> Minecraft.getInstance().setScreen(null), 2);
            }
        }
        client(() -> Minecraft.getInstance().stop(), 40);
    }

    /** (3.47) -Denhanced.mindtour.edit=true: a universe is edited while she stands in it, by clicks, and seen before and after. */
    private static void editWorlds() {
        server(p -> {
            String[] names = {"Old garden", "Wundagore", "Red rocks", "Islands", "Golden city", "Plains", "Night", "Westview"};
            int[] skies = {0x78A7FF, 0x8E24AA, 0xE53935, 0xFB8C00, 0x3FA9F5, 0xA5E887, 0x212121, 0x78A7FF};
            com.kolodkingal.enhanced.multiverse.made.MadeUniverses.Made made = null;
            for (int i = 0; i < names.length; i++) {
                made = com.kolodkingal.enhanced.multiverse.made.MadeUniverses.add(p, com.kolodkingal.enhanced.multiverse.made.UniverseRules.DEFAULT
                        .withName(names[i]).withStyle(i == names.length - 1 ? 0 : i % 4).withColours(skies[i], 0xFFF4C8, 0xDDE6F5));
            }
            var arrival = com.kolodkingal.enhanced.multiverse.UniverseTravel.arrival(p, made.universe());
            p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack().withSuppressedOutput(), "time set 1500");
            BlockPos feet = BlockPos.containing(arrival.spot());
            for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-3, 0, -5), feet.offset(12, 8, 5))) {
                arrival.level().setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            p.teleportTo(arrival.level(), arrival.spot().x, arrival.spot().y, arrival.spot().z, -90.0F, 0.0F);
        }, 200);
        shot("e1_before", 4);
        chaosScreen("e2_screen");
        press("screen.enhanced.my_universes.open");
        shot("e3_list", 4);
        client(() -> {
            var screen = Minecraft.getInstance().screen;
            double x = Math.max(8, screen.width / 2 - 270) + 20.0;
            screen.mouseClicked(x, 60.0, 0);
        }, 5);
        shot("e4_edit", 4);
        press("screen.enhanced.universe_maker.gravity.on");
        press("screen.enhanced.universe_maker.page.sky");
        client(() -> {
            var screen = Minecraft.getInstance().screen;
            double x = Math.max(8, screen.width / 2 - 270) + 8 * 18 + 5.0;
            screen.mouseClicked(x, 72.0, 0);
        }, 5);
        shot("e5_sky", 4);
        press("screen.enhanced.universe_maker.save");
        client(() -> { }, 15);
        shot("e6_after", 4);
        client(() -> com.kolodkingal.enhanced.client.screen.MyUniversesScreen.open(), 5);
        client(() -> {
            var screen = Minecraft.getInstance().screen;
            double x = Math.max(8, screen.width / 2 - 270) + 20.0;
            screen.mouseClicked(x, 60.0, 0);
        }, 5);
        press("screen.enhanced.universe_maker.style.nether");
        shot("e7_other_land", 4);
        press("screen.enhanced.universe_maker.save");
        client(() -> { }, 60);
        shot("e8_portal", 4);
        client(() -> Minecraft.getInstance().stop(), 40);
    }

    /** Presses the button with these words on the open screen. */
    private static void press(String key, Object... with) {
        client(() -> {
            String words = net.minecraft.network.chat.Component.translatable(key, with).getString();
            for (var child : java.util.List.copyOf(Minecraft.getInstance().screen.children())) {
                if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget && widget.getMessage().getString().equals(words)) {
                    double x = widget.getX() + 3.0;
                    double y = widget.getY() + 3.0;
                    widget.mouseClicked(x, y, 0);
                    return;
                }
            }
            com.kolodkingal.enhanced.Enhanced.LOGGER.error("Mind tour: no button {}", words);
        }, 4);
    }

    /** The upgrade menu (3.39): a new hero's page, an ability bought, the missions and the looks. */
    private static void upgrades() {
        upgradePage(Power.SCARLET_WITCH, 0, 0, 0, "wanda_new");
        server(p -> {
            p.setExperienceLevels(60);
            com.kolodkingal.enhanced.upgrade.Upgrades.buy(p, "flight");
        }, 3);
        for (int i = 0; i < 6; i++) {
            shot("u_wanda_buy_" + i, 4);
        }
        upgradePage(Power.SCARLET_WITCH, 4, 0, 6, "wanda_some");
        upgradePage(Power.SCARLET_WITCH, 4, 1, 0, "wanda_missions");
        // (3.42: the items are handed in)
        server(p -> p.getInventory().add(new net.minecraft.world.item.ItemStack(com.kolodkingal.enhanced.registry.ModItems.DARKHOLD.get())), 10);
        shot("u_wanda_missions_ready", 10);
        server(p -> com.kolodkingal.enhanced.upgrade.Upgrades.handIn(p, "get/enhanced:darkhold"), 10);
        shot("u_wanda_missions_handed_in", 10);
        upgradePage(Power.SCARLET_WITCH, 4, 2, 0, "wanda_looks");
        // (3.43: no great bosses; Love as in the film)
        upgradePage(Power.LOVE, 1, 1, 0, "love_missions");
        upgradePage(Power.LOVE, 1, 2, 0, "love_looks");
        client(() -> Minecraft.getInstance().setScreen(null), 4);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("u_love_front", 20);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("u_love_back", 20);
        camera(CameraType.FIRST_PERSON);
        upgradePage(Power.THING, 1, 1, 0, "thing_missions");
        upgradePage(Power.DOCTOR_DOOM, 5, 1, 0, "doctor_doom_missions");
        upgradePage(Power.MAGNETO, 1, 1, 0, "magneto_missions");
        upgradePage(Power.DOCTOR_STRANGE, 3, 1, 0, "strange_missions");
        upgradePage(Power.IRON_MAN, 3, 1, 0, "iron_man_missions");
        upgradePage(Power.THOR, 5, 0, 7, "thor");
        upgradePage(Power.SPIDER_MAN, 2, 0, 1, "spider_man");
        upgradePage(Power.DOCTOR_DOOM, 5, 0, 4, "doctor_doom");
        upgradePage(Power.THING, 1, 0, 1, "thing");
        upgradePage(Power.VISION, 9, 2, 0, "vision_looks");
        client(() -> { // (3.41: what stays of the upgrades is a setting)
            var file = com.kolodkingal.enhanced.config.core.Configs.of(com.kolodkingal.enhanced.config.core.ConfigFile.Type.SERVER).get(0);
            Minecraft.getInstance().setScreen(new com.kolodkingal.enhanced.config.screen.ConfigSectionScreen(null, file, java.util.List.of("upgrades"),
                    net.minecraft.network.chat.Component.translatable("enhanced.configuration.upgrades")));
        }, 4);
        shot("u_settings", 10);
        upgradePage(Power.SHANG_CHI, 0, 0, 1, "shang_chi_new");
        client(() -> Minecraft.getInstance().setScreen(null), 4);
        shot("u_shang_chi_hud_new", 10);
        upgradePage(Power.SHANG_CHI, 3, 0, 2, "shang_chi_rings");
        client(() -> Minecraft.getInstance().setScreen(null), 4);
        shot("u_shang_chi_hud_rings", 10);
        server(p -> {
            com.kolodkingal.enhanced.spellbook.Spellbooks.become(p, com.kolodkingal.enhanced.spellbook.Spellbook.ETHEREAL);
            p.setExperienceLevels(30);
            com.kolodkingal.enhanced.upgrade.Upgrades.buy(p, "ethereal_2");
        }, 20);
        client(() -> com.kolodkingal.enhanced.client.screen.UpgradeScreen.open(), 1);
        shot("u_witch", 40);
        client(() -> {
            if (Minecraft.getInstance().screen instanceof com.kolodkingal.enhanced.client.screen.UpgradeScreen menu) {
                menu.show(1, 0);
            }
        }, 1);
        shot("u_witch_missions", 40);
        client(() -> Minecraft.getInstance().setScreen(null), 4);
        shot("u_hud", 10);
    }

    /** This hero with so many abilities bought, and the menu open at a page. */
    private static void upgradePage(Power hero, int bought, int page, int panel, String name) {
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            if (Powers.power(p) != hero) {
                Powers.awaken(p, hero);
            }
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 40));
            p.setExperienceLevels(200);
            for (com.kolodkingal.enhanced.upgrade.UpgradeNode node : com.kolodkingal.enhanced.upgrade.UpgradeTree.of(hero)) {
                if (com.kolodkingal.enhanced.upgrade.Upgrades.active(p).nodes().size() <= bought) {
                    com.kolodkingal.enhanced.upgrade.Upgrades.buy(p, node.id());
                }
            }
            p.setExperienceLevels(12);
        }, 6);
        client(() -> {
            com.kolodkingal.enhanced.client.screen.UpgradeScreen.open();
            if (Minecraft.getInstance().screen instanceof com.kolodkingal.enhanced.client.screen.UpgradeScreen menu) {
                menu.show(page, panel);
            }
        }, 1);
        shot("u_" + name + "_opening", 6);
        shot("u_" + name, 40);
    }

    /** (3.37) -Denhanced.mindtour.mode=sentry: the Sentry's looks and the Void's, his powers, and the meter as it fills. */
    private static void sentry() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        for (String look : new String[]{"mcu", "comics"}) {
            sentryStage(look, 0);
            gambitCamera(2.6, -0.4, 0.9, 0.0, 1.05, 0.0);
            shot("b0_" + look + "_front", 4);
            gambitCamera(-2.4, -0.3, -1.2, 0.0, 1.05, 0.0);
            shot("b0_" + look + "_back", 4);
        }
        sentryStage("mcu", 1);
        gambitCamera(3.0, 0.2, -4.4, 3.0, 1.1, 0.0);
        gambitKey(1, true, 0);
        gambitBurst("b1_gaze", 8, 2);
        gambitCamera(1.6, 0.1, 0.4, 0.0, 1.5, 0.0);
        shot("b1_gaze_eyes", 4);
        gambitKey(1, false, 50);
        sentryOwnEyes();
        gambitKey(1, true, 0);
        gambitBurst("b1_own_gaze", 5, 3);
        gambitKey(1, false, 5);

        sentryStage("mcu", 1);
        gambitCamera(3.0, 0.4, -5.0, 3.0, 1.6, 0.0);
        gambitKey(3, true, 0);
        gambitKey(3, false, 0);
        server(p -> p.setXRot(-20.0F), 20);
        shot("b2_telekinesis", 4);
        gambitKey(3, true, 0);
        gambitKey(3, false, 20);

        sentryStage("mcu", 1);
        gambitCamera(8.0, 5.0, -15.0, 8.0, 7.0, 0.0);
        gambitKey(4, true, 0);
        gambitKey(4, false, 0);
        gambitBurst("b3_punch", 44, 1);
        sentryOwnEyes();
        server(MindTour::sentryRested, 1);
        gambitKey(4, true, 0);
        gambitKey(4, false, 0);
        gambitBurst("b3_own_punch", 24, 2);

        sentryStage("mcu", 1);
        gambitCamera(3.0, 0.6, -6.0, 3.0, 1.4, 0.0);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, true), 1);
        gambitBurst("c1_beam", 10, 1);
        sentryStage("mcu", 1);
        gambitCamera(1.5, 1.2, -7.0, 0.5, 2.0, 0.0);
        server(p -> p.getServer().getLevel(p.level().dimension()).getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class,
                p.getBoundingBox().inflate(20)).forEach(h -> h.teleportTo(p.getX() + 3.5, p.getY(), p.getZ())), 4);
        gambitKey(5, true, 0);
        gambitKey(5, false, 0);
        gambitBurst("c2_spin", 30, 2);

        for (String look : new String[]{"mcu", "comics"}) {
            sentryStage(look, 0);
            gambitCamera(3.4, 0.0, 1.6, 0.0, 1.1, 0.0);
            server(p -> com.kolodkingal.enhanced.sentry.SentryVoid.take(p, Powers.get(p)), 0);
            gambitBurst("b5_" + look + "_comes", 14, 3);
            sentryStage(look, 0);
            gambitCamera(-2.4, -0.3, -1.2, 0.0, 1.05, 0.0);
            server(p -> com.kolodkingal.enhanced.sentry.SentryVoid.take(p, Powers.get(p)), 24);
            shot("b8_" + look + "_void_back", 2);
        }
        sentryStage("mcu", 3);
        gambitCamera(4.0, 3.6, -11.0, 4.0, 1.6, 0.0);
        server(p -> com.kolodkingal.enhanced.sentry.SentryVoid.take(p, Powers.get(p)), 24);
        gambitBurst("b6_rampage", 40, 4);
        server(p -> com.kolodkingal.enhanced.sentry.SentryVoid.release(p, Powers.get(p)), 20);
        shot("b7_light_again", 4);
        sentryStage("comics", 3);
        sentryOwnEyes();
        server(p -> com.kolodkingal.enhanced.sentry.SentryVoid.take(p, Powers.get(p)), 24);
        gambitBurst("b6_own_rampage", 16, 5);
        sentryStage("mcu", 0);
        sentryOwnEyes();
        server(p -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.kolodkingal.enhanced.registry.ModEffects.SUN_BLIND, 60)), 30);
        shot("c3_blinded", 4);
        // Matter Manipulation: its HUD, its wheel, and him as he builds
        server(p -> p.removeAllEffects(), 10);
        client(() -> com.kolodkingal.enhanced.client.build.BuildClient.setMode(true), 20);
        shot("d1_matter_hud", 6);
        client(com.kolodkingal.enhanced.client.build.SpellWheelScreen::open, 12);
        shot("d1_matter_wheel", 6);
        client(() -> Minecraft.getInstance().setScreen(null), 4);
        gambitCamera(3.0, 0.3, 2.0, 0.0, 1.1, 0.0);
        gambitBurst("d2_matter", 3, 4);
        client(() -> com.kolodkingal.enhanced.client.build.BuildClient.setMode(false), 4);
    }

    /** (3.44) -Denhanced.mindtour.mode=sentry_free: his full potential, and what he swings in his hand. */
    private static void sentryFree() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        for (String look : Boolean.getBoolean("enhanced.mindtour.short") ? new String[]{"mcu"} : new String[]{"mcu", "comics"}) {
            freeStage(look, 0, false);
            gambitCamera(4.6, 0.3, 2.4, 0.0, 1.05, 0.0);
            server(p -> com.kolodkingal.enhanced.sentry.SentryPotential.free(p, p), 2);
            gambitBurst("a1_" + look + "_freed", 8, 5);
            shot("a2_" + look + "_glow", 10);
            gambitCamera(26.0, 9.0, -4.0, 0.0, 1.0, 0.0);
            shot("a3_" + look + "_far", 6);
        }
        freeStage("mcu", 1, true);
        gambitCamera(5.0, 2.4, -11.0, 5.0, 1.2, 0.0);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, true), 1);
        gambitBurst("b1_giant_beam", 10, 2);
        if (!Boolean.getBoolean("enhanced.mindtour.short")) {
            freeStage("mcu", 1, true);
            gambitCamera(-4.0, 6.0, -13.0, 5.0, 0.5, 0.0);
            gambitKey(1, true, 0);
            gambitBurst("b2_lava", 10, 12);
            gambitKey(1, false, 5);
            freeStage("mcu", 0, true);
            gambitCamera(-9.0, 6.0, -13.0, 3.0, 3.0, 0.0);
            server(p -> p.setXRot(24.0F), 4);
            gambitKey(3, true, 0);
            gambitKey(3, false, 0);
            gambitBurst("b3_hill", 8, 4);
            server(p -> p.setXRot(6.0F), 2);
            gambitKey(3, true, 0);
            gambitKey(3, false, 0);
            gambitBurst("b4_hill_thrown", 10, 1);
        }
        for (int i = 0; i < 2; i++) {
            sentryStage("mcu", 1);
            server(p -> p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class,
                    p.getBoundingBox().inflate(20)).forEach(h -> h.teleportTo(p.getX() + 3.0, p.getY(), p.getZ())), 4);
            if (i == 0) {
                gambitCamera(4.2, 0.6, 3.4, 0.0, 1.9, 0.0);
            } else {
                sentryOwnEyes();
            }
            server(p -> Powers.get(p).setFreedBy(""), 6);
            gambitKey(5, true, 0);
            gambitKey(5, false, 0);
            if (i == 1) {
                server(p -> p.setXRot(0.0F), 1);
            }
            gambitBurst(i == 0 ? "c1_spin" : "c2_own_spin", 46, 1);
        }
    }

    /** The Sentry's stage as a field with grass, and he in his full potential on it if {@code free}. */
    private static void freeStage(String look, int foes, boolean free) {
        sentryStage(look, foes);
        server(p -> {
            ServerLevel level = p.serverLevel();
            com.kolodkingal.enhanced.sentry.SentryVoid.release(p, Powers.get(p));
            BlockPos.betweenClosed(-22, 145, -14, 34, 149, 24).forEach(b -> level.setBlock(b, (b.getY() == 149
                    ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : b.getY() > 146 ? net.minecraft.world.level.block.Blocks.DIRT
                    : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState(), 2));
            BlockPos.betweenClosed(-22, 150, -14, 34, 152, 24).forEach(b -> level.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2));
            Powers.get(p).setFreedBy(free ? p.getStringUUID() : "");
        }, 30);
    }

    /** Shang-Chi's stage with the Sentry on it: his look, so many husks. */
    private static void sentryStage(String look, int foes) {
        server(p -> {
            if (Powers.power(p) != Power.SENTRY) {
                Powers.awaken(p, Power.SENTRY);
            }
            com.kolodkingal.enhanced.upgrade.Upgrades.unlockAll(p);
            com.kolodkingal.enhanced.sentry.SentryVoid.release(p, Powers.get(p));
        }, 1);
        stage(Power.SENTRY, look, foes);
        server(MindTour::sentryRested, 8);
    }

    private static void sentryRested(ServerPlayer p) {
        long now = p.level().getGameTime();
        Powers.get(p).startCooldown(com.kolodkingal.enhanced.custom.HeroAbility.SENTRY_GAZE, now, 0);
        Powers.get(p).startCooldown(com.kolodkingal.enhanced.custom.HeroAbility.SENTRY_PUNCH, now, 0);
        Powers.get(p).startCooldown(com.kolodkingal.enhanced.custom.HeroAbility.SENTRY_SPIN, now, 0);
    }

    /** Seen with his own eyes, facing what stands before him. */
    private static void sentryOwnEyes() {
        ownCamera();
        camera(CameraType.FIRST_PERSON);
        server(p -> p.teleportTo(p.serverLevel(), -1.5, 150, 5.5, -90.0F, 0.0F), 6);
    }

    private static void shangStage(String look, int foes) {
        stage(Power.SHANG_CHI, look, foes);
    }

    /** A stone field, this hero in it in this look facing east, so many husks six blocks before him. */
    private static void stage(Power hero, String look, int foes) {
        client(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setCameraEntity(mc.player);
        }, 1);
        server(p -> {
            ServerLevel level = p.serverLevel();
            p.getServer().tickRateManager().setTickRate(20.0F);
            level.setDayTime(3500);
            level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(-60, 100, -60, 60, 200, 60),
                    e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
            BlockPos.betweenClosed(-22, 149, -8, 22, 149, 13).forEach(b -> level.setBlock(b,
                    net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(), 2));
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            if (Powers.power(p) != hero) {
                Powers.awaken(p, hero);
            }
            Powers.setVariant(p, com.kolodkingal.enhanced.power.Variants.get(hero, look));
            p.getInventory().clearContent();
            p.teleportTo(level, -1.5, 150, 5.5, -90.0F, 0.0F);
            for (int i = 0; i < foes; i++) {
                net.minecraft.world.entity.monster.Husk husk = net.minecraft.world.entity.EntityType.HUSK.create(level);
                if (husk != null) {
                    husk.moveTo(4.5 + 0.5 * i, 150, 5.5 + (i == 0 ? 0.0 : i == 1 ? 1.6 : -1.6), 90.0F, 0.0F);
                    husk.setYHeadRot(90.0F);
                    husk.setYBodyRot(90.0F);
                    husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400.0);
                    husk.setHealth(400.0F);
                    husk.goalSelector.removeAllGoals(goal -> true);
                    husk.targetSelector.removeAllGoals(goal -> true);
                    husk.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
                    level.addFreshEntity(husk);
                }
            }
        }, 40);
        server(p -> com.kolodkingal.enhanced.custom.HeroAbility.of(hero)
                .forEach(a -> Powers.get(p).startCooldown(a, 0L, 0)), 2);
        client(() -> {
            var me = Minecraft.getInstance().player;
            me.setYRot(-90.0F);
            me.setXRot(0.0F);
            me.setYHeadRot(-90.0F);
            me.setYBodyRot(-90.0F);
        }, 8);
    }

    private static void shangOwnEyes(String look, int foes) {
        shangStage(look, foes);
        client(() -> { }, 40);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
    }

    private static void gambitKey(int ability, boolean down, int wait) {
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, ability, down), wait);
    }

    /** A camera so far from him, looking at a point so far from him (heights over the ground he stands on). */
    private static void gambitCamera(double x, double y, double z, double toX, double toY, double toZ) {
        double dx = toX - x;
        double dy = toY - (y + 1.78);
        double dz = toZ - z;
        sideCamera(x, y, z, (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F,
                (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG));
    }

    /** So many pictures, one every {@code every} ticks, the world slowed down so that none is missed. */
    private static void gambitBurst(String name, int count, int every) {
        server(p -> p.getServer().tickRateManager().setTickRate(5.0F), 0);
        for (int i = 0; i < count; i++) {
            shot(String.format(java.util.Locale.ROOT, "%s_%02d", name, i), every);
        }
        server(p -> p.getServer().tickRateManager().setTickRate(20.0F), 2);
    }

    /**
     * (3.34) -Denhanced.mindtour.mode=gambitquest: the items of Gambit's quest and the prophecy's pages, then the temple
     * and both guilds where the X-Men's universe built them: from outside, at the altar or the vault, a guard close by,
     * a vault cracked open; and the Amulet of Union held until he is Gambit.
     */
    private static void gambitQuest() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        server(p -> {
            p.setGameMode(GameType.CREATIVE);
            var items = List.of(com.kolodkingal.enhanced.registry.ModItems.WHITE_DEVIL_PROPHECY.get(),
                    com.kolodkingal.enhanced.registry.ModItems.THIEVES_GUILD_COMPASS.get(),
                    com.kolodkingal.enhanced.registry.ModItems.ASSASSINS_GUILD_COMPASS.get(),
                    com.kolodkingal.enhanced.registry.ModItems.THIEVES_GUILD_EMBLEM.get(),
                    com.kolodkingal.enhanced.registry.ModItems.ASSASSINS_GUILD_EMBLEM.get(),
                    com.kolodkingal.enhanced.registry.ModItems.UNION_AMULET.get(),
                    com.kolodkingal.enhanced.registry.ModItems.THIEVES_GUILD_VAULT.get(),
                    com.kolodkingal.enhanced.registry.ModItems.ASSASSINS_GUILD_VAULT.get());
            for (int i = 0; i < items.size(); i++) {
                p.getInventory().setItem(i, new net.minecraft.world.item.ItemStack(items.get(i)));
            }
        }, 20);
        client(() -> {
            Minecraft.getInstance().player.getInventory().selected = 0;
        }, 10);
        client(() -> com.kolodkingal.enhanced.gambit.guild.WhiteDevilProphecyItem.reader.run(), 10);
        shot("q0_prophecy", 5);
        client(() -> Minecraft.getInstance().setScreen(null), 5);
        gambitSite("thieves_temple", net.minecraft.world.level.block.Blocks.CHEST);
        gambitSite("thieves_guild", com.kolodkingal.enhanced.registry.ModBlocks.THIEVES_GUILD_VAULT.get());
        gambitSite("assassins_guild", com.kolodkingal.enhanced.registry.ModBlocks.ASSASSINS_GUILD_VAULT.get());
        client(() -> {
            Minecraft.getInstance().player.getInventory().selected = 1;
        }, 60);
        client(() -> Minecraft.getInstance().gameMode.useItem(Minecraft.getInstance().player, net.minecraft.world.InteractionHand.MAIN_HAND), 10);
        shot("q5_compass", 5);
        client(() -> {
            Minecraft.getInstance().player.getInventory().selected = 5;
        }, 10);
        camera(CameraType.THIRD_PERSON_FRONT);
        client(() -> Minecraft.getInstance().options.keyUse.setDown(true), 45);
        shot("q6_amulet_held", 40);
        client(() -> Minecraft.getInstance().options.keyUse.setDown(false), 20);
        shot("q7_gambit", 10);
    }

    /** Where the X-Men's universe built it: from two corners outside, before its altar or vault, and one of its guards. */
    private static void gambitSite(String name, net.minecraft.world.level.block.Block heart) {
        net.minecraft.world.level.levelgen.structure.BoundingBox[] box = {null};
        server(p -> {
            ServerLevel x = p.getServer().getLevel(com.kolodkingal.enhanced.multiverse.Multiverse.XMEN_KEY);
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                    com.kolodkingal.enhanced.Enhanced.id(name));
            var holder = x.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getHolderOrThrow(key);
            var found = x.getChunkSource().getGenerator().findNearestMapStructure(x, net.minecraft.core.HolderSet.direct(holder),
                    BlockPos.ZERO, 100, false);
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("GAMBITQUEST {} found {}", name, found == null ? null : found.getFirst());
            if (found == null) {
                return;
            }
            ServerLevel level = x;
            level.setDayTime(3000);
            var start = x.getChunk(found.getFirst()).getStartForStructure(holder.value());
            box[0] = start.getBoundingBox();
            BlockPos c = box[0].getCenter();
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(x, c.getX() - 26, box[0].maxY() + 6, c.getZ() - 26, -45.0F, 28.0F);
        }, 260);
        server(p -> aim(p, Vec3.atCenterOf(box[0].getCenter())), 20);
        shot("q1_" + name + "_a", 5);
        server(p -> {
            BlockPos c = box[0].getCenter();
            p.teleportTo(p.serverLevel(), c.getX() + 26, box[0].maxY() + 1, c.getZ() + 20, 135.0F, 20.0F);
            aim(p, Vec3.atCenterOf(c));
        }, 60);
        shot("q2_" + name + "_b", 5);
        server(p -> {
            for (BlockPos at : BlockPos.betweenClosed(box[0].minX(), box[0].minY(), box[0].minZ(), box[0].maxX(), box[0].maxY(), box[0].maxZ())) {
                var state = p.serverLevel().getBlockState(at);
                if (state.is(heart) && state.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)
                        && (heart != net.minecraft.world.level.block.Blocks.CHEST || p.serverLevel().getBlockEntity(at) != null)) {
                    var facing = state.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
                    Vec3 stand = Vec3.atBottomCenterOf(at.relative(facing, 4)).subtract(0.0, heart == net.minecraft.world.level.block.Blocks.CHEST ? 0.0 : 1.0, 0.0);
                    p.teleportTo(p.serverLevel(), stand.x, stand.y, stand.z, facing.getOpposite().toYRot(), 5.0F);
                    BlockPos vault = at.immutable();
                    aim(p, Vec3.atCenterOf(vault));
                    if (state.getBlock() instanceof com.kolodkingal.enhanced.gambit.guild.GuildVaultBlock) {
                        state.useWithoutItem(p.serverLevel(), p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(vault), facing, vault, false));
                    }
                    return;
                }
            }
        }, 60);
        shot("q3_" + name + "_heart", 110);
        client(() -> { }, 10);
        shot("q3_" + name + "_heart_open", 5);
        server(p -> {
            var guards = p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.gambit.guild.GuildGuardEntity.class, p.getBoundingBox().inflate(40.0));
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("GAMBITQUEST {} guards {}", name, guards.size());
            if (!guards.isEmpty()) {
                var guard = guards.get(0);
                guard.setNoAi(true);
                guard.setYRot(p.getYRot() + 180.0F);
                guard.setYBodyRot(p.getYRot() + 180.0F);
                guard.setYHeadRot(p.getYRot() + 180.0F);
                Vec3 look = Vec3.directionFromRotation(0.0F, p.getYRot());
                guard.moveTo(p.getX() + look.x * 2.2, p.getY(), p.getZ() + look.z * 2.2, p.getYRot() + 180.0F, 0.0F);
            }
        }, 20);
        shot("q4_" + name + "_guard", 5);
    }

    /** (3.35.1) The two styles of thermal vision before the same wall, their setting, and Jean Grey's force field with its HUD. */
    private static void fix3351() {
        server(p -> {
            Powers.setPower(p, Power.ICEMAN);
            surface(p, p.getX() + 30, p.getZ());
            p.setYRot(0.0F);
            p.setXRot(5.0F);
            net.minecraft.core.BlockPos base = p.blockPosition();
            for (int x = -10; x <= 10; x++) {
                for (int z = -3; z <= 16; z++) {
                    p.level().setBlockAndUpdate(base.offset(x, -1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y <= 8; y++) {
                        boolean wall = z == 6 && x <= 1 && y <= 4;
                        p.level().setBlockAndUpdate(base.offset(x, y, z), (wall ? net.minecraft.world.level.block.Blocks.STONE_BRICKS
                                : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState());
                    }
                }
            }
            net.minecraft.world.entity.EntityType<?>[] types = {net.minecraft.world.entity.EntityType.COW, net.minecraft.world.entity.EntityType.VILLAGER,
                    net.minecraft.world.entity.EntityType.ZOMBIE, net.minecraft.world.entity.EntityType.CREEPER, net.minecraft.world.entity.EntityType.PIG,
                    net.minecraft.world.entity.EntityType.SNOW_GOLEM};
            for (int i = 0; i < types.length; i++) {
                net.minecraft.world.entity.Entity e = types[i].create(p.level());
                e.moveTo(p.getX() - 5 + i * 2, p.getY(), p.getZ() + 9, 180, 0);
                if (e instanceof net.minecraft.world.entity.Mob m) {
                    m.setNoAi(true);
                }
                p.level().addFreshEntity(e);
            }
        }, 40);
        shot("w01_normal", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true), 80);
        shot("w02_thermal_camera", 5);
        client(() -> com.kolodkingal.enhanced.client.EnhancedClientConfig.THERMAL_STYLE.set(
                com.kolodkingal.enhanced.client.ThermalVision.Style.THROUGH_WALLS), 30);
        shot("w03_thermal_through_walls", 5);
        client(() -> {
            var file = com.kolodkingal.enhanced.config.core.Configs.of(com.kolodkingal.enhanced.config.core.ConfigFile.Type.CLIENT).get(0);
            Minecraft.getInstance().setScreen(new com.kolodkingal.enhanced.config.screen.ConfigSectionScreen(null, file,
                    java.util.List.of("thermal_vision"), net.minecraft.network.chat.Component.translatable("enhanced.configuration.thermal_vision")));
        }, 30);
        shot("w04_setting", 5);
        client(() -> {
            Minecraft.getInstance().setScreen(null);
            com.kolodkingal.enhanced.client.EnhancedClientConfig.THERMAL_STYLE.set(com.kolodkingal.enhanced.client.ThermalVision.Style.CAMERA);
        }, 20);
        server(p -> {
            Powers.setPower(p, Power.PHOENIX);
            p.setGameMode(GameType.SURVIVAL);
        }, 40);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true), 10);
        server(p -> p.hurt(p.damageSources().generic(), 50.0F), 10);
        shot("w05_field_120", 5);
        server(p -> {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().generic(), 121.0F);
        }, 20);
        shot("w06_field_broken", 5);
    }

    /**
     * (3.47) -Denhanced.mindtour.mode=shaders: the mod's kinds of drawing, to look at with a shader pack on and off (run with
     * Iris): shields, orbs and beams, lightning, a portal, a body of fire, Build Magic's ghost, thermal vision and the skies.
     */
    private static void shaders() {
        client(() -> Minecraft.getInstance().options.fov().set(70), 1);
        shaderShots(Power.SCARLET_WITCH, 4, false, "s01_wanda_shield", 20);
        shaderShots(Power.PHOENIX, 2, true, "s02_jean_shield", 20);
        shaderShots(Power.DOCTOR_DOOM, 1, false, "s03_doom_orbs", 12);
        shaderShots(Power.DOCTOR_DOOM, 4, true, "s04_doom_dome", 25);
        stage(Power.CYCLOPS, "", 1);
        sideCamera(1.0, 1.0, 7.0, 180.0F, 6.0F);
        server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(
                com.kolodkingal.enhanced.registry.ModItems.RUBY_QUARTZ_GLASSES.get())), 10);
        doomKey(1, false, true, 12);
        shot("s05_cyclops_beam", 2);
        doomKey(1, false, false, 10);
        server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                net.minecraft.world.item.ItemStack.EMPTY), 5);
        shaderShots(Power.STORM, 1, false, "s06_storm_lightning", 12);
        shaderShots(Power.DOCTOR_STRANGE, 4, false, "s07_strange", 20);
        shaderShots(Power.JIM_HAMMOND, 1, false, "s08_torch", 30);
        // the same dome by night
        stage(Power.DOCTOR_DOOM, "", 1);
        server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(15000);
        }, 20);
        sideCamera(1.0, 1.0, 7.0, 180.0F, 6.0F);
        doomKey(4, true, true, 25);
        shot("s09_doom_dome_night", 2);
        doomKey(4, true, false, 20);
        shaderGhost();
        shaderHeat();
        shaderSkies();
    }

    /** Build Magic's ghost. */
    private static void shaderGhost() {
        stage(Power.SCARLET_WITCH, "", 0);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
        server(p -> {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 64));
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        }, 5);
        client(() -> {
            Minecraft.getInstance().player.setXRot(20.0F);
            com.kolodkingal.enhanced.client.build.BuildClient.setMode(true);
            com.kolodkingal.enhanced.client.build.BuildClient.grammar().spell(com.kolodkingal.enhanced.build.Spell.SHAPE);
        }, 40);
        shot("s10_build_ghost", 2);
        client(() -> com.kolodkingal.enhanced.client.build.BuildClient.setMode(false), 5);
    }

    /** Thermal vision, a wall hiding half of them. */
    private static void shaderHeat() {
        stage(Power.ICEMAN, "", 3);
        ownCamera();
        camera(CameraType.FIRST_PERSON);
        server(p -> {
            net.minecraft.world.entity.EntityType<?>[] types = {net.minecraft.world.entity.EntityType.COW,
                    net.minecraft.world.entity.EntityType.VILLAGER, net.minecraft.world.entity.EntityType.SNOW_GOLEM};
            for (int i = 0; i < types.length; i++) {
                net.minecraft.world.entity.Entity e = types[i].create(p.level());
                e.moveTo(6.5, 150, 1.5 - i * 2, 90.0F, 0.0F);
                if (e instanceof net.minecraft.world.entity.Mob m) {
                    m.setNoAi(true);
                }
                p.level().addFreshEntity(e);
            }
            BlockPos.betweenClosed(3, 150, 6, 3, 151, 9).forEach(b -> p.level().setBlock(b,
                    net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(), 2));
        }, 20);
        shot("s11_normal", 2);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true), 25);
        shot("s12_thermal", 2);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true), 10);
    }

    private static void shaderSkies() {
        shaderSky(com.kolodkingal.enhanced.asgard.AsgardDimension.KEY, "s13_asgard_sky");
        shaderSky(com.kolodkingal.enhanced.nexus.Nexus.KEY, "s14_nexus_sky");
        server(p -> com.kolodkingal.enhanced.eternity.EternityRealm.enter(p, p.blockPosition()), 120);
        client(() -> Minecraft.getInstance().setScreen(null), 5);
        shot("s15_eternity", 5);
    }

    private static void shaderSky(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world, String name) {
        server(p -> {
            ServerLevel to = p.getServer().getLevel(world);
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(to, 40.5, 150.0, 40.5, 135.0F, -15.0F);
        }, 120);
        client(() -> Minecraft.getInstance().setScreen(null), 5);
        shot(name, 5);
    }

    /** One hero from the side, holding one key (with Sneak if {@code alt}). */
    private static void shaderShots(Power hero, int key, boolean alt, String name, int after) {
        stage(hero, "", 1);
        sideCamera(1.0, 1.0, 7.0, 180.0F, 6.0F);
        doomKey(key, alt, true, after);
        shot(name, 2);
        doomKey(key, alt, false, 20);
    }

    private static void script() {
        if ("shaders".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (-Denhanced.mindtour.part=ghost: only Build Magic's ghost and the skies)
            if ("ghost".equals(System.getProperty("enhanced.mindtour.part"))) {
                client(() -> Minecraft.getInstance().options.fov().set(70), 1);
                shaderGhost();
                shaderSkies();
                return;
            }
            shaders();
            return;
        }
        if ("fix3351".equals(System.getProperty("enhanced.mindtour.mode"))) {
            fix3351();
            return;
        }
        if ("gambit".equals(System.getProperty("enhanced.mindtour.mode"))) {
            gambitPowers();
            return;
        }
        if ("worlds".equals(System.getProperty("enhanced.mindtour.mode"))) {
            worlds();
            return;
        }
        if ("upgrades".equals(System.getProperty("enhanced.mindtour.mode"))) {
            upgrades();
            return;
        }
        if ("sentry_free".equals(System.getProperty("enhanced.mindtour.mode"))) {
            sentryFree();
            return;
        }
        if ("sentry".equals(System.getProperty("enhanced.mindtour.mode"))) {
            sentry();
            return;
        }
        if ("shangchi".equals(System.getProperty("enhanced.mindtour.mode"))) {
            shangChi();
            return;
        }
        if ("gambitquest".equals(System.getProperty("enhanced.mindtour.mode"))) {
            gambitQuest();
            return;
        }
        if ("animals".equals(System.getProperty("enhanced.mindtour.mode"))) {
            animals();
            return;
        }
        if ("mystique".equals(System.getProperty("enhanced.mindtour.mode"))) {
            mystique();
            return;
        }
        if ("gambit".equals(System.getProperty("enhanced.mindtour.mode"))) {
            gambit();
            return;
        }
        if ("config".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.16.1) the settings screen and its client section, in a world (a player's report: an empty screen)
            STEPS.add(new Step(40, () -> Minecraft.getInstance().setScreen(
                    new com.kolodkingal.enhanced.config.screen.ConfigScreen(null))));
            shot("c01_settings", 10);
            STEPS.add(new Step(40, () -> {
                var file = com.kolodkingal.enhanced.config.core.Configs.of(
                        com.kolodkingal.enhanced.config.core.ConfigFile.Type.CLIENT).get(0);
                Minecraft.getInstance().setScreen(new com.kolodkingal.enhanced.config.screen.ConfigSectionScreen(
                        new com.kolodkingal.enhanced.config.screen.ConfigScreen(null), file, java.util.List.of(),
                        net.minecraft.network.chat.Component.literal(file.fileName())));
            }));
            shot("c02_client", 10);
            // a section of values, filled again (as after a reset), which empties and refills its rows
            STEPS.add(new Step(40, () -> {
                var file = com.kolodkingal.enhanced.config.core.Configs.of(
                        com.kolodkingal.enhanced.config.core.ConfigFile.Type.CLIENT).get(0);
                var screen = new com.kolodkingal.enhanced.config.screen.ConfigSectionScreen(
                        new com.kolodkingal.enhanced.config.screen.ConfigScreen(null), file, java.util.List.of("animation"),
                        net.minecraft.network.chat.Component.literal("animation"));
                Minecraft.getInstance().setScreen(screen);
                try {
                    java.lang.reflect.Method rebuild = com.kolodkingal.enhanced.config.screen.ConfigSectionScreen.class
                            .getDeclaredMethod("rebuild");
                    rebuild.setAccessible(true);
                    rebuild.invoke(screen);
                    rebuild.invoke(screen);
                    com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mind tour: the section was filled again");
                } catch (ReflectiveOperationException e) {
                    com.kolodkingal.enhanced.Enhanced.LOGGER.error("Mind tour: refilling the section failed", e);
                }
            }));
            shot("c03_values", 10);
            STEPS.add(new Step(20, () -> Minecraft.getInstance().setScreen(null)));
            return;
        }
        if ("bunker".equals(System.getProperty("enhanced.mindtour.mode"))) {
            bunker(com.kolodkingal.enhanced.multiverse.Multiverse.GAMMA_KEY, com.kolodkingal.enhanced.multiverse.Multiverse.GAMMA, "b01_gamma");
            bunker(com.kolodkingal.enhanced.multiverse.Multiverse.ZOMBIES_KEY, com.kolodkingal.enhanced.multiverse.Multiverse.ZOMBIES, "b02_zombies");
            return;
        }
        if ("whatif".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.19.1) -Denhanced.mindtour.mode=whatif: the zombies' and the Gamma Bomb's creatures, and their people's talk
            whatIf(com.kolodkingal.enhanced.multiverse.Multiverse.ZOMBIES_KEY, "w01_zombies", com.kolodkingal.enhanced.asgard.npc.Role.SURVIVOR);
            whatIf(com.kolodkingal.enhanced.multiverse.Multiverse.GAMMA_KEY, "w03_gamma", com.kolodkingal.enhanced.asgard.npc.Role.SURVIVOR);
            whatIf(com.kolodkingal.enhanced.multiverse.Multiverse.HYDRA_KEY, "w05_hydra", com.kolodkingal.enhanced.asgard.npc.Role.HYDRA_CITIZEN);
            return;
        }
        if ("jean".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.19.2) -Denhanced.mindtour.mode=jean: Jean Grey's Brand New Day look, her telekinesis (orange, no lightning),
            // her psionic force field and her bigger Phoenix
            server(p -> {
                p.setGameMode(GameType.SURVIVAL);
                Powers.awaken(p, Power.PHOENIX, "brand_new_day", false);
                p.teleportTo(p.getX(), p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        (int) p.getX(), (int) p.getZ()), p.getZ());
                p.setYRot(0.0F);
                p.setXRot(0.0F);
            }, 40);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("j01_look_front", 30);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("j02_look_back", 20);
            server(p -> {
                net.minecraft.world.entity.Mob pig = net.minecraft.world.entity.EntityType.PIG.create(p.level());
                if (pig != null) {
                    pig.moveTo(p.getX() + 3.0, p.getY(), p.getZ() + 3.0, 180.0F, 0.0F);
                    pig.setNoAi(true);
                    p.level().addFreshEntity(pig);
                }
            }, 10);
            server(p -> p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                    p.position().add(3.0, 0.5, 3.0)), 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, false, false), 30);
            shot("j03_tk_back", 10);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("j04_tk_front", 15);
            camera(CameraType.FIRST_PERSON);
            shot("j05_tk_first", 15);
            server(p -> com.kolodkingal.enhanced.ability.Telekinesis.release(p, true), 10);
            server(p -> {
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true);
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, false, true);
            }, 10);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("j06_shield_front", 20);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("j06b_shield_back", 15);
            camera(CameraType.FIRST_PERSON);
            shot("j07_shield_first", 15);
            server(p -> {
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, true);
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, false, true);
                p.getFoodData().setFoodLevel(20);
                p.setYRot(180.0F);
            }, 10);
            camera(CameraType.THIRD_PERSON_BACK);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 10);
            shot("j08_charge", 45);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, false, false), 2);
            shot("j09_burst", 8);
            shot("j10_burst_late", 12);
            camera(CameraType.FIRST_PERSON);
            return;
        }
        if ("xavier".equals(System.getProperty("enhanced.mindtour.mode"))) {
            xavierQuest();
            return;
        }
        if ("tear2905".equals(System.getProperty("enhanced.mindtour.mode"))) {
            tear2905();
            return;
        }
        if ("oxe".equals(System.getProperty("enhanced.mindtour.mode"))) {
            oxe();
            return;
        }
        if ("holograms".equals(System.getProperty("enhanced.mindtour.mode"))) {
            holograms();
            return;
        }
        if ("fixes3383".equals(System.getProperty("enhanced.mindtour.mode"))) {
            fixes3383();
            return;
        }
        if ("reed2905".equals(System.getProperty("enhanced.mindtour.mode"))) {
            reed2905();
            return;
        }
        if ("witchorbs".equals(System.getProperty("enhanced.mindtour.mode"))) {
            witchOrbs();
            return;
        }
        if ("doom".equals(System.getProperty("enhanced.mindtour.mode"))) {
            doomTour();
            return;
        }
        if ("check2613".equals(System.getProperty("enhanced.mindtour.mode"))) {
            check2613();
            return;
        }
        if ("water2703".equals(System.getProperty("enhanced.mindtour.mode"))) {
            water2703();
            return;
        }
        if ("net2809".equals(System.getProperty("enhanced.mindtour.mode"))) {
            net2809();
            return;
        }
        if ("check2701".equals(System.getProperty("enhanced.mindtour.mode"))) {
            check2701();
            return;
        }
        if ("check2705".equals(System.getProperty("enhanced.mindtour.mode"))) {
            check2705();
            return;
        }
        if ("signs2801".equals(System.getProperty("enhanced.mindtour.mode"))) {
            signs2801();
            return;
        }
        if ("check2612".equals(System.getProperty("enhanced.mindtour.mode"))) {
            check2612();
            return;
        }
        if ("reed273".equals(System.getProperty("enhanced.mindtour.mode"))) {
            reed273();
            return;
        }
        if ("reed300".equals(System.getProperty("enhanced.mindtour.mode"))) {
            reed300();
            return;
        }
        if ("swing343".equals(System.getProperty("enhanced.mindtour.mode"))) {
            swing343();
            return;
        }
        if ("torch300".equals(System.getProperty("enhanced.mindtour.mode"))) {
            torch300();
            return;
        }
        if ("ff261".equals(System.getProperty("enhanced.mindtour.mode"))) {
            fantastic261();
            return;
        }
        if ("fix3241".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.24.1) Nightcrawler's tail gripping a sword, a trident and a mace; Iceman's slide of drawn ice, and him
            // standing on it
            client(() -> Minecraft.getInstance().options.fov().set(70), 1);
            server(p -> {
                p.setGameMode(GameType.SURVIVAL);
                { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); }
                Powers.awaken(p, Power.NIGHTCRAWLER, "classic", false);
                surface(p, p.getX(), p.getZ());
                p.setYRot(0.0F);
                p.setXRot(10.0F);
            }, 40);
            net.minecraft.world.item.Item[] weapons = {net.minecraft.world.item.Items.DIAMOND_SWORD, net.minecraft.world.item.Items.TRIDENT,
                    net.minecraft.world.item.Items.MACE};
            String[] names = {"sword", "trident", "mace"};
            for (int i = 0; i < weapons.length; i++) {
                net.minecraft.world.item.Item w = weapons[i];
                String name = names[i];
                server(p -> {
                    if (!com.kolodkingal.enhanced.nightcrawler.NightcrawlerAbilities.tailWeapon(p).isEmpty()) {
                        com.kolodkingal.enhanced.nightcrawler.NightcrawlerAbilities.armTail(p, Powers.get(p));
                    }
                    p.getInventory().clearContent();
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(w));
                    com.kolodkingal.enhanced.nightcrawler.NightcrawlerAbilities.armTail(p, Powers.get(p));
                    p.setYRot(0.0F);
                }, 30);
                // (3.24.1) seen from his side and from behind, close, by a camera standing beside him (no HUD)
                server(p -> {
                    p.setYRot(0.0F);
                    p.setYHeadRot(0.0F);
                    p.yBodyRot = 0.0F;
                    p.level().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, p.getBoundingBox().inflate(8))
                            .forEach(net.minecraft.world.entity.Entity::discard);
                    net.minecraft.world.entity.decoration.ArmorStand cam = new net.minecraft.world.entity.decoration.ArmorStand(p.level(),
                            p.getX() + 2.6, p.getY() - 0.45, p.getZ() - 0.6);
                    cam.setInvisible(true);
                    cam.setNoGravity(true);
                    cam.setYRot(90.0F);
                    cam.setYHeadRot(90.0F);
                    cam.setXRot(8.0F);
                    p.level().addFreshEntity(cam);
                }, 10);
                client(() -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.options.hideGui = true;
                    mc.player.setYRot(0.0F);
                    mc.player.setXRot(10.0F);
                    mc.level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, mc.player.getBoundingBox().inflate(8))
                            .stream().findFirst().ifPresent(mc::setCameraEntity);
                }, 5);
                camera(CameraType.FIRST_PERSON);
                shot("f" + (i + 1) + "1_tail_" + name + "_side", 5);
                server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 3);
                shot("f" + (i + 1) + "2_tail_" + name + "_lash_side", 2);
                client(() -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player), 25);
                camera(CameraType.THIRD_PERSON_BACK);
                shot("f" + (i + 1) + "3_tail_" + name + "_back", 5);
                server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 3);
                shot("f" + (i + 1) + "4_tail_" + name + "_lash_back", 2);
                client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; }, 25);
            }
            // Iceman's slide
            client(() -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; }, 1);
            server(p -> {
                p.getInventory().clearContent();
                Powers.awaken(p, Power.ICEMAN, "film", false);
                surface(p, p.getX() + 20, p.getZ());
                p.setYRot(0.0F);
                p.setXRot(0.0F);
                p.teleportTo(p.getX(), p.getY() + 6.0, p.getZ());
                p.getAbilities().mayfly = true;
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
            }, 30);
            client(() -> {
                Minecraft.getInstance().player.setXRot(20.0F);
                Minecraft.getInstance().options.keyUp.setDown(true);
            }, 25);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("i1_slide_back", 2);
            client(() -> Minecraft.getInstance().player.setXRot(-15.0F), 15);
            shot("i2_slide_up_back", 2);
            client(() -> Minecraft.getInstance().player.setXRot(5.0F), 10);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("i3_slide_front", 2);
            client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 3);
            server(p -> {
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            }, 15);
            camera(CameraType.THIRD_PERSON_BACK);
            client(() -> Minecraft.getInstance().player.setXRot(35.0F), 5);
            shot("i4_standing_on_slide", 5);
            client(() -> Minecraft.getInstance().player.setYRot(Minecraft.getInstance().player.getYRot() + 180.0F), 5);
            shot("i5_slide_behind", 5);
            shot("i6_slide_cracking", 50);
            shot("i7_slide_gone", 40);
            camera(CameraType.FIRST_PERSON);
            return;
        }
        if ("nightcrawler".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.24) Nightcrawler: his three looks and the own skin, each with the tail, the whip (both styles), the tail
            // holding a sword, the BAMF smoke, the teleport kick, the wall climb, the places screen, and the dark
            String[] looks = {"classic", "film", "apocalypse", "own"};
            server(p -> {
                p.setGameMode(GameType.SURVIVAL);
                { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); }
                Powers.awaken(p, Power.NIGHTCRAWLER, "classic", false);
                surface(p, p.getX(), p.getZ());
                p.setYRot(0.0F);
                p.setXRot(10.0F);
            }, 40);
            for (int i = 0; i < looks.length; i++) {
                String look = looks[i];
                int n = i;
                server(p -> Powers.awaken(p, Power.NIGHTCRAWLER, look, false), 20);
                camera(CameraType.THIRD_PERSON_FRONT);
                shot("nc0" + (n + 1) + "_" + look + "_front", 10);
                camera(CameraType.THIRD_PERSON_BACK);
                shot("nc0" + (n + 1) + "_" + look + "_back", 10);
            }
            server(p -> Powers.awaken(p, Power.NIGHTCRAWLER, "classic", false), 20);
            camera(CameraType.THIRD_PERSON_FRONT);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 3);
            shot("nc10_whip_over", 3);
            shot("nc11_whip_over2", 30);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 3);
            shot("nc12_whip_side", 3);
            shot("nc13_whip_side2", 30);
            server(p -> {
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
                com.kolodkingal.enhanced.nightcrawler.NightcrawlerAbilities.armTail(p, Powers.get(p));
            }, 30);
            shot("nc14_tail_sword_front", 5);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("nc15_tail_sword_back", 5);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 4);
            shot("nc16_sword_whip", 30);
            // BAMF: teleport 12 blocks ahead, the smoke where he left
            server(p -> {
                p.setXRot(25.0F);
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false);
            }, 2);
            shot("nc17_bamf", 4);
            shot("nc18_bamf2", 30);
            // the teleport kick on a zombie
            server(p -> {
                { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(6000); }
                net.minecraft.world.entity.Entity z = net.minecraft.world.entity.EntityType.HUSK.create(p.level());
                if (z != null) {
                    z.setPos(p.getX(), p.getY(), p.getZ() + 10.0);
                    if (z instanceof net.minecraft.world.entity.Mob m) {
                        m.setNoAi(true);
                        m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
                        m.setHealth(200.0F);
                    }
                    p.level().addFreshEntity(z);
                }
                p.setYRot(0.0F);
                p.setXRot(5.0F);
            }, 20);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, true), 3);
            shot("nc19_kick1", 6);
            shot("nc20_kick2", 6);
            shot("nc21_kick3", 30);
            // the wall climb: a stone wall before him, walking into it
            server(p -> {
                net.minecraft.core.BlockPos base = p.blockPosition().offset(0, 0, 2);
                for (int x = -2; x <= 2; x++) {
                    for (int y = 0; y < 8; y++) {
                        p.level().setBlockAndUpdate(base.offset(x, y, 0), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
                p.setYRot(0.0F);
                p.setXRot(0.0F);
                p.getInventory().clearContent();
            }, 10);
            client(() -> Minecraft.getInstance().options.keyUp.setDown(true), 30);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("nc22_climb_back", 4);
            client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 4);
            client(() -> Minecraft.getInstance().options.keyShift.setDown(true), 6);
            shot("nc23_climb_hang", 4);
            client(() -> Minecraft.getInstance().options.keyShift.setDown(false), 40);
            // the places screen (a mark first)
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, true), 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false), 20);
            shot("nc24_places_screen", 5);
            client(() -> Minecraft.getInstance().setScreen(null), 10);
            // the dark: at night only his eyes glow
            server(p -> {
                { net.minecraft.server.level.ServerLevel level = p.getServer().overworld(); level.setDayTime(18000); }
                surface(p, p.getX() + 6, p.getZ() - 6);
                p.setYRot(0.0F);
                p.setXRot(10.0F);
            }, 60);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("nc25_dark_eyes", 10);
            camera(CameraType.FIRST_PERSON);
            shot("nc26_dark_vision", 10);
            return;
        }
        if ("iceman4".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.21.2) the dome all of ice, the shield's and the giant's numbers on the HUD, frozen creatures held still, and
            // the player himself frozen (walking and jumping into it)
            server(p -> {
                p.setGameMode(GameType.SURVIVAL);
                Powers.awaken(p, Power.ICEMAN, "film", false);
                surface(p, p.getX(), p.getZ());
                p.setYRot(0.0F);
                p.setXRot(0.0F);
            }, 40);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, true), 15);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("n01_dome_back", 10);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("n02_dome_front", 10);
            camera(CameraType.FIRST_PERSON);
            server(p -> com.kolodkingal.enhanced.iceman.IcemanAbilities.wear(p, Powers.get(p), 37.0F), 10);
            shot("n03_dome_inside_hud", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false), 10);
            server(p -> com.kolodkingal.enhanced.iceman.IcemanAbilities.wear(p, Powers.get(p), 12.0F), 10);
            shot("n04_shield_hud", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false), 5);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, true), 80);
            shot("n05_giant_hud", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, true), 60);
            server(p -> {
                p.setYRot(0.0F);
                double[][] at = {{-2.5, 5.0}, {0.0, 4.0}, {2.5, 5.0}};
                List<net.minecraft.world.entity.EntityType<?>> types = List.of(net.minecraft.world.entity.EntityType.SLIME,
                        net.minecraft.world.entity.EntityType.RABBIT, net.minecraft.world.entity.EntityType.ZOMBIE);
                for (int i = 0; i < 3; i++) {
                    net.minecraft.world.entity.Entity m = types.get(i).create(p.level());
                    if (m != null) {
                        m.setPos(p.getX() + at[i][0], p.getY(), p.getZ() + at[i][1]);
                        p.level().addFreshEntity(m);
                    }
                }
            }, 40);
            server(p -> {
                for (net.minecraft.world.entity.Mob m : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(10))) {
                    com.kolodkingal.enhanced.iceman.IcemanAbilities.freeze(p, m, 400);
                    com.kolodkingal.enhanced.Enhanced.LOGGER.info("[MindTour] froze {} at {}", m.getType().getDescriptionId(), m.position());
                }
            }, 60);
            server(p -> {
                for (net.minecraft.world.entity.Mob m : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(10))) {
                    com.kolodkingal.enhanced.Enhanced.LOGGER.info("[MindTour] after 3s {} at {}", m.getType().getDescriptionId(), m.position());
                }
            }, 2);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("n06_frozen_mobs", 5);
            // and he himself: frozen, walking and jumping into it
            server(p -> {
                Powers.setPower(p, Power.NONE);
                com.kolodkingal.enhanced.Enhanced.LOGGER.info("[MindTour] before freeze player at {}", p.position());
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.kolodkingal.enhanced.registry.ModEffects.FROZEN, 200, 0, false, false, true));
            }, 5);
            client(() -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.keyUp.setDown(true);
                mc.options.keyJump.setDown(true);
            }, 60);
            server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("[MindTour] frozen player after 3s at {}", p.position()), 2);
            client(() -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.keyUp.setDown(false);
                mc.options.keyJump.setDown(false);
            }, 2);
            shot("n07_player_frozen", 5);
            camera(CameraType.FIRST_PERSON);
            return;
        }
        if ("iceman3".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.21.1) the weapons screen with the arrows and the blocks, the ice axe, the crystal ice and the spiked wall, the
            // crystal shield and dome, ice arrows in flight and stuck, and the slide up and down his stair
            server(p -> {
                p.setGameMode(GameType.SURVIVAL);
                Powers.awaken(p, Power.ICEMAN, "film", false);
                p.teleportTo(p.getX(), p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        (int) p.getX(), (int) p.getZ()), p.getZ());
                p.setYRot(0.0F);
                p.setXRot(0.0F);
                com.kolodkingal.enhanced.iceman.IcemanAbilities.makeWeapon(p, 2);
            }, 40);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 15);
            shot("m01_weapons_screen", 5);
            client(() -> Minecraft.getInstance().setScreen(null), 5);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("m02_axe", 15);
            server(p -> {
                BlockPos at = p.blockPosition();
                net.minecraft.world.level.block.state.BlockState ice = com.kolodkingal.enhanced.registry.ModBlocks.ICE_CRYSTAL.get().defaultBlockState();
                net.minecraft.world.level.block.state.BlockState spikes = com.kolodkingal.enhanced.registry.ModBlocks.ICE_SPIKES.get().defaultBlockState()
                        .setValue(com.kolodkingal.enhanced.block.IceSpikesBlock.FACING, net.minecraft.core.Direction.SOUTH);
                for (int x = -3; x <= -1; x++) {
                    for (int y = 0; y <= 2; y++) {
                        p.level().setBlockAndUpdate(at.offset(x, y, 3), ice);
                    }
                }
                for (int x = 1; x <= 3; x++) {
                    for (int y = 0; y <= 1; y++) {
                        p.level().setBlockAndUpdate(at.offset(x, y, 3), spikes);
                    }
                }
            }, 10);
            shot("m03_blocks", 10);
            server(p -> {
                p.setYRot(90.0F);
                surface(p, p.getX() + 6.0, p.getZ() + 4.5);
            }, 10);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("m03b_blocks_spiked_side", 10);
            server(p -> {
                surface(p, p.getX() + 12.0, p.getZ() + 4.0);
                p.setYRot(0.0F);
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false);
            }, 15);
            shot("m04_shield_back", 10);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("m05_shield_front", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, true), 15);
            shot("m06_dome", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, true), 5);
            camera(CameraType.THIRD_PERSON_BACK);
            server(p -> {
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.item.ItemStack(com.kolodkingal.enhanced.registry.ModItems.ICE_BOW.get()));
                p.setYRot(180.0F);
                p.setXRot(-8.0F);
                for (int i = 0; i < 3; i++) {
                    net.minecraft.world.entity.projectile.AbstractArrow arrow = net.minecraft.world.entity.EntityType.ARROW.create(p.level());
                    if (arrow != null) {
                        arrow.setOwner(p);
                        arrow.setPos(p.getX() + (i - 1) * 0.6, p.getEyeY() - 0.1, p.getZ() - 1.0);
                        arrow.shootFromRotation(p, -8.0F + i * 2.0F, 180.0F + (i - 1) * 3.0F, 0.0F, 0.6F, 0.0F);
                        p.level().addFreshEntity(arrow);
                    }
                }
            }, 4);
            shot("m07_ice_arrows", 3);
            shot("m08_ice_arrows_later", 25);
            server(p -> {
                p.setYRot(0.0F);
                p.setXRot(0.0F);
                p.setHealth(p.getMaxHealth());
                surface(p, p.getX() + 10.0, p.getZ());
                p.teleportTo(p.getX(), p.getY() + 2.0, p.getZ());
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false);
            }, 10);
            client(() -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    mc.player.setYRot(90.0F);
                    mc.player.setXRot(-18.0F);
                }
                mc.options.keyUp.setDown(true);
            }, 25);
            shot("m09_slide_up_back", 10);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("m10_slide_up_front", 10);
            // down: from high up, so the ground is still far below
            server(p -> p.teleportTo(p.getX(), p.getY() + 14.0, p.getZ()), 3);
            client(() -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    mc.player.setXRot(25.0F);
                }
            }, 10);
            shot("m11_slide_down_front", 5);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("m12_slide_down_back", 4);
            client(() -> Minecraft.getInstance().options.keyUp.setDown(false), 5);
            camera(CameraType.FIRST_PERSON);
            return;
        }
        if ("iceman2".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.21) the Freeze Ray on a pig, seen from the side and in first person, then the Ice Eruption from the front
            server(p -> {
                p.setGameMode(GameType.SURVIVAL);
                Powers.awaken(p, Power.ICEMAN, "film", false);
                p.teleportTo(p.getX(), p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        (int) p.getX(), (int) p.getZ()), p.getZ());
                net.minecraft.world.entity.Mob pig = net.minecraft.world.entity.EntityType.PIG.create(p.level());
                if (pig != null) {
                    pig.moveTo(p.getX() + 5.0, p.getY(), p.getZ(), 90.0F, 0.0F);
                    pig.setNoAi(true);
                    p.level().addFreshEntity(pig);
                    p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, pig.position().add(0, 0.5, 0));
                }
            }, 40);
            camera(CameraType.THIRD_PERSON_FRONT);
            server(p -> {
                p.setYRot(p.getYRot() + 0.0F);
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false);
            }, 20);
            shot("k01_ray_front", 20);
            camera(CameraType.FIRST_PERSON);
            shot("k02_ray_first", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 2);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("k03_frozen", 6);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, true), 40);
            shot("k04_eruption", 8);
            shot("k05_eruption_late", 8);
            return;
        }
        if ("iceman".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.21) -Denhanced.mindtour.mode=iceman: Iceman's two looks and their ice forms, the Freeze Ray, the Ice Eruption,
            // the shield, the dome, the prison, the slide and the giant
            server(p -> {
                p.setGameMode(GameType.SURVIVAL);
                Powers.awaken(p, Power.ICEMAN, "film", false);
                p.teleportTo(p.getX(), p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        (int) p.getX(), (int) p.getZ()), p.getZ());
                p.setYRot(0.0F);
                p.setXRot(0.0F);
            }, 40);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("i01_film_front", 30);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 5);
            shot("i02_film_ice", 15);
            server(p -> {
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false);
                Powers.awaken(p, Power.ICEMAN, "animated", false);
            }, 5);
            shot("i03_animated_front", 20);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("i04_animated_back", 10);
            camera(CameraType.THIRD_PERSON_FRONT);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 5);
            shot("i05_animated_ice", 15);
            server(p -> {
                for (int i = 0; i < 3; i++) {
                    net.minecraft.world.entity.Mob pig = net.minecraft.world.entity.EntityType.PIG.create(p.level());
                    if (pig != null) {
                        pig.moveTo(p.getX() - 1.5 + i * 1.5, p.getY(), p.getZ() + 4.0 + i * 2.0, 180.0F, 0.0F);
                        pig.setNoAi(true);
                        p.level().addFreshEntity(pig);
                    }
                }
                p.setYRot(0.0F);
                p.setXRot(10.0F);
            }, 10);
            camera(CameraType.THIRD_PERSON_BACK);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 10);
            shot("i06_ray", 25);
            camera(CameraType.FIRST_PERSON);
            shot("i07_ray_first", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 5);
            camera(CameraType.THIRD_PERSON_BACK);
            shot("i08_frozen", 5);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, true), 90);
            shot("i09_eruption", 6);
            shot("i10_eruption_late", 8);
            shot("i11_eruption_end", 30);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false), 30);
            shot("i12_shield_back", 15);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("i13_shield_front", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, true), 5);
            shot("i14_dome", 15);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, true), 5);
            camera(CameraType.THIRD_PERSON_BACK);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, true), 10);
            shot("i15_prison", 15);
            server(p -> {
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 2, true, false);
                p.setXRot(-20.0F);
            }, 10);
            shot("i16_slide", 30);
            server(p -> {
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.setYRot(180.0F);
                p.setXRot(0.0F);
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, true);
            }, 30);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("i17_giant", 80);
            camera(CameraType.FIRST_PERSON);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, true), 10);
            shot("i18_giant_eruption", 10);
            return;
        }
        if ("tk".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.16.1) -Denhanced.mindtour.mode=tk: the Scarlet Witch's telekinesis on a pig, then (Sneak) on a block
            server(p -> {
                p.setGameMode(GameType.SURVIVAL);
                Powers.awaken(p, Power.SCARLET_WITCH, "", false);
                // (her crown: the suit's skin draws it, so the item's must not show over it)
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                        new net.minecraft.world.item.ItemStack(com.kolodkingal.enhanced.registry.ModItems.WANDA_CROWN.get()));
                p.teleportTo(p.getX(), p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        (int) p.getX(), (int) p.getZ()), p.getZ());
                p.setYRot(0.0F);
                p.setXRot(10.0F);
            }, 40);
            server(p -> {
                net.minecraft.world.entity.Mob pig = net.minecraft.world.entity.EntityType.PIG.create(p.level());
                if (pig != null) {
                    pig.moveTo(p.getX(), p.getY(), p.getZ() + 4.0, 180.0F, 0.0F);
                    pig.setNoAi(true);
                    p.level().addFreshEntity(pig);
                }
            }, 30);
            server(p -> p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                    p.position().add(0, 0.5, 4.0)), 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 30);
            server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mind tour: tk holds {} ({})",
                    Powers.get(p).heldEntityId(), p.level().getEntity(Powers.get(p).heldEntityId())), 5);
            shot("tk01_pig", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, false, false), 10);
            // a second press throws it
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, false), 5);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, false, false), 30);
            server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mind tour: tk after the throw holds {}",
                    Powers.get(p).heldEntityId()), 10);
            // a block, with Sneak
            server(p -> {
                p.level().setBlockAndUpdate(net.minecraft.core.BlockPos.containing(p.getX(), p.getY(), p.getZ() + 3.0),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                        net.minecraft.world.phys.Vec3.atCenterOf(net.minecraft.core.BlockPos.containing(p.getX(), p.getY(), p.getZ() + 3.0)));
            }, 20);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, true, true), 30);
            server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mind tour: tk block holds {} ({})",
                    Powers.get(p).heldEntityId(), p.level().getEntity(Powers.get(p).heldEntityId())), 5);
            shot("tk02_block", 10);
            // her glowing eyes: in the open air, firing her chaos beam, seen from the front
            server(p -> com.kolodkingal.enhanced.ability.Telekinesis.release(p, true), 10);
            server(p -> {
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.teleportTo(p.getX(), p.getY() + 12.0, p.getZ() - 6.0);
                p.setYRot(180.0F);
                p.setXRot(0.0F);
            }, 30);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 15);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("tk03_face", 10);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 10);
            camera(CameraType.FIRST_PERSON);
            server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 3, false, true), 40);
            return;
        }
        if ("eternity".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.16) -Denhanced.mindtour.mode=eternity: Eternity's realm, and Eternity before you
            server(p -> p.setGameMode(GameType.CREATIVE), 40);
            server(p -> com.kolodkingal.enhanced.eternity.EternityRealm.enter(p, p.blockPosition()), 200);
            shot("e01_arrival", 20);
            server(p -> com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mind tour: Eternity entities near: {}",
                    p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.eternity.EternityEntity.class,
                            p.getBoundingBox().inflate(256)).stream().map(e -> e.blockPosition().toShortString()).toList()), 20);
            camera(CameraType.THIRD_PERSON_FRONT);
            shot("e02_behind", 20);
            camera(CameraType.FIRST_PERSON);
            server(p -> p.setXRot(-25.0F), 20);
            shot("e03_up", 20);
            // from far off: walking up to him across the water
            STEPS.add(new Step(10, () -> Minecraft.getInstance().setScreen(null)));
            server(p -> p.teleportTo(0.5, 66.0, 40.5), 40);
            server(p -> { p.setYRot(180.0F); p.setXRot(-10.0F); }, 40);
            shot("e04_far", 20);
            server(p -> p.teleportTo(0.5, 66.0, 110.5), 40);
            server(p -> { p.setYRot(180.0F); p.setXRot(-10.0F); }, 40);
            shot("e05_farther", 20);
            return;
        }
        if ("palette".equals(System.getProperty("enhanced.mindtour.mode"))) {
            // (3.16) -Denhanced.mindtour.mode=palette: the Scarlet Witch's block palette held open a minute, for clicks from
            // outside (xdotool) to be tried on it (26.3's mouse buttons)
            server(p -> Powers.awaken(p, Power.SCARLET_WITCH, "", false), 40);
            STEPS.add(new Step(1200, () -> Minecraft.getInstance().setScreen(
                    new com.kolodkingal.enhanced.client.build.BlockPaletteScreen())));
            return;
        }
        camera(CameraType.FIRST_PERSON);
        server(p -> {
            p.setGameMode(GameType.CREATIVE);
            Powers.awaken(p, Power.VISION, "white_vision", false);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }, 40);
        server(MindRealm::enter, 120);
        shot("m01_arrival", 10);
        at(4, 20, -48, 0.0F, 8.0F, 60);
        shot("m02_house", 10);
        at(0, 0, -6, 180.0F, 10.0F, 40);
        shot("m03_hall_dume", 10);
        server(p -> MindTalk.start(p, "dum_e", MindQuest_find(p, "dum_e"), false), 30);
        shot("m04_dume_talk", 10);
        choose("1", 30);
        shot("m05_dume_floors", 10);
        choose("bye", 20);
        // (3.15) U at the door with Dum-E (JARVIS is gone since 3.16: his grave is in the mausoleum)
        at(1, 0, -5, 160.0F, 5.0F, 40);
        shot("m05d_dume_u", 10);
        at(7, 0, -4, 135.0F, 10.0F, 40);
        shot("m06_kitchen", 10);
        at(-4, 0, 7, 90.0F, 0.0F, 40);
        server(p -> {
            var picture = MindBuilder.showPicture(p.serverLevel(), o(p));
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("Mind tour: the cinema's picture at {}", picture == null ? null : picture.getBoundingBox());
        }, 30);
        shot("m07_cinema", 10);
        at(-1, 0, 5, 270.0F, 0.0F, 30);
        shot("m08_friday", 10);
        server(MindTalk::elevator, 30);
        shot("m09_elevator", 10);
        choose("upper", 40);
        at(2, MindBuilder.UPPER, 6, 135.0F, 10.0F, 40);
        shot("m10_ultron_room", 10);
        at(-6, MindBuilder.UPPER, -6, 0.0F, 0.0F, 30);
        shot("m11_balcony", 10);
        server(MindTalk::elevator, 20);
        choose("top", 40);
        at(-6, MindBuilder.TOP, 8, 180.0F, 10.0F, 40);
        shot("m12_robots", 10);
        server(p -> MindTalk.start(p, "robot", MindQuest_find(p, "robot"), false), 30);
        choose("0", 15);
        choose("1", 15);
        shot("m13_riddle", 10);
        choose("1", 15);
        choose("1", 15);
        shot("m14_riddle_pass", 10);
        choose("0", 30);
        at(-6, MindBuilder.TOP, -3, 0.0F, 10.0F, 30);
        shot("m15_library", 10);
        server(MindTalk::elevator, 20);
        choose("down", 40);
        shot("m16_ultron_talk", 10);
        choose("0", 20);
        choose("0", 20);
        shot("m17_family", 10);
        choose("0", 40);
        shot("m18_corridor", 10);
        at(-11, MindBuilder.BOTTOM, 5, 90.0F, 5.0F, 60);
        shot("m19_torch", 20);
        choose("0", 25);
        shot("m20_flames", 10);
        choose("0", 40);
        shot("m21_first", 10);
        choose("0", 20);
        choose("0", 30);
        shot("m22_horton", 10);
        for (int i = 0; i < 20; i++) {
            choose("0", 8);
        }
        shot("m23_healed", 10);
        choose("0", 60);
        shot("m24_back_up", 10);
        server(p -> {
            p.getInventory().clearContent();
            p.getInventory().add(new net.minecraft.world.item.ItemStack(com.kolodkingal.enhanced.registry.ModItems.SOURCE_CODE.get()));
            p.getInventory().selected = 0;
        }, 10);
        server(p -> com.kolodkingal.enhanced.registry.ModItems.SOURCE_CODE.get().use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND), 40);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("m25_source_code", 20);
        // (3.16) Source Code Vision's powers in fire (the default), in the hall where there is room
        at(1, 0, -4, 90.0F, 2.0F, 30);
        camera(CameraType.THIRD_PERSON_BACK);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 15);
        shot("m25b_fire_beam_back", 5);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("m25c_fire_beam_front", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 10);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false), 25);
        shot("m25d_fire_density", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 4, true, false), 10);
        // ...and with the Solar Jewel turned on (vision.solar_jewel.enabled)
        server(p -> com.kolodkingal.enhanced.config.SolarJewelConfig.ENABLED.set(true), 10);
        camera(CameraType.THIRD_PERSON_BACK);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, false), 15);
        shot("m25e_solar_beam", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, false), 10);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, true, false), 15);
        shot("m25f_eye_beams", 5);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 5, false, false), 10);
        camera(CameraType.THIRD_PERSON_FRONT);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, true, true), 18);
        shot("m25g_overload_gather", 12);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("m25h_overload_fire", 6);
        server(p -> com.kolodkingal.enhanced.ability.AbilityHandler.onKey(p, 1, false, true), 40);
        server(p -> com.kolodkingal.enhanced.config.SolarJewelConfig.ENABLED.set(false), 10);
        camera(CameraType.FIRST_PERSON);
        server(MindRealm::leave, 80);
        if ("manor".equals(System.getProperty("enhanced.mindtour.from"))) {
            // (-Denhanced.mindtour.from=manor: only the manor and Nano Ultron)
            STEPS.subList(2, STEPS.size()).clear();
        }
        // the Horton manor, built here by its own piece (its spot kept, so every view is placed from it)
        server(p -> {
            ServerLevel level = p.serverLevel();
            BlockPos base = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    p.blockPosition().offset(60, 0, 0));
            manor = base;
            for (int cx = (base.getX() - 40) >> 4; cx <= (base.getX() + 40) >> 4; cx++) {
                for (int cz = (base.getZ() - 50) >> 4; cz <= (base.getZ() + 20) >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            com.kolodkingal.enhanced.nano.HortonManorPiece piece = new com.kolodkingal.enhanced.nano.HortonManorPiece(base);
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random,
                    piece.getBoundingBox(), new net.minecraft.world.level.ChunkPos(base), base);
            level.setDayTime(6000);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(level, base.getX() + 0.5, base.getY() + 20, base.getZ() - 66.5, 0.0F, 9.0F);
        }, 80);
        shot("m26_manor", 40);
        server(p -> p.teleportTo(p.serverLevel(), manor.getX() + 5.5, manor.getY(), manor.getZ() + 0.5, 270.0F, 25.0F), 40);
        shot("m27_storage", 40);
        server(p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.setInvulnerable(true);
            BlockPos storage = manor.offset(8, 0, 0);
            var state = p.serverLevel().getBlockState(storage);
            state.useWithoutItem(p.serverLevel(), p, new net.minecraft.world.phys.BlockHitResult(storage.getCenter(),
                    Direction.UP, storage, false));
        }, 60);
        shot("m28_nano_ultron", 10);
        server(p -> {
            for (var boss : p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.nano.NanoUltronEntity.class,
                    p.getBoundingBox().inflate(40))) {
                boss.setHealth(boss.getMaxHealth() * 0.49F);
            }
        }, 60);
        shot("m29_question", 10);
        choose("1", 60);
        shot("m30_peace", 10);
        server(p -> {
            Powers.awaken(p, Power.ULTRON, "", false);
            BlockPos storage = manor.offset(8, 0, 0);
            p.serverLevel().getBlockState(storage).useWithoutItem(p.serverLevel(), p,
                    new net.minecraft.world.phys.BlockHitResult(storage.getCenter(), Direction.UP, storage, false));
        }, 60);
        camera(CameraType.THIRD_PERSON_FRONT);
        shot("m31_ultron_nano", 20);
        server(p -> com.kolodkingal.enhanced.nano.NanoUltron.army(p, Powers.get(p)), 60);
        camera(CameraType.THIRD_PERSON_BACK);
        shot("m32_nano_army", 20);
    }

    /** Where the tour built the Horton manor. */
    private static BlockPos manor = BlockPos.ZERO;

    private static net.minecraft.world.entity.Entity MindQuest_find(ServerPlayer p, String role) {
        for (var npc : p.serverLevel().getEntitiesOfClass(com.kolodkingal.enhanced.mind.MindNpcEntity.class,
                p.getBoundingBox().inflate(80))) {
            if (npc.role().id().equals(role)) {
                return npc;
            }
        }
        return null;
    }
}
