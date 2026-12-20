package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.asgard.AsgardProgress;
import com.kolodkingal.enhanced.asgard.npc.AsgardTalk;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.school.LabSite;
import com.kolodkingal.enhanced.school.XavierQuest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * The old Professor X of the Mutant School's study (3.25.0): he sits in his wheelchair where the study's chair was, asks
 * a player to be the X-Men's scientist, and makes whoever brings him ten different potions at their strongest Beast.
 */
public final class XavierQuestTests {
    private static final String BATCH = "xavier_quest";

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theStrongestOfEachPotionIsKnown(GameTestHelper helper) {
        check(XavierQuest.strongest("strong_swiftness") && !XavierQuest.strongest("swiftness")
                && !XavierQuest.strongest("long_swiftness"), "Swiftness: only the II");
        check(XavierQuest.strongest("long_night_vision") && !XavierQuest.strongest("night_vision"), "Night Vision: the long one");
        check(XavierQuest.strongest("strong_turtle_master") && !XavierQuest.strongest("long_turtle_master"), "Turtle Master: the II");
        check(XavierQuest.strongest("luck") && XavierQuest.strongest("infested") && XavierQuest.strongest("long_weakness"),
                "a potion with no stronger one counts as it is");
        check(!XavierQuest.strongest("water") && !XavierQuest.strongest("awkward") && !XavierQuest.strongest("mundane")
                && !XavierQuest.strongest("thick"), "no effect, no potion");
        check(Role.values()[15] == Role.XAVIER && Role.XAVIER.seatedInChair() && Role.XAVIER.hero() == null, "the role is appended");
        check(AsgardProgress.XAVIER_JOINED == 1 << 11 && AsgardProgress.FLAG_COUNT == 13, "the quest's flags fit");
        helper.succeed();
    }

    /** A school whose study's chair is at the arena's (4, FLOOR, 4). */
    static LabSite site(GameTestHelper helper) {
        BlockPos seat = helper.absolutePos(new BlockPos(4, (int) FLOOR, 4));
        return new LabSite(seat.subtract(XavierQuest.SEAT), Rotation.NONE, BlockPos.ZERO);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void heSitsInHisChairAndStaysThere(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        LabSite site = site(helper);
        BlockPos seat = XavierQuest.seat(site);
        f.level().setBlock(seat, Blocks.SPRUCE_STAIRS.defaultBlockState(), 3);
        AsgardianEntity professor = XavierQuest.seatAt(f.level(), site);
        f.onClose(professor::discard);
        check(professor.role() == Role.XAVIER && professor.getTags().contains(XavierQuest.TAG), "the old Professor");
        check(f.level().getBlockState(seat).isAir(), "the study's chair makes room for his wheelchair");
        check(professor.blockPosition().equals(seat), "he sits where it was");
        check(XavierQuest.seatAt(f.level(), site) == professor, "only one of him");
        professor.moveTo(seat.getX() + 3.5, seat.getY(), seat.getZ() + 0.5);
        XavierQuest.seatAt(f.level(), site);
        check(professor.blockPosition().equals(seat), "moved, he is back in his chair");
        check(!professor.isPushable(), "nobody pushes him out of it");
        helper.succeed();
    }

    static ItemStack potion(Holder<Potion> potion) {
        return PotionContents.createItemStack(Items.POTION, potion);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void tenStrongPotionsMakeBeast(GameTestHelper helper) {
        XavierQuest.register();
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer player = f.player(5.5, FLOOR, 4.5, Power.NONE);
        ModAttachments.ASGARD.set(player, AsgardProgress.EMPTY);
        AsgardianEntity professor = XavierQuest.seatAt(f.level(), site(helper));
        f.onClose(professor::discard);
        f.onClose(() -> AsgardTalk.end(player));

        check(AsgardTalk.begin(player, professor) && "mission".equals(AsgardTalk.currentNode(player)), "a mission: a scientist is missing");
        check(AsgardTalk.tryChoose(player, professor.getId(), "xavier_yes") && "quest".equals(AsgardTalk.currentNode(player)),
                "yes: the ten potions");
        check(ModAttachments.ASGARD.get(player).has(AsgardProgress.XAVIER_ASKED), "the quest is his");
        AsgardTalk.end(player);

        List<Holder<Potion>> nine = List.of(Potions.STRONG_SWIFTNESS, Potions.STRONG_STRENGTH, Potions.STRONG_HEALING,
                Potions.STRONG_HARMING, Potions.STRONG_POISON, Potions.STRONG_REGENERATION, Potions.STRONG_LEAPING,
                Potions.LONG_FIRE_RESISTANCE, Potions.LONG_INVISIBILITY);
        for (Holder<Potion> p : nine) {
            player.getInventory().add(potion(p));
        }
        player.getInventory().add(potion(Potions.NIGHT_VISION)); // not its strongest
        player.getInventory().add(potion(Potions.STRONG_SWIFTNESS)); // the same kind again
        check(XavierQuest.count(player) == 9, "nine kinds at their strongest: " + XavierQuest.count(player));
        check(AsgardTalk.begin(player, professor) && "waiting".equals(AsgardTalk.currentNode(player))
                && !AsgardTalk.offered(player).contains("xavier_here"), "not yet");
        AsgardTalk.end(player);

        player.getInventory().add(potion(Potions.LONG_NIGHT_VISION));
        check(XavierQuest.count(player) == 10, "ten");
        check(AsgardTalk.begin(player, professor) && AsgardTalk.offered(player).contains("xavier_here"), "he may hand them over");
        check(AsgardTalk.tryChoose(player, professor.getId(), "xavier_here") && "welcome".equals(AsgardTalk.currentNode(player)),
                "welcome");
        check(Powers.is(player, Power.BEAST), "he is Beast");
        check(ModAttachments.ASGARD.get(player).has(AsgardProgress.XAVIER_JOINED), "he joined");
        check(XavierQuest.count(player) == 1 && player.getInventory().countItem(Items.POTION) == 2,
                "one of each kind taken, the extra two kept");
        AsgardTalk.end(player);
        check(AsgardTalk.begin(player, professor) && "joined".equals(AsgardTalk.currentNode(player)), "welcome back");
        helper.succeed();
    }
}
