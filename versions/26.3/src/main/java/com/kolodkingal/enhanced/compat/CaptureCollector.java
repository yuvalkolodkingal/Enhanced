package com.kolodkingal.enhanced.compat;
//#norenames

import com.kolodkingal.enhanced.client.render.ShapeCapture;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.List;

/**
 * 26.3 only: what a renderer submits, drawn at once into a {@link ShapeCapture} (Mystique's scales are made of it).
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
                                @Nullable UvMapping uv, int outline) {
        VertexConsumer vc = capture.getBuffer(type);
        model.setupAnim(state);
        model.renderToBuffer(pose, uv == null ? vc : uv.wrap(vc), light, overlay, tint);
    }

    @Override
    public void submitCustomGeometry(PoseStack pose, RenderType type, CustomGeometryRenderer renderer) {
        renderer.render(pose.last(), capture.getBuffer(type));
    }

    @Override
    public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints,
                           ItemQuads quads, ItemStackRenderState.FoilType foil) {
        SubmitNodeCollector frame = frame();
        if (frame != null) {
            frame.submitItem(capture.placed(pose), context, light, overlay, outline, tints, quads, foil);
        }
    }

    @Override
    public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light,
                                 int overlay, int outline) {
        SubmitNodeCollector frame = frame();
        if (frame != null) {
            frame.submitBlockModel(capture.placed(pose), type, parts, tints, light, overlay, outline);
        }
    }

    @Override
    public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack pose, RenderType type, int light,
                                           int overlay, int tint, ModelFeatureRenderer.CrumblingOverlay crumbling) {
    }

    @Override
    public void submitMovingBlock(PoseStack pose, MovingBlockRenderState state, int outline) {
    }

    @Override
    public void submitBreakingBlockModel(PoseStack pose, List<BlockStateModelPart> parts, int progress, boolean translucent) {
    }

    @Override
    public void submitShapeOutline(PoseStack pose, VoxelShape shape, RenderType type, int color, float width, boolean afterTerrain) {
    }

    @Override
    public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) {
    }

    @Override
    public void submitNameTag(PoseStack pose, @Nullable Vec3 at, int offset, Component name, boolean seeThrough, int light,
                              CameraRenderState camera) {
    }

    @Override
    public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode,
                           int light, int color, int background, int outline) {
    }

    @Override
    public void submitTextBackground(PoseStack pose, float x0, float y0, float x1, float y1, int color, Font.DisplayMode mode,
                                     int light) {
    }

    @Override
    public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf rotation) {
    }

    @Override
    public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) {
    }

    @Override
    public void submitQuadParticleGroup(QuadParticleRenderState particles) {
    }

    @Override
    public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {
    }
}
