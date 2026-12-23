package com.kolodkingal.enhanced.compat;
//#norenames

import com.kolodkingal.enhanced.client.render.ShapeCapture;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.List;

/**
 * 1.21.11 only: what a renderer submits, drawn at once into a {@link ShapeCapture} (Mystique's scales are made of it).
 * Models and custom geometry are kept as faces; items and blocks go on to the frame's own collector, in their place;
 * shadows, names, fire and the like are left out.
 */
public final class CaptureCollector implements SubmitNodeCollector {
    private final ShapeCapture capture;

    public CaptureCollector(ShapeCapture capture) {
        this.capture = capture;
    }

    /** The frame's collector, for what is held; null when this shape's things are not drawn. */
    @Nullable
    private SubmitNodeCollector frame() {
        return capture.items() && capture.target() instanceof SubmitBuffers sb ? sb.collector() : null;
    }

    @Override
    public OrderedSubmitNodeCollector order(int order) {
        return this;
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint,
                                @Nullable TextureAtlasSprite sprite, int outline,
                                @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        VertexConsumer vc = capture.getBuffer(type);
        model.setupAnim(state);
        model.renderToBuffer(pose, sprite == null ? vc : sprite.wrap(vc), light, overlay, tint);
    }

    @Override
    public void submitModelPart(ModelPart part, PoseStack pose, RenderType type, int light, int overlay,
                                @Nullable TextureAtlasSprite sprite, boolean sheeted, boolean foil, int tint,
                                @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling, int outline) {
        VertexConsumer vc = capture.getBuffer(type);
        part.render(pose, sprite == null ? vc : sprite.wrap(vc), light, overlay, tint);
    }

    @Override
    public void submitCustomGeometry(PoseStack pose, RenderType type, CustomGeometryRenderer renderer) {
        renderer.render(pose.last(), capture.getBuffer(type));
    }

    @Override
    public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints,
                           List<BakedQuad> quads, RenderType type, ItemStackRenderState.FoilType foil) {
        SubmitNodeCollector frame = frame();
        if (frame != null) {
            frame.submitItem(capture.placed(pose), context, light, overlay, outline, tints, quads, type, foil);
        }
    }

    @Override
    public void submitBlock(PoseStack pose, BlockState state, int light, int overlay, int outline) {
        SubmitNodeCollector frame = frame();
        if (frame != null) {
            frame.submitBlock(capture.placed(pose), state, light, overlay, outline);
        }
    }

    @Override
    public void submitBlockModel(PoseStack pose, RenderType type, BlockStateModel model, float r, float g, float b, int light,
                                 int overlay, int outline) {
        SubmitNodeCollector frame = frame();
        if (frame != null) {
            frame.submitBlockModel(capture.placed(pose), type, model, r, g, b, light, overlay, outline);
        }
    }

    @Override
    public void submitMovingBlock(PoseStack pose, MovingBlockRenderState state) {
    }

    @Override
    public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) {
    }

    @Override
    public void submitNameTag(PoseStack pose, @Nullable Vec3 at, int offset, Component name, boolean seeThrough, int light,
                              double distance, CameraRenderState camera) {
    }

    @Override
    public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode,
                           int light, int color, int background, int outline) {
    }

    @Override
    public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf rotation) {
    }

    @Override
    public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) {
    }

    @Override
    public void submitParticleGroup(ParticleGroupRenderer particles) {
    }
}
