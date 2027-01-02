package com.kolodkingal.enhanced.client.render;

import com.google.gson.JsonObject;
import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.custom.PreviewPuppet;
import com.kolodkingal.enhanced.hologram.HologramLooks;
import com.kolodkingal.enhanced.ironman.IronManState;
import com.kolodkingal.enhanced.ironman.IronSuits;
import com.kolodkingal.enhanced.ironman.SuitItemState;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.registry.ModDataComponents;
import com.kolodkingal.enhanced.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The heroes of the holograms (3.46). Each look is worn by a {@link PreviewPuppet} (a player who is not in the world), drawn
 * once a frame by the game's own player renderer, with every layer of the hero, into a {@link ShapeCapture}; what was drawn
 * is then drawn again wherever a hologram stands, see-through, in its light and colour and as big as it likes. So a hero
 * added to the mod has a hologram without a line of its own.
 */
public final class HologramPuppets {
    /** How many looks are kept though they are not seen (the one not seen for longest goes first). */
    private static final int KEPT = 48;
    /** A look drawn in the last this many ticks is seen now, and never goes: with more than {@link #KEPT} in sight, each would be made again every frame. */
    private static final int SEEN = 100;
    /** How many new looks are dressed in one tick: a whole hall of them coming into sight at once stopped the game for a moment. */
    private static final int NEW_A_TICK = 2;
    /** What a layer draws farther than this from the feet is no part of the body (a beam, a trail). */
    private static final float NEAR = 9.0F;
    private static final Pattern TEXTURE = Pattern.compile("[a-z0-9_.\\-]+:(?:textures/|skins/|dynamic/|custom_skin/|hologram/)?[a-z0-9_./\\-]+");

    private static final Map<String, Shown> SHOWN = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<RenderType, Optional<ResourceLocation>> LIGHT = new HashMap<>();
    private static final Set<String> BROKEN = new HashSet<>();

    private static long newTick = Long.MIN_VALUE;
    private static int newLooks;

    private static final class Shown {
        private final PreviewPuppet puppet;
        private long tick = Long.MIN_VALUE;
        private float partial = -1.0F;
        private ShapeCapture body;
        private float top = 1.9F;

        private Shown(PreviewPuppet puppet) {
            this.puppet = puppet;
        }
    }

    /** A puppet in this look (for a screen, which ticks, draws and releases it itself), or null when there can be none. */
    @Nullable
    public static PreviewPuppet wearing(HologramLooks.Look look) {
        PreviewPuppet puppet = PreviewPuppet.create();
        if (puppet == null) {
            return null;
        }
        JsonObject json = new JsonObject();
        json.addProperty("power", look.power().getSerializedName());
        if (look.suit() == null) {
            json.addProperty("variant", look.id());
        }
        json.addProperty("own_skin", false);
        ModAttachments.POWER.set(puppet, PowerData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        // (the three whose suit comes with what is on their head)
        puppet.setItemSlot(EquipmentSlot.HEAD, switch (look.power()) {
            case MAGNETO -> new ItemStack(ModItems.MAGNETO_HELMET.get());
            case SCARLET_WITCH -> new ItemStack(ModItems.WANDA_CROWN.get());
            case QUICKSILVER -> new ItemStack(ModItems.QUICKSILVER_GOGGLES.get());
            default -> ItemStack.EMPTY;
        });
        if (look.suit() != null) {
            IronManState state = IronManState.EMPTY.withSuit(look.suit()).with(IronManState.POWERED, true);
            if (look.suit().nanotech()) {
                state = state.withNanoSuit(look.suit()).with(IronManState.NANO_OUT, true);
            } else {
                ItemStack suit = new ItemStack(IronSuits.item(look.suit()));
                suit.set(ModDataComponents.SUIT.get(), SuitItemState.UNFOLDED);
                puppet.setItemSlot(EquipmentSlot.CHEST, suit);
            }
            ModAttachments.IRON_MAN.set(puppet, state);
        }
        AttributeInstance scale = puppet.getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.setBaseValue(1.0 + look.bigger());
        }
        return puppet;
    }

    @Nullable
    private static Shown shown(HologramLooks.Look look, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        String ref = look.ref();
        if (mc.level == null || BROKEN.contains(ref)) {
            return null;
        }
        Shown shown = SHOWN.get(ref);
        if (shown != null && shown.puppet.level() != mc.level) {
            clear();
            shown = null;
        }
        long now = mc.level.getGameTime();
        if (shown == null) {
            if (newTick != now) {
                newTick = now;
                newLooks = 0;
            }
            if (newLooks++ >= NEW_A_TICK) {
                return null;
            }
            PreviewPuppet puppet = wearing(look);
            if (puppet == null) {
                return null;
            }
            shown = new Shown(puppet);
            SHOWN.put(ref, shown);
            forgetUnseen(now);
        }
        if (shown.tick != now) {
            shown.puppet.tickPreview();
        }
        if (shown.body == null || shown.tick != now || shown.partial != partialTick) {
            shown.tick = now;
            shown.partial = partialTick;
            capture(shown, partialTick);
        }
        return shown;
    }

    private static void forgetUnseen(long now) {
        Iterator<Shown> oldest = SHOWN.values().iterator();
        while (SHOWN.size() > KEPT && oldest.hasNext()) {
            Shown shown = oldest.next();
            if (shown.tick == Long.MIN_VALUE || Math.abs(now - shown.tick) <= SEEN) {
                return;
            }
            shown.puppet.release();
            oldest.remove();
        }
    }

    private static void capture(Shown shown, float partialTick) {
        PreviewPuppet puppet = shown.puppet;
        puppet.yBodyRot = puppet.yBodyRotO = 0.0F;
        puppet.yHeadRot = puppet.yHeadRotO = 0.0F;
        puppet.setYRot(0.0F);
        puppet.yRotO = 0.0F;
        puppet.setXRot(0.0F);
        puppet.xRotO = 0.0F;
        HeroAnimator.preview(puppet, HeroAnimator.PreviewMotion.IDLE, partialTick);
        float own = HeroAnimator.previewPartialTick(puppet);
        ShapeCapture body = new ShapeCapture(type -> {
            throw new IllegalStateException("a hologram holds no items");
        }, new PoseStack(), false);
        if (shown.body != null) {
            body.reuse(shown.body);
            shown.body = null;
        }
        draw(puppet, own >= 0.0F ? own : partialTick, body);
        body.end();
        float top = 0.0F;
        for (Map.Entry<RenderType, List<ShapeCapture.Quad>> e : body.faces.entrySet()) {
            e.getValue().removeIf(HologramPuppets::far);
            if (ShapeCapture.kind(e.getKey()) == ShapeCapture.Kind.SCALES) {
                for (ShapeCapture.Quad q : e.getValue()) {
                    top = Math.max(top, Math.max(Math.max(q.at[1], q.at[4]), Math.max(q.at[7], q.at[10])));
                }
            }
        }
        shown.body = body;
        shown.top = top > 0.1F ? top : 1.9F;
    }

    private static boolean far(ShapeCapture.Quad q) {
        for (float at : q.at) {
            if (!(Math.abs(at) < NEAR)) {
                return true;
            }
        }
        return false;
    }

    private static void draw(LivingEntity body, float partialTick, MultiBufferSource buffers) {
        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body);
        PoseStack pose = new PoseStack();
        int light = LightTexture.FULL_BRIGHT;
        float yaw = 0.0F;
        renderer.render(body, yaw, partialTick, pose, buffers, light);
    }

    /**
     * Draws the look as light with its feet where {@code pose} is, in {@code tint} (0xRRGGBB) and {@code alpha}; returns how
     * tall it is, or 0 when it can't be drawn.
     */
    public static float draw(HologramLooks.Look look, float partialTick, PoseStack pose, MultiBufferSource buffers, int tint, float alpha) {
        Shown shown;
        try {
            shown = shown(look, partialTick);
        } catch (RuntimeException e) {
            BROKEN.add(look.ref());
            Enhanced.LOGGER.error("The hologram of {} can't be drawn", look.ref(), e);
            return 0.0F;
        }
        if (shown == null || shown.body == null) {
            return 0.0F;
        }
        Matrix4f at = pose.last().pose();
        Vector3f p = new Vector3f();
        Vector3f n = new Vector3f();
        for (Map.Entry<RenderType, List<ShapeCapture.Quad>> e : shown.body.faces.entrySet()) {
            if (e.getValue().isEmpty()) {
                continue;
            }
            boolean whole = ShapeCapture.kind(e.getKey()) == ShapeCapture.Kind.WHOLE;
            VertexConsumer out = buffers.getBuffer(whole ? e.getKey() : light(e.getKey()));
            for (ShapeCapture.Quad q : e.getValue()) {
                int color = FastColor.ARGB32.color(Math.round((q.color >>> 24) * alpha), (q.color >> 16 & 255) * (tint >> 16 & 255) / 255,
                        (q.color >> 8 & 255) * (tint >> 8 & 255) / 255, (q.color & 255) * (tint & 255) / 255);
                n.set(q.nx, q.ny, q.nz);
                pose.last().normal().transform(n);
                for (int i = 0; i < 4; i++) {
                    at.transformPosition(q.at[i * 3], q.at[i * 3 + 1], q.at[i * 3 + 2], p);
                    out.addVertex(p.x, p.y, p.z).setColor(color).setUv(q.uv[i * 2], q.uv[i * 2 + 1]).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(LightTexture.FULL_BRIGHT).setNormal(n.x, n.y, n.z);
                }
            }
        }
        return shown.top;
    }

    /** The see-through, shining kind of what a body was drawn with, of the same texture. */
    private static RenderType light(RenderType type) {
        return LIGHT.computeIfAbsent(type, t -> Optional.ofNullable(texture(t.toString()))).map(ShaderPacks::shining).orElse(type);
    }

    @Nullable
    static ResourceLocation texture(String type) {
        Matcher m = TEXTURE.matcher(type);
        while (m.find()) {
            String name = m.group();
            if (!name.contains("pipeline") && !name.contains("shader") && !name.contains("core/")
                    && (name.endsWith(".png") || name.contains(":skins/") || name.contains(":dynamic/") || name.contains("_skin"))) {
                return ResourceLocation.tryParse(name);
            }
        }
        return null;
    }

    /** The world is left: every puppet goes. */
    public static void clear() {
        for (Shown shown : SHOWN.values()) {
            shown.puppet.release();
        }
        SHOWN.clear();
        LIGHT.clear();
        BROKEN.clear();
    }

    private HologramPuppets() {
    }
}
