package com.kolodkingal.enhanced.gambit.guild;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.structure.Structure;

/** The two old guilds of the White Devil's prophecy (3.34), at war until Gambit unites them. */
public enum Guild {
    THIEVES("thieves", 0xB45CF0),
    ASSASSINS("assassins", 0xE0282E);

    private final String id;
    private final int color;
    private final TagKey<Structure> house;

    Guild(String id, int color) {
        this.id = id;
        this.color = color;
        this.house = TagKey.create(Registries.STRUCTURE, Enhanced.id(id + "_guild"));
    }

    public String id() {
        return id;
    }

    public int color() {
        return color;
    }

    /** The structure its compass points to. */
    public TagKey<Structure> house() {
        return house;
    }

    /** What its vault keeps. */
    public Item emblem() {
        return this == THIEVES ? ModItems.THIEVES_GUILD_EMBLEM.get() : ModItems.ASSASSINS_GUILD_EMBLEM.get();
    }
}
