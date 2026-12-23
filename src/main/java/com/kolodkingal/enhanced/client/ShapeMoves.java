package com.kolodkingal.enhanced.client;

import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What a shapeshifter's animal does with its body (3.34.2, Yuval: "all of the animals' animations: the rabbit's jump, the
 * camel's jump, the flying"). An animal's own mind starts its movements, and a stand-in body has none: here the player's
 * movements start them. Walking, a rabbit and a slime hop and a running frog leaps; a jump is a camel's dash, a horse's
 * rearing, a frog's leap, a fox's pounce and a panda's roll; a blow is a goat's lowered horns, a bear on its hind legs, a
 * frog's tongue; sneaking on the spot, an animal sits, grazes, digs or curls up. Wings beat by the animal's own tick, which
 * {@link Shapeshifts} runs. Every client works it out from what it sees of the player, so nothing is sent.
 */
final class ShapeMoves {
    private static final int BLOW_TICKS = 12;
    private static final int LEAP_TICKS = 10;
    private static final int LEAP_REST = 4;
    private static final int GRAZE_TICKS = 40;
    private static final int CURL_TICKS = 10;
    private static final int UNCURL_TICKS = 30;
    private static final int DIG_TICKS = 120;
    private static final int RISE_TICKS = 40;
    private static final int SETTLE_TICKS = 4;
    private static final double WALKING = 0.02;

    private static final class Moves {
        /** Off the ground by a jump (not falling off an edge, flying or swimming). */
        boolean leaping;
        boolean grounded = true;
        boolean wet;
        float swing;
        /** Ticks left of the last blow; ticks into the hop; ticks it has stood still sneaking; ticks into the resting pose. */
        int blow;
        int hop;
        int still;
        int rest;
        /** How high the hop is now, this tick and the one before; and how the leap is tipped. */
        float lift;
        float liftO;
        float pitch;
        float pitchO;
    }

    private static final Map<LivingEntity, Moves> MOVES = new WeakHashMap<>();

    static void clear() {
        MOVES.clear();
    }

    /** Before the body's own tick: starts and ends its movements by what the player does. */
    static void tick(Player player, LivingEntity body, Vec3 way) {
        Moves m = MOVES.computeIfAbsent(body, b -> new Moves());
        boolean water = player.isInWater();
        boolean flying = player.getAbilities().flying || Powers.get(player).flying() || player.isFallFlying();
        boolean ground = player.onGround();
        boolean jumped = m.grounded && !ground && way.y > 0.1 && !water && !flying;
        m.leaping = !ground && !water && !flying && (m.leaping || jumped);
        m.grounded = ground;
        float swing = player.getAttackAnim(1.0F);
        boolean struck = swing > 0.0F && (m.swing == 0.0F || swing < m.swing);
        m.swing = swing;
        m.blow = struck ? BLOW_TICKS : Math.max(0, m.blow - 1);
        double speed = way.horizontalDistance();
        boolean walks = ground && !water && speed > WALKING;
        boolean sneaks = player.isShiftKeyDown() && ground && !water;
        m.still = sneaks && !walks ? m.still + 1 : 0;
        boolean rests = m.still >= SETTLE_TICKS;
        m.liftO = m.lift;
        m.pitchO = m.pitch;
        float lift = move(player, body, m, walks, sneaks, rests, jumped, struck);
        m.lift = lift > 0.0F ? lift : m.lift < 0.02F ? 0.0F : m.lift * 0.5F;
        m.pitch = m.leaping ? (float) -(Mth.atan2(way.y, Math.max(speed, 0.15)) * Mth.RAD_TO_DEG) : m.pitch * 0.6F;
        m.wet = water || m.wet && !ground;
    }

    /** The animal's movements; returns how high a hop of its own lifts it. */
    private static float move(Player player, LivingEntity body, Moves m, boolean walks, boolean sneaks, boolean rests, boolean jumped,
                              boolean struck) {
        if (body instanceof Rabbit rabbit) {
            // (its legs follow its jump; its walk is a row of small ones)
            float done = rabbit.getJumpCompletion(0.0F);
            if (jumped || walks && done == 0.0F) {
                rabbit.startJumping();
                return 0.0F;
            }
            return walks || m.lift > 0.0F && player.onGround() ? 0.32F * arc(done) : 0.0F;
        }
        if (body instanceof Slime slime) {
            m.hop = walks || m.hop > 0 ? (m.hop + 1) % (LEAP_TICKS + LEAP_REST) : 0;
            boolean up = m.hop > 0 && m.hop < LEAP_TICKS;
            if (up) {
                slime.setOnGround(false); // (it stretches as it leaves the ground and flattens as it lands)
            }
            return up ? 0.55F * arc(m.hop / (float) LEAP_TICKS) : 0.0F;
        }
        if (body instanceof Frog frog) {
            boolean runs = walks && player.isSprinting();
            m.hop = m.leaping ? 0 : runs || m.hop > 0 ? (m.hop + 1) % (LEAP_TICKS + LEAP_REST) : 0;
            boolean up = m.hop > 0 && m.hop < LEAP_TICKS;
            frog.setPose(m.leaping || up ? Pose.LONG_JUMPING : m.blow > 0 ? Pose.USING_TONGUE : rests ? Pose.CROAKING : Pose.STANDING);
            return up ? 0.5F * arc(m.hop / (float) LEAP_TICKS) : 0.0F;
        }
        if (body instanceof Camel camel) {
            camel.setDashing(m.leaping);
            if (rests) {
                camel.sitDown();
            } else if (camel.isCamelSitting()) {
                if (walks || m.leaping || player.isInWater()) {
                    camel.standUpInstantly();
                } else {
                    camel.standUp();
                }
            }
        } else if (body instanceof AbstractHorse horse) {
            boolean rears = !(horse instanceof Llama) && (m.leaping || m.blow > 0);
            if (rears) {
                horse.setStanding(true);
            } else {
                horse.setStanding(false);
            }
            horse.setEating(rests && !rears);
        } else if (body instanceof Fox fox) {
            fox.setIsPouncing(m.leaping);
            fox.setIsCrouching(sneaks && !rests);
            fox.setSitting(rests);
        } else if (body instanceof Panda panda) {
            if (jumped) {
                panda.roll(true);
            }
            panda.sit(rests && !panda.isRolling());
        } else if (body instanceof PolarBear bear) {
            bear.setStanding(m.blow > 0);
        } else if (body instanceof Goat goat) {
            goat.handleEntityEvent((byte) (m.blow > 0 || walks && player.isSprinting() ? 58 : 59));
        } else if (body instanceof Armadillo armadillo) {
            curl(armadillo, m, sneaks);
        } else if (body instanceof Sniffer sniffer) {
            dig(sniffer, m, rests);
        } else if (body instanceof Axolotl axolotl) {
            axolotl.setPlayingDead(rests);
        } else if (body instanceof Sheep sheep) {
            if (rests && (m.still - SETTLE_TICKS) % GRAZE_TICKS == 0) {
                sheep.handleEntityEvent((byte) 10);
            }
        } else if (body instanceof Ocelot || body instanceof Cat) {
            body.setPose(sneaks && !(rests && body instanceof Cat) ? Pose.CROUCHING : Pose.STANDING);
            body.setSprinting(player.isSprinting());
        } else if (body instanceof Wolf wolf && m.wet && player.onGround() && !player.isInWater()) {
            wolf.handleEntityEvent((byte) 8); // (it shakes the water off)
        } else if (struck && (body instanceof IronGolem || body instanceof Ravager || body instanceof Hoglin || body instanceof Zoglin)) {
            body.handleEntityEvent((byte) 4);
        }
        if (body instanceof TamableAnimal pet) {
            pet.setInSittingPose(rests);
        }
        return 0.0F;
    }

    private static float arc(float done) {
        return Mth.sin(Mth.clamp(done, 0.0F, 1.0F) * Mth.PI);
    }

    /** An armadillo rolls up while the player sneaks, and opens again. */
    private static void curl(Armadillo armadillo, Moves m, boolean sneaks) {
        if (sneaks) {
            m.rest = Math.max(1, m.rest + 1);
            state(armadillo, m.rest <= CURL_TICKS ? Armadillo.ArmadilloState.ROLLING : Armadillo.ArmadilloState.SCARED);
        } else {
            m.rest = m.rest > 0 ? -UNCURL_TICKS : Math.min(0, m.rest + 1);
            state(armadillo, m.rest < 0 ? Armadillo.ArmadilloState.UNROLLING : Armadillo.ArmadilloState.IDLE);
        }
    }

    private static void state(Armadillo armadillo, Armadillo.ArmadilloState state) {
        if (armadillo.getState() != state) {
            armadillo.switchToState(state);
        }
    }

    /** A sniffer lies down and digs while the player sneaks on the spot, and gets up again. */
    private static void dig(Sniffer sniffer, Moves m, boolean rests) {
        if (rests) {
            if (m.rest <= 0 || m.rest >= DIG_TICKS) {
                m.rest = 0;
                sniffer.transitionTo(Sniffer.State.IDLING);
                sniffer.transitionTo(Sniffer.State.DIGGING);
            }
            m.rest++;
        } else if (m.rest > 0) {
            m.rest = -RISE_TICKS;
            sniffer.transitionTo(Sniffer.State.RISING);
        } else if (m.rest < 0 && ++m.rest == 0) {
            sniffer.transitionTo(Sniffer.State.IDLING);
        }
    }

    /** As the body is drawn: up in its hop, a pouncing fox tipped along its leap. */
    static void pose(LivingEntity body, float partialTick, PoseStack pose) {
        Moves m = MOVES.get(body);
        if (m == null) {
            return;
        }
        pose.translate(0.0F, Mth.lerp(partialTick, m.liftO, m.lift), 0.0F);
        if (body instanceof Fox fox && fox.isPouncing()) {
            fox.setXRot(m.pitch);
            fox.xRotO = m.pitchO;
        }
    }

    private ShapeMoves() {
    }
}
