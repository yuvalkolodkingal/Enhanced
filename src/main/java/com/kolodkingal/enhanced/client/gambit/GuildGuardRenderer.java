package com.kolodkingal.enhanced.client.gambit;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.gambit.guild.Guild;
import com.kolodkingal.enhanced.gambit.guild.GuildGuardEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

/** Draws the guards of the two guilds (3.34): the player model, hooded and masked, two looks to a guild, blade in hand. */
public class GuildGuardRenderer extends MobRenderer<GuildGuardEntity, PlayerModel<GuildGuardEntity>> {
    private static final ResourceLocation[] THIEVES = looks(Guild.THIEVES);
    private static final ResourceLocation[] ASSASSINS = looks(Guild.ASSASSINS);

    public GuildGuardRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    private static ResourceLocation[] looks(Guild guild) {
        return new ResourceLocation[]{Enhanced.id("textures/entity/gambit/" + guild.id() + "_guard_0.png"),
                Enhanced.id("textures/entity/gambit/" + guild.id() + "_guard_1.png")};
    }

    @Override
    public ResourceLocation getTextureLocation(GuildGuardEntity guard) {
        ResourceLocation[] looks = guard.guild() == Guild.THIEVES ? THIEVES : ASSASSINS;
        return looks[Math.floorMod(guard.getId(), looks.length)];
    }

    @Override
    protected void scale(GuildGuardEntity guard, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }
}
