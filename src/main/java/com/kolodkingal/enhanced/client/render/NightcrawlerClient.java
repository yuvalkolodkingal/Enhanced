package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;

/**
 * The client side of Nightcrawler (3.24), as a {@link HeroClient} plug-in: his gestures ({@link NightcrawlerGestures},
 * started by the payloads of his moves in {@link NightcrawlerActing}: out of the smoke, the two kicks, the tail's two
 * lashes, the weapon to the tail, the mark, the grab), his crawl up a wall on all fours, and his hands in first person
 * on the wall. His tail, the weapon on it and his eyes in the dark are {@link NightcrawlerLayer}'s.
 *
 * <p>The plug-in is built when {@link HeroClients} loads, which the game tests do on a server: nothing here names a
 * client class except in a signature of {@link HeroClient}.
 */
public final class NightcrawlerClient implements HeroClient {
    @Override
    public Power power() {
        return Power.NIGHTCRAWLER;
    }

    @Override
    public void registerGestures() {
        NightcrawlerGestures.register();
    }

    @Override
    public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
        NightcrawlerActing.stanceTargets(s, p, data, on);
    }

    @Override
    public void aimed(PoseContext c) {
        NightcrawlerActing.aimed(c);
    }

    @Override
    public float lean(HeroAnimState st) {
        return NightcrawlerActing.lean(st);
    }

    @Override
    public void advance(HeroAnimState s, AbstractClientPlayer p, float dt, boolean snap) {
        NightcrawlerActing.advance(s, p, dt, snap);
    }

    @Override
    public void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset main, FirstPersonArms.Offset off) {
        NightcrawlerActing.firstPerson(s, player, main, off);
    }

    @Override
    public boolean startedElsewhere(GestureId id) {
        // (every gesture of his is started by the payload of the move it acts, which names him)
        return id.name().startsWith("NC_");
    }

    @Override
    public void clear() {
        NightcrawlerActing.clear();
    }
}
