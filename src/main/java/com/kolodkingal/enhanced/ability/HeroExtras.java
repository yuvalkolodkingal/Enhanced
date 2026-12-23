package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.ironman.IronManAbilities;
import com.kolodkingal.enhanced.multiverse.UniverseTravel;
import com.kolodkingal.enhanced.nexus.WandaPortals;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.ultimate.Ultimate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * (3.34.5) The abilities a hero has only in another form, menu, look or suit ({@link HeroAbility#extra}: Ultimate Wanda's,
 * the Demiurge's, Cosmic Spider-Man's, Solar Jewel Vision's, Jean Grey's hold of a body, Iron Man's other suits), pressed by
 * a custom hero who put them on his own keys. For the heroes themselves nothing goes through here: their own key code picks
 * the form's. Those that need Ultimate ({@link HeroAbility#ultimate}) need it here too.
 */
public final class HeroExtras {
    /** The recharge of the Eye of Agamotto's two uses for a custom hero (ticks): Ultimate Wanda herself never waits. */
    public static final int EYE_COOLDOWN = 200;
    /** The recharge of the chaos portals. */
    public static final int CHAOS_PORTAL_COOLDOWN = 20;

    private HeroExtras() {
    }

    /** A key of a custom hero's with an {@link HeroAbility#extra} row went down or up ({@code alt}: the row's Sneak variant). */
    public static void press(ServerPlayer player, PowerData data, HeroAbility a, boolean down, boolean alt) {
        if (down && (player.isSpectator() || !player.isAlive())) {
            return;
        }
        if (down && a.ultimate && !Ultimate.allowed(player)) {
            player.displayClientMessage(Component.translatable("message.enhanced.hero_creator.needs_ultimate")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        // (the held ones hear their key come up as well)
        switch (a) {
            case WANDA_CHAOS_CANNON -> {
                ChaosCannon.onKey(player, data, down);
                return;
            }
            case VISION_SOLAR_BEAM -> {
                SolarJewel.onBeamKey(player, data, down, false);
                data.set(Live.SOLAR_BEAM, data.beamActive());
                return;
            }
            case VISION_SOLAR_EYES -> {
                SolarJewel.onEyesKey(player, data, down);
                return;
            }
            case SPIDER_COSMIC_BLAST, SPIDER_COSMIC_EYES -> {
                if (!down) {
                    CosmicSpider.stopBeam(player);
                } else if (cosmic(player, data)) {
                    CosmicSpider.startBeam(player, data, a == HeroAbility.SPIDER_COSMIC_EYES);
                }
                return;
            }
            case IRON_MARK1_FLAMETHROWER, IRON_MARK1_BOOST, IRON_MARK1_ROCKET, IRON_MARK1_BRACE, IRON_MARK1_PUNCH,
                    IRON_MARK3_DOUBLE_BLAST, IRON_MARK3_FLARES, IRON_MARK3_MISSILES, IRON_MARK5_DASH, IRON_MARK5_LASER,
                    IRON_NANO_BLADE, IRON_NANO_CANNON, HULKBUSTER_PUNCH, HULKBUSTER_GRAB, HULKBUSTER_ARM -> {
                IronManAbilities.customKey(player, data, a, down);
                return;
            }
            default -> {
            }
        }
        if (!down) {
            return;
        }
        long now = player.level().getGameTime();
        switch (a) {
            case WANDA_ULTIMATE -> UltimateWanda.toggle(player, data);
            case WANDA_UNIVERSE -> {
                if (alt) {
                    UltimateWanda.releaseAll(player.server, player.getUUID(), true);
                } else {
                    UltimateWanda.toggleTakeover(player);
                }
            }
            case WANDA_SKY_RUNES -> UltimateWanda.toggleRunes(player);
            case WANDA_EYE_LIGHT, WANDA_EYE_SIGHT -> {
                if (data.isReady(a, now)) {
                    data.startCooldown(a, now, EYE_COOLDOWN);
                    if (a == HeroAbility.WANDA_EYE_LIGHT) {
                        UltimateEye.light(player);
                    } else {
                        UltimateEye.sight(player);
                    }
                }
            }
            case WANDA_TAKE_OVER -> {
                if (MindLink.isLinked(player)) {
                    MindLink.end(player.server, player.getUUID(), MindLink.End.LET_GO);
                } else {
                    UltimateWanda.takeOver(player);
                }
            }
            case WANDA_BANISH -> UltimateWanda.banish(player);
            case WANDA_NEXUS_PORTAL -> WandaPortals.toNexus(player);
            // (the client opens the screens; a press that reaches here came from elsewhere)
            case WANDA_RED_PORTALS -> player.displayClientMessage(Component.translatable("message.enhanced.nexus.screen"), true);
            case SPIDER_COSMIC_PORTALS, BILLY_GIFT -> {
                if (a == HeroAbility.BILLY_GIFT ? !Demiurge.is(data) : !CosmicSpider.isCosmic(data)) {
                    needsForm(player, a == HeroAbility.BILLY_GIFT ? HeroAbility.BILLY_DEMIURGE : HeroAbility.SPIDER_COSMIC);
                }
            }
            case WANDA_ERUPTION -> {
                if (UltimateWanda.eruption(player) >= 0) {
                    data.startCooldown(a, now, UltimateWanda.ERUPTION_COOLDOWN);
                }
            }
            case WANDA_CHAOS_PORTAL, BILLY_CHAOS_PORTAL -> {
                if (data.isReady(a, now)) {
                    data.startCooldown(a, now, CHAOS_PORTAL_COOLDOWN);
                    UniverseTravel.open(player, UniverseTravel.CHAOS, null);
                }
            }
            case BILLY_DEMIURGE -> Demiurge.toggle(player, data);
            case PHOENIX_TAKE_OVER -> PhoenixBody.press(player);
            case VISION_SOLAR_OVERLOAD -> SolarJewel.onBeamKey(player, data, true, true);
            case SPIDER_COSMIC_WORLD -> {
                if (cosmic(player, data)) {
                    CosmicSpider.worldPortal(player, data, null);
                }
            }
            default -> {
            }
        }
    }

    /** Whether he is cosmic now and nothing holds him; says what is missing. */
    private static boolean cosmic(ServerPlayer player, PowerData data) {
        if (!CosmicSpider.isCosmic(data)) {
            needsForm(player, HeroAbility.SPIDER_COSMIC);
            return false;
        }
        return !SpiderServer.cosmicBlocked(player, data);
    }

    private static void needsForm(ServerPlayer player, HeroAbility form) {
        player.displayClientMessage(Component.translatable("message.enhanced.hero_creator.needs_form", Component.translatable(form.nameKey()))
                .withStyle(ChatFormatting.GRAY), true);
    }
}
