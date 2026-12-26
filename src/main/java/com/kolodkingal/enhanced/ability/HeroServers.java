package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

/**
 * The registry of {@link HeroServer}s: the heroes of 3.0 and after (the heroes before them are still routed by the {@code switch}
 * statements of {@link AbilityHandler} and {@link PowerTicker}). The shared code calls the registry once; a hero is
 * added here with one line, and everything else about it is in its own class.
 */
public final class HeroServers {
    private static final Map<Power, HeroServer> BY_POWER = new EnumMap<>(Power.class);

    static {
        register(new PhoenixServer());
        register(new SpiderServer());
        register(new ThanosServer());
        register(new UltronServer());
        register(new ApocalypseServer());
        // 3.3
        register(new CyclopsServer());
        // 3.3: the custom hero of the Hero Creator.
        register(new com.kolodkingal.enhanced.custom.CustomHeroServer());
        register(new XavierServer());
        register(new AgathaServer());
        // 3.5: the heroes of Asgard (each in its own package, filled by its lane).
        register(new com.kolodkingal.enhanced.heimdall.HeimdallServer());
        register(new com.kolodkingal.enhanced.odin.OdinServer());
        register(new com.kolodkingal.enhanced.hela.HelaServer());
        // 3.6: Doctor Strange and the Hulk (each in its own package, filled by its lane).
        register(new com.kolodkingal.enhanced.strange.StrangeServer());
        register(new com.kolodkingal.enhanced.hulk.HulkServer());
        // 3.7: Wolverine and Deadpool (each in its own package, filled by its lane).
        register(new com.kolodkingal.enhanced.wolverine.WolverineServer());
        register(new com.kolodkingal.enhanced.deadpool.DeadpoolServer());
        // 3.8: Captain America, Red Hulk, Iron Man, Falcon and Love (each in its own package, filled by its lane).
        register(new com.kolodkingal.enhanced.captain.CaptainServer());
        register(new com.kolodkingal.enhanced.redhulk.RedHulkServer());
        register(new com.kolodkingal.enhanced.ironman.IronManServer());
        register(new com.kolodkingal.enhanced.falcon.FalconServer());
        register(new com.kolodkingal.enhanced.love.LoveServer());
        // 3.17: Jim Hammond.
        register(new JimServer());
        // 3.20: Storm.
        register(new com.kolodkingal.enhanced.storm.StormServer());
        // 3.21: Iceman.
        register(new com.kolodkingal.enhanced.iceman.IcemanServer());
        // 3.22: Beast.
        register(new com.kolodkingal.enhanced.beast.BeastServer());
        // 3.24: Nightcrawler.
        register(new com.kolodkingal.enhanced.nightcrawler.NightcrawlerServer());
        // 3.23: Rogue.
        register(new com.kolodkingal.enhanced.rogue.RogueServer());
        // 3.26: the Fantastic Four.
        com.kolodkingal.enhanced.fantastic.FantasticServers.all().forEach(HeroServers::register);
        // 3.31: Gambit.
        register(new com.kolodkingal.enhanced.gambit.GambitServer());
        // 3.36: Shang-Chi.
        register(new com.kolodkingal.enhanced.shangchi.ShangChiServer());
        // 3.37: the Sentry.
        register(new com.kolodkingal.enhanced.sentry.SentryServer());
        // 3.32: Mystique.
        register(new com.kolodkingal.enhanced.mystique.MystiqueServer());
        // 3.29: Doctor Doom and his witch.
        com.kolodkingal.enhanced.doom.DoomServers.all().forEach(HeroServers::register);
    }

    /**
     * Registers a plug-in for the power it says it is the server side of, in place of the one there was. Done by the
     * static block above, once per hero when the mod loads; a test may put in a plug-in of its own and, when it ends,
     * the one it replaced.
     *
     * @return the plug-in that was registered before, or null
     */
    @Nullable
    public static HeroServer register(HeroServer server) {
        return BY_POWER.put(server.power(), server);
    }

    /** The plug-in of a hero, or null for the heroes that are not plug-ins (and for {@link Power#NONE}). */
    @Nullable
    public static HeroServer of(Power power) {
        return BY_POWER.get(power);
    }

    /** Every registered hero. */
    public static Collection<HeroServer> all() {
        return BY_POWER.values();
    }

    /** The key of hero {@code hero}, if it is a plug-in (the player's power, or 3.4 a custom hero's source). */
    static void onKey(Power hero, ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        HeroServer server = of(hero);
        if (server != null) {
            server.onKey(player, data, ability, down, alt);
        }
    }

    static void tick(Power hero, ServerPlayer player, PowerData data) {
        HeroServer server = of(hero);
        if (server != null) {
            server.tick(player, data);
        }
    }

    static void everyPlayerTick(ServerPlayer player, PowerData data) {
        for (HeroServer server : BY_POWER.values()) {
            server.everyPlayerTick(player, data);
        }
    }

    static void applyBody(ServerPlayer player, PowerData data) {
        for (HeroServer server : BY_POWER.values()) {
            server.applyBody(player, data);
        }
    }

    static void endAll(Power hero, ServerPlayer player, PowerData data) {
        HeroServer server = of(hero);
        if (server != null) {
            server.endAll(player, data);
        }
    }

    static void stopHold(PowerData data) {
        for (HeroServer server : BY_POWER.values()) {
            server.stopHold(data);
        }
    }

    private HeroServers() {
    }
}
