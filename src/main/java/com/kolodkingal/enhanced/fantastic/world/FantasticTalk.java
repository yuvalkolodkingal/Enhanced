package com.kolodkingal.enhanced.fantastic.world;

import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue;
import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue.Option;
import com.kolodkingal.enhanced.asgard.npc.AsgardTalk;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;

/**
 * What the people of Earth-828 say (3.26): the Fantastic Four at home (Reed tells how to build his Multiverse Bridge
 * and what the rocket does), and the city's people, each a person of his own. Registered once at common setup (from
 * {@code HydraEvents.Setup}) and by the tests.
 */
public final class FantasticTalk {
    /** How many people of the city there are (one skin each). */
    public static final int CITIZENS = 8;
    private static boolean registered;

    private FantasticTalk() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        reed();
        sue();
        johnny();
        ben();
        herbie();
        citizens();
    }

    private static void reed() {
        Role role = Role.REED;
        Option bridge = Option.to("reed_bridge", "bridge");
        Option rocket = Option.to("reed_rocket", "rocket");
        Option lab = Option.to("reed_lab", "lab");
        // (3.29.3, Yuval) Reed tells the way to Latveria, the only one, in this world, and warns you
        Option latveria = Option.to("reed_latveria", "latveria");
        Option bye = Option.close("reed_bye");
        // (3.29.5) a talk offers at most AsgardDialogue.MAX_OPTIONS answers: Latveria first, the rest one step further
        AsgardDialogue.node(role, "hello").when(ctx -> true).priority(1).option(latveria).option(bridge)
                .option(Option.to("reed_more", "more")).register();
        AsgardDialogue.node(role, "more").option(rocket).option(lab).option(bye).register();
        AsgardDialogue.node(role, "latveria").option(Option.to("reed_next", "latveria2")).register();
        AsgardDialogue.node(role, "latveria2").option(Option.to("reed_next", "latveria3")).register();
        AsgardDialogue.node(role, "latveria3").option(Option.to("reed_next", "latveria4")).register();
        AsgardDialogue.node(role, "latveria4").option(Option.close("reed_careful")).register();
        AsgardDialogue.node(role, "bridge").option(Option.to("reed_next", "bridge2")).register();
        AsgardDialogue.node(role, "bridge2").option(Option.to("reed_next", "bridge3")).register();
        AsgardDialogue.node(role, "bridge3").option(rocket).option(Option.close("reed_thanks")).register();
        AsgardDialogue.node(role, "rocket").option(Option.to("reed_rays", "rays")).option(bye).register();
        AsgardDialogue.node(role, "rays").option(bridge).option(bye).register();
        AsgardDialogue.node(role, "lab").option(bridge).option(bye).register();
    }

    private static void sue() {
        Role role = Role.SUE;
        Option bye = Option.close("sue_bye");
        AsgardDialogue.node(role, "hello").when(ctx -> true).priority(1).option(Option.to("sue_powers", "powers"))
                .option(Option.to("sue_family", "family")).option(bye).register();
        AsgardDialogue.node(role, "powers").option(Option.to("sue_family", "family")).option(bye).register();
        AsgardDialogue.node(role, "family").option(Option.to("sue_powers", "powers")).option(bye).register();
    }

    private static void johnny() {
        Role role = Role.JOHNNY;
        Option bye = Option.close("johnny_bye");
        AsgardDialogue.node(role, "hello").when(ctx -> true).priority(1).option(Option.to("johnny_flame", "flame")).option(bye).register();
        AsgardDialogue.node(role, "flame").option(bye).register();
    }

    private static void ben() {
        Role role = Role.BEN;
        Option bye = Option.close("ben_bye");
        AsgardDialogue.node(role, "hello").when(ctx -> true).priority(1).option(Option.to("ben_clobber", "clobber")).option(bye).register();
        AsgardDialogue.node(role, "clobber").option(bye).register();
    }

    /** (3.26.3) H.E.R.B.I.E.: ask him for food and he heats it and brings it ({@link HerbieKitchen}). */
    private static void herbie() {
        Role role = Role.HERBIE;
        Option bye = Option.close("herbie_bye");
        AsgardDialogue.node(role, "hello").when(ctx -> true).priority(1).option(Option.to("herbie_food", "heating")).option(bye).register();
        AsgardDialogue.node(role, "heating").onShow(ctx -> {
            if (ctx.npc() != null) {
                HerbieKitchen.order(ctx.player(), ctx.npc());
            }
        }).option(Option.close("herbie_thanks")).register();
    }

    private static void citizens() {
        Role role = Role.FUTURE_CITIZEN;
        Option city = Option.to("future_city", "city");
        Option four = Option.to("future_four", "four");
        Option bye = Option.close("whatif_bye");
        for (int v = 0; v < role.skins(); v++) {
            int person = v;
            AsgardDialogue.node(role, "p" + v).when(ctx -> ctx.speaker() instanceof AsgardianEntity npc && npc.variant() == person)
                    .priority(1).option(city).option(four).option(bye).register();
        }
        AsgardDialogue.node(role, "city").option(four).option(bye).register();
        AsgardDialogue.node(role, "four").option(city).option(bye).register();
    }

    /** (For the tests: the node a talk would open with.) */
    static void show(AsgardDialogue.Ctx ctx, String node) {
        AsgardTalk.show(ctx, node);
    }
}
