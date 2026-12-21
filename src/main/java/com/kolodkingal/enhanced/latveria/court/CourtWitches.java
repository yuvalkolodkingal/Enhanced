package com.kolodkingal.enhanced.latveria.court;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The three masked witches who stand before the throne (3.29), as the court sees them: they stand at their spots in
 * peace, fight beside Doom when a fight begins, stand down when it ends and are gone when he falls.
 *
 * <p>The witches themselves are the hero lane's entity ({@code doom.DoomWitchEntity}), which this lane's tree does not
 * have. So the court talks to this interface, and the one class that touches the entity is {@code CourtWitchesLive}
 * (kept beside this file as {@code CourtWitchesLive.java.txt} until the entity exists: rename it to {@code .java} and it
 * is found here by name, nothing else to change). Until then {@link #NONE} stands in: no witches.
 */
public interface CourtWitches {
    /** The class that is used when it exists. */
    String LIVE = "com.kolodkingal.enhanced.latveria.court.CourtWitchesLive";

    /** No witches (the shared entity is not in the tree). */
    CourtWitches NONE = new CourtWitches() {
        @Override
        public void ensure(ServerLevel level, LivingEntity doom) {
        }

        @Override
        public void rouse(ServerLevel level, LivingEntity doom, @Nullable LivingEntity foe) {
        }

        @Override
        public void calm(ServerLevel level, LivingEntity doom) {
        }

        @Override
        public void dismiss(ServerLevel level, LivingEntity doom) {
        }

        @Override
        public boolean ofCourt(Entity entity) {
            return false;
        }

        @Override
        public int count(ServerLevel level, LivingEntity doom) {
            return 0;
        }
    };

    /** The three stand at their spots before the throne, one of each suit, owned by Doom (made if they are not there). */
    void ensure(ServerLevel level, LivingEntity doom);

    /** The fight is on: they turn on {@code foe} (called again whenever Doom takes another foe). */
    void rouse(ServerLevel level, LivingEntity doom, @Nullable LivingEntity foe);

    /** The fight is over without a winner: they are at peace again, back at their spots. */
    void calm(ServerLevel level, LivingEntity doom);

    /** Doom fell: they are gone. */
    void dismiss(ServerLevel level, LivingEntity doom);

    /** Whether {@code entity} is one of the court's witches (their magic does not hurt Doom). */
    boolean ofCourt(Entity entity);

    /** How many of them stand in the hall. */
    int count(ServerLevel level, LivingEntity doom);

    /** The court's witches: the live ones when their class exists, else {@link #NONE}. */
    static CourtWitches get() {
        return Holder.INSTANCE;
    }

    /** Looked up once. */
    final class Holder {
        static final CourtWitches INSTANCE = find();

        private static CourtWitches find() {
            try {
                return (CourtWitches) Class.forName(LIVE).getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException | LinkageError e) {
                return NONE;
            }
        }

        private Holder() {
        }
    }
}
