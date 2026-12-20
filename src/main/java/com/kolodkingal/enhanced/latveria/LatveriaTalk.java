package com.kolodkingal.enhanced.latveria;

import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue;
import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue.Option;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;

/**
 * What the people of Latveria say (3.29). The townsfolk, each a person of his own, praise Doctor Doom with fear in
 * their eyes (and Reed Richards, Mister Fantastic, is always wrong); one can ask them about Doom, his castle and its
 * throne, the masked witches, the deal he offers, the Fantastic Four, the town, the Doombots and the food. The stall
 * keepers trade and grumble very quietly; the Doombots order one to move along. Registered once at common setup and
 * by the tests. Every line has several variants (one at random each time).
 */
public final class LatveriaTalk {
    /** How many townsfolk and stall keepers there are (one skin each). */
    public static final int FOLK = 10;
    public static final int VENDORS = 4;
    private static boolean registered;

    private LatveriaTalk() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        folk();
        vendors();
        doombot();
    }

    /** The townsfolk: their own greeting, then a web of questions (at most three answers on each line). */
    private static void folk() {
        Role role = Role.LATVERIAN;
        Option doom = Option.to("latveria_doom", "doom");
        Option town = Option.to("latveria_town", "town");
        Option bye = Option.close("latveria_bye");
        Option throne = Option.to("latveria_throne", "throne");
        Option reed = Option.to("latveria_reed", "reed");
        Option witches = Option.to("latveria_witches", "witches");
        Option deal = Option.to("latveria_deal", "deal");
        Option castle = Option.to("latveria_castle", "castle");
        Option better = Option.to("latveria_better", "praise");
        Option afraid = Option.to("latveria_afraid", "afraid");
        Option statues = Option.to("latveria_statues", "statues");
        Option food = Option.to("latveria_food", "food");
        Option doombots = Option.to("latveria_doombots", "doombots");
        Option four = Option.to("latveria_four", "four");
        for (int v = 0; v < role.skins(); v++) {
            int person = v;
            AsgardDialogue.node(role, "p" + v).when(ctx -> ctx.speaker() instanceof AsgardianEntity npc && npc.variant() == person)
                    .priority(1).variants(3).option(doom).option(town).option(bye).register();
        }
        AsgardDialogue.node(role, "doom").variants(8).option(throne).option(reed).option(witches).register();
        AsgardDialogue.node(role, "throne").variants(5).option(deal).option(castle).option(bye).register();
        AsgardDialogue.node(role, "deal").variants(5).option(witches).option(afraid).option(bye).register();
        AsgardDialogue.node(role, "witches").variants(5).option(throne).option(afraid).option(bye).register();
        AsgardDialogue.node(role, "reed").variants(8).option(better).option(four).option(bye).register();
        AsgardDialogue.node(role, "four").variants(5).option(better).option(bye).register();
        AsgardDialogue.node(role, "praise").variants(8).option(afraid).option(bye).register();
        AsgardDialogue.node(role, "afraid").variants(7).option(doom).option(bye).register();
        AsgardDialogue.node(role, "castle").variants(5).option(statues).option(throne).option(bye).register();
        AsgardDialogue.node(role, "statues").variants(4).option(castle).option(bye).register();
        AsgardDialogue.node(role, "town").variants(6).option(food).option(doombots).option(bye).register();
        AsgardDialogue.node(role, "food").variants(5).option(town).option(bye).register();
        AsgardDialogue.node(role, "doombots").variants(5).option(afraid).option(bye).register();
    }

    /** The stall keepers: their own greeting, their goods (the merchant screen), a very quiet word about business. */
    private static void vendors() {
        Role role = Role.LATVERIAN_VENDOR;
        Option trade = new Option("latveria_trade", ctx -> ctx.npc() != null, ctx -> {
            if (ctx.npc() != null) {
                ctx.npc().openTrades(ctx.player());
            }
        });
        Option business = Option.to("latveria_business", "business");
        Option bye = Option.close("latveria_bye");
        for (int v = 0; v < role.skins(); v++) {
            int person = v;
            AsgardDialogue.node(role, "p" + v).when(ctx -> ctx.speaker() instanceof AsgardianEntity npc && npc.variant() == person)
                    .priority(1).variants(2).option(trade).option(business).option(bye).register();
        }
        AsgardDialogue.node(role, "business").variants(6).option(trade).option(bye).register();
    }

    /** The Doombots: an order to move along, what they guard. */
    private static void doombot() {
        Role role = Role.DOOMBOT;
        Option bye = Option.close("latveria_doombot_bye");
        AsgardDialogue.node(role, "hello").when(ctx -> true).priority(1).variants(6)
                .option(Option.to("latveria_doombot_guard", "guard")).option(bye).register();
        AsgardDialogue.node(role, "guard").variants(4).option(bye).register();
    }
}
