# Hero Upgrades (3.39)

A new hero starts with **one basic ability** and one look. The other abilities are bought with **experience levels** in the upgrade menu, and the looks are unlocked on the way.

Press **O** (*Hero Upgrades* in the key settings) to open the menu. It is a page of a comic book with three tabs: **Abilities**, **Missions** and **Looks**.

## Abilities

* Every ability has its comic symbol, its key and its price. The price is 3, 6 or 10 levels by the ability's strength, 2 more for its Sneak half, and 8 for flight. In Creative mode it is free.
* A Sneak ability can be bought only after the ability of its key.
* The strongest ability of each hero comes last. It costs at least 20 levels, needs all of the others, and has a mission of its own.
* A key whose ability is not bought does nothing, and the panel says that it is locked.

## Shang-Chi

He starts with his kung fu and without the Ten Rings. The rings are his first upgrade (3 levels), and everything they do is bought after them.

## The witches of the spellbooks

The Ethereal, Eldritch and Green witches, and those who got their magic from the Demiurge, see the **five levels of their magic** in the same menu. The levels cost 0, 5, 10, 15 and 25 experience levels, one after the other. Practising magic still raises the level too, as before.

| Magic | Before level 4 | Before level 5 |
|---|---|---|
| Ethereal | Get 32 Amethyst Shard | Defeat 10 × Witch |
| Eldritch | Get 16 Ender Pearl | Defeat 3 × Evoker |
| Green | Get 32 Moss Block | Defeat 15 × Creeper |
| The Demiurge's gift | none | none |

## Looks

Every few abilities unlock the next look, and it is put on at once. After that the **H** key and the Looks page go between the ones you have. The Scarlet Witch goes from Civil War to the classic comics, House of M, the *WandaVision* suit, the modern comics and the two Sorceress Supreme looks. Your own skin is always open.

## Missions

When you have all the items a mission asks for, click **Hand in** on the Missions page: they are taken, and the mission is done (3.42). Only Doctor Strange's two books and Captain America's shield stay with you: it is enough to have them. A boss counts for everyone who took part in the fight.

| Hero | Missions |
|---|---|
| Magneto | Get 200 Iron Ingot; defeat Apocalypse |
| Scarlet Witch | Defeat 10 × Witch; before her Ultimate Form: get the Eye of Agamotto, get the Darkhold, unlock all of her other abilities |
| Quicksilver | Get 64 Sugar; defeat Apocalypse |
| Vision | Get 16 Redstone Block; get The Source Code |
| Billy (Wiccan) | Get 64 Lapis Lazuli; defeat Doctor Doom |
| Tommy (Speed) | Get 2 Rabbit Foot; defeat Ultron |
| Loki | Get 64 Gold Ingot; defeat Thanos |
| Thor | Get 8 Lightning Rod; defeat Hela; get Gungnir |
| Jean Grey (Phoenix) | Get 32 Blaze Powder; defeat Apocalypse |
| Spider-Man | Get 50 Cobweb; defeat Thanos |
| Thanos | Defeat 100 × any monster; defeat Ultron |
| Ultron | Get 16 Iron Block; defeat 5 × Iron Golem |
| Apocalypse | Get 16 Gold Block; defeat the Ender Dragon |
| Agatha Harkness | Get 64 Amethyst Shard; defeat 10 × Witch |
| Cyclops | Get 128 Redstone; defeat Apocalypse |
| Professor X | Get 16 Ender Eye; defeat Apocalypse |
| Heimdall | Get 16 Ender Pearl; defeat Hela |
| Odin | Get 16 Gold Block; defeat Hela |
| Hela | Get 128 Bone; defeat the Wither |
| Doctor Strange | Have the Darkhold; have the Book of the Vishanti (he keeps both) |
| The Hulk | Get 32 Slime Ball; defeat the Warden |
| Wolverine | Get 9 Iron Block; defeat 20 × Hydra Soldier |
| Deadpool | Get 10 Chimichanga; defeat 25 × Pillager |
| Captain America | Have the Vibranium Shield; defeat 5 × Hydra Officer |
| Red Hulk | Get 64 Magma Block; defeat the Wither |
| Iron Man | Get a Beacon; get 64 Iron Ingot; get 32 Gold Ingot; defeat Ultron |
| Falcon | Get 64 Feather; defeat 10 × Phantom |
| Love | Get 32 Poppy; get 64 Amethyst Shard |
| Jim Hammond | Get 16 Fire Charge; defeat 20 × Hydra Soldier |
| Storm | Get 8 Lightning Rod; defeat Apocalypse |
| Iceman | Get 16 Blue Ice; defeat 20 × Blaze |
| Beast | Brew a Potion of Leaping; defeat Apocalypse |
| Rogue | Defeat 40 × any monster; defeat Apocalypse |
| Nightcrawler | Get 32 Chorus Fruit; defeat 20 × Enderman |
| Mister Fantastic | Get 64 Slime Ball; defeat Doctor Doom |
| Invisible Woman | Get 128 Glass; defeat Doctor Doom |
| Human Torch | Get 16 Blaze Rod; defeat Doctor Doom |
| The Thing | Get 128 Bricks; defeat Doctor Doom |
| Doctor Doom | Get 8 Emerald Block; defeat Thanos |
| Latveria Witch | Get 8 Fermented Spider Eye; defeat 3 × Evoker |
| Gambit | Defeat 10 × Thief of the Guild (in the Thieves' Guild houses of Earth-10005); defeat 10 × Vindicator |
| Mystique | Get 3 Name Tag; defeat Apocalypse |
| Shang-Chi | Get 100 Gold Ingot; defeat the Ender Dragon |
| Sentry | Get 32 Sunflower; defeat the Warden |

## Changing heroes (3.41)

What happens to a hero's upgrades when you become another hero is a server setting: Mods > Enhanced > Config > Server Settings > Hero upgrades > **Progress when changing heroes**. The menu shows which one is on.

* **1 Normal** (default): they are lost every time you become another hero, missions and looks included.
* **2 Easier**: kept only of a hero whose abilities are all open.
* **3 Easy**: always kept.

The levels of the spellbooks' witches follow it too. Losing your power and getting the same hero back is not a change. In multiplayer only an operator can change it.

## Heroes from before 3.39

A hero you already were keeps every ability and look. The menu has a button that starts that hero from the beginning. A hero of your own from the [Hero Creator](Hero-Creator) has no upgrades, unless a spellbook made them a witch.

## For operators

* `/enhanced upgrades unlock <players>` opens everything of the hero they are.
* `/enhanced upgrades reset <players>` starts that hero from the beginning.
* The server config's section `[upgrades]`: `enabled` (off: every hero has everything), `keepProgress` (`NORMAL`, `EASIER`, `EASY`) and `costScale` (multiplies every price).
