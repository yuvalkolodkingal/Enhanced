# Iceman

Hebrew: [עברית](Iceman-HE)

Bobby Drake of the X-Men, the master of ice (3.21). Become him on the **Choose a Hero** screen, or with `/enhanced power set <player> iceman`.

## Keys

| Key | Ability |
|---|---|
| **R** (hold) | **Freeze Ray**: a ray of cold pours from both his hands, up to 7 blocks. What it hits is hurt and **frozen inside a block of ice** (for a few seconds it stays exactly where and as it was: it cannot walk, jump, strike or use a weapon). Water it touches turns to ice, lava to stone, and the ground to snow; fires and campfires go out, burning creatures stop burning, and fireballs (a blaze's, a ghast's, the Human Torch's) freeze out of the air. |
| **Sneak + R** | **Ice Eruption**: spikes of ice burst out of the ground in a line 10 blocks long toward where he looks, one after another. They hit hard (14) and hurl enemies into the air, then shatter and melt away. |
| **G** | **Ice Slide**: like flight, a little slower. Walking forward, he slides along where he looks, up or down, on a slide of ice three blocks wide that grows under him along his way (3.24.1: an animated sheet of ice, not blocks, so nobody gets stuck in it; it never stops him while he glides, and anyone, he too once he stops sliding, can climb onto it and walk on it until it cracks and shatters after a few seconds); he rides it like a board, one leg forward, and crystals of ice burst from its edges. |
| **Sneak + G** | **Thermal Vision**: he sees the heat of everything living, also in total darkness. **Two styles**, chosen in the mod's client settings (*Thermal vision*): **Thermal camera** (the default: the whole picture as a thermal camera sees it, walls hide what is behind them) or **Through walls** (every living thing within 48 blocks glows through the walls: players red, monsters orange, animals gold, the undead blue). |
| **V** | **Ice Body**: he turns to ice. Tougher (+10 armour), faster, stronger, and water freezes under his feet. |
| **Sneak + V** | **Ice Giant**: he grows into a giant of ice about 30 blocks tall, with twice the health and more armour. All his powers are 2.5 times as strong and big: the ray reaches further, the eruption is longer and wider, the shields bigger. It lasts 45 seconds (his HUD counts them down), then he shrinks back and must rest 120 seconds before growing again (`giantRestSeconds`). |
| **B** | **Ice Shield**: a huge, curved wall of great ice crystals stands before him toward where he looks. It stops blows, arrows and even light and energy powers from the front, until it has stopped 50 and shatters. While it is up his HUD shows how much more it can stop. |
| **Sneak + B** | **Ice Dome**: a closed ring of great ice crystals rises all round him, leaning in over his head (all ice, no energy), stops attacks from every side and pushes monsters out. |
| **N** | **Ice Weapons**: a screen of weapons to make from his ice: a sword, a spear, an axe (a real axe), a bow, a dagger and a hammer, as strong as netherite and held like the game's own. Under them, 64 at a click: **ice arrows**, **Crystal Ice** and the **Spiked Ice Wall**. Make as many as you like. A blow of an ice weapon slows what it hits. |
| **Sneak + N** | **Ice Prison**: a cage of ice closes on the creature he looks at (up to 24 blocks), freezes and hurts it, and traps it inside until it melts. It also stops what is shot at him from there. |

## Ice arrows

Whatever Iceman shoots from his ice bow is a shard of ice: it hits twice as hard as the arrow would (`arrowDamage`), freezes what it hits for a moment, cannot be picked up, and melts soon after it sticks. Anyone else shooting an ice bow needs plain arrows, and they stay plain arrows.

## Ice blocks

* **Crystal Ice**: clear, glowing ice like the Ice Eruption's, to build with. As hard as obsidian (it needs a diamond pickaxe), but an explosion breaks it easily and a fireball melts it.
* **Spiked Ice Wall**: the same ice with spikes on one side. Placed, its spikes point the way you look, so your side is a plain wall; anything that comes against the spikes is pricked (2 damage, like a cactus). Iceman is never hurt by it.

## Frozen

A creature frozen in his ice cannot walk, jump (a rabbit's or a slime's leap included), strike or use a weapon, and keeps the pose it was frozen in. A hero with superpowers (Thor, the Hulk, anyone with a power) can still use his abilities, but they go into the ice round him: each one breaks a part of it, and after about 30 (three abilities) it shatters and he is free. He still cannot move while he is inside.

## Always on

* **Ice and fire are even** (3.23.1): his cold puts fire out, and fire melts his ice. A creature frozen in his ice is freed by fire (a fire or lava it stands in, a fireball, fire damage), his ice beside fire or lava melts, a fireball melts the ice it hits, a flaming hero (the Human Torch, the Phoenix ablaze) melts his way out in about 3 seconds, and fire breaks his shield and dome twice as fast as a blow.
* **Body of cold**: cold, powder snow and freezing cannot hurt him; his ice soaks up almost all the heat of fire and lava (90%) and the force of explosions (90%).
* The shields are strongest against the physical: a blow wears them less than energy does.

## Looks (Change Look)

* **X-Men film leather suit**: the black leather X-suit of the films.
* **X-Men '97**: the animated series' Iceman.

Each look turns to clear blue ice in his Ice Body. Server settings are in the `[iceman]` section.
