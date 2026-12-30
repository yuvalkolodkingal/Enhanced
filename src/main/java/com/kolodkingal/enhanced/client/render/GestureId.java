package com.kolodkingal.enhanced.client.render;

/**
 * Every one-shot gesture of the heroes: a short timeline of poses played once by an edge in the synced data (a take-off, a
 * landing, a cast), blended over the poses below it. The timing of each is here; its keys are in {@link Gestures}
 * (a gesture without keys there does nothing, so the list can grow ahead of the poses).
 *
 * <p>A gesture's weight rises with an ease-out cubic over {@link #attack} ticks, holds, and falls with an ease-in-out
 * sine over the last {@link #release} ticks of {@link #dur}. At most one gesture of each {@link Group} plays at a time:
 * starting another in the same group fades the first out over 3 ticks. A {@link #force} gesture is not muted by the swing
 * restore (it replaces the vanilla punch).
 */
public enum GestureId {
    LOOK_CHANGE(Group.CAST, 10, 2, 5, false),

    TAKEOFF_MAGNETO(Group.TAKEOFF, 18, 2, 8, true),
    TAKEOFF_WANDA(Group.TAKEOFF, 20, 2, 8, true),
    TAKEOFF_VISION(Group.TAKEOFF, 14, 2, 6, true),
    TAKEOFF_BILLY(Group.TAKEOFF, 22, 3, 8, true),
    TAKEOFF_THOR(Group.TAKEOFF, 28, 2, 8, true),

    BRAKE(Group.BRAKE, 12, 2, 6, false),
    BRAKE_THOR(Group.BRAKE, 12, 2, 6, true),

    LAND_SOFT(Group.LAND, 12, 1, 5, false),
    LAND_HERO(Group.LAND, 26, 2, 9, true),
    /** The arrival of the Bifrost: the same landing, the weapon planted (bare fists to the ground without one). */
    THOR_ARRIVAL(Group.LAND, 26, 2, 9, true),

    RUN_SKID(Group.RUN, 10, 1, 5, false),

    /** Telekinesis has a style per hero: the grab and the fling of Magneto, the Scarlet Witch and Billy. */
    TK_GRAB_MAGNETO(Group.TK, 12, 2, 6, false),
    TK_GRAB_WANDA(Group.TK, 12, 2, 6, false),
    TK_GRAB_BILLY(Group.TK, 12, 2, 6, false),
    TK_RELEASE(Group.TK, 9, 1, 6, false),
    TK_FLING_MAGNETO(Group.TK, 10, 1, 5, true),
    TK_FLING_WANDA(Group.TK, 10, 1, 5, true),
    TK_FLING_BILLY(Group.TK, 10, 1, 5, true),

    MAG_SHRAPNEL_START(Group.CAST, 6, 1, 3, false),
    MAG_DISARM(Group.CAST, 14, 1, 6, false),
    MAG_SHIELD_ON(Group.CAST, 18, 3, 7, false),
    MAG_SHIELD_OFF(Group.CAST, 10, 1, 5, false),
    /** Magneto's Magnetic Pull (Sneak + R holding nothing): the arms flung wide, then both fists drawn in to the chest. */
    MAG_PULL(Group.CAST, 20, 2, 7, false),

    WANDA_BEAM_KICK(Group.CAST, 8, 1, 4, true),
    WANDA_SHIELD_RAISE(Group.CAST, 18, 2, 3, true),
    WANDA_SHIELD_SNAP(Group.CAST, 8, 1, 3, true),
    WANDA_SHIELD_DROP(Group.CAST, 10, 1, 5, false),
    WANDA_HEX_RISE(Group.CAST, 44, 6, 8, false),
    WANDA_HEX_DISSOLVE(Group.CAST, 16, 2, 6, false),
    WANDA_HEX_TWEAK(Group.CAST, 14, 2, 5, false),
    WANDA_HEX_GROW(Group.CAST, 16, 2, 6, false),
    WANDA_HEX_SHRINK(Group.CAST, 16, 2, 6, false),

    QS_GOGGLES(Group.CAST, 16, 2, 6, false),
    QS_START(Group.CAST, 8, 1, 4, false),
    QS_BLITZ(Group.CAST, 12, 1, 4, true),
    QS_SNATCH(Group.CAST, 12, 1, 4, false),
    QS_WALKMAN(Group.CAST, 8, 1, 3, false),

    VISION_FOCUS(Group.CAST, 12, 2, 5, false),
    VISION_PHASE_IN(Group.CAST, 16, 3, 5, false),
    VISION_PHASE_OUT(Group.CAST, 10, 1, 4, false),
    VISION_DISGUISE(Group.CAST, 12, 2, 4, false),

    TOMMY_READY(Group.CAST, 8, 1, 3, false),
    TOMMY_WHIRL_START(Group.CAST, 6, 1, 3, false),
    TOMMY_BLITZ(Group.CAST, 34, 2, 8, true),
    TOMMY_VIBRATE(Group.CAST, 10, 1, 4, false),
    TOMMY_ACCEL(Group.CAST, 12, 1, 5, false),

    // ===== speed (3.3) =====
    /** The Dash Strike (both speedsters): crouched to launch, then thrown forward with the shoulder leading. */
    SPEED_DASH(Group.CAST, 12, 1, 5, true),
    /** Tommy's slow time going on: both palms pushed out and slowly drawn back, as if holding the world back. */
    SPEED_TIME(Group.CAST, 18, 3, 6, false),
    /** Quicksilver's Pebble Barrage: a scoop low with the main hand, then a whip of flicks along the look. */
    QS_BARRAGE(Group.CAST, 14, 1, 5, true),
    /** Tommy's Sonic Boom: braced to a dead stop, both arms thrown out and down, the head back. */
    TOMMY_BOOM(Group.CAST, 14, 1, 6, true),

    BILLY_BOLT(Group.CAST, 8, 1, 5, true),
    BILLY_FREEZE_CAST(Group.CAST, 22, 3, 6, false),
    BILLY_NOISE_ON(Group.CAST, 14, 2, 5, false),
    BILLY_NOISE_OFF(Group.CAST, 8, 1, 3, false),

    LOKI_DAGGER(Group.CAST, 8, 1, 4, true),
    LOKI_FAN(Group.CAST, 12, 1, 5, true),
    LOKI_CAST(Group.CAST, 14, 3, 5, false),
    LOKI_FROST_ON(Group.CAST, 20, 3, 6, false),
    LOKI_FROST_OFF(Group.CAST, 12, 1, 5, false),

    THOR_THROW(Group.THOR_ARM, 12, 1, 6, true),
    THOR_SUMMON(Group.THOR_ARM, 10, 2, 5, false),
    THOR_RECALL_DRAW(Group.THOR_ARM, 8, 1, 4, true),
    THOR_CATCH(Group.THOR_ARM, 14, 1, 6, true),
    /** The kick of the lightning beam with the weapon in a hand (strength 1.7) and bare-handed (strength 1). */
    THOR_BEAM_KICK(Group.THOR_ARM, 8, 1, 5, true),
    THOR_BEAM_KICK_BARE(Group.THOR_ARM, 8, 1, 5, true),
    THOR_UNLEASH_ON(Group.CAST, 20, 2, 6, false),
    THOR_UNLEASH_OFF(Group.CAST, 10, 1, 5, false),
    /** Mjolnir bursts into fragments from his raised hand (its weapon "in flight" is a fragment). */
    THOR_SHATTER(Group.THOR_ARM, 22, 2, 8, true),
    /** The fragments come together in his hand. */
    THOR_REFORM(Group.THOR_ARM, 18, 3, 6, false),
    /** He brings Mjolnir down on someone and pins them (started by the server's payload). */
    THOR_PIN(Group.THOR_ARM, 20, 2, 8, true),

    // The gestures of 3.0, in one region per hero (the // ===== lines), each lane's own. A gesture needs its keys in
    // the hero's HeroClient.registerGestures and a route in GestureRoutes (or a line in startedElsewhere).
    // ===== phoenix =====
    /** Phoenix: the wings unfurl, the arms thrown overhead and swept down and out to the hover. */
    TAKEOFF_PHOENIX(Group.TAKEOFF, 24, 3, 8, true),
    /** Phoenix: telekinesis takes hold, an open palm at the thing and the other hand raised a little. */
    TK_GRAB_PHOENIX(Group.TK, 12, 2, 6, false),
    TK_FLING_PHOENIX(Group.TK, 10, 1, 5, true),
    /** Phoenix: two fingers to the temple as Mind Reading begins, a small shake of the head as it ends. */
    PHOENIX_READ_ON(Group.CAST, 14, 2, 5, false),
    PHOENIX_READ_OFF(Group.CAST, 8, 1, 3, false),
    /** Phoenix: Mind Sense, both hands to the temples and then the arms sweep out like a ripple. */
    PHOENIX_SENSE(Group.CAST, 20, 2, 6, false),
    /** Phoenix: Mind Control, fingers to the temple, the host held in the mind. */
    PHOENIX_MIND_CAST(Group.CAST, 16, 2, 6, false),
    /** Phoenix: the Psionic Field, both arms up and then thrown out and down with a push. */
    PHOENIX_PSIONIC_CAST(Group.CAST, 24, 2, 8, true),
    /** Phoenix: the Burst gathers, the arms sweep out and up into the V of the charge. */
    PHOENIX_CHARGE_START(Group.CAST, 14, 2, 5, false),
    /** Phoenix: the Burst goes off, the scream, the V thrown wide open and the back arched (started by the payload). */
    PHOENIX_BURST(Group.CAST, 24, 1, 9, true),

    // ===== spider =====
    /** Spider-Man: the thwip. The arm snaps to the aim, the wrist flicks, the other arm balances (a Web Shot). */
    SPIDER_SHOOT(Group.CAST, 8, 1, 4, true),
    /** The arms gather across the chest in a crouch, then are flung wide as he straightens (the Web Burst). */
    SPIDER_BURST(Group.CAST, 20, 3, 6, true),
    /** The arm shoots out at the anchor and the body tips toward it; hands over to the stance SPIDER_ZIP. */
    SPIDER_ZIP_START(Group.CAST, 10, 1, 4, true),
    /** The arm is thrown up at the anchor; hands over to the stance SPIDER_SWING. */
    SPIDER_SWING_START(Group.CAST, 10, 1, 4, true),
    /** Both hands up and spread, fingers flexing (Wall Crawl on), and shaken loose again (off). */
    SPIDER_CRAWL_ON(Group.CAST, 8, 1, 3, false),
    SPIDER_CRAWL_OFF(Group.CAST, 6, 1, 3, false),
    /** A finger to the temple: the spider-sense switched on or off. */
    SPIDER_SENSE_TOGGLE(Group.CAST, 8, 1, 3, false),
    /** The sense tingles: the guard goes up; hands over to the stance SPIDER_ALERT. */
    SPIDER_ALERT_START(Group.CAST, 12, 1, 5, false),
    /** The shoulders roll back and the arms open as the Iron Spider's legs unfold, and fold again. */
    SPIDER_LEGS_OUT(Group.CAST, 16, 2, 6, false),
    SPIDER_LEGS_IN(Group.CAST, 10, 1, 4, false),
    /** Instant Kill: the head drops, the arms go to the claw; hands over to the stance SPIDER_KILL. */
    SPIDER_KILL_ON(Group.CAST, 14, 2, 5, false),
    /** The Black Eyes: he clutches his head, shudders and snaps up; hands over to the stance SPIDER_SURGE. */
    SPIDER_SURGE_ON(Group.CAST, 22, 2, 8, false),
    /** The superhero landing after a fast fall: a fist and a toe to the ground (the animator's own edge starts it). */
    SPIDER_LAND(Group.LAND, 22, 2, 8, true),
    /** He pushes off a wall or a ceiling (started by the animator's own edge). */
    SPIDER_LEAP(Group.CAST, 10, 1, 4, true),
    /** A zip ends on a wall and the hands grab it (started by the animator's own edge). */
    SPIDER_ARRIVE(Group.CAST, 12, 1, 5, true),

    // ===== thanos =====
    /** Thanos: the Power Blast, the Gauntlet thrust at the aim (R). */
    THANOS_BLAST(Group.CAST, 10, 1, 5, true),
    /** Thanos: the Titan Slam, the Gauntlet raised overhead and driven into the ground (Sneak + R). */
    THANOS_SLAM(Group.CAST, 22, 2, 8, true),
    /** Thanos: the Portal Step, the Gauntlet draws a circle in the air (G). */
    THANOS_STEP(Group.CAST, 12, 1, 5, false),
    /** Thanos: the Space Pull, the palm forward and then dragged back (Sneak + G). */
    THANOS_PULL(Group.CAST, 16, 2, 6, true),
    /** Thanos: the Transmute, a flick of the Gauntlet toward the creature, fingers spread (V). */
    THANOS_WARP(Group.CAST, 14, 1, 5, true),
    /** Thanos: the Reality Veil closes round him, and opens again (Sneak + V). */
    THANOS_VEIL_ON(Group.CAST, 16, 2, 6, false),
    THANOS_VEIL_OFF(Group.CAST, 10, 1, 4, false),
    /** Thanos: the chain of the Soul Drain lashes out (hold B). */
    THANOS_DRAIN_CAST(Group.CAST, 12, 1, 5, true),
    /** Thanos: the Soul Sight, the Gauntlet to the eye and swept across (Sneak + B). */
    THANOS_SIGHT(Group.CAST, 14, 2, 5, false),
    /** Thanos: the Rewind, the palm up and trembling and then drawn back (N). */
    THANOS_REWIND(Group.CAST, 22, 2, 8, false),
    /** Thanos: the Time Lock, both palms pressing down in a stamp (Sneak + N). */
    THANOS_TIMELOCK(Group.CAST, 20, 2, 8, false),

    // ===== ultron =====
    /** Ultron: the anti-gravity palms push the air down and out as he rises; the arms settle on the hover. */
    TAKEOFF_ULTRON(Group.TAKEOFF, 18, 2, 8, true),
    /** Ultron: R goes down, both palms snap up along the look and the first bolt leaves. */
    ULTRON_FIRE_START(Group.CAST, 8, 1, 4, false),
    /** Ultron: the Overcharge gathers, a palm rises and the other hand braces its wrist. */
    ULTRON_CHARGE_START(Group.CAST, 12, 3, 4, false),
    /** Ultron: the Overcharge leaves the palm, the arm kicks up and the body is shoved back (the cooldown of R starts). */
    ULTRON_BLAST(Group.CAST, 12, 1, 5, true),
    /** Ultron: Gravity Pull, an open palm thrust at the creature and drawn back as it is hauled in (the payload of its effect). */
    ULTRON_PULL(Group.CAST, 16, 2, 6, true),
    /** Ultron: Gravity Slam, both arms raised over the head and brought down with the stamp (the payload of its effect). */
    ULTRON_SLAM(Group.CAST, 22, 3, 8, true),
    /** Ultron: Upload and Second Life, the arms drawn in, the head glitching, then thrown wide as he becomes data. */
    ULTRON_UPLOAD(Group.CAST, 20, 2, 6, false),
    /** Ultron: the Hack, one hand held out, trembling, as the other machine is overwritten. */
    ULTRON_HACK(Group.CAST, 22, 2, 6, false),
    /** Ultron: the Sentry Army, both arms raised and swept out like a conductor's. */
    ULTRON_ARMY(Group.CAST, 22, 2, 8, false),
    /** Ultron: Command, one arm thrown out at where the drones are sent (the payload of its mark). */
    ULTRON_COMMAND(Group.CAST, 14, 2, 5, false),

    // ===== apocalypse =====
    /** He rises as if lifted: the arms swept up a little, then settled on the hover pose. */
    TAKEOFF_APOC(Group.TAKEOFF, 22, 3, 8, true),
    /** The arms drawn back and low, then thrown forward and down, palms to the ground. */
    APOC_SAND_WAVE(Group.CAST, 18, 2, 6, false),
    /** The main arm reaches at the target and the hand closes. */
    APOC_ENTOMB(Group.CAST, 26, 3, 8, false),
    /** The arms spread wide, then drawn across the body as he steps through. */
    APOC_PORTAL(Group.CAST, 20, 2, 6, false),
    /** The hands drawn up to the chest and opened, palms out (played at the speed of the shield's wind-up). */
    APOC_SHIELD_RAISE(Group.CAST, 15, 2, 5, true),
    /** The shield is let go of: the arms fall. */
    APOC_SHIELD_DROP(Group.CAST, 8, 1, 4, false),
    /** The hand held out, palm up, to the ally; the other hand on the chest. */
    APOC_BESTOW(Group.CAST, 22, 2, 7, false),
    /** The arms gather, then are flung wide and up into the stance of the storm. */
    APOC_STORM_START(Group.CAST, 18, 2, 6, true),

    // ===== cyclops (3.3) =====
    /** Two fingers snap to the visor and the bolt leaves; the hand drops (the Ricochet Shot). */
    CYCLOPS_RICOCHET(Group.CAST, 14, 1, 5, false),
    /** Both hands to the visor, the body thrown back by the wide blast. */
    CYCLOPS_CONCUSSION(Group.CAST, 16, 1, 6, true),
    /** A crouch, the arms swung back, then flung up and forward as the blast at the ground throws him up. */
    CYCLOPS_LEAP(Group.CAST, 18, 1, 7, true),
    /** A fist raised high over his head: "To me, X-Men!" */
    CYCLOPS_RALLY(Group.CAST, 24, 3, 8, false),
    /** The hand to the visor, then pulled down and away with the glasses. */
    CYCLOPS_GLASSES_OFF(Group.CAST, 24, 2, 8, false),
    /** The hand brings the glasses up to his face and lets go. */
    CYCLOPS_GLASSES_ON(Group.CAST, 12, 2, 5, false),
    // ===== odin (3.5) =====
    /** The Gungnir Blast: the spear levelled and thrust along the look as the bolt leaves its tip. */
    ODIN_BLAST(Group.CAST, 14, 1, 5, false),
    /** The Gungnir Throw: the spear drawn back over the shoulder, then hurled with the whole body. */
    ODIN_THROW(Group.CAST, 16, 1, 6, true),
    /** Gungnir comes home: the open hand out, the spear slaps into it and the arm gives with it. */
    ODIN_CATCH(Group.CAST, 12, 1, 5, false),
    /** The Odinforce Shield: the spear's butt struck down and planted upright, the other hand opened at the dome. */
    ODIN_SHIELD_UP(Group.CAST, 10, 2, 4, true),
    /** The shield is let go of: the spear lifts from the ground, the hand falls. */
    ODIN_SHIELD_DOWN(Group.CAST, 8, 1, 4, false),
    /** The Odinforce Heal: the open palm swept slowly round before him. */
    ODIN_HEAL(Group.CAST, 22, 3, 7, false),
    /** Banish: the spear's point levelled at the one he banishes, held, then raised. */
    ODIN_BANISH(Group.CAST, 18, 2, 6, true),
    /** The Odinforce Wave: the spear raised, then its butt driven into the ground. */
    ODIN_WAVE(Group.CAST, 16, 1, 6, true),
    /** Huginn and Muninn: the free arm flung out from the shoulder, and the ravens leave it. */
    ODIN_RAVENS(Group.CAST, 16, 2, 6, false),
    /** The Allfather's Command: the spear raised high over his head. */
    ODIN_COMMAND(Group.CAST, 26, 3, 8, false),
    /** The Odinsleep: he sinks to one knee, the head bowed. */
    ODIN_KNEEL(Group.CAST, 18, 2, 6, true),
    /** He wakes from the Odinsleep and rises. */
    ODIN_RISE(Group.CAST, 16, 2, 6, true),
    /** The coronation: the spear lifted high with both hands, then brought down to rest upright. */
    ODIN_CROWN(Group.CAST, 40, 4, 10, false),
    // ===== professor_x (3.3) =====
    /** Professor X's Mental Blast: two fingers to his temple, the head pushed a little forward. */
    XAVIER_BLAST(Group.CAST, 16, 2, 5, false),
    /** Freeze Minds: two fingers to his temple, the other hand held out, palm open. */
    XAVIER_FREEZE(Group.CAST, 24, 3, 6, false),
    /** His mind leaves for another body: the fingers go to the temple and the head bows, into the trance. */
    XAVIER_LINK(Group.CAST, 14, 2, 4, false),
    /** Cerebro: both hands lift the helmet onto his head and stay at its sides. */
    XAVIER_CEREBRO(Group.CAST, 18, 2, 5, false),
    /** Hear Thoughts on: the fingers brush the temple, the head tilts to listen. */
    XAVIER_THOUGHTS_ON(Group.CAST, 14, 2, 5, false),
    /** Hear Thoughts off: a small shake of the head. */
    XAVIER_THOUGHTS_OFF(Group.CAST, 10, 1, 4, false),
    // ===== agatha (3.3) =====
    /** Agatha rises like a witch lifted by her own magic: the arms swept up and open, then settled on the hover pose. */
    TAKEOFF_AGATHA(Group.TAKEOFF, 20, 2, 8, true),
    /** The Purple Beam begins (R): the hand drawn back to the shoulder, then thrust out along the look. */
    AGATHA_BEAM(Group.CAST, 10, 1, 4, false),
    /** The hex mark or the mind glimpse (Sneak + R): the hand raised, the fingers flicked open at the target. */
    AGATHA_HEX(Group.CAST, 14, 2, 5, false),
    /** The Power Drain (V): both hands thrust at the target, clawed, and dragged back to the chest. */
    AGATHA_DRAIN(Group.CAST, 22, 2, 7, true),
    /** The Witch's Shield forms (B): the hands drawn in, then pushed out into the shield's stance. */
    AGATHA_SHIELD_RAISE(Group.CAST, 10, 2, 4, true),
    /** The shield is let go of: the arms fall. */
    AGATHA_SHIELD_DROP(Group.CAST, 8, 1, 4, false),
    /** The Rune Trap (N): the hand draws a circle in the air, then both palms are driven down at the ground. */
    AGATHA_RUNES(Group.CAST, 24, 2, 8, true),
    // ===== heimdall (3.5) =====
    /** Hofund's first blow: a forehand cut from high on the right down across to the left. */
    HEIMDALL_SLASH_1(Group.CAST, 12, 1, 5, true),
    /** The second: the backhand, from the left back across to the right. */
    HEIMDALL_SLASH_2(Group.CAST, 12, 1, 5, true),
    /** The third: both hands on the hilt, raised overhead and brought down hard. */
    HEIMDALL_SLASH_3(Group.CAST, 16, 2, 6, true),
    /** The Hofund Lunge: the blade drawn back, then the whole body behind the thrust. */
    HEIMDALL_LUNGE(Group.CAST, 14, 1, 6, true),
    /** The Sight opens: the head lifts and the hand passes before the eyes. */
    HEIMDALL_SIGHT_ON(Group.CAST, 16, 2, 6, false),
    /** The Sight closes: a slow blink of a nod. */
    HEIMDALL_SIGHT_OFF(Group.CAST, 10, 1, 5, false),
    /** The Bifrost gathers: both hands on the hilt before him turn the sword, as Hofund turns in the Observatory's socket. */
    HEIMDALL_BIFROST(Group.CAST, 30, 3, 6, true),
    /** The Gatekeeper's Call: the sword raised to the sky. */
    HEIMDALL_CALL(Group.CAST, 22, 3, 7, true),
    /** The Bifrost Strike: the sword raised, then brought down to point where the light falls. */
    HEIMDALL_STRIKE(Group.CAST, 20, 2, 7, true),
    /** The Bifrost for a friend: the open hand pushed out towards him. */
    HEIMDALL_SEND(Group.CAST, 16, 2, 6, false),
    /** Hofund returns: the hand thrown out, and the sword caught in it. */
    HEIMDALL_RETURN(Group.CAST, 14, 1, 6, true),
    // ===== hela (3.5) =====
    /** The Necrosword Volley (R): both hands drawn back behind the shoulders, then flung outward at the target. */
    HELA_THROW(Group.CAST, 16, 2, 6, true),
    /** The Blade Rain (Sneak + R): an arm raised high, palm down, held, and brought down. */
    HELA_RAIN(Group.CAST, 22, 2, 7, false),
    /** The Blade Wall (G): a low sweep of the hand along the floor, the body bent into it. */
    HELA_WALL(Group.CAST, 18, 2, 6, true),
    /** The Blade Burst (Sneak + G): the arms flung wide and down. */
    HELA_BURST(Group.CAST, 18, 2, 6, true),
    /** The Goddess of Death comes on (V): both hands sweep back over the head as the headdress grows. */
    HELA_FORM_ON(Group.CAST, 24, 3, 7, false),
    /** And goes: the hands come down from the head. */
    HELA_FORM_OFF(Group.CAST, 14, 2, 5, false),
    /** The Death Dash (Sneak + V): a lunge, arms swept back. */
    HELA_DASH(Group.CAST, 12, 1, 5, true),
    /** Raise the Dead (B): both arms rise slowly, palms up. */
    HELA_RAISE(Group.CAST, 26, 3, 8, false),
    /** Fenris (Sneak + B): a point at where he comes. */
    HELA_FENRIS(Group.CAST, 18, 2, 6, false),
    /** Death's Grasp (N): the hand thrust out, fingers spread (the stance HELA_GRASP holds it). */
    HELA_GRASP(Group.CAST, 8, 1, 3, true),
    // ===== strange (3.6) =====
    /** Doctor Strange's take-off: the Cloak of Levitation lifts him, the arms float open, the legs together. */
    TAKEOFF_STRANGE(Group.TAKEOFF, 18, 2, 7, true),
    /** The Eldritch Whip, first lash: from the hip, flung out along the look. */
    STRANGE_WHIP_1(Group.CAST, 10, 1, 4, true),
    /** The second lash: a backhand from the far shoulder out to his side. */
    STRANGE_WHIP_2(Group.CAST, 10, 1, 4, true),
    /** The third lash: raised overhead and brought down, the whip wrapping its creature. */
    STRANGE_WHIP_3(Group.CAST, 14, 2, 5, true),
    /** The Whip Grapple: the whip cast at the anchor, then the arm hauling him toward it. */
    STRANGE_GRAPPLE(Group.CAST, 16, 2, 6, true),
    /** The Shield of the Seraphim rises: the off palm pushed out, the other hand circling (the stance holds it). */
    STRANGE_SHIELD_UP(Group.CAST, 8, 1, 3, true),
    /** The Seraphim Dome: both arms swept open and up as the sphere of mandalas closes round him. */
    STRANGE_DOME(Group.CAST, 22, 3, 7, true),
    /** The Crimson Bands: both hands thrown forward, the fingers spread. */
    STRANGE_BANDS(Group.CAST, 14, 1, 5, true),
    /** The Astral Projection: the spirit rises out of the body, the arms floating open and the head thrown back. */
    STRANGE_ASTRAL(Group.CAST, 20, 3, 7, true),
    /** The spirit returns to the body: the arms drawn in. */
    STRANGE_ASTRAL_IN(Group.CAST, 12, 1, 5, true),
    /** The Sling Ring's circle: the hand sweeps a ring of sparks in the air before him. */
    STRANGE_SLING(Group.CAST, 18, 2, 6, true),
    /** The Mirror Dimension: both palms pressed together, then pulled apart, the world bending with them. */
    STRANGE_MIRROR(Group.CAST, 22, 3, 7, true),
    /** The Eye of Agamotto opens: the hands frame it before the chest, the forearms turning in the mudra. */
    STRANGE_EYE_OPEN(Group.CAST, 24, 3, 7, false),
    /** The Eye's Rewind: the forearm turns back, the green rings running backward. */
    STRANGE_REWIND(Group.CAST, 20, 2, 6, true),
    // ===== hulk (3.6) =====
    // (Started by the payloads of his moves, which name him: HulkClient.startedElsewhere.)
    /** Hulk Smash (R): both fists high over his head, then down into the ground, the knees giving. */
    HULK_SMASH(Group.CAST, 16, 2, 5, true),
    /** The Grab Smash (Sneak + R): the grab by the legs, then the swing left, right, left with the slams. */
    HULK_GRAB_SMASH(Group.CAST, 32, 2, 6, true),
    /** The Thunder Clap (G): the arms flung wide, then the hands slammed together in front, the shoulders forward. */
    HULK_CLAP(Group.CAST, 14, 2, 5, true),
    /** The Roar (Sneak + G): the chest out, the arms back and down, the head thrown up. */
    HULK_ROAR(Group.CAST, 30, 3, 8, true),
    /** The Super Leap's crouch and launch (V). */
    HULK_LEAP_CROUCH(Group.CAST, 6, 1, 2, true),
    /** The landing: the three-point landing, a fist in the ground. */
    HULK_LAND(Group.CAST, 14, 1, 6, true),
    /** The Bound (Sneak + V): a quick crouch and a long stride into the air. */
    HULK_BOUND(Group.CAST, 10, 1, 4, true),
    /** The Boulder Throw (B): both hands down to the ground, the boulder torn up and lifted overhead... */
    HULK_RIP(Group.CAST, 10, 2, 3, true),
    /** ...and hurled from overhead with both hands. */
    HULK_THROW(Group.CAST, 10, 1, 5, true),
    /** The Gamma Charge (Sneak + B): the shoulder down and forward, the body leaning into it. */
    HULK_CHARGE(Group.CAST, 14, 2, 4, true),
    /** Banner Hulks out (N): he hunches, clenches, grows and roars (40 ticks, as the transformation). */
    HULK_OUT(Group.CAST, 40, 3, 8, true),
    /** The Hulk calms down (N): he shrinks, kneels, the hands on his knees. */
    HULK_CALM(Group.CAST, 40, 3, 8, true),
    /** Switch Hulk (Sneak + N): a flex in a green shimmer. */
    HULK_SWITCH(Group.CAST, 20, 2, 6, true),
    // ===== healing (3.7) =====
    /**
     * A healer goes DOWN: to one knee, a hand to the ground, then onto his side; held there while he is DOWN (the
     * client holds it, {@code client/healing/HealingClient}), then he pushes himself up and stands. Its own group (the
     * landings'), so the CAST gestures of his keys never cut it short.
     */
    HEALING_DOWN(Group.LAND, 44, 2, 20, true),
    /** Up again: a shake of the head, the shoulders rolled back. */
    HEALING_RISE(Group.CAST, 18, 3, 6, false),
    /** The Healing Burst: the arms flung wide, the chest up, the head back, as the shimmer runs through him. */
    HEALING_BURST(Group.CAST, 18, 2, 6, true),
    // ===== wolverine (3.7) =====
    // (The claws' out and in are the toggle's routes; the rest are started by the payloads of his moves, which name
    // him, and his two states by his plug-in's liveGesture: WolverineClient.)
    /** The claws come out (G): the fists brought up before the chest, a jolt as the blades shoot. */
    WOLVERINE_SNIKT(Group.CAST, 12, 1, 5, false),
    /** The claws go back in: the fists lowered, a short shake of the hands. */
    WOLVERINE_SHINK(Group.CAST, 10, 1, 5, false),
    /** The Claw Slash's first hit (R): the main hand high, then down and across. */
    WOLVERINE_SLASH_1(Group.CAST, 10, 1, 5, true),
    /** The second hit: the other hand, the mirror of the first. */
    WOLVERINE_SLASH_2(Group.CAST, 10, 1, 5, true),
    /** The third hit: both hands crossed high, then torn apart: the cross-slash. */
    WOLVERINE_SLASH_3(Group.CAST, 14, 1, 6, true),
    /** The Spin Slash (Sneak + R): both arms out, one full turn. */
    WOLVERINE_SPIN(Group.CAST, 14, 1, 4, true),
    /** The Pounce's crouch (V): low, the arms drawn back, the weight on the toes. */
    WOLVERINE_POUNCE_CROUCH(Group.CAST, 6, 1, 2, true),
    /** In the air: the claws forward, the knees tucked. */
    WOLVERINE_POUNCE_AIR(Group.CAST, 14, 1, 3, true),
    /** The stab: both claws driven down into the prey, a crouched landing. */
    WOLVERINE_POUNCE_STAB(Group.CAST, 14, 1, 6, true),
    /** The Feral Leap (Sneak + V): a long running stride into the air, one arm forward. */
    WOLVERINE_FERAL_LEAP(Group.CAST, 14, 1, 5, true),
    /** The Berserker Rage (B): the head thrown back, the arms wide, a roar. */
    WOLVERINE_BERSERK_ROAR(Group.CAST, 30, 3, 8, true),
    /** The Sniff (N): the chin up, the head turning one way and the other. */
    WOLVERINE_SNIFF(Group.CAST, 30, 3, 6, false),
    /** Track (Sneak + N): the head down a moment, then the hand points the way. */
    WOLVERINE_TRACK(Group.CAST, 16, 2, 5, false),
    /** Claw Climb on (Sneak + G): a claw hooked high, then the other. */
    WOLVERINE_CLIMB(Group.CAST, 12, 1, 4, false),
    // ===== deadpool (3.7) =====
    // (3.7: each lane appends its gestures in its region, with their keys in Gestures in the same commit:
    // AnimationMathTests wants keys for every gesture.)
    // (Deadpool's, lane L3: started by the payloads of his moves, which name him: DeadpoolClient.startedElsewhere.)
    /** The katanas' first cut (R): the right sword from high on the right down across to the left. */
    DEADPOOL_SLASH_1(Group.CAST, 10, 1, 4, true),
    /** The second cut: the left sword, the mirror of the first. */
    DEADPOOL_SLASH_2(Group.CAST, 10, 1, 4, true),
    /** The X-cut: both swords crossed high, then down and out together. */
    DEADPOOL_SLASH_3(Group.CAST, 14, 2, 5, true),
    /** The Parry begins (Sneak + R held): both swords brought up before him, into the spinning stance. */
    DEADPOOL_PARRY(Group.CAST, 8, 2, 3, true),
    /** A shot of the left pistol (G): a small kick of the left arm. */
    DEADPOOL_SHOOT_L(Group.CAST, 6, 1, 3, false),
    /** A shot of the right pistol. */
    DEADPOOL_SHOOT_R(Group.CAST, 6, 1, 3, false),
    /** The reload: the pistols twirled round the fingers, the head down to watch. */
    DEADPOOL_RELOAD(Group.CAST, 20, 2, 5, true),
    /** The Trick Shot (Sneak + G): one arm out along the look, the other hand on the hip, the head tilted. */
    DEADPOOL_TRICK_SHOT(Group.CAST, 16, 2, 5, true),
    /** The Teleport Belt (V): a slap of the belt's buckle, the head down. */
    DEADPOOL_BLINK(Group.CAST, 8, 1, 3, true),
    /** The Drop-In (Sneak + V): both hands high on the sword's grip, point down, then the plunge. */
    DEADPOOL_DROP_IN(Group.CAST, 16, 2, 5, true),
    /** The Taunt's wave: the right hand high and waving, the left on the hip. */
    DEADPOOL_TAUNT_WAVE(Group.CAST, 30, 3, 6, true),
    /** The Taunt's finger guns: both hands forward, two little pretend shots. */
    DEADPOOL_TAUNT_GUNS(Group.CAST, 26, 3, 6, true),
    /** The Taunt's heart: both hands make a heart before the chest, the head tilted. */
    DEADPOOL_TAUNT_HEART(Group.CAST, 30, 3, 6, true),
    /** Dogpool's whistle (N): two fingers to the mask's mouth. */
    DEADPOOL_WHISTLE(Group.CAST, 16, 2, 5, true),
    /** The Smoke Vanish (Sneak + N): the smoke bomb thrown down at his feet. */
    DEADPOOL_SMOKE(Group.CAST, 12, 1, 4, true),
    /** The Chimichanga Break (Sneak + B): the snack to the mouth, three happy bites. */
    DEADPOOL_EAT(Group.CAST, 24, 2, 6, true),
    // ===== captain (3.8) =====
    // (Captain America's, lane L1: every one is started by the payload of his move, which names him
    // (CaptainGestures.gestureOf, CaptainClient.startedElsewhere). Each ends in a comma: a region may follow.)
    /** The Shield Throw from the main hand (R): the shield drawn back across the chest, then flung flat. */
    CAP_THROW(Group.CAST, 12, 1, 4, true),
    /** The throw from the off hand: the mirror. */
    CAP_THROW_OFF(Group.CAST, 12, 1, 4, true),
    /** The catch into the off hand: the arm out, the shield slaps onto it, a little give. */
    CAP_CATCH(Group.CAST, 10, 1, 4, false),
    /** The catch into the main hand. */
    CAP_CATCH_MAIN(Group.CAST, 10, 1, 4, false),
    /** The Shield Slam's hop (G): crouch and spring, the shield lifted over the head. */
    CAP_SLAM_LEAP(Group.CAST, 8, 1, 2, true),
    /** The slam's landing: the shield driven down into the ground, a deep crouch. */
    CAP_SLAM_DOWN(Group.CAST, 14, 1, 6, true),
    /** The Super-Soldier Leap (Sneak + G): a long running bound, one knee up, the arms swinging. */
    CAP_LEAP(Group.CAST, 14, 1, 5, true),
    /** The Shield Charge (V): his shoulder behind the shield before him, leaning in, the head down. */
    CAP_CHARGE(Group.CAST, 16, 2, 4, true),
    /** The Shield Bash (Sneak + V): the shield punched out from the shoulder. */
    CAP_BASH(Group.CAST, 10, 1, 4, true),
    /** Assemble (B): the shield raised high, the other hand waving them on. */
    CAP_ASSEMBLE(Group.CAST, 30, 3, 8, true),
    /** Inspire (Sneak + B): the arms opened wide, the chest up, the head lifted. */
    CAP_INSPIRE(Group.CAST, 24, 3, 6, false),
    /** The combo's first punch (N): a straight jab of the main hand. */
    CAP_PUNCH_1(Group.CAST, 8, 1, 3, true),
    /** The second: a hook of the off hand. */
    CAP_PUNCH_2(Group.CAST, 8, 1, 3, true),
    /** The third: a spinning kick, a whole turn, the leg out. */
    CAP_KICK(Group.CAST, 14, 1, 5, true),
    /** The Flip Kick (Sneak + N): thrown back, the leg kicking high, the arms flung back. */
    CAP_FLIP_KICK(Group.CAST, 16, 1, 5, true),
    // ===== red_hulk (3.8) =====
    // (Red Hulk's, lane L2: started by the payloads of his moves and by his states, which name him:
    // RedHulkClient.startedElsewhere. What he shares with the Hulk (the Smash, the Roar, the grab, the Bound, the
    // landing) plays the Hulk's own gestures. Every entry of a 3.8 region ends with a comma: the list's ';' after a
    // trailing comma is legal Java, so the lanes' regions merge in any order.)
    /** The Heat Wave (G): the arms flung wide, the chest pushed out, then both palms driven forward. */
    RED_HULK_HEAT_WAVE(Group.CAST, 20, 2, 6, true),
    /** The Super Jump's crouch (V held): down on his haunches, the knuckles to the ground (RED_HULK_CHARGING holds). */
    RED_HULK_JUMP_CROUCH(Group.CAST, 8, 2, 3, true),
    /** The Super Jump's launch: up out of the crouch, the arms thrown high (RED_HULK_AIR takes over). */
    RED_HULK_JUMP(Group.CAST, 10, 1, 4, true),
    /** The Anger Burst: the head thrown back, the arms flung out and down, the whole body shaking as the ring goes. */
    RED_HULK_BURST(Group.CAST, 24, 2, 6, true),
    /** The Energy Absorb begins (Sneak + B held): the feet planted, the fists drawn in to the chest. */
    RED_HULK_ABSORB(Group.CAST, 10, 2, 3, true),
    /** Ross grows into Red Hulk: he doubles over, clenches, trembles as he grows, and stands up roaring. */
    RED_HULK_TRANSFORM_OUT(Group.CAST, 30, 2, 5, true),
    /** Red Hulk shrinks into Ross: he sinks to one knee, the heat going out of him, the head bowed. */
    RED_HULK_TRANSFORM_IN(Group.CAST, 30, 2, 5, true),
    /** Ross again: he straightens his jacket and his tie (the switch ROSS_FORM coming on). */
    RED_HULK_ROSS(Group.CAST, 16, 2, 5, true),
    // ===== iron_man (3.8) =====
    // (Lane L3. Each constant ends in a comma, so the regions of 3.8 join in any order.)
    /** A suit goes on: the arms a little out from the body, the chin up (the suit assembles round him). */
    IRON_SUIT_UP(Group.CAST, 20, 3, 6, true),
    /** A suit comes off: the arms out, then down; the head bows as the helmet opens. */
    IRON_SUIT_DOWN(Group.CAST, 16, 2, 6, true),
    /** The Hulkbuster's frame: a step forward into it, the arms reaching into its sleeves. */
    IRON_STEP_IN(Group.CAST, 24, 3, 8, true),
    /** A repulsor from the right palm: the arm thrown up along the look, the palm out, the kick of the blast. */
    IRON_REPULSOR_R(Group.CAST, 10, 1, 4, true),
    /** A repulsor from the left palm. */
    IRON_REPULSOR_L(Group.CAST, 10, 1, 4, true),
    /** The Double-Hand Blast: both palms out along the look together. */
    IRON_DOUBLE_BLAST(Group.CAST, 14, 2, 5, true),
    /** The Unibeam: the chest thrust out, the arms swept back. */
    IRON_UNIBEAM(Group.CAST, 16, 3, 6, true),
    /** The Flares: the arms a little out and down, the hips' pods firing behind. */
    IRON_FLARES(Group.CAST, 14, 2, 5, true),
    /** The shoulder Mini-Missiles: the shoulders up as the pods open. */
    IRON_MISSILES(Group.CAST, 14, 2, 5, true),
    /** The Mark 1's Flamethrower: both forearms thrust forward. */
    IRON_FLAME(Group.CAST, 12, 2, 4, true),
    /** The Mark 1's Rocket Boost: the arms straight down at the sides, the body stiff as a rocket. */
    IRON_BOOST(Group.CAST, 20, 2, 6, true),
    /** The Mark 1's crash landing: down hard on one knee, a hand to the ground. */
    IRON_CRASH_LAND(Group.LAND, 26, 2, 9, true),
    /** The Mark 1's Arm Rocket: the left forearm up along the look. */
    IRON_ARM_ROCKET(Group.CAST, 12, 1, 4, true),
    /** The Mark 1's Brace: the arms crossed before the chest, the feet planted. */
    IRON_BRACE(Group.CAST, 10, 2, 4, true),
    /** The Mark 1's Heavy Punch: a slow, crushing right hook. */
    IRON_HEAVY_PUNCH(Group.CAST, 14, 1, 5, true),
    /** The Mark 5's Dash Punch: the fist thrown forward, the body leaning into the thrust. */
    IRON_DASH_PUNCH(Group.CAST, 12, 1, 5, true),
    /** The Mark 5's Laser Burst: the arms flung out to the sides, a full turn. */
    IRON_LASER_BURST(Group.CAST, 20, 2, 6, true),
    // ===== nanotech (3.8) =====
    // ===== suit_art (3.8) =====
    // ===== falcon (3.8) =====
    // (Falcon's, lane L5: started by the payloads of his moves, which name him: FalconClient.startedElsewhere.)
    // (Lane L5. Each constant ends in a comma, so the regions of 3.8 join in any order.)
    /** A dart from the left wrist (R): the off arm up along the look, a small kick. */
    FALCON_BLAST_L(Group.CAST, 8, 1, 3, false),
    /** A dart from the right wrist, 3 ticks later. */
    FALCON_BLAST_R(Group.CAST, 8, 1, 3, false),
    /** The Wrist Rocket (Sneak + R): the right arm out along the look, braced by the left hand, a heavier kick. */
    FALCON_ROCKET(Group.CAST, 14, 2, 4, true),
    /** The Dive (V): the arms tight along his sides, the head first, the legs together. */
    FALCON_DIVE(Group.CAST, 12, 3, 4, true),
    /** The Dive's hit: both fists forward into the blow, then out of it. */
    FALCON_DIVE_HIT(Group.CAST, 12, 1, 5, true),
    /** The Boost Climb (Sneak + V): the arms down and back along him, the head up, the knees together. */
    FALCON_CLIMB(Group.CAST, 20, 2, 5, true),
    /** The Wing Shield goes up (B held): the arms crossed before the chest as the wings wrap round. */
    FALCON_SHIELD(Group.CAST, 6, 2, 2, true),
    /** The Wing Slash (Sneak + B): one whole spin with the arms out wide. */
    FALCON_SLASH(Group.CAST, 12, 1, 3, true),
    /** Redwing launches (N): a flick of the right hand up over the shoulder. */
    FALCON_REDWING_LAUNCH(Group.CAST, 10, 1, 4, true),
    /** Redwing Strike (Sneak + N): the right arm points at the foe. */
    FALCON_REDWING_POINT(Group.CAST, 16, 2, 5, true),
    // ===== love (3.8) =====
    // (Lane L8. Each constant ends in a comma, so the regions of 3.8 join in any order. Her throw is the cooldown of
    // R, her lightning and her eyes her states (LoveClient); the catch and the strike are started by her client when
    // the axe comes home and by the strike's payload.)
    /** The Axe Throw (R): Stormbreaker hauled back over the shoulder, then whipped forward along the look. */
    LOVE_THROW(Group.CAST, 12, 1, 6, true),
    /** The axe slaps back into her hand: the arm reaches and absorbs it. */
    LOVE_CATCH(Group.CAST, 12, 1, 5, true),
    /** The Thunder Strike (Sneak + R): the axe raised high to the sky, then brought down. */
    LOVE_STRIKE(Group.CAST, 16, 2, 6, true),
    /** Her lightning leaves the hand: the arm kicks up, then points down the look (the hold is LoveClient's). */
    LOVE_LIGHTNING(Group.CAST, 8, 1, 5, true),
    /** The Eye Laser lights: the chin thrust forward, the fists pulled down to her sides. */
    LOVE_EYE_LASER(Group.CAST, 10, 1, 5, false),
    /** Jim Hammond's fireball (V): the throwing arm wound back, then hurled forward at the release. */
    JIM_THROW(Group.CAST, 14, 2, 6, true),
    // ===== nightcrawler (3.24) =====
    // (Started by the payloads of his moves, NightcrawlerActing; their keys are NightcrawlerGestures'.)
    /** He comes out of the smoke: landed low on his heels, one hand to the ground, the other out, and up again. */
    NC_BAMF(Group.CAST, 14, 1, 6, true),
    /** The first kick of the Teleport Kick: the knee drawn up, the foot driven straight out, the arms back. */
    NC_KICK(Group.CAST, 10, 1, 4, true),
    /** The kick from behind: a spin on the standing leg and the heel lashed round at the foe. */
    NC_KICK_SPIN(Group.CAST, 12, 1, 4, true),
    /** The Tail Whip over the shoulder: he crouches and leans in as the tail comes down over his head. */
    NC_WHIP_OVER(Group.CAST, 12, 1, 5, true),
    /** The Tail Whip from the side: the hips swing and the shoulders turn away as the tail sweeps round. */
    NC_WHIP_SIDE(Group.CAST, 12, 1, 5, true),
    /** The weapon given to the tail (or taken back): the hand reaches back behind the hip. */
    NC_TAIL_ARM(Group.CAST, 14, 2, 5, false),
    /** A place marked: he drops to a crouch and lays a hand flat on the ground. */
    NC_MARK(Group.CAST, 18, 2, 6, false),
    /** He grabs the people near him: both arms flung out wide, then pulled in as the smoke takes them. */
    NC_GRAB(Group.CAST, 8, 1, 2, true),
    // ===== gambit (3.31) =====
    /** His throw of a charged thing (and his charged touch): a quick flick of the arm from behind the shoulder. */
    GAMBIT_THROW(Group.CAST, 8, 1, 3, true),
    // ===== shang-chi (3.36) =====
    /** The Ring Shot: both arms drawn back, then both palms thrust out. */
    SC_SHOT(Group.CAST, 10, 1, 4, true),
    /** A blow of the ringed fist, from the hip with the whole waist behind it. */
    SC_PUNCH(Group.CAST, 9, 1, 3, true),
    /** The Ring Whip swept round and cracked. */
    SC_WHIP(Group.CAST, 14, 1, 4, true),
    /** What the whip holds is swung and let go. */
    SC_HURL(Group.CAST, 12, 1, 4, true),
    /** All ten rings sent off in a wide circle of both arms. */
    SC_LAUNCH(Group.CAST, 10, 1, 3, true),
    /** The fists closed and pulled in to the chest, and the blast. */
    SC_CRUSH(Group.CAST, 20, 1, 6, true),
    /** A leap off a ring in the air. */
    SC_LEAP(Group.CAST, 9, 1, 3, false),
    // ===== the sentry (3.37) =====
    /** The Flying Punch: he flies at the enemy fist first, and the fist drives it up into the sky. */
    SENTRY_STRIKE(Group.CAST, 12, 1, 4, true),
    /** Behind it in the sky: both fists over his head, and down. */
    SENTRY_SMASH(Group.CAST, 12, 1, 4, true),
    /** The Void comes out: he doubles over, and his arms are flung wide. */
    SENTRY_VOID(Group.CAST, 40, 2, 8, true),
    /** (3.40) The Spin Grab: his arm goes round and round over his head, faster and faster. */
    SENTRY_SPIN(Group.CAST, 46, 2, 3, true),
    /** (3.40) The Sun Beam: both hands thrown forward while the light pours out of them. */
    SENTRY_BEAM(Group.CAST, 24, 2, 5, true),
    // (3.8: each lane appends its gestures in its region, with their keys in Gestures in the same commit:
    // AnimationMathTests wants keys for every gesture.)
    ;

    /** Gestures of one group never play together. */
    public enum Group {
        TAKEOFF, LAND, BRAKE, TK, CAST, THOR_ARM, RUN
    }

    public final Group group;
    /** Total length in ticks, and the attack and release ticks at its two ends. */
    public final int dur;
    public final int attack;
    public final int release;
    /** Not muted by the swing restore. */
    public final boolean force;

    GestureId(Group group, int dur, int attack, int release, boolean force) {
        this.group = group;
        this.dur = dur;
        this.attack = attack;
        this.release = release;
        this.force = force;
    }
}
