package com.kolodkingal.enhanced.upgrade;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.power.Power;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One ability in a hero's upgrade menu (3.39).
 *
 * @param key      the hero's key it is on (1-5, 6 for Y), or 0 for one that is on no key
 * @param sneak    whether it is the key's Sneak half
 * @param levels   the experience levels it costs before the config's scale; the stronger it is, the more
 * @param parent   the ability that must be bought first (a key's main ability, before its Sneak half), or null
 * @param missions the missions that must be done first
 * @param last     the hero's strongest: it needs every other ability first
 */
public record UpgradeNode(Power hero, String id, int key, boolean sneak, int levels, String nameKey, String descKey,
                          @Nullable String parent, List<Mission> missions, boolean last) {

    /** The comic icon, drawn by tools/gen_comic_icons.py. */
    public ResourceLocation icon() {
        return Enhanced.id("textures/gui/upgrade/" + hero.getSerializedName() + "_" + id + ".png");
    }

    /** Its name, without the note in brackets some ability names end with ("Build Magic (Scarlet Witch)"). */
    public Component name() {
        String text = Component.translatable(nameKey).getString();
        int note = text.indexOf(" (");
        return note > 0 ? Component.literal(text.substring(0, note)) : Component.translatable(nameKey);
    }

    public Component description() {
        return Component.translatable(descKey);
    }
}
