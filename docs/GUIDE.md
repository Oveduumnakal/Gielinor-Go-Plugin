# Gielinor Go: full guide

Every feature and every number, in detail. For the short version, see the [README](../README.md).

### Wild creatures

- **Monsters near you sometimes turn wild**

  When a monster turns wild, a smaller copy of it (75% size) appears on a free tile within two tiles of it, on
  your side of any wall or fence, with a soft outline and a level tag. A small mark beside the name shows what
  your Creature Log knows: a star for a species you have never met, an eye for one you have seen but not caught,
  a jar for one you have already caught. The right-click menu says the same in words (New, Seen, Caught).
  The real monster carries on as if nothing happened and is never touched. The wild copy is its own creature: it
  wanders a step or two (never more than 3 tiles from where it appeared), stays about 3 minutes (the clock stops
  while you fight or catch it) and fades out over 2 seconds when its time is up, when you walk more than 25 tiles away or change floors. If there is no free
  tile you can walk to, no wild creature appears. Move the mouse near it for its **bubbles** (see **Bubbles** below), or right-click it for **Walk here**, **Battle** and **Catch**; with two or more jars, Catch opens a list: the jars worth throwing first (best odds, the cheaper one on a tie), a line, then every other jar you own, each with its odds and how many you have. Hover over it to see its name, level, style, rarity and whether you have met or caught its species (switch this off with **Wild creature tooltip**; it hides while a menu is open, during a battle and while the creature's bubbles show). A plain left click on the copy no longer battles or catches: it walks like any other click. Any monster you can fight can turn wild, from chickens to bosses, and stronger monsters are rarer
  finds (the **Wild creature rarity** setting is the chance for Common monsters; Uncommon ones turn wild 0.6 times as
  often, Rare 0.35, Epic 0.15 and Legendary 0.05). Hunter creatures such as pyre foxes, kebbits, salamanders, moths,
  antelope and implings have no combat level in the game; they turn wild like any other monster and their level is
  their Hunter level. At most three wild creatures exist at once.

  While you are in combat with a real monster (and for 5 seconds after), wild creatures are hidden: not drawn, not
  clickable, and none new appear; their time stands still, and they return where they were. If one is still there
  after the fight, a line over your head says that it is waiting. Only a monster
  with an Attack option counts, so fishing, banking, shopping, talking to people and your pet are not combat.

- **Bubbles**

  Move the mouse within about two tiles of a wild creature and three round bubbles pop out of it and settle in an
  arc above it. The **Wild creature bubbles** setting (on by default) turns them on or off; off means the
  right-click **Battle** and **Catch** entries are all you get.

  - **Left bubble: the jar.** Its ring is coloured to match your selected jar (or the one **Choose for me** picks).
    A left click throws that jar.
    Hover it for about half a second, or right-click it, and the jars you own pop out to its left in a honeycomb, each
    the same size as the bubble, with how many of each; click one to select it (it does not throw). The selected
    jar stays selected after a throw.
  - **Middle bubble: Battle** (red ring, the game's Combat tab icon). A click starts a battle.
  - **Right bubble: Info** (light blue ring, an "i"). Hover it for a short summary card of the creature next to it;
    click it to pin the card until you click elsewhere or move the mouse away from the creature.

  In the Field journal theme every bubble, these and those over your creature and round the jar button, is a scrap of
  paper with its rim coloured in pencil, a pencil drawing on it and handwritten numbers.

  The bubbles close a moment after the mouse leaves. They do not show during a battle (except on the creature you
  are fighting in a wild battle that plays itself, to throw a jar), while the game menu is open or over the Gielinor
  Go window. Right-clicking the creature's body still opens the game's own menu with
  **Walk here**, **Battle** and **Catch** (with the jar list).

- **While skilling**

  Fishing, Woodcutting, Mining, Farming and Hunter XP drops sometimes bring a wild creature to a free tile one or
  two tiles from you: "A wild Crab surfaced!" (Woodcutting: "dropped from the branches", Mining: "crawled out of the
  rock", Farming: "came out of the patch", Hunter: "broke cover"). It is an ordinary wild creature: Battle, Catch,
  about 3 minutes, and it counts toward the limit of three. The bigger the XP drop, the likelier the creature, so
  fast small drops and slow big ones find creatures at about the same rate per XP: about one every 6 to 10 minutes
  of steady skilling at the default **Wild creature rarity**, never two within 3 minutes. Each skill has its own
  species (Fishing water creatures, Woodcutting birds and tree dwellers, Mining cave and rock creatures, Farming
  pests and field animals, Hunter prey). The species follows your level in the skill: a level 90 fisher meets
  stronger creatures than a level 20 one, and a higher tier is rarer, the same factors as for monsters (Uncommon 0.6,
  Rare 0.35, Epic 0.15, Legendary 0.05). Three species are met **only** this way, from skill level 40: the River
  troll while Fishing, the Rock Golem while Mining and the Tree spirit while Woodcutting. They are Epic, so each is
  about one encounter in 133 (one in 20 times 0.15). Nothing appears with the **Skilling encounters** setting off,
  in an instance or in a PvP area, or when there is no free
  tile.

- **Catch them with jars**

  Throwing a jar has a chance to catch the creature. The menu shows your odds before you click. Stronger monsters
  are harder to catch, and better jars (Bronze, Iron, Rune, Dragon) improve your chance. A creature that breaks
  out of a jar has a 30% chance of running away for good, gilded creatures too.

  Each throw uses the jar you picked. To have it picked for you, press **Choose for me** above the jars on the Bag
  tab (off until you do). Each throw then takes your lowest ordinary jar (Bronze, Iron, Rune, Dragon) with at least
  80% odds. If none reaches 80%, it takes the best odds among your ordinary jars and the specialty jars that fit the
  creature. A specialty jar that does not fit is used only when you have nothing else. The bubble, the right-click
  menu and the battle controls name the jar before you throw it. Picking a jar yourself, on the Bag tab or beside the
  jar bubble, switches **Choose for me** off.

- **See the catch happen**

  Your character makes a throwing motion when you throw a jar, then cheers for a catch, stamps when the
  creature breaks free and cries when it runs away (skipped if you moved or started something else). The jar you threw
  flies in an arc from your hand to the creature; it tumbles on the way, and a long throw arcs higher and takes longer. The creature reacts when the jar lands: it
  flinches and shrinks into the jar, which lands upright at its feet and rocks. A catch then settles and bursts with
  sparks themed to the jar. A creature that breaks free makes the jar shake hard while cracks spread, then shatters it
  (the cork blows straight up) as it pops back out, turns to you, attacks and stands again (a beaten one stays down).
  One that runs away makes the jar struggle, pops the cork and jumps back out with a "!", leaving the empty jar to tip
  over and roll, then dashes off in a trail of dust and fades. Each break and escape plays a little differently. The result text floats over the creature's copy. Only you see this, and no real monster is ever hidden or
  changed. You can switch it off in the settings: a caught or fled creature then just disappears.

- **Tessellation build-up**

  In Glass silver (see Looks), a wild creature builds itself up from the ground when it appears: its
  triangles grow outward from where it stands, each one glowing in its own colour as it forms and settling as the growth
  moves on. Loose parts such as wings or a tail start from the point nearest what has already grown. The triangles come
  in as shards of mixed sizes, big plates and small chips, each a little early or late, so the growing edge is ragged.
  Your lead follower builds up the same way when it comes out, changes or evolves, and so do the window's pictures of a
  creature you just caught, hatched or evolved, and any picture the window draws for the first time. It takes 1.5
  seconds for a one-tile creature and about 1.1 seconds more for each extra tile, up to 6 seconds. In RuneLite dark
  creatures simply appear; with **Window animations** set to Off the window's pictures skip it.

  The catch plays in shards too. Instead of shrinking into the jar, the creature breaks into shards that stream into
  its mouth, the nearest first, each glowing in its own colour. One that breaks free rebuilds itself outward from the
  shattered jar, and one that runs away rebuilds the same way, then comes apart from the head down as it runs instead
  of fading. The timing is the same as in RuneLite dark, which keeps the shrink, pop and fade. A jar thrown at a
  creature that is still building hurries the rest of its build into 0.4 seconds, so it is whole before
  the jar lands.

- **Earn jars by playing**

  You start with 10 Bronze jars. Walking earns more ("Found a Bronze jar" every 300 tiles), every level-up in the real game gives three, and battle wins
  can drop better ones as your trainer level grows.

- **Find specialty jars while skilling**

  Training a skill can turn up a jar that is much better on one kind of creature. Mining finds Cave jars for
  creatures you meet underground, Agility finds Swift jars for fast attackers, Prayer finds Blessed jars for
  undead and demons, and so on for almost every skill. When you own one that suits the creature in front of
  you, it shows up as its own **Catch** option with its odds. Every jar has its own small picture, in the Bag,
  on the champion cards and beside the "Found a ... jar" lines that float over your head.

  The Attack, Strength and Defence skills find their own jars: **Stab** jars (Attack), **Slash** jars (Strength)
  and **Crush** jars (Defence), each ×2.5 on creatures of that style. A save from before the split turns its old
  Warrior jars into the three, a third each, with any left over going to Crush.

- **Combat styles**

  Every creature has one of five styles, taken from how the monster really fights on the wiki; monsters the wiki
  does not give a style (an Imp, a Chompy bird, a Void Flare) have one picked by hand. An attack of the right style
  does 25% more damage and the wrong one 20% less.

  | Style  | Strong against | Weak against  |
  |--------|----------------|---------------|
  | Stab   | Slash, Ranged  | Crush, Magic  |
  | Slash  | Crush, Ranged  | Stab, Magic   |
  | Crush  | Stab, Magic    | Slash, Ranged |
  | Ranged | Crush, Magic   | Stab, Slash   |
  | Magic  | Stab, Slash    | Crush, Ranged |

  To remember it: Stab and Slash beat Ranged, Ranged beats Magic, Magic beats Stab and Slash. Crush is the odd one
  out: it beats Magic and falls to Ranged. Among the melee styles, Stab beats Slash, Slash beats Crush and Crush
  beats Stab. There is one starter for each style. Friends on an older version cannot battle or trade with you.

- **Healing items**

  Four items help a hurt creature. A **Small salve** restores 25% health and a **Large salve** 60%. A **Revive
  draught** lifts a creature that is too tired to battle (below 25% health) to 50%, and also brings back a creature
  that has fainted, to 50%, anywhere. Salves do nothing for a fainted creature. An **Antidote** cures poison,
  venom and burn, in battle only. Small salves turn
  up while training Herblore or Cooking and after about one battle win in ten; Herblore also finds Antidotes.
  Bigger XP drops find more, up to a 30% chance, and the roll is separate from the specialty jar's, so one drop can
  give a jar, an item, both or neither. Battle wins can also drop a Large salve (3%) or a Revive draught (2%), and
  your first win over each City Champion pays 2 Large salves and a Revive draught. Right-click a creature in the
  Party and choose **Use item** to pick an item that would help it; one that would do nothing is not
  offered and never spent. Health also comes back by itself over five minutes, except for a fainted creature. The Bag
  shows how many of each you own, greyed at zero. In the Bag, a picture with no number means you have one. Items
  cannot be traded.

- **Held items**

  Each creature can hold one item into battle. Right-click it and choose **Give item**, or **Take item** to put it
  back in your Bag, which shows what you own under your jars. A creature's Summary shows what it holds.

  | Item | What it does | Found while training |
  | --- | --- | --- |
  | Honing steel | Stab moves hit 10% harder | Crafting |
  | Whetstone | Slash moves hit 10% harder | Smithing |
  | Maul weight | Crush moves hit 10% harder | Mining |
  | Fletching kit | Ranged moves hit 10% harder | Fletching |
  | Rune pouch | Magic moves hit 10% harder | Runecraft |
  | Cooked meal | Heals 1/16 of full health after each round | Cooking |
  | Antipoison charm | Cannot be poisoned or envenomed | Herblore |

  **Berries** work once and are then gone. You find them while training Farming, the better ones at higher levels.

  | Berry | What it does | Farming level |
  | --- | --- | --- |
  | Redberries | Below half health: heals 25% | 10 |
  | Cadava berries | Below half health: attack +25% until it leaves the fight | 22 |
  | Dwellberries | Below half health: defence +25% until it leaves the fight | 36 |
  | Jangerberries | Cures the first status it gets | 48 |
  | White berries | At full health, survives a knockout blow with 1 HP | 59 |
  | Poison ivy berries | Poisons the first creature that hits it | 70 |

  About one battle win in 50 also drops a held item. Held items work in friend battles, where no berry is used up.
  They cannot be traded: a creature you trade away leaves its item in your Bag, and so does one you release.

- **Everything shows where it happens**

  News about a creature floats over that creature: it appeared, you caught it, it broke free. Things you find or
  earn, such as jars and level-ups, float over your own head.

- **Boss eggs from real kills**

  When the game tells you a boss kill count (`Your Vorkath kill count is: 12.`), you may find that boss's egg. The
  first kill of each boss the plugin sees always gives its egg, and after that one kill in 20 does. A completed
  raid counts as one kill of its final boss: the Great Olm for the Chambers of Xeric, Verzik Vitur for the Theatre
  of Blood and Elidinis' Warden for the Tombs of Amascut, solo or in a group. The egg appears after the fight
  (`You found a Vorkath egg!`) and works in instances, where no wild creature ever turns up. It shows in the Bag as `Vorkath egg` and hatches by walking into that exact boss at the level of its tier (see Eggs hatch as you walk), rolled and
  gilded like any other egg. Nothing about loot is read, only the kill-count line. With three eggs already carried the new one
  waits, one per boss, and arrives when a slot frees up (a waiting egg is lost if you log out, and the first-kill
  egg is then given again at the next kill). Re-fightable instance bosses such as Vorkath are in the Creature Log
  because of this, though they never turn wild. A boss egg can be given to a friend in a trade.

### Your team

- **Your first creature**

  A new player sees **Choose your first creature** at the top of the Party tab: an Imp (Slash), a Gnome Archer
  (Ranged), a Wizard (Magic), a Bat (Stab) or a Frog (Crush), one of each style. Each card shows the portrait, the style, the temperament and
  rating it rolled (rolled like a catch, so two Imps differ) and what it grows into. Click a card, then **Yes**: the
  creature joins as your lead at level 5 and starts following you. All five are rolled once and stay the same while
  you look at them. It is an ordinary creature from then on, never gilded. It counts in the Creature Log, but not
  for the daily tasks, the login streak or trainer XP, because it is not a catch.

  The offer shows only while your team and Storage are empty and you have caught nothing. Until you pick, nothing
  progresses: wild creatures still appear but refuse a jar (`Choose your first creature first.`), and there are no
  battles or trades, no jar finds, items, XP, eggs, daily tasks, milestones or boss eggs, and nothing new in the
  Creature Log. What you walked and the XP you earned before picking are not paid later. 

  The lines they grow through: Imp, Lesser demon (Lv 20), Greater demon (Lv 40), Black demon (Lv 60). Gnome Archer,
  Archer (Lv 20), Tower Archer (Lv 40), Elf Archer (Lv 60). Wizard, Dark wizard (Lv 15), Elite Dark Mage (Lv 40).
  Bat, Giant bat (Lv 12), Dire bat (Lv 40, underground). Frog, Big frog (Lv 10), Giant frog (Lv 40).

- **Your XP trains your creatures**

  Every XP drop you earn, in any skill, also trains your team of up to six creatures. The creature in the lead
  slot learns twice as fast.

- **XP you gain while away**

  XP gained somewhere the plugin was not running, such as on mobile, in the official client or with the plugin
  switched off, counts the next time you log in. The plugin remembers your XP in every skill, and at login it
  compares that with what the game reports now. No web request is made.

  What it pays: creature XP at one point for every 10 XP gained, shared **equally** across your whole team, with no
  extra share for the lead (a bond bonus still applies to each creature); specialty jars and healing items by skill,
  at the usual rate of one jar for every 20,000 XP and one item for every 30,000 XP (the part of a jar that is left
  over is a chance); and 3 Bronze jars for each level you gained. You see up to three short lines: how much your team
  trained, the jars found and the items found.

  What it does not pay: steps, egg hatching, Bronze jars from walking, bond, daily and weekly tasks, days played and
  anything that needs a place or an action, because the plugin cannot know when or where the XP was gained. At most
  1,000,000 XP of one skill and 3,000,000 XP in all count in one login; the rest is dropped, and the first line says
  it was capped.

  It needs one login with the plugin first: the first login after an update only records your starting point. XP
  from seasonal, deadman, tournament and similar worlds never counts. Turn it off with **Count XP gained while away**
  in the settings; XP gained while it is off is not counted later.

- **Your lead walks with you**

  Your lead creature follows a step behind you as a small copy of itself, so it never gets in the way. A gilded
  lead follows in gold. A creature looks like the monster you caught: the small Monkey Guard stays small, in the
  follower, the Party row and the battle scenes. Creatures that hatch, evolve or come from a trade, and creatures
  caught before this was added, look like the species' usual monster. Only you can see it, it cannot be clicked, and
  you can switch it off in the settings.
  When you stand still it wanders around within 3 tiles of you, and walks back to your trail when you set off; the
  setting "Lead wanders when you stop" turns that off.

- **Every creature is one of a kind**

  Each creature you catch or hatch rolls four hidden bonuses, for health, attack, defence and speed, and one of ten
  temperaments. A roll runs from -5 to +5 and is worth 1.5% of that stat, so a creature is up to 7.5% stronger or
  weaker in each. A temperament is either Steady, which changes nothing, or gives 10% more of one stat and 10% less
  of another: Brave (attack up, defence down), Reckless, Fierce, Guarded, Stubborn, Hardy, Stout, Hasty and Nimble.
  The four rolls add up to a rating: Weak, Average, Strong or Exceptional. The card shows the temperament beside the
  style and the rating on the right, and hovering explains them: the temperament with its effect (`Nimble: +10% Speed, -10% Health`) and each
  stat's roll with the net percentage it really gets from roll and temperament together (`Speed -4 (+3%)`).
  Average creatures show no rating word, and a rated lead shows its rating in place of "Lead". Catching a rated
  creature adds a line with its rating. The faster creature strikes first in a battle; with equal speed the higher
  level goes first, and then it is a coin toss. Wild creatures fight at average until you catch them. Creatures
  you had before this update keep exactly the strength they had: average rolls and the Steady temperament. A
  creature keeps its rolls when it evolves, moves to Storage or is traded.

  A species with a higher combat level is stronger, but each doubling of the combat level adds the same amount, so
  the gap between a weak monster and a boss is far smaller than in the game. At creature level 99 the strongest species
  have about three times the stats of the weakest, and a well-trained common creature stays worth using.

  On top of that, every species has its own make-up, taken from the real monster in the wiki: its hitpoints, its
  strongest hit, its defence level and how fast it attacks, each compared with what is usual for its combat level.
  A species is up to 25% stronger or weaker than the baseline in health, attack, defence and speed, and the four
  are balanced against each other, so a tough species pays for it somewhere else. A monster that attacks every
  three ticks or faster really is fast and strikes first. When a stat is 12% or more away from the baseline the
  card names it beside the style: Tough or Frail (health), Hits hard or Hits soft (attack), Sturdy or Brittle
  (defence), Fast or Slow (speed). Hover the card for all four percentages. A creature that evolves is never worse
  in any stat than the stage before it, and wild creatures have the species' make-up too.

- **Nicknames**

  Right-click a creature in Team or Storage and choose **Rename...** to give it a name of 1 to 12 letters, numbers,
  spaces or hyphens. The nickname shows on its card (hover the card for the species), in Storage, in battle
  lines and in level-up and evolution lines, and a creature keeps it when it evolves. Leave the box empty to go
  back to the species name. With **Show lead's name** on (the default), your lead's name (its nickname, or its species name
  without one) floats above it at half opacity as it follows you. Nicknames stay on your computer: friends never see them, and a creature you trade away
  arrives without one.

- **Moves**

  Every creature knows up to four moves. A move has a style (Stab, Slash, Crush, Ranged or Magic), a power (1 is a plain
  attack), an accuracy (a move below 100% can miss and does no damage then) and sometimes an effect. A creature
  starts with the newest four moves its level has unlocked. New moves unlock at set levels: a dragon bites at level
  1, claws at 10, uses Dragonfire at 20 and Inferno at 40, a wizard goes from a strike to a bind to a blast, a spider
  adds a venom bite, and about twenty families have a pool of their own, written in the table
  `scripts/move-pools.json`. A new move is learned at once while the creature knows fewer than four ("Bob learned
  Dragonfire!"). With four known it waits ("Bob wants to learn Dragonfire"): a gold **New move** line shows on the
  creature's card (in a small window it is just the move's name beside a gold star), and clicking it (or **Moves...**
  in the card's right-click menu) lets you pick a move to forget or skip the new one. Hover a card to see its moves with their power and accuracy. An evolved creature keeps the
  moves its new species can still know. A wild creature has the newest four moves its level unlocks, and an
  automatic battle picks a move for your creature by power, accuracy and the style match-up. Friends see the same
  moves, and a friend's creature can only use moves its species could really know.

- **Support moves**

  21 moves deal no damage. They heal (**Mend** 30%, **Eat** 40%, **Soul leech** 1/12 of full health each round for
  5 rounds, **Purify** cures a status and keeps new ones off for 3 rounds), raise your own stats (**Focus**, **Stone
  skin**, **Quicken**, **Piety**), pray (**Protect from Melee**, **Missiles** or **Magic**: 60% less damage from that
  style for 2 rounds), lower the foe's (**Intimidate**, **Weaken**, **Curse**, **Confuse**, **Ink cloud**, **Web**),
  put a status on it (**Entangle** stuns, **Toxic spit** poisons, **Scorch** burns) or **Taunt** it into plain
  attacks for 2 rounds. Every family learns at least one; `docs/MOVESETS.md` lists who learns what. A creature
  learns them as it reaches their levels, so one that was already past a level when they arrived does not get that
  move. A move whose
  effect is already on fails and wastes the turn ("Bob uses Focus, but it is already on"), as does a status move on
  a foe that has a status or is immune. Mend and Eat work twice a battle; in the Elite challenge the two uses last
  the whole run. Effects end when the creature leaves the fight or the battle ends, and are never saved. The battle
  box shows them as tags after the name (ATK+, DEF-, PRAY, LEECH, WARD, TAUNT). A creature starts with at most two
  support moves, and an automatic battle uses one only when it helps: it heals when low, prays against the foe's
  strongest style and buffs on its first turn, never when it can win with an attack. Friend battles need party
  protocol 11.

- **Status effects**

  Some moves can leave a creature **poisoned** (PSN), **envenomed** (VNM), **burned** (BRN), **frozen** (FRZ) or
  **stunned** (STN) after a hit: a venom bite or a scorpion's sting poisons, a constrictor envenoms, Dragonfire and fire
  spells burn, an icy breath freezes, a bind or a shield bash stuns. A poisonous creature's melee hit also poisons one
  time in five. Poison and burn take 1/16 of full health at the end of each round and venom takes 1/20, then 2/20,
  then 3/20 and on, all for four rounds; a burned creature's melee hits do a quarter less. A frozen creature loses
  one or two turns and a stunned one has a 50% chance to lose each of three turns. A creature has one status at a
  time, poisonous creatures cannot be poisoned or envenomed and fiery ones cannot be burned. A status ends with its
  time, when the creature is switched out and when the battle ends; it is never saved. The battle text says it
  ("Bob is poisoned!", "Bob is hurt by poison -3 (12/40)", "Bob is frozen solid", "Bob shook it off"), a small
  coloured tag floats over an affected creature in a battle that is acted out, and the battle box shows the tag next
  to each name. A wild creature with a status is easier to catch while it lasts (see **Catch** below). Friends see the same statuses (party protocol 4).

- **Fainting**

  A creature of yours that reaches 0 health in a battle (wild, City Champion, rematch, rival or Elite) faints: the
  line `Bob fainted. Revive it at a bank` appears, its portrait turns grey and dim with a **Fainted** tag (on the
  Party tab `Revive at a bank` takes the place of its health bar), and it never rests back up, in the team or in
  Storage. When you reach a city, a team town or a bank, or open the bank, every fainted creature stands up by itself
  at 50%, except during an Elite run. A creature that wins with health left just rests as before.
  **Revive** (right-click a fainted creature in Party, Summary or Storage) brings it back at 50% for free, but only
  where you may change your team: in a city or team town, near a banker, bank booth or chest, or with the bank open.
  Away from those it is dim (`Needs a city or bank`), and during an Elite run it is dim too (`Finish the Elite run`).
  A **Revive draught** works anywhere, also during an Elite run: **Use item** on the fainted creature. Fainted
  creatures still get training XP and can still be made the lead, but they cannot be traded. If your lead has fainted,
  the first creature that has not follows you and fights, and takes the lead after the battle. If everything you own
  has fainted, you have no draught and nothing living to catch with, a passing healer stands your first creature up at
  25% health 10 minutes after the last one fainted.

- **Battles that play themselves**

  Choose **Battle** on a wild creature and your lead fights it right away. When it faints, the next creature of
  your team that can fight steps in by itself ("Go, Bob!") and the battle goes on; it is lost only when your whole
  team is down. Creatures below a quarter of their health sit out, so when the lead is too tired the first rested
  creature opens. A creature that reaches 0 health **faints**: it does not rest back up and sits out every battle
  until you revive it (see **Fainting** below). A win pays once and the creature that lands the last blow gets the creature XP. Each hit floats over the creature's
  head, and the hits your own creature takes float over yours, so you never have to stop skilling or fighting. There are five styles and each beats two and loses to two (see the chart below). A creature's
  card tooltip reminds you of its style's match-up. There is no opening line: the fight goes
  straight from the face-off to the first blow. A creature that loses to you is easier to catch. Every attack is one of the creature's moves, and the
  line says which ("Bob uses Dragonfire: -14" or "Bob's Bite missed"); see **Moves** below.

  With **Battle animations** on (the default), your lead walks up to the wild creature and they face each other
  two tiles apart (one tile when the far spot cannot be reached). The lead walks round walls and objects, and
  every step of a melee attacker is over open ground. When the lead has no way to get to the wild creature (it
  stands behind a fence), the battle is shown as text and says so once. Each hit plays as an attack by one and a flinch by the
  other, one every 3 game ticks, and the flinch and the floating line come at the same moment of the turn for every
  attack. A Stab, Slash or Crush attacker steps up, strikes and steps back. A Ranged or Magic attacker stays where it is and an
  arrow or a bolt flies from one body to the other, at the height each is drawn at; a dragon steps in to bite but
  stays put to use Dragonfire, and a wyvern uses Icy breath. A move that misses is acted out like a hit, but the
  other creature does not flinch.
  The arrow, bolt and breath are drawn on your own screen only, they are not real game projectiles, so other plugins
  do not see them. A wild creature you beat stays down; one that beats you gets up again after a few seconds. Your
  lead then walks back to you. The fight is played on the wild copy itself, which turns to face your lead. Only you see any of this, and the real monster is
  untouched. A breath plays the creature's breath animation. Creatures with no animation for a
  move lunge or tip over instead. Every variant of a monster that shares its name (a goblin of any kind, a small or a big
  Monkey Guard) has its own animations, and a monster the data does not know yet stands and walks the way the game
  draws it. Switch it off in the settings.

  **Catch a knocked-out creature.** When your lead wins, the wild creature lies knocked out and stays down until its
  time as a wild creature runs out, at least 10 seconds.
  The jar bubble, or **Catch** in the right-click menu, throws your selected jar (you can also do this
  while it fights). A knocked-out creature is 1.5 times as easy to catch (x1.5), the same as one you have
  worn down to almost nothing mid-battle. Caught: the jar
  flies to the lying creature, which shrinks into it (it does not get up to flinch). Broke free: it pops back out still down. Ran away: it pops back out standing and runs off fading out, and it
  is no longer wild. A jar thrown while it still fights is played on the creature the same way.

- **Follower bubbles**

  Rest your mouse on your lead creature for a moment and bubbles pop out above it: **Switch**, **Item** and, in a wild
  battle, **Run**. Click Switch or the backpack, or hold the mouse on either, for the list. Out of battle Switch
  changes your lead and items work on any team member they would help. In a battle you steer they do what the battle
  box does and are dim until it is your turn. A wild battle that plays itself offers **Switch**, **Item** and **Run**;
  a switch takes the place of your creature's next attack. The bubbles pop out one after another and go back the same
  way. A click on Item, the backpack, opens your items: click the one to use, then the creature if it would help
  several. Wild creature bubbles come first when both would show. Neither kind opens while the bank or another
  interface is under your mouse. The **Follower bubbles** setting turns them off.

- **Using an item in a battle that plays itself**

  In a wild battle that plays itself, click the backpack over your creature, or press the **Item** hotkey, and pick
  an item that would help. It takes the place of your creature's next attack, so the other creature attacks. A newer
  item, a jar or **Run** replaces the one waiting. The item is spent only when its turn is played: it stays in your bag if it
  would do nothing by then, or if the battle ends first, or you walk away or log out. With no click the battle plays
  itself as always. City Champion, rival and Elite battles that play themselves take no items.

- **Catching in a battle that plays itself**

  In a wild battle that plays itself, the creature you are fighting keeps its bubbles (Battle stays grey): click the
  jar bubble, or press the **Catch** hotkey, to throw the jar you have selected, and right-click the jar bubble to
  pick another jar. You can also right-click the creature and pick **Catch** (with two or more kinds of jar it lists
  them all, best odds first).
  "Throwing a ... jar next" shows, and the jar takes the place of your creature's next attack, with the same odds as
  in a battle you steer: the more health the creature has lost, the better. A newer jar, an item, a switch or **Run**
  replaces the one waiting. The jar is spent only when its turn is played. A catch, or a creature that runs off, ends
  the battle; a creature that breaks free attacks and the battle goes on. Nothing waits while a fainted creature is
  being replaced.

- **Running from a battle that plays itself**

  A wild battle that plays itself can be run from too: press the **Run** bubble over your creature, or set a **Run**
  hotkey. The try takes the place of your creature's next attack, with the same odds as below. Walking away or logging
  out does not run: the battle is finished and counts as usual.

- **Turn-based battles**

  Turn on **Turn-based battles** in the settings (it is off by default, and then every battle plays itself as
  described above, with your whole team: the next creature steps in on its own). A battle with a wild creature or a City Champion then waits for you each
  turn, and the battle controls box appears on the game screen, with both creatures' health, a
  countdown bar and five buttons:

  - **Attack**: your creature attacks, then the other one does (or the other way round: the faster creature is
    first, and a level tie is a coin toss). A creature that knows more than one move opens the list of its moves
    under the button; pick one. Each button shows the move's name: rest the mouse on it to read its style, power,
    accuracy, effect and uses left under the list. A move with no uses left is greyed. The Attack hotkey and the
    10-second timeout let the creature pick for itself.
  - **Switch**: pick any other creature of your team that can still fight. It costs your turn, so the other creature
    attacks the one that steps in. When your creature faints you must pick the next one, and that switch is free.
    The battle is lost when your whole team is down. Only creatures rested to a quarter of their health or more
    take part, and a creature that fainted in an earlier battle sits out.
  - **Catch** (wild creatures only): throws your selected jar (pick it on the Bag tab). The chance grows with the
    health the creature has lost, from the normal chance at full health up to 1.5 times it near zero. A status helps
    too: x1.5 while the creature is frozen or stunned, x1.25 while it is poisoned, envenomed or burned (the right-click
    menu shows the odds). A jar that does not hold costs your turn and the creature attacks; a catch or a creature that
    runs off ends the battle with the usual catch scene.
  - **Item**: uses a healing item you own as your turn, so the other creature attacks. A Small or Large salve heals
    a creature of your team that is still up and hurt, a Revive draught brings back a creature that fainted in this
    battle at half health, and an Antidote cures poison, venom or burn on the creature in the fight. The button lists
    only items that would do something and asks which creature when an item could help several. The item is spent
    once the turn is played, and nothing is spent when it would do nothing. From a creature's menu in the window,
    items cannot be used while a battle is on.
  - **Run**: ends the battle. Nothing is won and that creature cannot be battled again. Against a wild creature the
    try can fail: the chance is 50%, plus or minus 3% for each level your creature that is out is above or below
    it, plus 20% if it has a status effect, never under 10% or over 95%. A failed try costs your turn and it
    attacks. Champion, Elite and friend battles are always left at once. Logging out, hopping, walking more than 15
    tiles away or the monster going away always ends a battle you steer.

  Choose nothing for 10 seconds (set **Seconds per turn** from 5 to 30) and your creature attacks by itself, or steps
  in the next creature after a faint. A small prompt on the game screen shows whose turn it is, the time left and both
  health values, and you can set **Attack**, **Switch**, **Catch**, **Item** and **Run** hotkeys (none are set by
  default, so no key is taken from chat or dialogue, and they work only while a choice is open, except Catch, Item and
  Run, which also work during a wild battle that plays itself). The Switch hotkey steps in the first creature that can
  fight, and the Item hotkey uses the first item that would help (Small salve, Large salve, Revive draught, Antidote);
  use the box's buttons to pick a creature or an item.

  Every blow and every switch ("Go, Bob!", "Bob comes back", "You ran away") floats as it happens, with no summary.
  With **Battle animations** on, the scene waits for you between turns: the lead and the wild creature (or the two
  teams in a champion battle) stand ready, a creature that steps in takes the lead's place and one that faints lies
  down and is replaced. With it off, the same battle is played with floating text only. Winning pays the same as an
  automatic win (XP for the creature that won, jar and egg drops, the champion's sigil, tasks), and a beaten wild
  creature lies knocked out and can be caught at the x1.5 odds. A friend battle is played turn by turn only when you and the friend both choose (see Friends below).

- **Creatures evolve**

  Many creatures grow into a stronger relative when they reach a certain level: an Imp becomes a Lesser demon,
  then a Greater demon, then a Black demon. There are over 150 evolutions to find.

  A few evolutions ask for more than a level. A Zombie, Skeleton, Ghost, Banshee or Vampyre only grows **at night**
  (20:00 to 06:00 on your computer's clock), and a Giant bat, Rockslug, Bloodveld, Crypt rat and other cave dwellers
  only grow **underground**. A creature that has the level but not the moment waits, and its card says what for, for
  example `Evolves at night`. It evolves as soon as the night falls or you walk into a cave, with no XP needed. Only
  your team evolves; creatures in Storage wait. Some species grow into different creatures depending on the
  condition: a Rat becomes a Giant rat on the surface but a Crypt rat underground, and a Wolf becomes a Dire Wolf by
  day but a Werewolf at night. Each Creature Log entry shows these conditions beside the stages you know. Every
  condition can be met alone, and no creature needs a trade to evolve.

- **Releasing creatures**

  Right-click a creature in Storage and choose **Release**, or press **Select** at the top of the Storage page, tick
  as many creatures as you like and press **Release selected**. Filter first, then **Tick all shown**, to release a
  whole set at once. One confirm lists the first 10 names, counts the rest and shows the total XP. Your
  lead creature gains creature XP for each one: 20 plus 4 for every level of the released creature, times 1 for a
  Common, 1.5 for an Uncommon, 2 for a Rare, 3 for an Epic and 4 for a Legendary. A Level 10 Common pays 60 XP. The
  XP counts like any other, so it can level the lead, teach it moves and evolve it. A release never pays jars or
  items, so catching and releasing cannot make jars. With no creature on your team the release pays nothing. A
  gilded creature, one rated Strong or Exceptional, and one with a nickname ask a second time. A creature promised
  in a trade is skipped, and so is a locked one.

- **Locking a creature**

  Right-click a creature on the Party or Storage page and choose **Lock** to keep it safe. A locked creature shows a
  small padlock and cannot be released or traded: **Release** and its place in the trade list are greyed and say
  **Locked**, **Tick all shown** skips it, and a friend who asks for it is turned down. It still leads, moves,
  evolves and battles as before. **Unlock** undoes it. The lock stays on your computer, so a creature you receive in
  a trade arrives unlocked. A creature that an accepted trade is about to give away cannot be locked. **Start over**
  removes locked creatures with everything else.

- **Eggs hatch as you walk**

  Battle wins sometimes drop an egg. Carry up to three, and each hatches into a new creature once you have
  walked far enough. Rarer eggs take longer and hatch rarer creatures: a Common egg needs 1,000 tiles, an Uncommon
  1,600, a Rare 2,400, an Epic 3,200 and a Legendary 4,000. An egg you already carry keeps its old target.
  The creature that hatches starts above level 1 for the rarer tiers: Common hatches at level 1, Uncommon at
  level 5, Rare at 10, Epic at 20 and Legendary at 30, and a boss egg hatches at the level of its boss's tier
  (Vorkath, a Legendary, at 30). From there it levels like any other creature. An egg that is ready while your team
  and Storage are both full waits: release some creatures in a city or bank, and it hatches as you go on.

- **Gilded creatures**

  One wild creature in 500 is gilded: gold outline in the world, gold name in your window. They are only for
  showing off.

- **Bond**

  Each creature has a bond, shown as up to five hearts under its name on its card. Only your lead earns it: 1 point
  for every 100 tiles you walk with it following, 5 for a battle it wins, and 20 for a City Champion or Elite win
  with it as your lead. The hearts come at 100, 400, 1,200, 3,000 and 6,000 points. From the first heart a small
  heart shows beside its name over the follower. Three hearts give it 2% more creature XP, four give 4%, and five
  give 5% and gold hearts. A bond never changes a battle. It stays through evolution, Storage and renaming, is lost
  when you release the creature, and starts at zero after a trade.

### Spawn variety

- **Featured today**

  Each day one species of every rarity is featured, the same for every player on the same plugin version, and a
  featured species turns wild three times as often (this multiplies with the tier's own factor). Fishing,
  Woodcutting, Mining, Farming and Hunter encounters are weighted by tier in the same way. The Today section in the
  Collection tab names the featured species and shows when they change (midnight UTC). A star marks them in the Log,
  and the Log's filter has a
  **Featured** choice.

- **Night**

  Between 20:00 and 06:00 on your computer's clock, undead, demons and other unholy creatures turn wild twice as
  often.

- **Weekend events**

  Each Saturday and Sunday (UTC) one group turns wild twice as often and is gilded twice as often: Dragons, Undead,
  Tide, Giants, Slayer monsters or Goblins, a new one each week. When boosts overlap they multiply, up to six times.

- **Roaming creatures**

  One wild creature in 20 is a stronger roaming one: 10 levels higher, with "Roaming" in front of its name. Beating
  one drops an egg 30% of the time instead of 10%, and the egg is one rarity higher.

  Switch featured species, night, weekend events and roaming creatures off with **Spawn events** in the settings.

### Daily and weekly tasks

- **Three daily tasks and one weekly task**

  Every day at 00:00 UTC (the same moment the game's daily reset happens) three new tasks appear, and a new weekly
  task every Monday. They are the same for every player. Daily tasks are things like catching a few creatures,
  catching ones of one combat style, catching one underground, winning battles, walking, gaining XP in any skill or
  hatching an egg. The weekly task is bigger: beat a City Champion, catch 25 creatures, win 15 battles or walk
  10,000 tiles (the daily walking task is 1,200 tiles). They show on the Tasks tab (and the top three in the Party tab), with a bar for each and the time left to the reset.
  Setting the computer's clock back gives no new tasks. When the stored day is more than two days ahead of the
  clock, the clock is taken to have been wrong: the tasks return to today, marked as done, and new ones can be
  earned from the next day.

- **Rewards are paid for you**

  When a task is done the reward is paid at once and floats over your head: 2 jars of the best tier you have
  unlocked, or 100 trainer XP, for a daily task; 5 jars and a Rare egg for the weekly one. When you have no room
  for an egg you get 5 jars instead.

- **Days played**

  The first catch of each UTC day pays 2 Bronze jars and adds a day to your days played. The count only goes up:
  missing a day costs nothing. Every 7th day played pays an Uncommon egg. The window shows the day you are on
  and how many days are left to the next egg. The plugin goes by your computer's clock, so changing the clock would
  cheat; nothing stops that in a single-player side game.

- **Where to find each species**

  Click a row of the Creature Log, also one you have never met, and the strip at the bottom says where to get it:
  **Found near:** two or three places with the most of them, the skill that brings it, or **Egg from ... kills** for a
  boss. The places come from the OSRS Wiki; a few raid and minigame monsters have none.

- **Catch chains**

  Catch the same species again and again and it turns up gilded more often: twice as often from 10 catches in a row,
  three times from 20 and four times from 31, on top of the Gilded charm and weekend events. Catching another species
  ends the chain, and so does the chained species running away; a creature that only breaks free does not. A wild
  creature of the chained species shows the count in its tooltip and info card. The Collection page shows the chain
  too, with a pin button that puts it in the pinned tasks box.

- **Research**

  Every species you have met has three to five research tasks, shown in the Creature Log's bottom strip (hover it for
  the whole list): catch 3 of it (one for an Epic or Legendary), win 5 battles against it, see it use its strongest
  attack, catch one at night (unholy creatures) or underground (species that live there), and evolve one if it can. A
  boss asks you to own one and to win 5 wild battles with it. Finishing a species pays one jar of your best tier and
  100 trainer XP. Finish 50 species for the **Researcher** title. Catches you made before count; wins and the rest
  start from now.

### Creature Log milestones

- **Rewards for a growing Log**

  Catching new species pays rewards once each, at 25, 50, 100, 250, 500, 750 and 1,000 species: 5 Iron jars; 5 Rune
  jars and a Rare egg; 5 Dragon jars and an Epic egg; the **Gilded charm**; 10 Dragon jars and a Legendary egg; 10
  Dragon jars and an Epic egg; then 3 of every specialty jar and a Legendary egg. The charm
  is not an item: from then on gilded creatures turn up twice as often (1 in 250 instead of 1 in 500), in the wild
  and from eggs. A **complete Log** (every species) pays a Legendary egg and the title
  **Master Collector**. Completing a family, such as every goblin or every dragon, pays 3 jars of the family's specialty
  type and an egg of the rarest creature in it. Milestones you had already reached are paid when you log in. When
  your egg bag is full an egg reward waits until you have a free slot.

- **Progress on the Collection tab**

  The Collection tab shows the next goal with a bar (`Next: 100 species`, `87 / 100`), and the Tasks tab lists
  every milestone and family with its bar, its reward and a tick once it is paid.

- **Titles**

  The Bag tab shows your title next to your trainer level: **Grand Champion** after the Elite challenge,
  **Master Collector** for a complete Log and **Researcher** for 50 finished species. When you hold more than one,
  click that line to switch between them. The one you pick is saved. Until you pick, Researcher shows before Master
  Collector, and Master Collector before Grand Champion.

- **Species that are not in the game**

  A monster that a player cannot actually meet in the live game, that only existed for a limited time (an event, a
  beta, a league or Deadman Mode), or that only exists during a quest, is not in the species list at all. Every
  species in the Log can be met by a player who has finished every quest.

### City Champions

- **Six leagues, eight champions each**

  Forty-eight cities and towns each have a champion with a team of three. Stand in the city, open the Battle tab and
  challenge them with your whole team. Your first win earns the city's sigil and a stack of better jars. No town needs
  a Master or Grandmaster quest to reach.

  In a city with a champion, the top of the Battle tab says **You are in** and the city's name, with a row for that
  champion: its levels, whether you have beaten it, and the **Challenge** button (**Rematch** once you have). This is
  the only Challenge button for that champion; its card further down shows its team and reward.

  | League | Cities, easiest first |
  |---|---|
  | Misthalin & Desert | Lumbridge, Draynor Village, Al Kharid, Varrock, Edgeville, Pollnivneach, Nardah, Sophanem |
  | Asgarnia & Karamja | Port Sarim, Taverley, Burthorpe, Brimhaven, Falador, Tai Bwo Wannai, Shilo Village, Mor Ul Rek |
  | Kandarin | Witchaven, Port Khazard, Catherby, Tree Gnome Village, Tree Gnome Stronghold, Seers' Village, East Ardougne, Yanille |
  | Fremennik & Troll Country | Rellekka, Miscellania, Neitiznot, Keldagrim, Etceteria, Jatizso, Lunar Isle, Troll Stronghold |
  | Morytania | Port Phasmatys, Canifis, Mort'ton, Burgh de Rott, Slepe, Mos Le'Harmless, Meiyerditch, Ver Sinhaza |
  | Kourend & Varlamore | Port Piscarilius, Hosidius, Auburnvale, Tal Teklan, Lovakengj, Shayzien, Arceuus, Civitas illa Fortis |

  The Battle tab has a card for each league with how many of its sigils you hold. The league you are standing in is
  open; the small arrow on each card opens and closes it.

  Every city has its own badge: a cut stone in its own colour and shape, with an emblem of the place (a castle tower
  for Lumbridge, an anchor for Port Sarim). The badge on the champion's card is grey until you win the sigil, full
  color once you have it, and gold after you win the rematch.

- **Start anywhere**

  Every league is open from the start. Each one gets harder with the number of *other* leagues you have won:

  | Other leagues won | City Champions | Elite challenge |
  |---|---|---|
  | None | levels 3 to 56 | levels 55 to 75 |
  | One or two | levels 45 to 75 | levels 70 to 88 |
  | Three or more | levels 65 to 85 | levels 81 to 96 |

  With **Battle animations** on, the battle is acted out beside you: the champion's first creature fades in about 3
  tiles away, your lead walks up to it, and they fight with the same attacks, arrows and breath as a wild battle.
  Three hits of each duel are shown (the first, one from the middle and the last) with their lines floating over the
  creature that was hit. The loser lies down for a couple of seconds and fades out, and the next creature of its team
  steps in; your lead is drawn as whichever of your creatures is fighting, and walks back to you afterwards. A
  knock-out line floats over you as it happens, and the verdict and any rewards float up once the scene is over. A
  battle of three creatures against three takes about 45 seconds at most. Creatures are drawn small, like your
  follower. The result is decided before the scene starts, so nothing in it can change the outcome. With the setting
  off, or when there is no room or no follower on screen, the battle is text only.

- **Rematches**

  Once you have won a league, each of its City Champions fields a second team of six creatures, at levels 54 to 81
  (68 to 90 with one or two other leagues won, 80 to 96 with three or more), harder in each later city. The
  **Rematch** button at the top of the Battle tab fights it in the same way as the
  first battle, in the city, automatic or turn by turn. Your first rematch win in a city turns its sigil **gold** and
  pays 5 Dragon jars. Win in any eight cities and the Log pays an Epic egg and 3 of every specialty jar. After that
  each champion pays 1 Dragon jar once per UTC day, the same day as the daily tasks; the card says "Reward ready" or
  when it comes back. A rematch won on a day that champion has already paid gives half the creature XP and nothing
  else. Rematches are not open during an Elite run. Until you have won its league, a champion is fought with the first
  team only.

### Your rival

- **Bryn, from the Battle tab**

  A rival trainer named Bryn has a card above the City Champions on the Battle tab. It shows what Bryn says, the
  team for the next battle, and what a win pays. While a battle against Bryn is acted out (**Battle animations** on),
  she stands behind her creature, facing you, when there is a free tile for her. When you pick a starter,
  Bryn takes the one that beats it: the Frog against your Bat, the Imp against your Frog, the Wizard against your
  Imp, the Gnome Archer against your Wizard and the Bat against your Gnome Archer. A save that never picked a
  starter gets the one that beats the style of your lead, or
  the Imp when none matches. The choice is saved the first time it is needed and never changes.

- **Five battles**

  Battle 1 opens with 2 sigils, battle 2 with 4, battle 3 with 6, battle 4 with 8 (from any league), and battle 5
  after your first Elite clear. Bryn brings 2 creatures, then 3, 4, 5 and 6, from level 12 up to levels 59 to 77, and the starter
  evolves along the way. The teams are fixed for each starter and are picked to answer its weak style. You can fight
  anywhere, with your whole team, and the battle plays like a City Champion battle: automatic, or turn by turn with
  **Turn-based battles**. It cannot be started during an Elite run. Bryn speaks before each battle
  and after you beat her, and her words float over her. She stays until her last line has faded. When she is not
  drawn, they float over you.

- **Rewards**

  The first win of each battle pays creature XP, trainer XP, jars of the best tier you have unlocked (3, 4, 5, 6 and
  8) and an egg (Rare, Rare, Epic, Epic, Legendary), as jars when you have no room for an egg. A loss costs nothing
  except the health your creatures lost (a creature that reaches 0 faints, see **Fainting**); rest or revive and challenge
  again. After battle 5 the card stays, marked beaten.
  Nothing Bryn gives needs another player.

### Elite challenge

- **One for each league**

  Once you hold all eight sigils of a league, its **Elite challenge** card unlocks under its champions. Go to the place
  it is held and press **Challenge**. The ground in front of a guild's door counts, so you do not need to be able to
  go in.

  | League | Elite challenge held at |
  |---|---|
  | Misthalin & Desert | the Champions' Guild, south-west of Varrock |
  | Asgarnia & Karamja | the Heroes' Guild, north of Taverley |
  | Kandarin | the Legends' Guild, north-east of Ardougne |
  | Fremennik & Troll Country | Waterbirth Island (Jarvald sails there from Rellekka) |
  | Morytania | the Barrows |
  | Kourend & Varlamore | Kourend Castle |

  You fight four Elite trainers with five creatures each, then the Grand Champion with six, all Epic or Legendary
  creatures, back to back with your whole team. Their levels are in the table under **City Champions**.

- **No resting**

  Your creatures' health carries from one battle to the next and nothing rests until the run ends. Between battles the
  card shows `Elite 3 of 5` with **Continue** and **Forfeit**. While a run is open you cannot change your team or
  battle anything else. A creature you catch, hatch or receive meanwhile goes to storage, so the team keeps the health
  it carried. Lose a battle, forfeit or log out and the run is over; the next attempt starts at the first
  trainer. A creature that faints in the run stays fainted for the run unless you use a Revive draught, and you cannot
  revive it at a bank until the run ends; fainted creatures stay fainted after it. You cannot start with a full egg bag (`Free an egg slot first`). The battles are acted out like a City
  Champion battle. With **Turn-based battles** off they are decided automatically.

- **Choosing your turns**

  With **Turn-based battles** on, every Elite battle waits for you each turn, as a City Champion battle does:
  Attack, Switch or use an item such as a salve. There is no catching. **Run**, walking far away or logging out
  during a battle loses it, and the run is over. While a battle waits, **Continue** and healing items on the cards
  are blocked (`Finish the battle first`); **Forfeit** gives the run up.

- **Rewards**

  The first clear of each league's challenge wins that league and pays 10 Dragon jars, 3 of every specialty jar and a
  Legendary egg. Your first win of any league earns the title **Grand Champion** (shown in the window). Clearing a
  challenge again pays 2 Dragon jars. Beating Elite trainers pays creature XP, half as much once you have won that
  league.

- **If you played before the leagues**

  Your sigils are kept: each counts for the league its city is now in. If you had cleared the Elite challenge, you
  have won Misthalin & Desert, you keep your title, and the rematches you had open stay open.

### Friends

- **Battle a friend's team**

  Join a RuneLite party with a friend, using RuneLite's Party plugin, and everyone in it who plays Gielinor Go
  shows up on your Battle tab. Challenge one and they are asked first: **Accept** and **Decline** appear on your
  card on their Battle tab. On Accept your two teams fight it out at once, with the result floating over both your
  heads. They have 50 seconds to answer; no answer counts as a no, and you are told. Starting another battle,
  logging out or hopping takes your challenge back. With **Accept friend battles** off, every challenge is turned
  down without asking. While somebody else is playing, the friends are near the top of the Battle tab, under
  your city's champion; when you are alone they are at the bottom.
  **A friend battle can faint your team.** Nothing is won, and both teams fight at full health, but a creature that
  reaches 0 health in it faints and needs reviving like any other; the health of the creatures that win is not
  changed. A creature that has fainted is not sent into a friend battle.
  When you and the friend both have **Turn-based battles** on, the battle is played turn by turn instead: each of
  you picks Attack, Switch or Item, and the turn is played when both choices are in. You have 20 seconds each turn;
  if the time runs out your creature picks for itself, and if your friend has not answered 10 seconds after that, the
  battle ends with no result. That wait starts when both of your choices are open, so a friend with animations off is not cut short by one with them on, and whichever of you ends the battle tells the other. Items are allowed: you may use up to as many of each as you owned when the battle began, and none is used up from your bag. Run, logging out, leaving the party or walking
  away ends it with no result. If either of you has the setting off, the battle plays itself as before. You only see
  your friend's choice once yours is in, but nothing here is checked against cheating, so battle people you trust.
  With **Battle animations** on, you each see the battle acted out beside you, the same way as a champion battle,
  drawn from the teams you both already showed each other: nothing extra is sent. A friend battle that plays itself
  is only acted out when you are not busy fighting or talking to something, so it never takes over a boss fight; you
  then get the text only. A friend's gilded creature is drawn plain.
  Both players need the same version of the plugin (moves and held items changed the battle rules, so an older build
  cannot battle a newer one): a battle with a player on another version is turned away with a line saying so.

- **Trade creatures and eggs**

  Offer a friend one of your creatures or eggs, for one of theirs or as a gift. They see the offer on your card
  and choose Accept or Decline, and nothing changes hands until they accept. A traded creature keeps its level,
  and an egg keeps the walking already done. Rolls and temperament travel with it, and the offer shows the rating. Jars cannot be traded. During an Elite run a new creature can only go to Storage, so a swap of a team creature is refused while Storage is full. Promised creatures and eggs cannot be released or hatched until the trade ends. If your friend confirms while you are in a battle, your half waits until it ends, and it still happens if the creature you promised faints in it. There is no server to referee, so a trade
  can complete on one side only: if either player leaves the party, logs out or changes world in the middle of a
  trade, one creature can end up with both of you while the other one is lost.

- **Only your party hears about it**

  The only things the plugin ever sends are your team (species, levels, rolls, temperaments, moves and held items), your trainer level, the rarities of
  the eggs you carry and whatever you put in a trade (never nicknames), and only to the people in your own party. You can turn
  battle challenges off in the settings.

### Sounds

- **Game sounds**

  A short sound from the game itself plays for a catch, a creature breaking free, a creature gaining a level, an
  evolution, an egg hatching, a gilded creature appearing, a sigil and a Creature Log milestone. No sound file is
  added: the plugin asks the game to play one of its own sound effects, so the game's sound effect volume applies
  and muting the game mutes them. Only one sound plays at a time (a second one within 0.6 seconds is dropped),
  except the gilded creature's sound, which always plays. Battle hits, jar finds and task progress are silent, and
  so is everything while the plugin is hidden in PvP areas. Switch them off with **Sounds** in the settings.

### The window

- **First-run intro**

  The first time you open the window, a short intro plays instead of the Party page. It starts with how things look: you
  pick a theme, and a small window beside the buttons keeps opening and closing the way that theme does. From
  **Confirm** on the whole intro uses it. The Wise Old Man then introduces the game, a Man in a jar demonstrates
  catching, and the style chart shows what each style beats. You pick **Automatic** or **Turn based** battles and your
  first creature (an Imp, Gnome Archer, Wizard, Bat or Frog), and meet Bryn, your rival, who takes the style that beats
  yours. Your choices save only when you press **Confirm**, and **Skip** or the X at the top right leaves at any time.
  **Replay intro** in the More menu plays the explanation again from its first line, with the choices you have now
  picked. You can change the battle type and the theme later in the settings.

- **Opening it**

  Click the jar button at the top left of the game screen to open and close the window, or set **Open window key** to
  do it from the keyboard. Rest the mouse on the jar and five small bubbles pop out around it: Bag, Collection, Tasks,
  Battle and Storage; click one to open the window on that page. The window has six tabs: **Party**, **Bag**,
  **Storage**, **Collection**, **Tasks** and **Battle**. The **More** button on the Party tab opens the change log and
  Feedback. Alt + right-click on the window puts it back to its normal size and place. Nothing is shown before your
  save has loaded; the jar says "Still loading your save." instead.

- **Party and Summary**

  Party lists your team of up to six as rows with portrait, nickname, gender, style, level, health and XP bars. A new
  player sees **Choose your first creature** here. Left-click a row for its **Summary** (left: style badge, name,
  gender and level, chips, picture, description and **Grows into...** with the next form, shown as `???` until you
  have seen or caught it; right: stat bars with their numbers, nature, bond hearts and moves). With the keys, press
  Enter or Space on a highlighted row for its Summary, and Enter or Space again there for the creature's menu. Esc or
  Backspace goes back to the same row. Right-click a row for **Summary**, **Make lead**, **Move to storage**,
  **Rename**, **Moves** and **Use item**, plus **Give item** when you have a held item, **Take item** when the creature
  holds one, **Revive** for a fainted creature, which has a grey, dim portrait and a **Fainted** tag, and **Lock** or
  **Unlock**. The Summary's menu has the same entries without **Summary**. A small column on the right shows your eggs,
  each with a dot in its rarity colour, and top tasks. Each portrait here, in the pinned party and in Storage has a
  soft, blurred view of the creature's home biome behind it.

  The Summary also says where and when the creature came to be, such as `Caught in Lumbridge, 12 Nov 2026`,
  `Hatched in Varrock, 3 Dec 2026` or `Gift from the Wise Old Man`. The place is the area the wild creature appeared
  in (a town, or a wider region such as the Wilderness, `Underground` in a cave and `Gielinor` anywhere else) and
  never changes. Creatures from before this feature, and creatures that came by trade, show only the day.

  Behind the picture on the Summary plays the creature's home biome (twelve of them, from caves to the Wilderness),
  and the two shift a little as your mouse moves. In the Field journal theme it is a drawing
  that moves like a flip-book, a few seconds after you open the page. With **Window animations** set to Reduced or Off
  the scene holds still. Switch off **Animated backgrounds** for the plain box
  and plain portraits. The creature also moves as it does standing in the world, a few seconds after you open the page
  while logged in; **Idle animation** switches that off.

- **Bag, Storage, Collection, Tasks and Battle**

  **Bag** holds your jars, healing items and the eggs you carry; hover over a jar or an item for its name, how many
  you have and what it does. **Choose for me** above the jars picks the jar for each throw (see **Catch them with
  jars**). **Storage** holds the
  creatures you are not carrying. On Storage, **Sort** orders the list by level, species, rarity, date caught or
  nickname, and **Filter** shows only some creatures: pick a level, style, rarity, rating, gender, gilded or
  nicknamed, then click its chip to flip between showing and hiding it. Your choice is kept until you restart
  RuneLite. **Select** with **Tick all shown** ticks only what you can see, and hidden creatures are never released.
  **View** switches Storage between **List**, **Box** and **By species** (it starts on List each time RuneLite
  starts). In **Box**, creatures sit in a grid of eight columns with a card beside it for the one you point at: drag
  one onto another to swap them, or onto an empty cell to put it last, and the order is saved. A plain click still
  opens the creature's Summary. Dragging works with Sort on Box order, no filter and Select off. With the keys, the
  arrows move between cells, and **Move within box** carries one: press Enter for its Summary, Enter again for the
  menu and choose it, then pick a place with the arrows, press Enter to put it there and Esc to cancel. **By species** puts a heading over each species with how many you
  have and the best level. **Select** works in every view, and in By species a click on a heading ticks the group.
  In Storage, click a creature (or press Enter on it) for its **Summary**, the same screen as your team's: Up and
  Down move through the creatures you see, and the buttons along the foot rename it, show its moves, move it to your
  team (**To team**, greyed out while the team is full), release it (with the usual confirmation) or use an item.
  Right-click a creature in the list for the same actions without opening it.
  **Collection** is the Creature Log of every species you can meet in the game
  (1,052): what you have caught, what you have only seen, how rare the missing ones are and what is featured today.
  Click a species you have seen or caught for its rarity, examine text, evolution line (stages you have not met show
  as `???`), how many you have caught and whether you own a gilded one, and right-click it for **Open wiki**. **Tasks**
  has your daily and weekly tasks, the login streak and the milestone list. **Battle** lists the City Champions, the
  Elite challenge, your Rival, your party friends and trades.

  You can move a creature between your team and Storage only inside a city or town (any City Champion's area, or a
  town such as Civitas illa Fortis, Hosidius, Prifddinas, Burthorpe or Catherby), within 10 tiles of a banker, a bank
  booth or a bank chest, or while the bank is open. A town does not let you challenge its champion; only a champion's
  own city does. Anywhere else the Storage tab is greyed out and shakes when clicked. Making another team member the
  lead is allowed anywhere, and so is a catch that goes to Storage because your team is full, a creature you receive
  in a trade, a hatched egg and releasing a stored creature.

- **Closing and the jar button**

  Real combat closes the window when it starts, with a short pop-up message. Click the jar button or press the
  **Open window key** to open it anyway: a window you open during a fight stays open until you close it or the next
  fight starts. A Gielinor Go battle closes the window too, and the jar button turns grey until the battle ends; a
  click on the grey jar shows why it cannot open, and so does the **Open window key**. A pulsing dot on the jar
  means something waits for you: a creature has a move to decide on, a task was completed, an egg is ready, or you
  have a creature to choose. Rest the mouse on the jar to see what, and click it to open the window on the page of the
  first one listed (Party, Tasks or Bag); the **Open window key** still opens the window as it was. During a Gielinor Go
  battle every tab stays shut until it ends.

  Until a new player has chosen a first creature, the jar rings like an incoming call each time they log in, until
  they open the window: in short bursts it rocks side to side with ring arcs on both sides. With **Window
  animations** on Reduced the jar keeps still and the arcs stay lit; with Off it does not ring.

- **Moving and resizing**

  Hold RuneLite's drag key (Alt unless you changed it) and drag the window or the jar button to move them. To resize
  the window, drag the grip in its bottom-right corner or its right or bottom edge, no key needed. It keeps its
  shape, never gets smaller than its smallest readable size or bigger than the game screen, and follows the size of
  the game window. A new window is Small. **Window animations** sets Full, Reduced or Off.

- **Looks**

  **Theme** picks one of three, in the settings or in the intro: RuneLite dark is solid grey and orange, Glass silver
  is tinted glass the game shows through, and Field journal is bright parchment, drawn and written by hand, with a
  leather header and a red lead row. Each theme also has its own animation: RuneLite dark is Smooth and fades windows in
  and out, Glass silver is Tessellation and builds them up from small tiles, and Field journal is Sketch and draws them
  line by line. A new player starts with Glass silver. A theme you chose before stays as it was, except that Bronze glass
  is gone and becomes Field journal. The Animation setting is gone: the theme decides.

  In RuneLite dark every part of a page is slanted. In Glass silver panels, cards, menus, dialogs and creature pictures
  are straight, and tabs, buttons, chips, bars and rows are slanted. In Field journal everything is drawn upright.

  Field journal looks as if someone drew it: boxes are inked twice with a slightly unsteady hand, their colours are
  scribbled in with a pencil that leaves slivers bare, the header is cross-hatched and the letters are handwritten. Every
  page, menu, dialog and pop-up you open is drawn a little differently, some looser than others, and stays as it is
  while you look at it. The window's edge, its header and its tabs change when you open the window again. On the Summary
  the creature and its home biome are drawn in coloured pencil. That takes a few seconds the first time, and longer in a
  large window; until then you see the usual picture. The biome then moves like a flip-book, and the creature moves as usual.

  In Glass silver the Summary shows the creature's home biome as a stained glass window. The lead follows the shapes in
  the scene and stays still, while what moves in the scene shows through the glass and slow sunlight drifts across it.
  Like the rest of the window, the glass lets a little of what is behind it through. The creature is cut crystal: each
  face of it is a polished facet in its own colours, and as the light moves, facets flash one after another. See-through
  parts, such as a block of jelly round a creature, are clear crystal with the creature showing inside. A fainted
  creature is crystal without its colours. The rating and traits over the picture stand on dark frosted glass. The
  crystal and the stained glass fade in within about a second after you open a Summary. With **Window animations** set
  to Reduced or Off both stand still.

  In Field journal a bare sheet spreads out from what opened the window, the pen draws every line and letter on it, and then
  the colours wash in behind them. Closing runs it backwards. The main window takes 0.8 seconds; pages, menus, dialogs,
  the Info card, notices and pinned boxes do the same in less. A part you see for the first time may start its lines a
  moment late.

  Each opening and each tab switch is drawn another way. The lines go outward from the click, borders first, row by row
  like handwriting, or from five pens at once. The colours spread from the click, grow out of ink blots, come as tight
  hatching, or are scribbled in with a coloured pencil. Both are picked at random, and neither comes twice in a row. What
  you open closes the way it opened. Colours that are not ready in time spread from the click.

  Creatures are drawn too: a creature appears as a paper figure, its lines are drawn from the feet up, then its colours
  wash in. On a catch its colours drain and its lines are pulled into the jar like threads. One that breaks free is
  drawn again by the lines flying back out, and one that runs off loses its colours and is rubbed out from the head
  down. Each takes as long as it does in Glass silver. To a bubble a pen line runs from the creature and circles round
  into its ring, then its picture is drawn and coloured. The lines are ink.

  In Glass silver creatures build themselves up as they appear (see Tessellation build-up), and the window, its pages,
  menus, dialogs, the Info card, the catch notice and the pinned boxes build themselves up from small tiles, each a
  little early or late and glowing in its own colour as it forms, like the creatures do. The tiles come in five
  patterns: triangles of mixed sizes, tilted squares with triangles, five-sided tiles, plain squares, and diamonds that
  look like stacked cubes. Every time the window opens, you switch tab, or a menu, pop-up or set of bubbles comes out,
  another pattern is picked at random, never the one just seen there; it closes in the pattern it opened in. Each grows
  out of what opened it: the window from the jar button, a page from the tab you clicked, a menu from the pointer, a
  submenu from its row, the Info card from the Info bubble, a dialog or the notice from its middle and a pinned box from
  the screen edge it sits nearest. The round bubbles over a wild creature and your follower, the jars beside the Catch
  bubble and the bubbles round the jar button fly out in pieces, one by one, and fly back when they go. On a tab switch
  the old page clears away from the clicked tab first and the new one builds close behind it. A tab clicked while a page
  is still on its way shows the next page with a short fade, and opening the window while it is still closing carries on
  from where it is. The window folds back into the jar button when it closes, and the notice folds away the same way.
  Bigger parts use bigger tiles and take longer: the window takes about two thirds of a second, a small menu about 0.3
  seconds, and closing is quicker than opening. A notice takes 0.3 to 0.5 seconds, by its width. The window's build-up
  needs **Window animations** on Full; on Reduced or Off everything fades or is instant, as in RuneLite dark, and
  closing for combat is always a quick fade.

  On a Steam Deck in KDE desktop mode, Alt+drag moves the whole RuneLite window instead. To change that, either set
  another key in RuneLite's own settings (Configuration, RuneLite, **Drag hotkey**; Shift or Ctrl work), or change
  KDE's shortcut under System Settings, Window Management, Window Behavior, **Modifier key** for the window
  actions. Or skip dragging: pick a size with **Window size** in the settings, or Alt + right-click the window to reset
  it to Small, centred.

- **Keyboard and controller**

  Click the window to give it focus, and the keys go to it instead of the game: Left and Right change tab (in the
  first-run intro they move the highlight instead), Up and Down move the highlight, Page Up, Page Down, Home and End
  move through the long lists (Collection, Storage and Battle), Enter or Space press it, Esc goes back and then
  closes, and Backspace goes back without closing. Click in the game world and the arrow keys and Enter go back to the
  game; typing in chat is never touched. Turn this off with **Window keyboard**, and set **Open window key** to open
  and close the window from the keyboard (not set by default). **Controls** in the Party page's **More** menu lists
  every key.

  A suggested Steam Input layout: D-pad to the arrow keys, A to Enter, B to Escape, and the left and right bumpers to
  Left and Right. That plays the window like a Pokemon menu.

- **Battle controls box**

  When **Turn-based battles** is on, a small box on the game screen shows whenever a battle waits for your choice,
  with both creatures' health, the time left and the buttons **Attack**, **Switch**, **Catch**, **Item** and **Run**.
  Click a button; Attack, Switch and Item open a list when there is something to pick, and a right-click or **Back**
  goes back one step. No hotkeys are needed. Hold RuneLite's drag key to move the box.

- **Pinned tracker**

  Press the pin button on a task row (Tasks tab) or an egg row (Bag tab) to pin it to a small box on the game screen.
  Tasks and eggs have a box each: the tasks box top left under the jar button and the eggs box just below it. A box
  shows each pinned thing with its progress and a bar: `340 / 1.2k` for a task and `780 steps` for an egg, whose name
  is in its rarity colour. Each box holds up to 5; press the pin again to unpin, or right-click a box for
  **Clear pins**. A finished task cannot be pinned. When a pinned task finishes or a pinned egg
  hatches, its line says **Done!** or **Hatched!** for about 4 seconds and then leaves. Pins are saved with your
  progress; the day's task pins end when the day does and the weekly pin when the week does, while egg pins stay. The
  boxes stay on screen during battles. They have no buttons of their own, so clicks on them go
  through to the game; hold RuneLite's drag key and drag to move one. The **Pinned tracker** setting turns both off.
  Turn on **Auto Pin Eggs** to pin each new egg by itself while the eggs box has room.

- **Starting over**

  **Start over** is in the Party tab's **More** menu. It asks once, listing what you would lose
  (team, Storage, Log species, sigils, eggs), and only **Yes, reset** goes ahead; **No** is the default. A reset puts
  your whole save back to a new player's, with 10 Bronze jars. Settings and hotkeys are kept, and other accounts are
  not touched. It is refused with a reason while a battle, a trade or an Elite run is on, and while you are logged
  out. The old save is copied aside first as a safety net. There is no button to bring it back, so if you reset by
  mistake, ask for help and it can be copied back by hand.

- **Change log**

  **Change log** in the Party tab's **More** menu opens it in the window: every release, newest first, with a short
  overview and the changes by area. After the plugin updates, the menu item reads **What's New** until you open it. A
  first install does not show that.

- **Feedback**

  **Feedback** in the Party tab's **More** menu offers **Report a bug** and **Request a feature**. Each opens GitHub's
  new-issue page in your browser with the plugin version and area already filled in. You write the rest there and post
  it. The plugin sends nothing itself.

## Links

- [Report a bug](https://github.com/Oveduumnakal/Gielinor-Go-Plugin/issues/new?template=bug_report.yml)
- [Request a feature](https://github.com/Oveduumnakal/Gielinor-Go-Plugin/issues/new?template=feature_request.yml)
- [Buy me a coffee](https://buymeacoffee.com/oveduumnakal)
