<p align="center">
  <img src="docs/img/00-banner.jpg" alt="Gielinor Go banner" width="100%">
</p>
<h1 align="center">Gielinor Go</h1>

Gielinor Go is a RuneLite plugin that adds a creature-raising side game to Old School RuneScape. Monsters near you
sometimes turn wild. Catch one and it joins a team of six that levels up from the XP you earn in any skill, learns
moves, evolves, and fights wild creatures, City Champions in six regional leagues and your friends' teams. Battles play themselves
unless you ask to choose each turn, so you can keep skilling while one runs.

Everything is drawn on your own screen. The plugin never clicks or acts for you, and no real monster is hidden or
changed. This page is the short version: every rule and number is in the [full guide](docs/GUIDE.md).

<!--
IMAGE 01 · docs/img/01-wild-creature.png · full width · THE HERO SHOT, the first thing a new reader sees
Capture: the whole RuneLite window with the Gielinor Go window open on the Party tab (Small size, moved aside so it
does not cover the creature). In the game view, a wild creature (outlined, with its level tag) stands near its real
monster, and your lead creature stands behind you. Pick a place people know (Lumbridge goblins or cows) in daylight,
with the camera zoomed in enough that the outline and the level tag are easy to read.
Then replace this comment with:

<p align="center">
  <img src="docs/img/01-wild-creature.png" alt="A wild goblin with a soft outline and a level tag beside the real goblin, the player's lead creature behind them and the Gielinor Go window open on the Party tab" width="100%">
</p>
-->

## Getting started

1. Open the **Plugin Hub** in RuneLite, search for **Gielinor Go** and click **Install**.
2. Click the jar on the game screen to open the window. The first time, the Wise Old Man explains the game, then you
   choose how battles play and your first creature. You start with 10
   Bronze jars. The starter choices are: an Imp, a Gnome Archer, a Wizard, a Bat or a Frog. Nothing is
   earned or caught until you do. Rest the mouse on the jar and five small bubbles pop out around it: Bag,
   Collection, Tasks, Battle and Storage. Click one to open the window on that page.
3. Walk near monsters until one turns wild: a smaller, outlined copy with a level tag appears beside it.
4. Move the mouse close to the copy: three bubbles pop out above it. Click the left bubble to throw your selected
   jar. A knocked-out creature is 1.5 times as easy to catch.
5. Click the middle red bubble to **Battle** it. The right bubble shows a short summary card.

## Features

### Wild creatures and jars

- **Monsters near you turn wild**

  A wild creature is its own smaller copy that stands beside the real monster for about three minutes. There are
  1,055 species to find, from chickens to bosses. Wild creatures do not appear inside instances.

- **Boss eggs**

  Kill a boss and the game's kill-count line can give you its egg: always the first time, then one kill in 20.
  It hatches into that boss when you walk, and it works inside instances.

- **Catch them with jars**

  Right-click a wild creature to see your odds before you throw. Stronger monsters are harder to catch, a
  knocked-out creature is 1.5 times as easy, and better jars (Bronze, Iron, Rune, Dragon) improve your chance.
  Walking, level-ups and battle wins earn more jars.

- **Specialty jars**

  Thirteen more jars turn up while skilling, each much better on one kind of creature: Mining finds Cave jars for
  creatures underground, Prayer finds Blessed jars for undead and demons, and so on.

<!--
IMAGE 02 · docs/img/02-catch-menu.png · about 60% width
Capture: the right-click menu on a wild creature, showing Battle and Catch with the catch odds, and a specialty jar
option if you own one that fits. Crop to the creature and the menu.
Then replace this comment with:

<p align="center">
  <img src="docs/img/02-catch-menu.png" alt="The right-click menu on a wild creature with Battle and Catch options and the catch odds for each jar" width="60%">
</p>
-->

<!--
IMAGE 03 · docs/img/03-jar-throw.png · about 60% width
Capture: a jar in the air between your character and a knocked-out wild creature, or the "Caught!" text floating
over the creature just after. Catch effects must be on (the default).
Then replace this comment with:

<p align="center">
  <img src="docs/img/03-jar-throw.png" alt="A jar flying in an arc from the player to a knocked-out wild creature" width="60%">
</p>
-->

### Your team

- **Your XP trains your creatures**

  Every XP drop you earn, in any skill, also trains your team of up to six. The lead creature learns twice as fast
  and walks a step behind you.

- **Every creature is one of a kind**

  Each creature rolls hidden bonuses for health, attack, defence and speed, and one of ten temperaments. The best
  are rated Strong or Exceptional. Each species also has its own strengths, from the real monster (Tough, Fast, ...).
  You can give any of them a nickname.

- **Moves and evolutions**

  A creature knows up to four moves and unlocks new ones as it levels: a dragon bites at level 1 and uses
  Dragonfire at 20. Many species evolve too. An Imp becomes a Lesser demon, then a Greater demon, then a Black
  demon, and there are over 150 evolutions to find.

- **Eggs and gilded creatures**

  Battle wins sometimes drop an egg, which hatches once you have walked far enough. Skilling helps slowly: each XP
  drop in a skill that is not a combat skill counts as one step, up to 1,200 an hour (setting "Skilling hatches
  eggs"). One wild creature in 500 is gilded, with a gold outline and a gold name.

<!--
IMAGE 04 · docs/img/04-party-tab.png · about 45% width, sits beside IMAGE 05
Capture: the Gielinor Go window on the Party tab with a full team of six. Show portraits, health and XP bars, at
least one nickname, one rated creature (Strong or Exceptional), a gold "New move" line if you can, and the eggs and top
tasks in the column on the right. Crop to the window only.

IMAGE 05 · docs/img/05-follower.png · about 45% width, sits beside IMAGE 04
Capture: your lead creature following your character, with its name floating above it. A recognisable creature
(a dragon or a demon) in an open area reads best. Crop close.
Then replace this comment with:

<p align="center">
  <img src="docs/img/04-party-tab.png" alt="The Party tab with six creatures, their portraits, health and XP bars, eggs and daily tasks" width="45%"> <img src="docs/img/05-follower.png" alt="The lead creature following the player with its name above it" width="45%">
</p>
-->

### Battles

- **Battles that play themselves**

  Click the red Battle bubble on a wild creature and your lead walks up and fights it in front of you. When one of your creatures
  faints, the next steps in by itself. Each hit floats over the creature that took it, so you can carry on with
  what you were doing while the battle runs. The bubbles over your creature still let you use an item or run.

- **Styles and status effects**

  Five styles (Stab, Slash, Crush, Ranged, Magic), each strong against two and weak against two. Some moves poison, burn, freeze or stun.

- **Choose your own turns**

  Turn on **Choose battle actions** and each turn waits for you: **Attack**, **Switch**, **Catch**, **Item** or
  **Run**, from the battle controls box on the game screen or with hotkeys. Do nothing for 10 seconds and your creature attacks by itself.

<!--
IMAGE 06 · docs/img/06-battle-scene.png · full width
Capture: a battle in progress in the game view. Your lead and the wild creature face each other, with a damage
line floating over one of them ("Bob uses Dragonfire: -14"). A Ranged or Magic move with its arrow or bolt in the
air is the best frame. Battle animations must be on (the default).
Then replace this comment with:

<p align="center">
  <img src="docs/img/06-battle-scene.png" alt="The player's lead creature and a wild creature facing each other mid-battle, with a damage line floating over the one that was hit" width="100%">
</p>
-->

<!--
IMAGE 07 · docs/img/07-battle-box.png · about 45% width
Capture: the battle controls box on the game screen during a battle with "Choose battle actions" on. Show both
health bars, the countdown bar, the five buttons and, if you can, a status tag (PSN, BRN) beside a name and the
move list open under Attack. Crop to the box only.
Then replace this comment with:

<p align="center">
  <img src="docs/img/07-battle-box.png" alt="The battle controls box with both creatures' health, a countdown bar and the Attack, Switch, Catch, Item and Run buttons" width="45%">
</p>
-->

### Goals

- **Creature Log**

  Every species you have caught, seen or still need, with rewards at 25, 50, 100, 250 and 500 species.

- **Daily and weekly tasks**

  Three new tasks a day and one a week, paid the moment you finish them.

- **City Champions**

  Six regional leagues, from Kandarin to Morytania, each have eight champions with a sigil to win. Start in any of
  them.

- **Elite challenge**

  Hold all eight sigils of a league, then fight five trainers back to back with no resting to win it and earn the
  title **Grand Champion**.

- **A rival**

  Bryn picks the starter that beats yours and challenges you five times as you earn sigils, from the Battle tab.

- **Daily events**

  A few featured species turn wild more often each day, unholy creatures do at night, and every weekend boosts one
  group, such as dragons or goblins.

<!--
IMAGE 08 · docs/img/08-creature-log.png · about 45% width, sits beside IMAGE 09
Capture: the Collection tab (the Creature Log) with the Today section at the top (featured species and the weekend
event), the "Next: N species" progress bar, and a mix of caught, seen and missing species below. Crop to the window
only.

IMAGE 09 · docs/img/09-battle-tab.png · about 45% width, sits beside IMAGE 08
Capture: the Battle tab showing City Champion cards, with at least one sigil already won and one champion you can
challenge. If you hold all eight sigils, include the Elite challenge card. Crop to the window only.
Then replace this comment with:

<p align="center">
  <img src="docs/img/08-creature-log.png" alt="The Collection tab with today's featured species, the next milestone bar and the species list" width="45%"> <img src="docs/img/09-battle-tab.png" alt="The Battle tab listing City Champions with their teams and sigils" width="45%">
</p>
-->

### Friends

Join a RuneLite party and everyone in it who plays Gielinor Go shows up on your Battle tab. Challenge a friend's
team, or trade creatures and eggs.

<!--
IMAGE 10 · docs/img/10-friends.png · about 45% width · optional, needs a second player in your party
Capture: the Battle tab with a friend's card showing their name, trainer level and team, with the Challenge and
Trade buttons. An open trade offer with Accept and Decline is the best frame. Crop to the window only, and check
that the friend is happy for their name to be shown.
Then replace this comment with:

<p align="center">
  <img src="docs/img/10-friends.png" alt="A friend's card on the Battle tab with their team and the Challenge and Trade buttons" width="45%">
</p>
-->

## Only on your screen

- **The plugin never plays for you.** It sends no clicks, no key presses and no game actions.
- **Nothing real is touched.** Wild creatures, your follower and battle scenes are drawn for you alone. No real
  monster is hidden, moved or changed, and other players see none of it.
- **Your save stays on your computer.** There is no server and no account.
- **Friends are opt-in.** Only if you join a RuneLite party does the plugin send your team, your trainer level,
  the rarities of your eggs and your trade offers, and only to that party. Nicknames are never sent.
- **Off in PvP by default.** Nothing extra is on your screen or in your menus in the Wilderness or on PvP worlds
  unless you turn on **Play in PvP areas**.

## Settings

| Setting | Default | What it does |
|---|---|---|
| Wild creature rarity | 1 in 8 | How often a nearby Common monster turns wild; stronger ones are rarer. Lower numbers mean more wild creatures. |
| Wild creature bubbles | On | Three bubbles (jar, Battle, Info) pop out when the mouse is near a wild creature. Off uses the right-click Battle and Catch entries. |
| Skilling encounters | On | Fishing, Woodcutting, Mining, Farming and Hunter XP sometimes bring a wild creature. |
| Choose battle actions | Off | Each battle turn waits for you instead of playing itself. |
| Battle animations | On | Battles are acted out in the game view. Off shows them as floating text. |
| Lead creature follows you | On | Your lead walks a step behind you. |
| Lead wanders when you stop | On | Your lead roams within 3 tiles of you while you stand still. |
| Also print to chat | Off | Writes catches, battles and rewards to your chatbox as well. Only you see them. |
| Count XP gained while away | On | XP from mobile or another client trains your team when you log in. |
| Sounds | On | A short game sound for a catch, a level-up, an evolution and other big moments. Uses the game's sound effect volume. |

The rest of the settings are described in the [full guide](docs/GUIDE.md).

## Links

- [Full guide](docs/GUIDE.md)
- [Movesets](docs/MOVESETS.md), every species and every move it can learn (generated by `scripts/gen-movesets.py`)
- [Report a bug](https://github.com/Oveduumnakal/Gielinor-Go-Plugin/issues/new?template=bug_report.yml)
- [Request a feature](https://github.com/Oveduumnakal/Gielinor-Go-Plugin/issues/new?template=feature_request.yml)
- [Buy me a coffee](https://buymeacoffee.com/oveduumnakal)
