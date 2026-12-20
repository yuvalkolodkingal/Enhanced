package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue;
import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue.Ctx;
import com.kolodkingal.enhanced.asgard.npc.AsgardDialogue.Option;
import com.kolodkingal.enhanced.asgard.npc.AsgardTalk;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * What Doctor Doom says from his throne (3.29), on the Asgardians' talk system (lines {@code npc.enhanced.doctor_doom.*},
 * answers {@code npc.enhanced.option.court_*}). Whoever comes before the throne and speaks to him is offered the deal:
 * join him (and choose which of his three witches' suits to wear: purple, green or orange; the player is then a witch of
 * his court, the Book of Doom is his and the daily tribute begins, {@link CourtDeal}), or defy him (he answers "Then face
 * loss.", rises, and the fight begins with his witches).
 *
 * <p>The nodes, by who stands before him:
 * <ul>
 * <li>{@code audience}: a stranger. Join, defy, or leave.</li>
 * <li>{@code again}: one who broke a deal before. The same answers; Doom has not forgotten.</li>
 * <li>{@code rival}: one who is Doctor Doom himself (he wore the mask). Doom does not take a Doom into his service: defy,
 * or leave.</li>
 * <li>{@code tribute}: his witch, the day's tribute unpaid. Hand it over (if he carries it), not yet, or betray him.</li>
 * <li>{@code servant}: his witch, the day paid.</li>
 * </ul>
 * Defying him as his witch is a betrayal: what he gave is taken back first, then he rises. Leaving mid-talk (walking
 * away, closing the screen) changes nothing: nothing is given or started until an answer is chosen. Each player's deal
 * is his own.
 */
public final class CourtDialogue {
    private static boolean registered;

    private CourtDialogue() {
    }

    private static CourtData.Deal deal(Ctx ctx) {
        return CourtDeal.deal(ctx.player());
    }

    private static boolean sworn(Ctx ctx) {
        return CourtDeal.sworn(ctx.player());
    }

    private static boolean isDoom(Ctx ctx) {
        return Powers.is(ctx.player(), Court.MASK_POWER);
    }

    private static boolean broke(Ctx ctx) {
        return CourtData.get(ctx.player().server).broke(ctx.player().getUUID());
    }

    /** He joins Doom and takes the suit {@code suit}. */
    private static void join(Ctx ctx, int suit) {
        CourtDeal.join(ctx.player(), suit);
        AsgardTalk.show(ctx, "sworn");
    }

    /** He defies Doom: a sworn one loses what he was given; Doom rises. */
    private static void defy(Ctx ctx) {
        ServerPlayer player = ctx.player();
        if (CourtDeal.deal(player) != null) {
            CourtDeal.revoke(player, "npc.enhanced.doctor_doom.betrayed");
        }
        if (ctx.speaker() instanceof DoomBossEntity doom) {
            doom.challenge(player, false);
        }
    }

    /** He hands over the day's tribute (or is told what he still lacks). */
    private static void give(Ctx ctx) {
        AsgardTalk.show(ctx, CourtDeal.pay(ctx.player()) ? "accepted" : "lacking");
    }

    private static List<String> tributeArgs(Ctx ctx) {
        CourtData.Deal deal = deal(ctx);
        return deal == null ? List.of("0", "") : CourtDeal.args(deal);
    }

    /** Registers what he says (once; at common setup, and by the tests). */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        Role role = Court.ROLE;
        Option join = Option.to("court_join", "suits");
        Option defy = new Option("court_defy", AsgardDialogue.ALWAYS, CourtDialogue::defy);
        Option leave = Option.close("court_leave");
        Option give = new Option("court_give",
                ctx -> deal(ctx) != null && Tribute.carried(ctx.player(), deal(ctx).item()) >= deal(ctx).count(), CourtDialogue::give);
        Option notYet = Option.close("court_not_yet");
        Option betray = new Option("court_betray", AsgardDialogue.ALWAYS, CourtDialogue::defy);
        Option asYouWill = Option.close("court_as_you_will");

        AsgardDialogue.node(role, "audience").when(ctx -> true).priority(1)
                .option(join).option(defy).option(leave).register();
        AsgardDialogue.node(role, "again").when(ctx -> broke(ctx) && !sworn(ctx)).priority(3)
                .option(join).option(defy).option(leave).register();
        AsgardDialogue.node(role, "rival").when(ctx -> isDoom(ctx)).priority(5)
                .option(defy).option(leave).register();
        AsgardDialogue.node(role, "suits")
                .option("court_suit_purple", AsgardDialogue.ALWAYS, ctx -> join(ctx, 0))
                .option("court_suit_green", AsgardDialogue.ALWAYS, ctx -> join(ctx, 1))
                .option("court_suit_orange", AsgardDialogue.ALWAYS, ctx -> join(ctx, 2))
                .register();
        AsgardDialogue.node(role, "sworn").args(CourtDialogue::tributeArgs).option(asYouWill).register();
        AsgardDialogue.node(role, "tribute").when(ctx -> sworn(ctx) && !deal(ctx).paid()).priority(10)
                .args(CourtDialogue::tributeArgs).option(give).option(notYet).option(betray).register();
        AsgardDialogue.node(role, "lacking").args(CourtDialogue::tributeArgs).option(notYet).register();
        AsgardDialogue.node(role, "accepted").option(asYouWill).register();
        AsgardDialogue.node(role, "servant").when(ctx -> sworn(ctx) && deal(ctx).paid()).priority(10)
                .option(asYouWill).option(betray).register();
        // Said outside the talk (chat lines in his name): the tests' scan knows them.
        AsgardDialogue.lines("npc.enhanced.doctor_doom.face_loss", "npc.enhanced.doctor_doom.struck",
                "npc.enhanced.doctor_doom.storm", "npc.enhanced.doctor_doom.dome", "npc.enhanced.doctor_doom.fallen",
                "npc.enhanced.doctor_doom.demand", "npc.enhanced.doctor_doom.last_day", "npc.enhanced.doctor_doom.revoked",
                "npc.enhanced.doctor_doom.betrayed", "npc.enhanced.doctor_doom.released", "npc.enhanced.doctor_doom.book_ash");
    }

    /**
     * The player right-clicked Doom on his throne: the talk opens at the node that fits him (false if he cannot talk
     * now: too far, a spectator, or Doom is not seated).
     */
    public static boolean begin(ServerPlayer player, DoomBossEntity doom) {
        register();
        if (player.isSpectator() || !doom.isAlive() || doom.act() != DoomBossEntity.Act.SEATED
                || player.distanceTo(doom) > AsgardTalk.talkDistance() + 0.5) {
            return false;
        }
        Ctx ctx = AsgardTalk.context(player, doom, Court.ROLE);
        AsgardDialogue.Node node = AsgardDialogue.pick(ctx);
        if (node == null) {
            return false;
        }
        AsgardTalk.show(ctx, node);
        return true;
    }
}
