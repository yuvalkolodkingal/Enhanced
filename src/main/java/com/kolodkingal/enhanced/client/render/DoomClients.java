package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.client.PowerHud;
import com.kolodkingal.enhanced.client.doom.DoomFx;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.doom.DoomAbilities;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * The client plug-ins of Doctor Doom and of his witch (3.29): their stances, told by their Live states. Doom raises his
 * right hand to cast (the orbs, the runes, the portals: {@link Stance#BEAM_HAND}, the arm out along his look), thrusts
 * both palms forward for the barrage ({@link Stance#ULTRON_FIRE}), holds both hands out before him behind his shield
 * ({@link Stance#AGATHA_SHIELD}), raises the dome with Apocalypse's guard ({@link Stance#APOC_SHIELD}) and flings his
 * arms wide as his witches come ({@link Stance#APOC_STORM}); his Magic Throw is the telekinesis's own stance. The magic
 * itself is drawn by {@link DoomFx} and {@code client.doom.DoomLayer}.
 */
public final class DoomClients {
    private DoomClients() {
    }

    static final class Doom implements HeroClient {
        @Override
        public Power power() {
            return Power.DOCTOR_DOOM;
        }

        @Override
        @Nullable
        public ShieldStyle shieldStyle() {
            return null; // (his shield is one way, a curved plane before him: DoomFx draws it, not the sphere)
        }

        @Override
        public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
            boolean barrage = data.is(Live.DOOM_BARRAGE);
            boolean shield = data.chaosShieldActive() && data.has(HeroAbility.DOOM_SHIELD);
            boolean summoning = data.is(Live.DOOM_SUMMONING);
            on[Stance.ULTRON_FIRE.ordinal()] = barrage;
            on[Stance.AGATHA_SHIELD.ordinal()] = shield && !barrage;
            on[Stance.APOC_STORM.ordinal()] = summoning && !barrage && !shield;
            on[Stance.BEAM_HAND.ordinal()] = data.is(Live.DOOM_CASTING) && !barrage && !shield && !summoning;
            // the Magic Blade: his right arm up and forward, the blade held out before him like a sword (not into the ground)
            on[Stance.NANO_BLADES.ordinal()] = data.is(Live.DOOM_BLADE) && !barrage && !shield && !summoning
                    && !data.is(Live.DOOM_CASTING);
        }

        @Override
        public void aimed(PoseContext c) {
            float w = c.st.stance(Stance.NANO_BLADES);
            if (w > 0.001F) {
                float sway = 2.5F * net.minecraft.util.Mth.sin(c.age * 0.1F);
                c.arm(true, -78.0F + sway, -14.0F, 8.0F, w);
            }
            UltronHeroPoses.aimed(c);
            ApocalypseActing.aimed(c);
            AgathaActing.aimed(c);
        }

        @Override
        @Nullable
        public Component hudStatus(LocalPlayer player, PowerData data, int ability, long now) {
            return switch (ability) {
                case 2 -> data.is(Live.DOOM_BLADE) ? Component.translatable("hud.enhanced.doom.blade").withStyle(ChatFormatting.GREEN) : null;
                case 3 -> data.heldEntityId() != -1 ? Component.translatable("hud.enhanced.holding").withStyle(ChatFormatting.GREEN)
                        : PowerHud.cooldown(data, ability, now);
                case 4 -> {
                    if (data.chaosShieldActive() && data.has(HeroAbility.DOOM_SHIELD)) {
                        if (!data.chaosShieldUp(now)) {
                            yield Component.translatable("hud.enhanced.shield_forming").withStyle(ChatFormatting.GOLD);
                        }
                        float left = data.shieldStrength();
                        float max = DoomAbilities.SHIELD_STRENGTH;
                        ChatFormatting color = left > max * 0.5F ? ChatFormatting.GREEN : left > max * 0.25F ? ChatFormatting.YELLOW : ChatFormatting.RED;
                        yield Component.translatable("hud.enhanced.shield_strength", (int) Math.ceil(left), (int) Math.ceil(max)).withStyle(color);
                    }
                    yield data.is(Live.DOOM_DOME) ? Component.translatable("hud.enhanced.doom.dome").withStyle(ChatFormatting.GREEN)
                            : PowerHud.cooldown(data, ability, now);
                }
                case 6 -> data.is(Live.DOOM_EMPOWERED) ? Component.translatable("hud.enhanced.doom.empowered").withStyle(ChatFormatting.GREEN)
                        : null;
                default -> PowerHud.cooldown(data, ability, now);
            };
        }

        @Override
        public void tick(Minecraft mc) {
            DoomFx.tick(mc);
        }

        @Override
        public void clear() {
            DoomFx.clear();
        }
    }

    static final class Witch implements HeroClient {
        @Override
        public Power power() {
            return Power.DOOM_WITCH;
        }

        @Override
        public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
            on[Stance.ULTRON_FIRE.ordinal()] = data.is(Live.DOOM_BARRAGE);
            on[Stance.BEAM_HAND.ordinal()] = data.is(Live.DOOM_CASTING) && !data.is(Live.DOOM_BARRAGE);
        }

        @Override
        public void aimed(PoseContext c) {
            UltronHeroPoses.aimed(c);
        }
    }
}
