package com.kolodkingal.enhanced.power;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * A shapeshifter is as big as the creature they turned into (3.34.2, Yuval), eyes and all: a rabbit slips through a hole one
 * block high, a horse is hit where a horse stands. Holds for everyone with a {@link LokiForm}; a copied player is a player's
 * size anyway. Worked out alike on the server and on every client, each tick, from the form they all know.
 */
public final class ShapeSize {
    /** What {@code PlayerMixin} adds to every player: the creature whose size they have now, or null for their own. */
    public interface Shaped {
        @Nullable
        EntityType<?> enhanced$sizeOf();

        void enhanced$setSizeOf(@Nullable EntityType<?> type);
    }

    /** Takes the size of the player's form; one with no room for it yet (a horse in a tunnel) once there is. */
    public static void update(Player player) {
        Shaped shaped = (Shaped) player;
        EntityType<?> type = LokiForm.of(Powers.get(player)).filter(form -> !form.isPlayer()).map(LokiForm::type).orElse(null);
        if (type == shaped.enhanced$sizeOf() || type != null && !fits(player, type)) {
            return;
        }
        shaped.enhanced$setSizeOf(type);
        player.refreshDimensions();
    }

    private static boolean fits(Player player, EntityType<?> type) {
        EntityDimensions size = type.getDimensions().scale(player.getScale());
        return player.noPhysics || size.width() <= player.getBbWidth() && size.height() <= player.getBbHeight()
                || player.level().noCollision(player, size.makeBoundingBox(player.position()).deflate(1.0E-7));
    }

    /** The size of the shape the player is in, or {@code own}. */
    public static EntityDimensions of(Player player, EntityDimensions own) {
        EntityType<?> type = ((Shaped) player).enhanced$sizeOf();
        return type == null ? own : type.getDimensions();
    }

    private ShapeSize() {
    }
}
