package com.kolodkingal.enhanced.power;

import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.config.CustomHeroConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.custom.HeroKit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Per-player power state. Attached to every player, saved with the player, kept on death and synced to every
 * client that can see the player (other clients need it to draw suits, beams and shields).
 */
public final class PowerData {
    public static final int ABILITIES = 5;

    // ---- persisted ----
    private Power power = Power.NONE;
    /** Magneto: magnetic shield toggle. */
    private boolean magneticShield;
    /** Magneto: shards left from the last melted iron item. */
    private int ironCharge;
    /** Quicksilver: Quicksilver Time is on (the world around him is slowed, whether he runs or not). */
    private boolean quicksilverTime;
    /** Quicksilver: Super Speed is on (only he is fast, the world isn't slowed); never with Quicksilver Time. */
    private boolean superSpeed;
    /** Quicksilver: run up walls and across water while he runs (in Quicksilver Time or Super Speed). */
    private boolean wallRun = true;
    /** Quicksilver: his Walkman plays the theme during Quicksilver Time. */
    private boolean walkman = true;
    /** Vision: intangible, passing through walls (saved, so he can't log back in stuck inside a wall). */
    private boolean visionPhased;
    /** Vision: human disguise from WandaVision. */
    private boolean disguise;
    /** The hero's current look (see {@link Variants}); empty means the default one. */
    private String variant = "";
    /**
     * (3.17) The player wears his own Minecraft skin instead of the hero's suit: his choice, whatever the hero (built-in or
     * custom), kept when he becomes another. Saved and synced, so everyone sees it; nothing but the drawing reads it.
     */
    private boolean ownSkin;
    /** On/off states of the newer heroes, one bit per {@link Toggle}. */
    private int toggles;
    /** Loki: the creature he has shapeshifted into (an entity type id), or empty. */
    private String form = "";
    /** (3.23) Rogue: the powers she has absorbed and the one on her keys ({@code rogue.RogueState}); saved and synced. */
    private String rogue = "";
    /** (3.37) The Sentry: how long the Void still has him ({@code sentry.SentryVoid}); saved and synced. */
    private VoidMeter voidMeter = VoidMeter.EMPTY;
    /** (3.37) The game time the Void lets him go at, as the clients count it down (0: it has not got him). */
    private long voidEnds;
    /** (3.44) The Sentry's full potential, as the clients are told of it. */
    private boolean fullPotential;

    /**
     * (3.37) The Sentry's Void (3.40: it comes when he is almost dead; the meter that filled is gone).
     *
     * @param ticks how long the Void still has him (0: he is himself)
     * @param freed (3.44) the telepath (his UUID) who set his mind free, or "": he is not ({@code sentry.SentryPotential})
     */
    public record VoidMeter(int ticks, String freed) {
        public static final VoidMeter EMPTY = new VoidMeter(0, "");
        static final Codec<VoidMeter> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("ticks", 0).forGetter(VoidMeter::ticks),
                Codec.STRING.optionalFieldOf("freed", "").forGetter(VoidMeter::freed)).apply(i, VoidMeter::new));
    }

    // ---- runtime (synced, not saved) ----
    private boolean beamActive;
    /** Scarlet Witch: B is held and the Chaos Shield is forming or up (see {@link #chaosShieldUp}). */
    private boolean chaosShieldActive;
    /** Chaos Shield: game time B was pressed, game time the shield is complete, and the strength it has left. */
    private long shieldStart;
    private long shieldFormedAt;
    private float shieldStrength;
    private boolean shrapnelActive;
    private boolean flying;
    /** Quicksilver Time is slowing the world around him right now (it is on and he is not a spectator). */
    private boolean slowMo;
    /** Entity currently held with telekinesis, or -1. */
    private int heldEntityId = -1;
    /** Thor: Mjolnir while it is thrown and flying, or -1. */
    private int hammerEntityId = -1;
    /** Momentary states, one bit per {@link Live}: the first 64 states (3.0-3.7). */
    private long live;
    /** 3.8: the momentary states from the 65th on ({@link Live#word} 1): two words since 3.8, room for 128. */
    private long liveHigh;
    /** Game time at which each ability (index 1-5) is ready again. */
    private final long[] cooldownUntil = new long[ABILITIES + 1];

    private boolean dirty;

    // ---- transient (3.4): a custom hero's kit, installed by Powers.get from his definition ----
    @Nullable
    private HeroKit kit;

    public static final Codec<PowerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Power.CODEC.optionalFieldOf("power", Power.NONE).forGetter(d -> d.power),
            Codec.BOOL.optionalFieldOf("magnetic_shield", false).forGetter(d -> d.magneticShield),
            Codec.INT.optionalFieldOf("iron_charge", 0).forGetter(d -> d.ironCharge),
            // A new key: the old "quicksilver_time" meant "sprinting starts it" and was on for everyone.
            Codec.BOOL.optionalFieldOf("quicksilver_time_on", false).forGetter(d -> d.quicksilverTime),
            Codec.BOOL.optionalFieldOf("super_speed_on", false).forGetter(d -> d.superSpeed),
            Codec.BOOL.optionalFieldOf("wall_run", true).forGetter(d -> d.wallRun),
            Codec.BOOL.optionalFieldOf("walkman", true).forGetter(d -> d.walkman),
            Codec.BOOL.optionalFieldOf("vision_phased", false).forGetter(d -> d.visionPhased),
            // (3.17: Vision's Density is gone; the field stays in the saved form so an older save still reads, and is never set)
            Codec.BOOL.optionalFieldOf("dense", false).forGetter(d -> false),
            Codec.BOOL.optionalFieldOf("disguise", false).forGetter(d -> d.disguise),
            Codec.STRING.optionalFieldOf("variant", "").forGetter(d -> d.variant),
            Codec.INT.optionalFieldOf("toggles", 0).forGetter(d -> d.toggles),
            Codec.STRING.optionalFieldOf("form", "").forGetter(d -> d.form),
            Codec.BOOL.optionalFieldOf("own_skin", false).forGetter(d -> d.ownSkin),
            Codec.STRING.optionalFieldOf("rogue", "").forGetter(d -> d.rogue),
            VoidMeter.CODEC.optionalFieldOf("void_meter", VoidMeter.EMPTY).forGetter(d -> d.voidMeter)
    ).apply(i, (power, shield, iron, qsTime, superSpeed, wallRun, walkman, phased, dense, disguise, variant, toggles, form, ownSkin, rogue, voidMeter) -> {
        PowerData d = new PowerData();
        d.power = power;
        d.magneticShield = shield;
        d.ironCharge = iron;
        d.quicksilverTime = qsTime;
        d.superSpeed = superSpeed;
        d.wallRun = wallRun;
        d.walkman = walkman;
        d.visionPhased = phased;
        d.disguise = disguise;
        d.variant = variant;
        d.toggles = toggles;
        d.form = form;
        d.ownSkin = ownSkin;
        d.rogue = rogue;
        d.voidMeter = voidMeter;
        d.fullPotential = !voidMeter.freed.isEmpty();
        return d;
    }));

    public static final StreamCodec<RegistryFriendlyByteBuf, PowerData> STREAM_CODEC = StreamCodec.of(
            (buf, d) -> d.write(buf), PowerData::read);

    private void write(ByteBuf buf) {
        ByteBufCodecs.VAR_INT.encode(buf, power.ordinal());
        int flags = (magneticShield ? 1 : 0) | (beamActive ? 2 : 0)
                | (chaosShieldActive ? 4 : 0) | (shrapnelActive ? 8 : 0) | (flying ? 16 : 0)
                | (quicksilverTime ? 32 : 0) | (wallRun ? 64 : 0) | (walkman ? 128 : 0) | (slowMo ? 256 : 0)
                | (visionPhased ? 512 : 0) | (disguise ? 2048 : 0) | (superSpeed ? 4096 : 0) | (ownSkin ? 8192 : 0) | (fullPotential ? 16384 : 0);
        ByteBufCodecs.VAR_INT.encode(buf, flags);
        if (chaosShieldActive) {
            ByteBufCodecs.VAR_LONG.encode(buf, shieldStart);
            ByteBufCodecs.VAR_LONG.encode(buf, shieldFormedAt);
            ByteBufCodecs.FLOAT.encode(buf, shieldStrength);
        }
        ByteBufCodecs.VAR_INT.encode(buf, ironCharge);
        ByteBufCodecs.VAR_INT.encode(buf, heldEntityId + 1);
        ByteBufCodecs.VAR_INT.encode(buf, hammerEntityId + 1);
        ByteBufCodecs.stringUtf8(64).encode(buf, variant);
        ByteBufCodecs.VAR_INT.encode(buf, toggles);
        ByteBufCodecs.VAR_LONG.encode(buf, live);
        ByteBufCodecs.VAR_LONG.encode(buf, liveHigh);
        ByteBufCodecs.stringUtf8(256).encode(buf, form);
        ByteBufCodecs.stringUtf8(4096).encode(buf, rogue);
        ByteBufCodecs.VAR_LONG.encode(buf, voidEnds);
        for (int i = 1; i <= ABILITIES; i++) {
            ByteBufCodecs.VAR_LONG.encode(buf, cooldownUntil[i]);
        }
    }

    private static PowerData read(ByteBuf buf) {
        PowerData d = new PowerData();
        Power[] values = Power.values();
        int ordinal = ByteBufCodecs.VAR_INT.decode(buf);
        d.power = ordinal >= 0 && ordinal < values.length ? values[ordinal] : Power.NONE;
        int flags = ByteBufCodecs.VAR_INT.decode(buf);
        d.magneticShield = (flags & 1) != 0;
        d.beamActive = (flags & 2) != 0;
        d.chaosShieldActive = (flags & 4) != 0;
        d.shrapnelActive = (flags & 8) != 0;
        d.flying = (flags & 16) != 0;
        d.quicksilverTime = (flags & 32) != 0;
        d.wallRun = (flags & 64) != 0;
        d.walkman = (flags & 128) != 0;
        d.slowMo = (flags & 256) != 0;
        d.visionPhased = (flags & 512) != 0;
        d.disguise = (flags & 2048) != 0;
        d.superSpeed = (flags & 4096) != 0;
        d.ownSkin = (flags & 8192) != 0;
        d.fullPotential = (flags & 16384) != 0;
        if (d.chaosShieldActive) {
            d.shieldStart = ByteBufCodecs.VAR_LONG.decode(buf);
            d.shieldFormedAt = ByteBufCodecs.VAR_LONG.decode(buf);
            d.shieldStrength = ByteBufCodecs.FLOAT.decode(buf);
        }
        d.ironCharge = ByteBufCodecs.VAR_INT.decode(buf);
        d.heldEntityId = ByteBufCodecs.VAR_INT.decode(buf) - 1;
        d.hammerEntityId = ByteBufCodecs.VAR_INT.decode(buf) - 1;
        d.variant = ByteBufCodecs.stringUtf8(64).decode(buf);
        d.toggles = ByteBufCodecs.VAR_INT.decode(buf);
        d.live = ByteBufCodecs.VAR_LONG.decode(buf);
        d.liveHigh = ByteBufCodecs.VAR_LONG.decode(buf);
        d.form = ByteBufCodecs.stringUtf8(256).decode(buf);
        d.rogue = ByteBufCodecs.stringUtf8(4096).decode(buf);
        d.voidEnds = ByteBufCodecs.VAR_LONG.decode(buf);
        for (int i = 1; i <= ABILITIES; i++) {
            d.cooldownUntil[i] = ByteBufCodecs.VAR_LONG.decode(buf);
        }
        return d;
    }

    // ---- accessors ----

    public Power power() {
        return power;
    }

    /** Sets the power and resets everything that belonged to the old one. Use {@link Powers#setPower} from game code. */
    void setPowerRaw(Power power) {
        this.power = power;
        this.magneticShield = false;
        this.ironCharge = power == Power.JIM_HAMMOND ? com.kolodkingal.enhanced.ability.JimSolar.capacity() : 0; // (Jim starts full)
        this.quicksilverTime = false;
        this.superSpeed = false;
        this.wallRun = true;
        this.walkman = true;
        this.slowMo = false;
        this.visionPhased = false;
        this.disguise = false;
        this.variant = "";
        this.toggles = Toggle.defaults(power);
        this.live = 0;
        this.liveHigh = 0;
        this.form = "";
        this.rogue = "";
        this.voidMeter = VoidMeter.EMPTY;
        this.voidEnds = 0L;
        this.fullPotential = false;
        this.hammerEntityId = -1;
        this.beamActive = false;
        this.chaosShieldActive = false;
        this.shieldStart = 0L;
        this.shieldFormedAt = 0L;
        this.shieldStrength = 0F;
        this.shrapnelActive = false;
        this.heldEntityId = -1;
        this.kit = null;
        java.util.Arrays.fill(cooldownUntil, 0L);
        dirty = true;
    }

    // ---- the abilities of the built-in heroes, for them and for a custom hero (3.4) ----

    /** A custom hero's kit (null for every other power, and before {@code Powers.get} installs it). */
    @Nullable
    public HeroKit kit() {
        return kit;
    }

    /** Installs a custom hero's kit (by {@code Powers.get}, both sides; it is never saved nor synced). */
    public void setKit(@Nullable HeroKit kit) {
        this.kit = kit;
    }

    /**
     * Whether this player has the hero ability: the hero himself always ({@code power == a.hero}), a custom hero when
     * he picked it. What a hero's code asks where it used to ask "is he this hero?" about one of his abilities.
     */
    public boolean has(HeroAbility a) {
        // (3.6: a custom hero in the Hulk's Human Form has none of his rows but the Transform that ends it; 3.8: Red
        // Hulk's Transform ends it too.)
        // (3.18.1: Billy the Demiurge, with another witch's or sorcerer's magic on his keys (Magic Types), has that hero's
        // abilities in place of his own: com.kolodkingal.enhanced.ability.Demiurge.borrowed)
        Power borrowed = borrowed();
        if (borrowed != Power.NONE) {
            // (3.23: Rogue has the absorbed hero's abilities, but for those she can never take: RogueRules.takes)
            return a.hero == borrowed && (power != Power.ROGUE || com.kolodkingal.enhanced.rogue.RogueRules.takes(a));
        }
        // (3.19: Ultimate Wanda takes over bodies as Professor X does and reads minds as the Phoenix does)
        if ((a == HeroAbility.XAVIER_TAKE_OVER || a == HeroAbility.PHOENIX_MIND)
                && com.kolodkingal.enhanced.ability.UltimateWanda.herself(this)) {
            return true;
        }
        // (3.26: the Human Torch's fire is the first Human Torch's: his beam, his fireballs, his immunity and his burning body
        // are Jim Hammond's code, run for him: com.kolodkingal.enhanced.fantastic.TorchAbilities)
        if (power == Power.HUMAN_TORCH && com.kolodkingal.enhanced.fantastic.TorchAbilities.borrows(a)) {
            return true;
        }
        // (3.34.5: and a custom hero with one of the Human Torch's fires has the part of Jim Hammond's it runs on)
        if (power == Power.CUSTOM && kit != null && !kit.has(a)) {
            HeroAbility lender = com.kolodkingal.enhanced.fantastic.TorchAbilities.lender(a);
            return lender != null && kit.has(lender) && !toggle(Toggle.HUMAN_FORM);
        }
        return power == a.hero || power == Power.CUSTOM && kit != null && kit.has(a)
                && (a == HeroAbility.HULK_TRANSFORM || a == HeroAbility.RED_HULK_TRANSFORM
                || !toggle(Toggle.HUMAN_FORM));
    }

    /**
     * (3.18.1) The witch or sorcerer whose magic Billy the Demiurge has taken on (Magic Types), or {@link Power#NONE}: read
     * from the synced state alone (his power, {@link Live#BILLY_DEMIURGE} and the magic type in {@link #ironCharge}), so both
     * sides agree.
     */
    public Power borrowed() {
        if (power == Power.ROGUE) {
            return com.kolodkingal.enhanced.rogue.RogueState.active(this); // (3.23: the power Rogue has put on her keys)
        }
        return com.kolodkingal.enhanced.ability.Demiurge.borrowed(this);
    }

    /** Whether any of this built-in hero's upkeep runs for the player: he is the hero, or a custom hero with one of his abilities. */
    public boolean acts(Power hero) {
        return power == hero || power == Power.CUSTOM && kit != null && kit.acts(hero)
                || (power == Power.BILLY || power == Power.ROGUE) && hero != Power.NONE && borrowed() == hero;
    }

    /**
     * The cooldown slot (1-5) of a hero ability: its home key for the hero, its column for a custom hero, 0 for none.
     * 3.5: while a custom hero's key is being pressed ({@link #pressing}) and that key holds the ability, that key: an
     * ability on two keys (its main on one, its variant row on another) waits on the key that was used.
     */
    public int slot(HeroAbility a) {
        if (a == HeroAbility.XAVIER_TAKE_OVER && com.kolodkingal.enhanced.ability.UltimateWanda.herself(this)) {
            return 3; // (3.19: her V takes a body and brings her back)
        }
        if (power == a.hero || a.hero != Power.NONE && borrowed() == a.hero
                || power == Power.HUMAN_TORCH && com.kolodkingal.enhanced.fantastic.TorchAbilities.borrows(a)) {
            return a.home >= 1 && a.home <= ABILITIES ? a.home : 0;
        }
        if (power != Power.CUSTOM || kit == null) {
            return 0;
        }
        HeroAbility lender = com.kolodkingal.enhanced.fantastic.TorchAbilities.lender(a); // (3.34.5: see has)
        if (pressColumn > 0) {
            HeroKit.Binding b = kit.binding(pressColumn, pressSneak);
            if (b != null && (b.ability() == a || lender != null && b.ability() == lender)) {
                return pressColumn;
            }
        }
        return lender != null && !kit.has(a) ? kit.column(lender) : kit.column(a);
    }

    /** 3.5: the custom hero's key being pressed (1-5, with Sneak or not), or 0 when none is; never saved nor synced. */
    private int pressColumn;
    private boolean pressSneak;

    /** 3.5: the custom hero's router says which key it is pressing ({@code column} 0: none any more). */
    public void pressing(int column, boolean sneak) {
        pressColumn = column;
        pressSneak = sneak;
    }

    /**
     * Starts the cooldown of a hero ability: on the hero's home key, unchanged; on a custom hero's column, times his
     * strength's factor ({@code HeroKit.cooldownFactor}) and {@code custom_hero.cooldownScale}. Nothing when the ability
     * is on no key.
     */
    public void startCooldown(HeroAbility a, long gameTime, int ticks) {
        int slot = slot(a);
        if (slot == 0) {
            return;
        }
        if (power == Power.CUSTOM && kit != null) {
            double scale = EnhancedConfig.SPEC.isLoaded() ? CustomHeroConfig.COOLDOWN_SCALE.get() : 1.0;
            ticks = Math.max(0, Math.round(ticks * kit.cooldownFactor(a) * (float) scale));
        }
        startCooldown(slot, gameTime, ticks);
    }

    /** Whether a hero ability's cooldown has run out (an ability on no key is always ready). */
    public boolean isReady(HeroAbility a, long gameTime) {
        int slot = slot(a);
        return slot == 0 || isReady(slot, gameTime);
    }

    /** How much of a hero's body (health, armour, speed...) a body ability gives: 1 for the hero, the strength's for a custom. */
    public float bodyScale(HeroAbility a) {
        return power == Power.CUSTOM && kit != null ? kit.bodyFactor(a) : 1.0F;
    }

    // ---- what the custom hero's key router compares before and after a key (3.4) ----

    /** The toggles, as their bits. */
    public int toggleBits() {
        return toggles;
    }

    /**
     * The momentary states, as their bits: the low word (the first 64 states). Since 3.8 the states fill two words:
     * compare {@link #liveBitsHigh} too, and use {@link #is}/{@link #set} for one state.
     */
    public long liveBits() {
        return live;
    }

    /** 3.8: the high word of the momentary states (the 65th state on). */
    public long liveBitsHigh() {
        return liveHigh;
    }

    /** The synced on/off flags (beam, shields, shrapnel, Quicksilver's and Vision's switches...), as bits. */
    public int flagBits() {
        return (magneticShield ? 1 : 0) | (beamActive ? 2 : 0) | (chaosShieldActive ? 4 : 0) | (shrapnelActive ? 8 : 0)
                | (quicksilverTime ? 32 : 0) | (wallRun ? 64 : 0) | (walkman ? 128 : 0) | (slowMo ? 256 : 0)
                | (visionPhased ? 512 : 0) | (disguise ? 2048 : 0) | (superSpeed ? 4096 : 0)
                | (heldEntityId >= 0 ? 8192 : 0) | (hammerEntityId >= 0 ? 16384 : 0) | (form.isEmpty() ? 0 : 32768);
    }

    public boolean magneticShield() {
        return magneticShield;
    }

    public void setMagneticShield(boolean v) {
        if (magneticShield != v) {
            magneticShield = v;
            dirty = true;
        }
    }

    public int ironCharge() {
        return ironCharge;
    }

    public void setIronCharge(int v) {
        if (ironCharge != v) {
            ironCharge = v;
            dirty = true;
        }
    }

    public boolean quicksilverTime() {
        return quicksilverTime;
    }

    public void setQuicksilverTime(boolean v) {
        if (quicksilverTime != v) {
            quicksilverTime = v;
            dirty = true;
        }
    }

    public boolean superSpeed() {
        return superSpeed;
    }

    public void setSuperSpeed(boolean v) {
        if (superSpeed != v) {
            superSpeed = v;
            dirty = true;
        }
    }

    public boolean wallRun() {
        return wallRun;
    }

    public void setWallRun(boolean v) {
        if (wallRun != v) {
            wallRun = v;
            dirty = true;
        }
    }

    public boolean walkman() {
        return walkman;
    }

    public void setWalkman(boolean v) {
        if (walkman != v) {
            walkman = v;
            dirty = true;
        }
    }

    public boolean slowMo() {
        return slowMo;
    }

    public void setSlowMo(boolean v) {
        if (slowMo != v) {
            slowMo = v;
            dirty = true;
        }
    }

    public boolean visionPhased() {
        return visionPhased;
    }

    public void setVisionPhased(boolean v) {
        if (visionPhased != v) {
            visionPhased = v;
            dirty = true;
        }
    }

    public boolean disguise() {
        return disguise;
    }

    public void setDisguise(boolean v) {
        if (disguise != v) {
            disguise = v;
            dirty = true;
        }
    }

    /** The id of the hero's current look; empty for the default. Use {@link Variants#current} for the look itself. */
    public String variant() {
        return variant;
    }

    /** Changes the look. Use {@link Powers#setVariant} from game code, which also sends the change to the player. */
    void setVariantRaw(String v) {
        if (!variant.equals(v)) {
            variant = v;
            dirty = true;
        }
    }

    /** (3.17) Whether the player wears his own skin instead of the hero's suit (his choice, for every hero). */
    public boolean ownSkin() {
        return ownSkin;
    }

    /** (3.17) Changes the choice of skin. Use {@link Powers#setOwnSkin} from game code, which also sends the change. */
    void setOwnSkinRaw(boolean v) {
        if (ownSkin != v) {
            ownSkin = v;
            dirty = true;
        }
    }

    public boolean toggle(Toggle toggle) {
        return (toggles & toggle.bit()) != 0;
    }

    public void setToggle(Toggle toggle, boolean on) {
        int updated = on ? toggles | toggle.bit() : toggles & ~toggle.bit();
        if (updated != toggles) {
            toggles = updated;
            dirty = true;
        }
    }

    /**
     * 3.4: a custom hero becomes a new definition: every toggle off, then those its kit starts with on
     * ({@code HeroKit.defaultToggles}), as {@link Powers#setPower} starts a built-in hero with his.
     */
    public void resetToggles(java.util.Set<Toggle> on) {
        int updated = 0;
        for (Toggle t : on) {
            updated |= t.bit();
        }
        if (updated != toggles) {
            toggles = updated;
            dirty = true;
        }
    }

    public boolean is(Live state) {
        return ((state.word() == 0 ? live : liveHigh) & state.mask()) != 0;
    }

    /** Sets or clears one momentary state, in whichever of the two words it sits (3.8). */
    public void set(Live state, boolean on) {
        long word = state.word() == 0 ? live : liveHigh;
        long updated = on ? word | state.mask() : word & ~state.mask();
        if (updated != word) {
            if (state.word() == 0) {
                live = updated;
            } else {
                liveHigh = updated;
            }
            dirty = true;
        }
    }

    /** Loki's shapeshifted form (an entity type id, or another player: see {@link LokiForm}), or empty for his own body. */
    public String form() {
        return form;
    }

    /** (3.23) Rogue's absorbed powers, as {@code rogue.RogueState} writes them ("" for anyone else). */
    public String rogue() {
        return rogue;
    }

    public void setRogue(String v) {
        if (!rogue.equals(v)) {
            rogue = v;
            dirty = true;
        }
    }

    /** (3.37) How long the Void still has him, in ticks (the server's; the clients count to {@link #voidEnds}). */
    public int voidTicks() {
        return voidMeter.ticks;
    }

    /** (3.37) The game time at which the Void lets him go, or 0. */
    public long voidEnds() {
        return voidEnds;
    }

    /** (3.37) Whether the Void has him now (both sides). */
    public boolean isVoid() {
        return voidEnds != 0L || voidMeter.ticks > 0;
    }

    /** (3.37) Gives him to the Void for so long (0: he is himself); the clients hear of it when its end changes. */
    public void setVoid(int ticks, long now) {
        long ends = ticks > 0 ? now + ticks : 0L;
        if (ends != voidEnds) {
            dirty = true;
        }
        voidMeter = new VoidMeter(ticks, voidMeter.freed);
        voidEnds = ends;
    }

    /** (3.44) Whether a telepath has set the Sentry's mind free, and he has his full potential (both sides). */
    public boolean fullPotential() {
        return fullPotential;
    }

    /** (3.44) The telepath who set him free (a UUID), or "" (the server's). */
    public String freedBy() {
        return voidMeter.freed;
    }

    /** (3.44) His full potential, set free by this telepath; "" takes it from him. */
    public void setFreedBy(String telepath) {
        voidMeter = new VoidMeter(voidMeter.ticks, telepath);
        if (fullPotential == telepath.isEmpty()) {
            fullPotential = !telepath.isEmpty();
            dirty = true;
        }
    }

    public void setForm(String v) {
        if (!form.equals(v)) {
            form = v;
            dirty = true;
        }
    }

    public int hammerEntityId() {
        return hammerEntityId;
    }

    public void setHammerEntityId(int v) {
        if (hammerEntityId != v) {
            hammerEntityId = v;
            dirty = true;
        }
    }

    public boolean beamActive() {
        return beamActive;
    }

    public void setBeamActive(boolean v) {
        if (beamActive != v) {
            beamActive = v;
            dirty = true;
        }
    }

    public boolean chaosShieldActive() {
        return chaosShieldActive;
    }

    public void setChaosShieldActive(boolean v) {
        if (chaosShieldActive != v) {
            chaosShieldActive = v;
            dirty = true;
        }
    }

    /**
     * Starts raising the Chaos Shield: it is complete {@code windUp} ticks after {@code now}, and takes
     * {@code strength} points of damage before it shatters.
     */
    public void raiseChaosShield(long now, int windUp, float strength) {
        chaosShieldActive = true;
        shieldStart = now;
        shieldFormedAt = now + windUp;
        shieldStrength = strength;
        dirty = true;
    }

    /** The Chaos Shield is held and complete at game time {@code now}: only then does it stop anything. */
    public boolean chaosShieldUp(long now) {
        return chaosShieldActive && now >= shieldFormedAt;
    }

    /** How far the Chaos Shield has formed at game time {@code now} (fractions of a tick allowed): 0 to 1. */
    public float chaosShieldProgress(float now) {
        long span = shieldFormedAt - shieldStart;
        return span <= 0 ? 1F : Mth.clamp((now - shieldStart) / span, 0F, 1F);
    }

    /** Game time at which the Chaos Shield started to form (its wind-up ran from here to {@link #shieldFormedAt}). */
    public long shieldStart() {
        return shieldStart;
    }

    /** Game time at which the Chaos Shield is, or will be, complete. */
    public long shieldFormedAt() {
        return shieldFormedAt;
    }

    /** What is left of the Chaos Shield's strength, in points. */
    public float shieldStrength() {
        return shieldStrength;
    }

    public void setShieldStrength(float v) {
        if (shieldStrength != v) {
            shieldStrength = v;
            dirty = true;
        }
    }

    public boolean shrapnelActive() {
        return shrapnelActive;
    }

    public void setShrapnelActive(boolean v) {
        if (shrapnelActive != v) {
            shrapnelActive = v;
            dirty = true;
        }
    }

    public boolean flying() {
        return flying;
    }

    public void setFlying(boolean v) {
        if (flying != v) {
            flying = v;
            dirty = true;
        }
    }

    public int heldEntityId() {
        return heldEntityId;
    }

    public void setHeldEntityId(int v) {
        if (heldEntityId != v) {
            heldEntityId = v;
            dirty = true;
        }
    }

    /** (3.18.1) A key with no cooldown slot (the Y row, 6, which Doctor Strange's Eye is on) reads as never cooling down. */
    public long cooldownUntil(int ability) {
        return ability >= 1 && ability <= ABILITIES ? cooldownUntil[ability] : 0L;
    }

    public boolean isReady(int ability, long gameTime) {
        // (3.19: Ultimate Wanda's chaos magic is endless: nothing of hers waits for a recharge)
        return gameTime >= cooldownUntil(ability) || com.kolodkingal.enhanced.ability.UltimateWanda.is(this);
    }

    public void startCooldown(int ability, long gameTime, int ticks) {
        if (ability < 1 || ability > ABILITIES || com.kolodkingal.enhanced.ability.UltimateWanda.is(this)) { // (3.19: no recharge)
            return;
        }
        cooldownUntil[ability] = gameTime + ticks;
        dirty = true;
    }

    /**
     * Makes every cooldown that is still running at {@code gameTime} end {@code ticks} sooner (but not before now), the
     * way Apocalypse's Power Bestowal makes the cooldowns of whoever it empowers recharge faster. Marks the data dirty
     * only if a cooldown moved, so a caller that calls it every second tick does not make the server sync idle data.
     */
    public void shiftCooldowns(long gameTime, long ticks) {
        if (ticks <= 0) {
            return;
        }
        for (int i = 1; i <= ABILITIES; i++) {
            if (cooldownUntil[i] > gameTime) {
                cooldownUntil[i] = Math.max(gameTime, cooldownUntil[i] - ticks);
                dirty = true;
            }
        }
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        dirty = true;
    }

    public void clearDirty() {
        dirty = false;
    }
}
