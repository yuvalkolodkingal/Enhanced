package com.kolodkingal.enhanced.command;

import com.kolodkingal.enhanced.boss.BossFight;
import com.kolodkingal.enhanced.boss.BossFights;
import com.kolodkingal.enhanced.boss.BossKind;
import com.kolodkingal.enhanced.boss.StopReason;
import com.kolodkingal.enhanced.build.BuildCommands;
import com.kolodkingal.enhanced.hex.Hex;
import com.kolodkingal.enhanced.hex.HexManager;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.vishanti.WardCommands;
import com.kolodkingal.enhanced.road.RoadCommands;
import com.kolodkingal.enhanced.world.SchoolRepair;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * /enhanced power get [player]
 * /enhanced power set &lt;players&gt; &lt;power&gt; [look]
 * /enhanced look &lt;players&gt; &lt;look&gt;
 * /enhanced skin &lt;players&gt; &lt;own|suit&gt;
 * /enhanced hex list
 * /enhanced hex clear
 * /enhanced boss start &lt;ultron|thanos|apocalypse&gt; [force]
 * /enhanced boss stop
 * /enhanced boss list
 * /enhanced boss cleanup &lt;center&gt; &lt;radius&gt;
 * /enhanced build undo &lt;player&gt; [steps]
 * /enhanced build stop [&lt;player&gt;|all]
 * /enhanced build list
 * /enhanced build history &lt;player&gt;
 * /enhanced build rank &lt;player&gt; [1-10]
 * /enhanced build meter &lt;player&gt; &lt;value&gt;
 * /enhanced build forget &lt;player&gt;
 * /enhanced ward list
 * /enhanced ward remove &lt;player&gt;
 *
 * /enhanced road status|enter|leave|reset|skip|set|cells
 * /enhanced structure repair_school [radius]
 *
 * <p>The {@code build} branch is {@link BuildCommands#node()} (Build Magic's operators' tools, D-B 16); the {@code road}
 * branch is {@link RoadCommands#node()} (the Witches' Road trials, 3.2), which also gives everyone {@code /road leave}; the
 * {@code structure} branch is {@link SchoolRepair#node()} (mends a Mutant School built before 3.3.1).
 */
public final class EnhancedCommand {
    private static final DynamicCommandExceptionType UNKNOWN_POWER =
            new DynamicCommandExceptionType(name -> Component.translatable("commands.enhanced.power.unknown", name));
    private static final DynamicCommandExceptionType UNKNOWN_BOSS =
            new DynamicCommandExceptionType(name -> Component.translatable("commands.enhanced.boss.unknown", name));
    private static final DynamicCommandExceptionType UNKNOWN_LOOK =
            new DynamicCommandExceptionType(name -> Component.translatable("commands.enhanced.look.unknown", name));

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("enhanced")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("power")
                        .then(Commands.literal("get")
                                .executes(ctx -> get(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> get(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("power", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                                                        Arrays.stream(Power.values()).map(Power::getSerializedName),
                                                        java.util.stream.Stream.concat(com.kolodkingal.enhanced.spellbook.Spellbook.heroIds().stream(),
                                                                com.kolodkingal.enhanced.power.Characters.playable().stream()
                                                                        .map(com.kolodkingal.enhanced.power.Characters.Playable::id))), builder))
                                                .executes(ctx -> set(ctx, ""))
                                                .then(Commands.argument("look", StringArgumentType.word())
                                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(lookIds(
                                                                Power.byName(StringArgumentType.getString(ctx, "power"))), builder))
                                                        .executes(ctx -> set(ctx, StringArgumentType.getString(ctx, "look"))))))))
                .then(Commands.literal("look")
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("look", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(Power.values()).flatMap(p -> lookIds(p).stream()).distinct(), builder))
                                        .executes(EnhancedCommand::look))))
                // Spellbooks: make players a book's caster, or give it up
                .then(com.kolodkingal.enhanced.spellbook.SpellbookCommand.node())
                // 3.18: the Ultimate switch and its grants (Cosmic Spider-Man)
                .then(com.kolodkingal.enhanced.ultimate.UltimateCommand.node())
                // 3.39: the hero upgrades (open everything, or from the beginning)
                .then(com.kolodkingal.enhanced.upgrade.UpgradeCommand.node())
                // 3.18.1: Billy the Demiurge, and his gift of magic, by an operator
                .then(com.kolodkingal.enhanced.ultimate.DemiurgeCommand.node())
                // 3.19: the multiverse (where am I; an operator's journey; the other universes' stones)
                .then(com.kolodkingal.enhanced.multiverse.MultiverseCommand.node())
                // (3.17) the player's own skin on his hero (any hero, built-in or custom), or the suit again
                .then(Commands.literal("skin")
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.literal("own").executes(ctx -> skin(ctx, true)))
                                .then(Commands.literal("suit").executes(ctx -> skin(ctx, false)))))
                // (3.18) Cosmic Spider-Man's meter, set by an operator
                .then(Commands.literal("cosmic")
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("energy", IntegerArgumentType.integer(0, 10000))
                                        .executes(EnhancedCommand::cosmic))))
                // (3.16) SMP Balance Mode: how strong every power is, for everyone on the server
                .then(com.kolodkingal.enhanced.balance.BalanceCommand.node())
                // 3.17: every server setting, read and changed from inside the game
                .then(com.kolodkingal.enhanced.config.ConfigCommand.node())
                .then(Commands.literal("hex")
                        .then(Commands.literal("list").executes(ctx -> listHexes(ctx.getSource())))
                        .then(Commands.literal("clear").executes(ctx -> clearHexes(ctx.getSource()))))
                .then(Commands.literal("boss")
                        .then(Commands.literal("start")
                                .then(Commands.argument("boss", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(BossKind.values()).map(BossKind::id), builder))
                                        .executes(ctx -> startBoss(ctx, false))
                                        .then(Commands.literal("force").executes(ctx -> startBoss(ctx, true)))))
                        .then(Commands.literal("stop").executes(ctx -> stopBosses(ctx.getSource())))
                        .then(Commands.literal("list").executes(ctx -> listBosses(ctx.getSource())))
                        .then(Commands.literal("cleanup")
                                .then(Commands.argument("center", Vec3Argument.vec3())
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 512))
                                                .executes(ctx -> cleanupBosses(ctx.getSource(), Vec3Argument.getVec3(ctx, "center"),
                                                        IntegerArgumentType.getInteger(ctx, "radius")))))))
                .then(BuildCommands.node())
                .then(WardCommands.node())
                .then(RoadCommands.node())
                .then(SchoolRepair.node())
                .then(com.kolodkingal.enhanced.music.MusicCommands.node())
                .then(com.kolodkingal.enhanced.asgard.AsgardCommands.node())
                // 3.8: the serum's screen (lane L1) and Eternity's wish and journey (lane L8), for operators.
                .then(com.kolodkingal.enhanced.serum.SerumCommand.node())
                .then(com.kolodkingal.enhanced.eternity.EternityCommand.node()));
        RoadCommands.registerPlayerCommands(dispatcher);
        // 3.18.1: what the Demiurge's gift screen sends (anyone may run it; only the Demiurge is let through)
        dispatcher.register(com.kolodkingal.enhanced.ultimate.DemiurgeCommand.root());
    }

    private static int get(CommandSourceStack source, ServerPlayer player) {
        Power power = Powers.power(player);
        // (3.18.1: a spellbook's witch by her own name)
        com.kolodkingal.enhanced.spellbook.Spellbook witch = com.kolodkingal.enhanced.spellbook.Spellbook.of(player);
        Component name = witch != null ? witch.title() : power.displayName();
        source.sendSuccess(() -> Component.translatable("commands.enhanced.power.get", player.getDisplayName(), name), false);
        return power.ordinal();
    }

    private static List<String> lookIds(@Nullable Power power) {
        return power == null ? List.of() : Variants.of(power).stream().map(Variant::id).toList();
    }

    private static int set(CommandContext<CommandSourceStack> ctx, String look) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "power");
        com.kolodkingal.enhanced.spellbook.Spellbook witch = com.kolodkingal.enhanced.spellbook.Spellbook.byHeroId(name);
        if (witch != null) {
            // (3.18.1) a spellbook's witch, as a hero of her own: at her level in the book (she has no looks)
            if (!look.isEmpty()) {
                throw UNKNOWN_LOOK.create(look);
            }
            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
            for (ServerPlayer player : players) {
                if (com.kolodkingal.enhanced.spellbook.Spellbook.of(player) != witch) {
                    com.kolodkingal.enhanced.spellbook.Spellbooks.become(player, witch);
                }
            }
            ctx.getSource().sendSuccess(() -> Component.translatable("commands.enhanced.power.set", players.size(), witch.title()), true);
            return players.size();
        }
        // (3.19) Red Skull and Captain Hydra, heroes of their own: Captain America's powers in their one look
        com.kolodkingal.enhanced.power.Characters.Playable character = com.kolodkingal.enhanced.power.Characters.playable(name);
        if (character != null) {
            if (!look.isEmpty()) {
                throw UNKNOWN_LOOK.create(look);
            }
            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
            for (ServerPlayer player : players) {
                if (Powers.power(player) == character.power()) {
                    Powers.setVariant(player, Variants.get(character.power(), character.look()));
                } else {
                    Powers.awaken(player, character.power(), character.look(), false);
                }
            }
            ctx.getSource().sendSuccess(() -> Component.translatable("commands.enhanced.power.set", players.size(), character.name()), true);
            return players.size();
        }
        Power power = Power.byName(name);
        if (power == null) {
            throw UNKNOWN_POWER.create(name);
        }
        if (!look.isEmpty() && !lookIds(power).contains(look)) {
            throw UNKNOWN_LOOK.create(look);
        }
        Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "players");
        for (ServerPlayer player : players) {
            if (power == Power.NONE) {
                Powers.setPower(player, Power.NONE);
            } else if (Powers.power(player) == power && !look.isEmpty()) {
                Powers.setVariant(player, Variants.get(power, look));
            } else {
                Powers.awaken(player, power, look, false);
                if (!look.isEmpty()) { // (3.39: an operator's choice of look needs no upgrades)
                    com.kolodkingal.enhanced.upgrade.Upgrades.grantLook(player, Variants.get(power, look));
                    Powers.setVariant(player, Variants.get(power, look));
                }
            }
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.enhanced.power.set", players.size(), power.displayName()), true);
        return players.size();
    }

    /** Changes the look of every given player whose hero has that look. */
    private static int look(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String look = StringArgumentType.getString(ctx, "look");
        int changed = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(ctx, "players")) {
            Power power = Powers.power(player);
            if (lookIds(power).contains(look)) {
                Powers.setVariant(player, Variants.get(power, look));
                changed++;
            }
        }
        if (changed == 0) {
            throw UNKNOWN_LOOK.create(look);
        }
        int n = changed;
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.enhanced.look.set", n, look), true);
        return changed;
    }

    /** (3.17) Puts the own skin on, or the suit back on, every given player who has a hero. */
    private static int skin(CommandContext<CommandSourceStack> ctx, boolean own) throws CommandSyntaxException {
        int changed = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(ctx, "players")) {
            if (Powers.power(player).hasPowers()) {
                Powers.setOwnSkin(player, own);
                changed++;
            }
        }
        int n = changed;
        ctx.getSource().sendSuccess(() -> Component.translatable(own ? "commands.enhanced.skin.own" : "commands.enhanced.skin.suit", n), true);
        return changed;
    }

    /** (3.18) Sets the cosmic meter of every Spider-Man among the players (clamped to the meter). */
    private static int cosmic(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int energy = IntegerArgumentType.getInteger(ctx, "energy");
        int changed = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(ctx, "players")) {
            com.kolodkingal.enhanced.power.PowerData data = Powers.get(player);
            if (com.kolodkingal.enhanced.ability.CosmicSpider.hasMeter(data)) {
                com.kolodkingal.enhanced.ability.CosmicSpider.setEnergy(player, data, energy);
                Powers.syncIfDirty(player);
                changed++;
            }
        }
        int n = changed;
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.enhanced.cosmic.set", n, energy), true);
        return changed;
    }

    /** Wakes a boss at the player who runs the command; "force" skips the ritual's own checks. */
    private static int startBoss(CommandContext<CommandSourceStack> ctx, boolean force) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "boss");
        BossKind kind = BossKind.byId(name);
        if (kind == null) {
            throw UNKNOWN_BOSS.create(name);
        }
        Component boss = Component.translatable("entity.enhanced." + kind.id());
        if (!BossFights.start(kind, ctx.getSource().getPlayerOrException(), force)) {
            ctx.getSource().sendFailure(Component.translatable("commands.enhanced.boss.start.failed", boss));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.enhanced.boss.start", boss), true);
        return 1;
    }

    private static int stopBosses(CommandSourceStack source) {
        int running = BossFights.all(source.getServer()).size();
        BossFights.stopAll(source.getServer(), StopReason.COMMAND);
        source.sendSuccess(() -> Component.translatable(running == 0 ? "commands.enhanced.boss.stop.none" : "commands.enhanced.boss.stop"), true);
        return 1;
    }

    private static int listBosses(CommandSourceStack source) {
        List<BossFight> fights = BossFights.all(source.getServer());
        if (fights.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.enhanced.boss.list.none"), false);
            return 0;
        }
        for (BossFight fight : fights) {
            source.sendSuccess(() -> Component.literal(fight.describe()), false);
        }
        return fights.size();
    }

    /** Removes the boss entities left in a ball round a point: what a fight that went wrong leaves behind. */
    private static int cleanupBosses(CommandSourceStack source, Vec3 center, int radius) {
        List<Entity> strays = source.getLevel().getEntities((Entity) null, AABB.ofSize(center, radius * 2.0, radius * 2.0, radius * 2.0),
                entity -> BossFights.isFightEntity(entity) && entity.position().distanceToSqr(center) <= (double) radius * radius);
        strays.forEach(Entity::discard);
        source.sendSuccess(() -> Component.translatable("commands.enhanced.boss.cleanup", strays.size()), true);
        return strays.size();
    }

    private static int listHexes(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var hexes = HexManager.data(level).hexes();
        if (hexes.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.enhanced.hex.none"), false);
            return 0;
        }
        for (Hex hex : hexes) {
            source.sendSuccess(() -> Component.translatable("commands.enhanced.hex.entry", hex.ownerName(),
                    (int) hex.center().x, (int) hex.center().y, (int) hex.center().z, hex.radius(), hex.allowed().size()), false);
        }
        return hexes.size();
    }

    private static int clearHexes(CommandSourceStack source) {
        int n = HexManager.clear(source.getLevel());
        source.sendSuccess(() -> Component.translatable("commands.enhanced.hex.cleared", n), true);
        return n;
    }

    private EnhancedCommand() {
    }
}
