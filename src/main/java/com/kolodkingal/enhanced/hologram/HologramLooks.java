package com.kolodkingal.enhanced.hologram;

import com.kolodkingal.enhanced.custom.HeroLooks;
import com.kolodkingal.enhanced.deadpool.DeadpoolAbilities;
import com.kolodkingal.enhanced.fantastic.ThingAbilities;
import com.kolodkingal.enhanced.hulk.HulkAbilities;
import com.kolodkingal.enhanced.ironman.IronSuits;
import com.kolodkingal.enhanced.ironman.SuitKind;
import com.kolodkingal.enhanced.power.Characters;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Every hero a hologram can show and every look of each (3.46): those of {@link HeroLooks}, so a hero added to the mod is
 * here by itself, and Iron Man's six suits besides his own clothes. A hero made by a player has no hologram, and neither
 * has "your own skin".
 */
public final class HologramLooks {
    /**
     * A hero in one of their looks.
     *
     * @param suit Iron Man's suit, or null for a look of the hero's own
     */
    public record Look(Power power, String id, @Nullable ResourceLocation skin, @Nullable SuitKind suit, int color) {
        public String ref() {
            return power.getSerializedName() + "/" + id;
        }

        public Component name() {
            return suit != null ? new ItemStack(IronSuits.item(suit)).getHoverName()
                    : Component.translatable(new HeroLooks.Look(power, id, skin, false).nameKey());
        }

        /** The name of the one it shows: the hero's, or the character's made from the hero (Red Skull). */
        public Component heroName() {
            for (Characters.Playable made : Characters.playable()) {
                if (made.power() == power && made.look().equals(id)) {
                    return made.name();
                }
            }
            return power.displayName();
        }

        /** How much bigger than a person they are in this look (0: as big). */
        public double bigger() {
            if (suit == SuitKind.HULKBUSTER) {
                return 2.5;
            }
            return switch (power) {
                case HULK -> HulkAbilities.scaleOf(id);
                case RED_HULK -> 0.5;
                case THING -> ThingAbilities.SCALE;
                case THANOS -> 0.1;
                case DEADPOOL -> id.equals("kidpool") ? DeadpoolAbilities.KIDPOOL_SCALE : 0.0;
                default -> 0.0;
            };
        }
    }

    /** One of the menu's heroes: a hero, or a character made from one, with their looks. */
    public record Hero(Component name, int color, List<Look> looks) {
    }

    /** The heroes in the order of the mod, Red Skull and Captain Hydra last. */
    public static List<Hero> heroes() {
        List<Hero> list = new ArrayList<>();
        List<Hero> made = new ArrayList<>();
        for (Power power : HeroLooks.heroes()) {
            List<Look> own = new ArrayList<>();
            for (Look look : of(power)) {
                Characters.Playable character = null;
                for (Characters.Playable p : Characters.playable()) {
                    character = p.power() == power && p.look().equals(look.id()) ? p : character;
                }
                if (character != null) {
                    made.add(new Hero(character.name(), character.color(), List.of(look)));
                } else {
                    own.add(look);
                }
            }
            if (!own.isEmpty()) {
                list.add(new Hero(power.displayName(), power.titleColor(), own));
            }
        }
        list.addAll(made);
        return list;
    }

    /** The looks of one hero; Iron Man's suits come first. */
    public static List<Look> of(Power power) {
        List<Look> list = new ArrayList<>();
        if (power == Power.IRON_MAN) {
            for (int i = SuitKind.VALUES.length - 1; i >= 0; i--) {
                SuitKind suit = SuitKind.VALUES[i];
                list.add(new Look(power, suit.id(), null, suit, 0xFFB347));
            }
        }
        if (power.hasPowers() && power != Power.CUSTOM) {
            for (HeroLooks.Look look : HeroLooks.of(power)) {
                int color = power.color;
                for (Variant v : Variants.of(power)) {
                    color = v.id().equals(look.id()) ? v.color() : color;
                }
                list.add(new Look(power, look.id(), look.skin(), null, color));
            }
        }
        return list;
    }

    @Nullable
    public static Look find(Power power, String id) {
        for (Look look : of(power)) {
            if (look.id().equals(id)) {
                return look;
            }
        }
        return null;
    }

    private HologramLooks() {
    }
}
