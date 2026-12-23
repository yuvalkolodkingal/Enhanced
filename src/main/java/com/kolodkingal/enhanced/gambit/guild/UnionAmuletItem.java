package com.kolodkingal.enhanced.gambit.guild;

import com.kolodkingal.enhanced.item.AwakeningItem;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Power;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Amulet of Union (3.34): Gambit's own eye, red with a black dot in its middle, made of both guilds' emblems and the
 * prophecy between them. Held for three seconds it makes its holder Gambit.
 */
public class UnionAmuletItem extends AwakeningItem {
    private static final int PINK = 0xF03CC8;
    private static final int RED = 0xFF2030;

    public UnionAmuletItem(Properties properties) {
        super(properties);
    }

    @Override
    public Power power() {
        return Power.GAMBIT;
    }

    /** While it is held: his charge gathers round the holder, faster and closer. */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int left) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        int t = holdTicks() - left;
        double k = Math.min(1.0, t / (double) holdTicks());
        for (int i = 0; i < 3; i++) {
            double a = t * (0.2 + k * 0.4) + i * Math.PI * 2.0 / 3.0;
            double r = 1.3 - k * 0.8;
            server.sendParticles(new EnergyParticleOptions(i == 0 ? RED : PINK, 1.2F), entity.getX() + Math.cos(a) * r,
                    entity.getY() + 0.2 + (t * 0.06 + i * 0.6) % 1.9, entity.getZ() + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (t % 12 == 0) {
            server.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS,
                    1.0F, 0.6F + (float) k);
        }
    }

    @Override
    protected void awaken(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < 70; i++) {
            double a = i * 0.55;
            double h = i / 70.0 * 3.2;
            level.sendParticles(new EnergyParticleOptions(i % 4 == 0 ? RED : PINK, 1.6F), player.getX() + Math.cos(a) * 0.8, player.getY() + h,
                    player.getZ() + Math.sin(a) * 0.8, 1, 0.05, 0.05, 0.05, 0.02);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8F, 1.3F);
        super.awaken(player);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.enhanced.union_amulet.desc").withStyle(ChatFormatting.DARK_RED));
        tooltip.add(Component.translatable("item.enhanced.union_amulet.use").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
