package com.kolodkingal.enhanced.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.config.HologramConfig;
import com.kolodkingal.enhanced.custom.HeroLooks;
import com.kolodkingal.enhanced.hologram.HologramLooks;
import com.kolodkingal.enhanced.hologram.HologramMakerBlock;
import com.kolodkingal.enhanced.hologram.HologramMakerBlockEntity;
import com.kolodkingal.enhanced.hologram.HologramShow;
import com.kolodkingal.enhanced.hologram.HologramSymbols;
import com.kolodkingal.enhanced.hologram.PixelPicture;
import com.kolodkingal.enhanced.hologram.SvgPixels;
import com.kolodkingal.enhanced.ironman.SuitKind;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.registry.ModBlocks;
import com.kolodkingal.enhanced.registry.ModItems;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * The Hologram Maker (3.46): it shows every hero of the mod in every look and suit, every ready-made symbol (each has its
 * drawing and its name), and a player's own picture made from an SVG; it is never used up; any player near a hologram may
 * change it; and what comes from a client is kept within bounds.
 */
public final class HologramTests {
    private static final String BATCH = "holograms";
    private static final String BATCH_OFF = "holograms_off";

    private static String file(String path) {
        try (InputStream in = HologramTests.class.getResourceAsStream(path)) {
            check(in != null, "there is a file " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static HologramShow there(HologramShow show) {
        ByteBuf buf = Unpooled.buffer();
        HologramShow.STREAM_CODEC.encode(buf, show);
        HologramShow back = HologramShow.STREAM_CODEC.decode(buf);
        check(!buf.isReadable(), "every byte is read");
        return back;
    }

    private static PixelPicture cross() {
        return SvgPixels.read("<svg viewBox='0 0 10 10'><rect x='4' width='2' height='10' fill='red'/><path d='M0 4h10v2H0z' fill='#00f'/></svg>", 16);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void everyHeroHasAHologramInEveryLook(GameTestHelper helper) {
        Set<String> refs = new HashSet<>();
        Set<Power> shown = new HashSet<>();
        for (HologramLooks.Hero hero : HologramLooks.heroes()) {
            check(!hero.looks().isEmpty(), "a look for " + hero.name().getString());
            for (HologramLooks.Look look : hero.looks()) {
                shown.add(look.power());
                check(refs.add(look.ref()), "no look twice: " + look.ref());
                HologramShow show = new HologramShow(look.ref(), 100, -1, PixelPicture.EMPTY);
                check(show.equals(show.checked()) && show.look() != null && show.look().ref().equals(look.ref()), "it can be chosen: " + look.ref());
                check(!look.name().getString().isEmpty() && !look.heroName().getString().isEmpty(), "it has a name: " + look.ref());
            }
        }
        for (Power power : Power.values()) {
            if (power.hasPowers() && power != Power.CUSTOM) {
                check(shown.contains(power), "a hologram of " + power);
                for (HeroLooks.Look look : HeroLooks.of(power)) {
                    check(refs.contains(power.getSerializedName() + "/" + look.id()), power + " as " + look.id());
                }
            }
        }
        for (SuitKind suit : SuitKind.values()) {
            check(refs.contains("iron_man/" + suit.id()), "Iron Man's suit " + suit);
        }
        check(HologramShow.FIRST.equals(HologramShow.FIRST.checked()), "a new hologram shows the Sentry");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void everySymbolHasItsDrawingAndItsName(GameTestHelper helper) {
        JsonObject en = JsonParser.parseString(file("/assets/enhanced/lang/en_us.json")).getAsJsonObject();
        JsonObject he = JsonParser.parseString(file("/assets/enhanced/lang/he_il.json")).getAsJsonObject();
        check(HologramSymbols.ALL.size() >= 70 && new HashSet<>(HologramSymbols.ALL).size() == HologramSymbols.ALL.size(), "the symbols, each once");
        Set<PixelPicture> different = new HashSet<>();
        for (String id : HologramSymbols.ALL) {
            PixelPicture picture = SvgPixels.read(file("/assets/enhanced/hologram_symbols/" + id + ".svg"), HologramSymbols.SIDE);
            check(picture != null && !picture.isEmpty(), "the symbol " + id + " is drawn");
            check(different.add(picture), "no other symbol looks like " + id);
            String key = "hologram.enhanced.symbol." + id;
            check(en.has(key) && he.has(key), "its name in both languages: " + key);
            check(new HologramShow(HologramShow.SYMBOL + id, 100, 0xFF0000, PixelPicture.EMPTY).checked() != null, "it can be chosen: " + id);
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void anSvgBecomesPixels(GameTestHelper helper) {
        PixelPicture cross = cross();
        check(cross != null && cross.width() == 16 && cross.height() == 16, "its longer side is as asked: " + cross);
        check(cross.argb(8, 1) == 0xFFFF0000 && cross.argb(1, 8) == 0xFF0000FF && cross.argb(8, 8) == 0xFF0000FF, "the colours, the later on top");
        check(!cross.filled(0, 0) && !cross.filled(15, 15), "empty where nothing is drawn");
        PixelPicture turned = SvgPixels.read("<?xml version='1.0'?><svg xmlns='http://www.w3.org/2000/svg' width='20' height='10'><style>.a{fill:#0f0}</style>"
                + "<path d='M0 0h2v10h-2z' fill='blue'/><g transform='translate(10 0)'><circle class='a' cx='5' cy='5' r='5'/></g></svg>", 32);
        check(turned != null && turned.argb(24, 8) == 0xFF00FF00 && turned.argb(0, 8) == 0xFF0000FF && !turned.filled(8, 8), "a group moved, a class's colour");
        for (String bad : List.of("", "hello", "<svg", "<html></html>", "<svg viewBox='0 0 1 1'/>",
                "<!DOCTYPE svg [<!ENTITY a SYSTEM 'file:///etc/hostname'>]><svg viewBox='0 0 9 9'><text>&a;</text></svg>")) {
            PixelPicture none = SvgPixels.read(bad, 32);
            check(none == null || none.isEmpty(), "no picture from: " + bad);
        }
        int[] many = new int[64 * 64];
        for (int i = 0; i < many.length; i++) {
            many[i] = 0xFF000000 | i * 4001;
        }
        PixelPicture few = PixelPicture.of(64, 64, many);
        check(few.palette().length <= PixelPicture.MAX_COLORS && PixelPicture.checked(64, 64, few.palette(), few.pixels()) != null,
                "thousands of colours are brought together: " + few.palette().length);
        helper.succeed();
    }

    /** 3.47: a drawing as sharp as it is, which travels and is saved small. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void anSvgStaysAsSharpAsItIs(GameTestHelper helper) {
        PixelPicture.Raw raw = SvgPixels.sharp("<svg viewBox='0 0 10 5'><rect width='5' height='5' fill='#f00'/><circle cx='7.5' cy='2.5' r='2.5' fill='#0000ff'/></svg>");
        check(raw != null && raw.width() == PixelPicture.SHARP_SIDE && raw.height() == PixelPicture.SHARP_SIDE / 2, "as fine as can be: " + raw);
        PixelPicture sharp = PixelPicture.sharp(raw);
        check(sharp != null && sharp.sharp() && sharp.width() == PixelPicture.SHARP_SIDE, "nothing is lost: " + sharp);
        check(sharp.argb(100, 100) == 0xFFFF0000 && sharp.argb(384, 128) == 0xFF0000FF && sharp.argb(511, 0) == 0, "its colours");
        boolean soft = false;
        for (int c : sharp.argb()) {
            soft |= c >>> 24 > 40 && c >>> 24 < 215;
        }
        check(soft, "smooth edges");
        HologramShow show = new HologramShow(HologramShow.PICTURE, 100, 0x12AB34, sharp);
        check(there(show).equals(show) && show.equals(show.checked()), "it travels whole");
        check(sharp.in(0xFFFFFF).sharp() && !sharp.in(0x00FF00).equals(sharp), "in another colour");
        PixelPicture.Raw small = raw.scaled(32);
        check(small.width() == 32 && small.height() == 16 && PixelPicture.of(32, 16, small.argb()).argb(4, 4) == 0xFFFF0000, "and made into pixels");
        PixelPicture.Raw clean = sharp.raw().pixelated(30);
        for (int c : PixelPicture.of(clean.width(), clean.height(), clean.argb()).argb()) {
            check(c == 0 || c == 0xFFFF0000 || c == 0xFF0000FF, "of its own colours only: " + Integer.toHexString(c));
        }

        int[] noise = new int[512 * 512];
        java.util.Random random = new java.util.Random(1);
        for (int i = 0; i < noise.length; i++) {
            noise[i] = 0xFF000000 | random.nextInt(0x1000000);
        }
        PixelPicture photo = PixelPicture.sharp(new PixelPicture.Raw(512, 512, noise));
        check(photo != null && photo.packed().length <= PixelPicture.MAX_PACKED && photo.width() >= 64, "the worst is made smaller until it fits: " + photo);
        check(PixelPicture.unpacked(512, 512, new int[1], new byte[20]) == null && PixelPicture.unpacked(513, 1, new int[1], sharp.packed()) == null
                && PixelPicture.unpacked(512, 256, new int[0], sharp.packed()) == null, "what is broken is not read");

        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(at, ModBlocks.HOLOGRAM_MAKER.get().defaultBlockState());
        HologramMakerBlockEntity hologram = (HologramMakerBlockEntity) helper.getLevel().getBlockEntity(at);
        hologram.setShow(show);
        HologramMakerBlockEntity again = new HologramMakerBlockEntity(at, hologram.getBlockState());
        again.loadWithComponents(hologram.saveWithoutMetadata(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        check(again.show().equals(show), "it is saved: " + again.show());
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void whatAPlayerSendsIsKeptWithinBounds(GameTestHelper helper) {
        HologramShow own = new HologramShow(HologramShow.PICTURE, 250, 0x12AB34, cross());
        check(there(own).equals(own) && own.equals(own.checked()), "a picture travels whole");
        check(there(HologramShow.FIRST).equals(HologramShow.FIRST), "a hero too");
        HologramShow big = there(new HologramShow("thor/" + HologramLooks.of(Power.THOR).get(0).id(), 100_000, -7, cross())).checked();
        check(big != null && big.size() == HologramShow.MAX_SIZE && big.tint() == -1 && big.picture().isEmpty(), "too big becomes the biggest: " + big);
        check(HologramShow.FIRST.withSize(-5).checked().size() == HologramShow.MIN_SIZE, "too small becomes the smallest");
        for (String bad : List.of("", "/", "thor", "thor/nobody", "nobody/mcu", "custom/mcu", "none/mcu", "symbol/", "symbol/nothing", HologramShow.PICTURE)) {
            check(new HologramShow(bad, 100, -1, PixelPicture.EMPTY).checked() == null, "nothing goes by the name '" + bad + "'");
        }
        check(PixelPicture.checked(2, 2, new int[] {1}, new byte[] {0, 1, 2, 0}) == null, "a colour that is not there");
        check(PixelPicture.checked(65, 1, new int[0], new byte[65]) == null && PixelPicture.checked(2, 2, new int[0], new byte[3]) == null, "a wrong size");
        ByteBuf buf = Unpooled.buffer();
        HologramShow.STREAM_CODEC.encode(buf, new HologramShow(HologramShow.PICTURE, 100, -1, new PixelPicture(200, 200, new int[0], new byte[40_000])));
        boolean refused = false;
        try {
            HologramShow.STREAM_CODEC.decode(buf);
        } catch (RuntimeException e) {
            refused = true;
        }
        check(refused, "a picture too big is not read");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theMakerIsNeverUsedUpAndAnyPlayerChangesAHologram(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer a = f.player(5.5, FLOOR, 5.5);
        ServerPlayer b = f.player(6.5, FLOOR, 7.5);
        ItemStack maker = new ItemStack(ModItems.HOLOGRAM_MAKER.get());
        a.setItemInHand(InteractionHand.MAIN_HAND, maker);
        List<BlockPos> placed = new ArrayList<>();
        for (int x = 7; x <= 8; x++) {
            BlockPos on = helper.absolutePos(new BlockPos(x, (int) FLOOR - 1, 5));
            a.gameMode.useItemOn(a, level, a.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(on).add(0.0, 0.5, 0.0), Direction.UP, on, false));
            check(level.getBlockState(on.above()).is(ModBlocks.HOLOGRAM_MAKER.get()), "a hologram is put down");
            check(a.getMainHandItem().is(ModItems.HOLOGRAM_MAKER.get()) && a.getMainHandItem().getCount() == 1, "the maker is kept: " + a.getMainHandItem());
            placed.add(on.above());
        }
        BlockPos at = placed.get(0);
        HologramMakerBlockEntity hologram = (HologramMakerBlockEntity) level.getBlockEntity(at);
        check(hologram.show().equals(HologramShow.FIRST), "it shows the Sentry first");
        HologramShow hulkbuster = new HologramShow("iron_man/" + SuitKind.HULKBUSTER.id(), 300, -1, PixelPicture.EMPTY);
        HologramMakerBlock.choose(b, at, hulkbuster);
        check(hologram.show().equals(hulkbuster), "another player chooses what it shows: " + hologram.show());
        HologramShow picture = new HologramShow(HologramShow.PICTURE, 50, -1, cross());
        HologramMakerBlock.choose(a, at, picture);
        check(hologram.show().equals(picture), "a picture of one's own");
        HologramMakerBlock.choose(a, at, new HologramShow("nobody/mcu", 100, -1, PixelPicture.EMPTY));
        check(hologram.show().equals(picture), "nonsense changes nothing");
        HologramMakerBlockEntity again = new HologramMakerBlockEntity(at, level.getBlockState(at));
        again.loadWithComponents(hologram.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        check(again.show().equals(picture), "it is saved: " + again.show());
        b.teleportTo(b.getX() + 14.0, b.getY(), b.getZ());
        HologramMakerBlock.choose(b, at, hulkbuster);
        check(hologram.show().equals(picture), "from far away nobody changes it");
        for (BlockPos pos : placed) {
            check(Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos)).isEmpty(), "broken, it leaves nothing");
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theMakerAndTheCaseCanBeCrafted(GameTestHelper helper) {
        for (String id : List.of("hologram_maker", "hologram_maker_from_sentry_hologram", "tech_case")) {
            var made = id.equals("tech_case") ? ModBlocks.TECH_CASE.get().asItem() : ModItems.HOLOGRAM_MAKER.get();
            var holder = helper.getLevel().getRecipeManager().byKey(Enhanced.id(id)).orElse(null);
            check(holder != null && holder.value() instanceof CraftingRecipe, "a recipe for " + id);
            CraftingRecipe recipe = (CraftingRecipe) holder.value();
            check(recipe.getResultItem(helper.getLevel().registryAccess()).is(made), "it makes " + id);
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH_OFF)
    public static void aServerCanAllowNoPicturesOfPlayersOwn(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        f.config(HologramConfig.OWN_PICTURES, false);
        ServerPlayer a = f.player(5.5, FLOOR, 5.5);
        BlockPos at = helper.absolutePos(new BlockPos(7, (int) FLOOR, 5));
        level.setBlock(at, ModBlocks.HOLOGRAM_MAKER.get().defaultBlockState(), Block.UPDATE_ALL);
        HologramMakerBlockEntity hologram = (HologramMakerBlockEntity) level.getBlockEntity(at);
        HologramMakerBlock.choose(a, at, new HologramShow(HologramShow.PICTURE, 100, -1, cross()));
        check(hologram.show().equals(HologramShow.FIRST), "no picture of one's own");
        HologramShow symbol = new HologramShow(HologramShow.SYMBOL + HologramSymbols.ALL.get(0), 100, -1, PixelPicture.EMPTY);
        HologramMakerBlock.choose(a, at, symbol);
        check(hologram.show().equals(symbol), "a ready-made symbol is fine");
        helper.succeed();
    }

    private HologramTests() {
    }
}
