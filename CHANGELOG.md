# Changelog

## [2.2.1]

New skills for every sector and a birth sign that grows with you. The tree is also easier to read, easier to plan and
playable without a mouse. Players and server need the same version.

### New

- New skills. A world that already has a tree gets them too and keeps every skill it had. If there is no free spot left in
  a sector, one or two of them stay out of that world.
  - Marksman: Snare Shot, Critical Shot and Camper. Duelist: Gank and Night Owl. Guardian: Perfect Parry and Team Shield.
  - Berserker: Last Hit and Storm Mode. Arcanist: Full Buff. Artificer: Night Shift, Almost Broken and Mining Regen.
  - Mage: Barrier, Mana Steal, Night Caster, Kite, Spell Vamp and Turret. They stay out of the tree when Malum is installed.
  - Farmer keystones: Foodie, Speed Farm, AFK Fishing and Meal Prep.
- Your birth sign gets stronger as you learn: twice the bonus with 25 skills and three times with 50.
- The telescope says how many days are left until the next eclipse and the next star shower.
- New advancements for your first legendary, the Star of the World, skills in two sectors and a finished community tree.
- Five more stars in the community tree: Step Assist, Parkour, Stealth Mode, Riptide and Big Lungs.
- The skills you marked stay marked when you close the tree, until you leave the world. Closing it no longer asks
  whether to discard them.
- Hover Confirm to see everything your marks add up to, such as more health or critical chance, before you spend.
- Sneak and use a Star Fragment to spend the whole stack at once, up to the point limit.
- Boiling Blood, Hit Combo and the other legendaries that count something show their counter above your health bar. Turn it
  off with `legendaryCounters` in the client config.
- A three step tour shows how to start the first time you open the tree.
- A short message tells you when you have enough XP for a skill point, once per point. Turn it off with `pointReminder`
  in the client config.
- Searching darkens every skill that does not match.
- The tree works with the keyboard:
  - The description of the skill you reach with the arrow keys opens by itself.
  - B buys a point and C opens your stats. Tab goes through the buttons when there is no search.
  - The left and right arrows pick the answer to a question, and Enter accepts it.
  - In the community screen, the arrow keys jump from star to star.
- Tree keys can be bound to extra mouse buttons.
- The narrator reads messages and questions out loud.

### Changes

- Arrows and other projectiles can land the tree's critical hits, up to a 25% chance. Change it with `projectileCritChance`.
- Warlord's Web and Krampus Chains hold enemies in place instead of only slowing them down. They can still attack.
- Descriptions say how many points you already have in the sector, next to how many the skill needs.
- The buy button shows your level before and after the purchase.
- You can read skill descriptions with the stats sheet open.
- Hidden Powers and other triggered skills that hit nobody no longer start their cooldown.
- The birth chart shows your second sign when you have one, and the open tree key closes it.
- The donation buttons say which star gets the XP.
- Searching ignores accents.
- Critical damage skills say that jump crits keep the game's normal 1.5x, and Double Dose says that only good effects go
  up a level.

### Fixes

- Fixes for combat, skills, the tree and community screens, skill texts, tree generation, custom trees, the tree editor and commands.
- Reduced motion also stops the camera flights and the fade between tabs.
- High contrast also brightens the faintest texts, and the legend shows blocked and sealed skills in different colors.
- A description taller than the window shows first what is blocking the skill. Before, that part was cut off.
- Long birth sign descriptions no longer cover the other signs on small windows.
- The line that says you haven't donated fits inside the ranking box.

### For pack authors

- New conditions: `target_health_below`, `time_of_day`, `raining`, `standing_still`, `beneficial_effects_at_least` and
  `held_durability_below`.
- New triggers `on_first_hit` and `on_perfect_block`, and a new action, `ally_effect`, which gives an effect to nearby
  players, except whoever is fighting you.
- New effect `celestialskilltree:rooted`: the target can't walk, fly or jump.
- A sector accepts up to 180 skills instead of 170.
- In the tree editor:
  - The skill's name is a text box at the top of the panel. A new skill starts with it selected, so you can type right away.
  - Pick the skills a requirement asks for by clicking them on the map.
  - The special effects of the legendaries can be added and edited like any other effect.
  - Selecting several skills shows how many there are and what you can do with all of them.
  - Costs and levels can be typed. Changing an effect's type keeps the numbers both types have.
  - Images can be locked in place, and dragging on an image that isn't selected no longer moves it.
  - Ctrl+Z brings back what you discarded, and Apply keeps your skill selected.
  - Search results move the map to the skill, and problems with a line select that line.
- A misspelled field in a skill file gives a warning that suggests the right name.
- `/celestialskilltree validate` writes the full list to a file you can open from the chat, lists every unreachable skill
  at once and fails when a file can't be read.
- `/celestialskilltree tree reset confirm` saves a copy of your tree in `tree_backups` first.
- `/celestialskilltree world community reset confirm` empties the community stars and the donor ranking.
- An eclipse or star shower started by command ends with the day or night it started in.

### Changes

- Skills that react to running out of mana now activate when your mana drops to 5% or less, instead of exactly zero.
- After a dodge you get the same short protection as after a normal hit. Slimes and other mobs that hurt on touch no
  longer hit you right after you dodge them, and standing inside one does not stack dodge bonuses.
- Mana Shield counts the damage left after armor, so it spends less mana when you wear armor.
- The point limit (`pointLimit`) counts bought and granted points together. Before, buying ignored the points you got
  from Star Fragments, so the order decided how many you could have. Nobody loses points they already have.
- Skill prices in the server config also apply to a tree made in the editor, replacing the prices set there. Leave them
  at -1 to keep the editor's prices.
- Skills that shared a name with another skill have new names. What they do is the same, and you keep the ones you own.
  - Legendaries: Momentum is now Hit Combo, Shield Wall is Overshield, Iron Will is Tank, Eagle Eye is Sniper, Bloodlust
    is Killstreak, Arcane Surge is Out of Mana, Deep Delver is Strip Mine and Twin Births is Double Spawn.
  - The Arcanist's Steady Hand is now Extended Buff.
- In the tree editor:
  - When the tree changed on the server while you were editing, Apply offers to apply your version over it. The version it
    replaces goes to `tree_backups`.
  - To make skills exclude each other, pick them from a list. Before, you typed a group name, and writing another skill's
    name there did nothing. Skills that exclude each other form one group, so adding one more blocks it with all of them.
  - The right-click menu groups its appearance and test progress options, and scrolls when it does not fit the screen.
  - The 128 KB limit per sector is gone. Only the whole tree has a limit now, and the report warns you from 80% of it.
  - Problems in the report and the names of new skills and sectors follow the game's language.
  - The size field accepts the same range as the game, from 0.01 to 100. Before, anything above 3 turned red but was still
    accepted.
- Bonuses that depend on a condition now respect the limits in the server config. Fortress, for example, no longer goes
  past the damage reduction limit.
- When a skill's maximum level goes down, you get back the points spent on the levels above it.
- Gaia's Step grows the field once when you harvest many crops at the same moment, for example with another mod's area
  harvest. Before, it grew the field once for every crop, which could make the server stutter.

### Performance

- Typing in the tree's search box no longer stutters after the first letter.
- Buying and marking skills costs the server much less, mainly in worlds where many players have donated XP.
- Joining a world calculates your skills once instead of twice, and saving the config no longer sends the tree again to
  players who already have it.
- Leyline, Taunting Presence and empty Community Basins do less work while they are active.
- `/celestialskilltree player <player> node unlock random` no longer freezes the server when it unlocks many skills.
- The tree editor checks for overlapping skills much faster in big trees.

### Fixed

- Hit Combo (Momentum) lost its bonus whenever your sword swept a second enemy.
- Clicking fast on an enemy filled Hit Combo and spent First Blood with hits that dealt no damage.
- Mana Shield spent mana on hits that did not hurt you, such as standing in lava between two burns or blocking with a
  shield.
- Life steal healed far too much when Executioner finished an enemy. It now counts only the health the enemy had left.
- An execution cancelled by another mod could kill the enemy later, even at full health.
- Taunting Presence angered endermen and zombified piglins that were calm.
- Effects made endless by Perpetual Brew stayed after you gave the skill back. They now go back to the potion's normal
  duration. Endless effects from potions you drank before this version stay until you die or drink milk.
- One error inside another mod, such as a spell repeated by Twin Cast, turned off every skill for that mod until the
  server restarted.
- A boss that died to poison, fire or anything else without an owner gave no Star Fragments. Everyone who fought it now
  gets their first-kill reward.
- Overshield (Shield Wall) kept the extra hearts of a golden apple after its effect ended.
- Your own explosions and other damage you cause to yourself no longer make you the target of your skills, such as being
  set on fire or caught in a web.
- Damage stored by Boiling Blood, and other combat counters, carried over after you died.
- Tool Preservation never saved a tool on its last use.
- In some packs, the tree grew or a skill beside a black hole changed the first time the world was reopened.
- In worlds with an extra legendary, adding a magic mod could move that legendary to another sector.
- The Star of World gave no bonuses of its own in worlds that started with a tree made in the editor.
- `/celestialskilltree tree use_default confirm` reported success even when the tree had errors. It now lists the errors
  and keeps the current tree.
- A broken datapack file stopped a tree made in the editor from loading, even though that tree does not use it.
- Renaming a sector did not reach players, even after they rejoined.
- Marking a mirrored copy as owned in the editor gave the skill's effect twice.
- A skill that required a mirrored copy could never be unlocked.
- `node unlock` with `grant_cost` left one extra point when it unlocked a player's free first root.
- `node unlock random` could stop early in trees with mirrored copies.
- A huge number in the community XP command erased the star's progress. The command now accepts up to 1 billion.
- Skills you marked while the server was still confirming a purchase lost their mark.
- Giving back a skill left marks on skills you could no longer reach. Undo could also bring back marks from an old tree.
- The tooltip counted only one of the extra levels you had marked.
- Mirrored copies could not be unlearned, leveled up or unmarked, and showed level 0. Turning a skill off through its
  copy said it was turned on.
- Clicking a skill sealed by a black hole did nothing. It now tells you why it is blocked.
- With the interface hidden (F1), a question could open without being drawn and block every click.
- The camera ignored zoom, movement and Home while it was flying to a sector.
- The opening animation could play again when you zoomed in.
- The spark of a new skill left the line on curved paths.
- The eclipse followed you to the Nether and the End for a few seconds.
- In a short window, clicking the community ranking made it disappear. It now opens the full list.
- Long player names covered the XP beside them, and "Maximum" did not fit in the XP bar.
- The right and middle mouse buttons pressed the buttons of open windows.
- Six legendary skills did not say that they heal only once every 4 seconds. Detailed descriptions now show this wait on
  every skill that has it.
- Mother's Lure said it works near you. It works within 12 blocks of the target.
- Descriptions showed internal ids instead of the names of dimensions, biomes, creatures and freezing damage.
- The effects of many legendaries, such as Executioner and Leyline, showed an internal code instead of their text in
  detailed descriptions and in the tree editor.
- The message about your second birth sign appeared every time you joined.
- Using a Star Fragment at the point limit showed a message meant for admins.
- A mob killed by Executioner could count as dying twice, giving its kill rewards twice.
- A Constellated mob left the radar team when its area unloaded or it changed dimension.
- Machines that act in your name, such as an auto clicker, used your skills.
- You dropped a Fallen Star even when another mod saved you from dying.
- Buying points or donating XP above level 21,863 cut your level down to that number.
- While the game was frozen with `/tick freeze`, the tree stopped answering after a few clicks.
- Legendaries of a sector that is merged into another one could never be drawn.
- `points set max` took points away from players above the limit.
- `world community set all` lit stars that exclude each other. It now skips the second one and tells you.
- `world stop` said it had stopped an event that Astral Sorcery controls. It now tells you it cannot.
- In the tree editor:
  - When a broken datapack stopped the new tree from loading, Apply still said it had worked.
  - Apply overwrote files changed by hand while the editor was open. It now asks first.
  - Two sectors could be saved to the same file, and one of them was lost.
  - A tree with too many sectors, images or exclusive groups was accepted, but players could not open it.
  - An old backup open in another program stopped every save.
  - Changing the interface scale with a list or menu open left it in the wrong place.
  - A rule with an error, such as a required skill that does not exist, did not turn red.
  - Long lists of required skills were cut at 512 characters.
  - A rule you had started to fill in could move to another skill after you deleted one.
  - "Linked to" disappeared in small windows when a skill had many links.
  - Number fields refused a decimal comma, such as `1,5`.
  - The "heal percent" action had no amount field, so it was never accepted.
  - The last option of a list was out of reach in a small window.
  - The report kept showing problems you had already fixed.
  - Moving skills left the curves between them behind, and linking skills that were already linked straightened their
    curve.
  - A path to a skill that starts hidden was not drawn.
  - The sector list kept the old names after Reload.
  - Undoing a new skill while linking from it could leave a broken path.
  - Setting a value that was already there cleared Redo.
  - With several skills selected, pressing an arrow key closed the effect form you were filling in.
  - Marking a skill you had not applied yet as owned said it worked, but did nothing. The option now asks you to apply
    first.
  - Renaming a skill with the panel hidden blocked every shortcut.
  - Tooltips of buttons under an open list showed on top of it.
  - Esc while dragging closed the editor. It now cancels the drag.

### For pack authors

- The tree is no longer rejected when a skill links to two skills with the same name from different mods.
- A trigger skill cancelled by a script (`TriggerFiring`) no longer goes on cooldown, and the event only runs when the skill
  is ready.
- New warnings in the log and in `/celestialskilltree validate`:
  - a skill requires skills that exclude each other, so nobody can buy it;
  - `exclusive_with` points to a keystone that does not exist or is in another sector;
  - a datapack has the wrong kind of value, such as `"toggleable": "yes"` or `"tier": 2.9`. It is still read as before.

## [2.2.0]

Your world's seed now picks legendary skills and can give each sector a specialization. The Star of World sits
at the center of the tree. We also redrew the icons on the tree and community screens and animated most of them.

### Highlights

- Sectors can have a specialization. Farmer might specialize in cooking in one world, with a notable like Kitchen Lore
  within reach early on, and have more fishing skills along the way in another. Hover over a sector's starting node to
  see its specialization, if it has one, and the matching skills light up.
- Everyone in the same world sees the same specializations. You can still follow other paths, and each skill
  gives the same bonus as before.
- There are 48 legendary skills, 6 per sector. Your world's seed picks one for each sector and puts it at the outer tip
  of that sector. A legendary costs 5 points and does something no other skill does. It links to every keystone in its
  sector and unlocks once you own them all. Where two keystones exclude each other, owning either one is enough.
- About 1 world in 10 draws a second legendary for one sector, and about 1 in 400 draws a third. About 1 in 100 also
  moves a sector's most expensive keystone into its first ring.
- The Star of World is a node at the center of the tree that everyone in the world sees. It starts with a few small
  random bonuses, given as percentages, and unlocks once you own legendaries in 2 sectors (fewer if the tree has fewer
  legendaries). From then on, each keystone you buy makes the star copy a small share of what that keystone's sector
  gives you. On a dedicated server it can carry the server's name.
- Legendary skills and the Star of World have their own icons, frames and purchase animations. Pack authors can pick a
  legendary's frame with the optional `frame` field.

### New

- The 26 specializations are defined in `data/<namespace>/skill_specializations/<sector>/<profile>.json`.
  Pack authors can choose which themes and notables belong to each profile. Farmer uses `colonist` in file paths
  and IDs.
- The default limits are 5 copies per common skill and 7 for skills in the sector's specialization. If you change
  `max_copies_per_skill`, that limit applies to both unless you also set `max_specialized_copies`.
- The server owner can use `/celestialskilltree legendaries` to add legendaries and the Star of World to a world made
  before this version. The rest of its tree stays as it was. Add `confirm` to apply it.
- In the server config, `enabled` under `[legendaries]` can turn legendary skills off. Players get back the ones they
  already bought.
- The server config also has `[star_of_world]`, with `enabled`, `sectorShare` (how much each keystone copies, default
  `0.025`), `blockedAttributes` (attributes the star never draws, default `neoforge:creative_flight`) and `serverName`.
- Mage legendaries need Iron's Spells 'n Spellbooks or Ars Nouveau, like the rest of the Mage sector.
- The tree screen has a small surprise in December. It leaves by itself in early January.
- Final Flourish, a Duelist legendary, needs Better Combat because it reacts to that mod's combos.

### Changes

- Rage Burst now sends a ring of amber sparks out from the player and marks enemies hit by the blast.
- Ricochet arrows leave a brief violet trail between impacts so you can follow each bounce.
- Every text in the game says "sector" where it used to say "class".
- Icons now stay inside their frames when you zoom far out. Portals are drawn smaller, the same size as a sector's
  starting node.
- Legendary skills have their own cyan tooltip, with a larger medallion and a small constellation across the top.
- New worlds use the seed to shuffle the sector order, black hole positions and portals. Existing worlds keep their
  trees and purchases. To generate a new tree with specializations, run `/celestialskilltree regenerate confirm`.
- The tree makes room for each available skill before adding extra copies of favored skills. If there are more
  slots than the copy limits allow, the tree spreads the extras as evenly as it can, giving favored skills first pick.
  Reloading a data pack keeps the saved layout. Hand-built trees and layouts with pinned nodes stay as you made them.
- We redrew 17 icons: the three sky tabs and their lock, the side buttons, the four filters, search and the skill point.
- Community stars have a new icon, a five-point gold star. It replaces the skill point icon on the community screen's
  star button, star counter and donation bar.
- All the new icons except search are animated. Each one holds still for a moment, plays a short movement and repeats
  every 4 seconds.
- Removed 15 unused textures, `textures/gui/sprites/hud/icon/editor_*.png`. The editor looks the same. A custom tree
  that uses one of them as a skill icon needs a different path, and a resource pack that replaces them can drop those
  files.
- With Apothic Attributes, critical and dodge skills now use this mod's own stats, so the skills that react to a critical
  hit or a dodge work. Set `redirectCritAndDodge` to `true` in the server config to go back to Apothic's stats.
- The community screen updates at most once per second while people donate, and only for players who have it open.
- The help panel and the birth sign screen do less work on every frame.
- In the tree editor:
  - Apply installs the new tree right away instead of reloading every data pack on the server. If you also edited
    data pack files, run `/reload` to load them.
  - Large trees respond faster while you type, drag skills or have errors in the report.
  - Holding an arrow key to move skills counts as one step for Ctrl+Z, and the editor remembers the last 200 steps.
  - "Add image" opens the same icon picker as skills, with search and tabs.
  - Texts use Minecraft's own font, so they follow the font of your resource pack.

### Fixed

- Health above 20 now stays when you leave the world and come back.
- Regeneration from a skill with a condition, such as sneaking, now heals while the condition holds.
- The lightning from Scylla's Storm deals its full damage on top of the hit that called it.
- Skills that raise magic damage, such as Starborn, had no effect on it. Now they do.
- With Lodestone installed (Malum needs it), magic damage ignored bonuses like Starborn and Leyline, and protections like
  Mana Shield and the Protection enchantment. All of them count now.
- Blood for Mana gives back the mana it charges health for (Iron's Spells 'n Spellbooks).
- Turtle Master with Double Dose or Perpetual Brew made you immune to damage. Resistance from potions now stops at
  level IV and always runs out.
- When two skills can save you from the same fatal blow, only one is spent.
- Teleporting behind an attacker needs solid ground without lava within 8 blocks. Otherwise the skill waits and does not
  go on cooldown.
- Bursts, pulls and Ricochet leave peaceful animals and golems alone, unless they are fighting you.
- Shift-clicking cooked food with a full inventory drew its stars again.
- Dead players could buy skill points and use boons.
- A Fallen Star lost in the void comes back to you when you respawn.
- Breaking a Stellar Condenser or Community Basin keeps the experience inside the item, and its tooltip shows how much.
- When you donate to the community, choosing another star cancels a pending "Donate all". A star that somebody completes
  stays selected, so your XP does not go to another one.
- Attack damage and knockback resistance on the Stats panel show your real values.
- The search box took the keyboard as soon as you opened the tree.
- The tree screen crashed if the tree changed while it was asking about dependent skills, or if you hovered an empty
  sector list.
- The Brazilian Portuguese texts say "setor" everywhere, like the English ones say "sector".
- Installing a mod that adds a sector, such as a magic mod, took most builds apart. Builds now stay, and only skills whose
  place in the tree is gone are refunded.
- The server crashed when a machine or fake player used a Star Fragment or another redeemable item. The item now stays
  unused.
- The server did not start with `rings` set to 1, 2 or 3. Those values now count as 4, the smallest tree.
- A mistake in a hand-made tree or a theme's `notables` stopped the world from loading. It is now reported with the file
  name.
- A birth sign or community star with an ID longer than 64 characters disconnected players. It is now reported when the
  data pack loads.
- In the tree editor:
  - Apply keeps class files you wrote by hand, such as `classes/extra.json`.
  - The editor stays locked until the server finishes applying, however long that takes, so later edits are not lost.
    Esc still closes the screen while you wait.
  - Unapplied changes are saved every minute and when you leave, and come back the next time you open the editor.
  - When a tree file on disk has a mistake, Reload and Apply tell you to fix it and leave the file alone.
  - Skills added by KubeJS or another mod's code lost their effects when you opened the tree in the editor.
  - One wrong value could freeze the map, and a new skill could replace an existing one.
  - Pressing Enter after removing an effect crashed the game or removed the next effect.
  - Cancel and Esc close the first screen.
  - After you rename a skill, the next field shows what you type.
  - A curve is saved when you let go of its handle. Clicking elsewhere used to lose it.
  - Unmarking a skill you own gives its points back.
  - Deleting a skill also deletes its mirrors and the requirements that pointed to it, in one undo step.
  - Pasted skills require and exclude each other, not the skills they were copied from.

## [2.1.7]

The tree has a seventh sector, the Farmer, for players who farm, breed animals, fish and cook. Food a Farmer cooks
can come out with stars of quality and with seasonings that give an effect to whoever eats it. Server owners get an
in-game editor for the whole tree, and the tree screen is easier to read.

### Highlights

- The Farmer sector: 17 themes, 30 notables and 6 keystones, with 62 new icons.
- Cooked food with 1 to 3 stars and up to 3 seasonings, shown in a new food tooltip.
- 11 seasonings, each with a stronger second rank, and two skills that make seasonings last longer.
- A new shape for the tree: each sector climbs through 3 to 5 arcs, and a black hole is the gate to the next arc.
- Strong minor skills, a new kind of skill between a minor and a notable, with a gold square frame.
- An in-game tree editor: `/celestialskilltree editor` lets the server owner move, add, delete, link and edit every
  skill without touching JSON, starting from the current tree or from scratch.
- On the tree screen, hovering a skill lights the way to it and what it unlocks, and a class list on the left shows
  your progress in each class.

### New

- The tree editor, for the server owner (permission level 3, or the host of a world with cheats on).
  `/celestialskilltree editor` turns editing mode on and off. The first time, a choice screen asks whether to start
  from the current world's tree or from scratch. If the world still uses its own drawn tree while a default tree
  exists, it asks before switching the world over and refunds skills that change. In editing mode the tree key opens
  the editor, with every skill visible and nothing to buy. Closing it keeps the changes you have not applied.
  - A short tour on first use points at the map, the skill panel and Apply. F1 or "?" lists every shortcut.
  - Drag a skill to move it (Shift snaps to a grid of 10). The link tool joins two skills with a path; click a path
    to select it and Delete removes it.
  - A right click on empty space creates an empty skill, a keystone, a black hole, a starting node or a new class on
    the spot, linked to the nearest skill. "New skill with…" creates a skill that already has the chosen effect.
  - Classes are optional, and a skill can belong to no class. The class list on the left can be hidden; it shows each
    class with its color, icon and number of skills. Clicking one moves the view there, and a right click renames,
    recolors, reorders, copies the ID or deletes it (asking where its skills go).
  - Ctrl+click, a box drag and Ctrl+A select several skills. Dragging or the arrow keys move them together (Shift
    moves 10), and a right click links, unlinks, adds an effect, changes size, frame, color or class, makes them
    exclusive or deletes them all at once.
  - Ctrl+C and Ctrl+V copy and paste skills with their paths (Ctrl+Shift+V without them), also between sessions.
    "Paste as mirror" places a copy that stays the same skill as the original: buying either one buys both, and
    owning it opens the paths next to both. "Edit the original" on a mirror jumps to it.
  - Each skill can use any of the tree's frames (minor, notable, major, keystone, class center, portal) in any color
    (`#RRGGBB`), at half to three times its size. Paths can bend (drag the two handles) or be hidden from players
    while still counting as paths. Images and loose texts can sit behind the skills, resized and rotated.
  - The panel on the right reads like sentences. It has the name (a translation key or plain text) and description,
    the kind as four frame buttons, cost and max rank with − and + (empty means the default), the icon (any skill
    icon from the loaded resource packs, or any item) and the class. Double click a name to rename it in place.
  - "What it does" lists the effects folded, one line each; click one to open its form. Each type has its own form,
    with conditions and actions inside, times in seconds and chances in percent. A right click on an effect moves it,
    duplicates it, deletes it or uses its icon for the skill.
  - Adding an effect starts with ready-made recipes (more chance of food with a star, more health, faster, faster
    mining, more damage, less damage, armor while sneaking, heal on a kill, regeneration on a potion), then every
    effect grouped by when it applies. Attributes, potion effects, tags and dimensions are searchable lists, and
    attributes come grouped (defense, attack, work, movement) with a line saying what each one does.
  - Rules replace the old advanced section: what the skill needs (`all_of`, `any_of`, `class_points`), which skills
    exclude it, when it shows up, its size, shape and color, whether it can be switched off and its black hole
    multiplier. Each rule is picked from a list with an icon and shows as a sentence you can remove.
  - "Player tooltip" shows the skill exactly as players will see it.
  - "Open the tree here" sets where the tree opens for players. "Mark as bought" (with or without the skills before
    it) and "Unmark" test a build without spending points, and the reload button reads the files again.
  - Ctrl+Z and Ctrl+Y undo and redo. Nothing changes for players until Apply: the server checks everything, writes the
    tree to `config/celestialskilltree/tree/`, reloads it and gives players their points back for skills that left.
    The previous tree is copied to `config/celestialskilltree/tree_backups/`, which keeps the last 10.
  - If something is wrong, nothing is written and the report lists the errors. Clicking a line goes to the skill, and
    some errors have a fix button: a number out of range goes to its limit, and an unknown class becomes no class.
  - Only one person edits at a time; anyone else who tries sees who is editing.
- The tree can come from a file, like quest books in quest mods. When `config/celestialskilltree/tree/tree.json` exists
  with its `classes/*.json` files, it is the default tree of the installation: new worlds use it, and older worlds keep
  their own drawn tree until you run `/celestialskilltree tree use_default` (with confirmation, refunding skills that
  change). Without that folder, each world draws its own tree as before. The first Apply in the editor creates the
  folder, and a modpack ships the tree by copying `config/celestialskilltree/tree/`. While a world uses it,
  `regenerate`, `tree size` and `tree rings` point to that folder, and `/celestialskilltree tree reset` removes it.
- Datapacks can switch off a class, theme or keystone that another pack (or the mod) adds, with a file at the same path
  and `"disabled": true`.
- Datapacks can place skills by hand with `data/celestialskilltree/skill_layout/main.json`: pinned positions, extra
  paths, removed paths and loose skills, applied on top of the drawn tree. A pin for a skill not in the tree is ignored
  with a warning.
- A smaller tree per world: `/celestialskilltree tree rings <4-6>` sets how many orbits each sector has (the inner ring
  counts), and `/celestialskilltree tree size <skills>` sets the most skills per sector. The server config has a
  default for both (`tree.rings` and `tree.sizePerSector`, 0 means no limit). A size keeps the orbits and makes them
  shorter, so every orbit still closes; a sector drops an orbit only when even the shortest ones do not fit. Strong
  minors leave first, starting with those that repeat a stat, then notables of themes that still have another one.
  Black holes, keystones and the last notable of each theme stay when they fit, and the command lists what left.
  `reset` goes back to the config, and players get their points back for skills that left.
- The tree screen:
  - Point the mouse at a skill you don't have yet, and the cheapest way to it from the skills you own lights up in
    gold (this used to work only on locked skills). The same hover draws white lines to the skills it unlocks next.
  - Without hovering, the lines you already walked are amber, the lines from your skills to a skill you can learn
    right now are gold, and every other line stays dark.
  - A locked skill's tooltip says what is missing, such as "Learn Bastion first" or "Spend 10 points in Guardian
    first".
  - A new button on the left opens a list of the classes, each with a bar of how many of its skills you learned, and
    clicking a class flies the view there.
  - The help (H) explains every color, mark and line on the tree.
- The Farmer sector. Its themes cover the fields (Bountiful Fields, Quickening Hands, Sun and Soil, Orchard Keeper),
  the herd (Herd Keeper, Animal Bond, Stable Hand, Shepherd's Crook), fishing (Patient Line, Deep Waters, Sea Bounty,
  Rod and Reel) and the kitchen (Home Cook, Spice Rack, Well Fed, Baker's Oven, Field Rations). Its skills make crops
  drop more and grow around you when you harvest, give experience for harvesting, breeding, fishing and cooking, and
  give twins when you breed animals. A harvest also counts when a mod such as Harvest with Ease, RightClickHarvest or
  Quark picks a ripe crop with a right click and replants it, or when the crop picks itself, like Farmer's Delight
  tomatoes and Farm & Charm strawberries. A slice of cake or pie eaten from the block counts as a meal.
- Farmer keystones:
  - Grand Chef: food you cook gets stars much more often and takes one more seasoning, but you deal 10% less damage.
  - Everbloom: every harvest grows the crops within 5 blocks, but you attack 10% slower.
  - Herd Lord: animals you breed have a 25% chance of twins, but you move 5% slower.
  - Land Bound and Sea Bound exclude each other: one favours harvests, the other fishing, and each makes the other
    activity worse.
  - Fertile Core is the sector's black hole.
- Food quality. Food a Farmer takes out of a crafting table, furnace, smoker or another mod's cooking station can
  come out Homemade (1 star), Well-made (2) or Masterwork (3). The Culinary Quality stat sets the chance of the first
  star, and each further star has half the previous chance. Eating it restores 1, 2 or 4 extra health and 0, 1 or 2
  extra hunger, and a Masterwork dish says so in its name. The stars stay on the item, so anyone can eat it; food
  bought from villagers comes out plain.
- Seasonings. Each seasoning skill adds its effect to the food you cook, up to 2 per dish (3 with Grand Chef). Stars
  make seasonings last longer: 1.5 times at 2 stars, twice at 3.

  | Seasoning  | Effect                              | Food                           |
  | ---------- | ----------------------------------- | ------------------------------ |
  | Spicy      | Strength I, 30s                     | any                            |
  | Comforting | Regeneration I, 10s                 | any                            |
  | Hearty     | Absorption I, 30s                   | any                            |
  | Warming    | Fire Resistance, 30s                | any                            |
  | Nourishing | Nourishment, 60s (Farmer's Delight) | any                            |
  | Refreshing | Water Breathing, 30s                | cooked fish                    |
  | Light      | Speed I, 45s                        | fruit, vegetables and berries  |
  | Sweet      | Haste I, 30s                        | cookies, pies, candy and honey |
  | Bright     | Night Vision, 60s                   | carrots and golden food        |
  | Smoked     | Resistance I, 20s                   | cooked meat                    |
  | Feathered  | Slow Falling, 15s                   | chicken, eggs and pumpkin pie  |

- Every seasoning skill has a second rank. At rank 2 an effect with levels goes up one level and lasts two thirds as
  long (Spicy goes from Strength I for 30s to Strength II for 20s); effects without levels last twice as long. The
  tooltip shows both ranks.
- Seasoning Duration, a new stat, makes the seasonings in your food last longer. Slow Simmer gives 15% per rank (3
  ranks) and Preserves 25%, so with both, Strength II from Spicy lasts 34s.
- Food follows the modpack like the rest of the tree. The extra health from stars grows with the eater's survival
  attunement, and seasonings grow like hidden skill powers: they last up to 1.5 times as long, Strength gains levels
  with the eater's damage and Absorption with their survival, up to level 10. The tooltip keeps the base numbers.
- The food tooltip shows the stars and a small icon per seasoning. Hold Shift for the extra health and hunger and each
  seasoning's effect and time, or turn on `detailedTooltips` in the client config.
- New stats: Culinary Quality, Twins, Seasoning Slots and Seasoning Duration.
- Skills that change with installed mods:
  - Starcatcher replaces Patient Wait with Steady Line and Patient Angler.
  - Stardew Fishing replaces Patient Wait with Reel Master, which gives more experience per catch for the minigame.
  - Aquaculture replaces Tide Reader with Aquaculturist, which gives luck while holding a fishing rod.
  - Mystical Agriculture adds Essence Harvest.
  - Farmer's Delight replaces Steady Hand with Pot Master and adds the Nourishing seasoning.
  - Spice of Life: Carrot Edition replaces Full Belly with Varied Palate.
  - With Quality Food, the Farmer leaves food quality to Quality Food: its cooking quality skills give luck instead,
    Grand Chef becomes Lucky Chef, and seasonings still go on the food.
- A `colonist` section in the server config: `qualityStep`, and `heal`, `food` and `seasoningDuration` for each number
  of stars.
- Strong minors are a new kind of skill, between a minor and a notable. They have a gold square frame, and the tooltip
  calls them Strong Minor.
  - Notables that only raise stats are now strong minors. That covers 49 skills without counting the ones other mods
    add: 44 from 2.1.6 and 5 of the new Farmer.
  - The 44 from 2.1.6 keep their numbers, ranks and price. Gatekeeper still gives 2 hearts plus 4% max health, and
    Crossbow Drill 10% Crossbow Damage.
  - The round purple frame is now for notables that do more than raise a stat, such as giving an effect when you
    block.
  - They sit along the arcs, so you pass through them on the way to a notable or a black hole.
  - The `notable` cost in the server config also sets the price of strong minors.
  - For datapacks: a notable with only attribute effects becomes a strong minor by itself, unless it is a black hole,
    stays hidden until something reveals it or can be switched on and off. `"kind": "notable"` keeps the old frame,
    and `"kind": "major"` forces the new one.
- A chat message when a new tree gives points back: "The skill tree changed: N point(s) came back to you".
- For datapacks: `"tier"` (1 to 3) on a notable chooses its arc, and a class may add a `"gate"` block (name, icon,
  effects) for the gates the tree adds.
- For datapacks: the `seasoning` effect, the `on_harvest`, `on_fish`, `on_breed` and `on_cook` triggers, the
  `grow_area` and `grant_experience` actions, the `food_level_at_least` condition, and `unless_mod`, which removes a
  theme, skill or entry when any of the listed mods is installed.

### Changed

- The Angler and Essence Tender themes moved from the Artificer to the Farmer.
- The generated tree has a new shape. The hubs sit close to the middle, inside a short inner ring that joins every
  sector and has no gate. Each sector then climbs through 3 to 5 arcs, bridged to the next sector on every arc, and
  every sector has the same number of arcs of the same length, so the tree is round. Between two arcs there is one
  gate: a black hole just above the arc, between two notables with two minors between them. Learn one or both before
  the gate, because the one you leave behind is sealed. Each theme with a notable gets a moon, a short branch that
  ends in that notable and always grows outward. Keystones sit in rows past the last arc, and each sector has at most
  one portal, on its middle arc.
- Two notables or strong minors always have at least two minors between them. Arcs grow to fit every notable, so a
  sector can hold up to 170 skills (`nodes_per_class` and a class's `nodes` go up to 170).
- With an odd number of sectors, one sector has no portal instead of two and reaches the others through its bridges.
- A sector needs one gate per climb but has one black hole of its own, so the tree adds the others. They only boost
  their neighbours, unless the class gives them effects with a `"gate"` block.
- A black hole seals and boosts only its neighbours on the arc, never the stair above it. A black hole without arc
  links, as in a hand-made tree from a datapack, keeps the old rule.
- The arrows between two linked portals show when you select either portal, learned or not.
- When a world draws its tree again, the sides of a gate stay notables, and old skills saved there or next to them
  move instead.
- A route you click never crosses a black hole from one side to the other, since that side would be sealed.
- When the whole tree fits on the screen, the common skills shrink a little so the paths between them show. Their icons
  stay, and nothing changes once you zoom in.
- Learned ranks show as amber pips, the color of learned skills, and gold now only marks what you can learn.
- Existing worlds draw the tree again once. Skills you can still reach stay, and the rest give their points back.

### Fixed

- Hammers, paxels, excavators, mattocks, saws, sickles and shears from Silent Gear now get Mining Speed and Tool
  Preservation. The tooltip already listed these bonuses on most of them, but they had no effect.
- Spears, tridents and maces from Silent Gear count as heavy weapons, and its bow and crossbow now work with the
  skills that ask for one.
- Hephaestus Tools now show Mining Speed and Tool Preservation in the tooltip. They already had the bonuses. Its
  sledge hammer and scythe count as heavy weapons.
- Shears and other items that had a tree bonus without showing it now list it in the tooltip.

### Coming later

- Other tree shapes are on the way, for players who liked the old one better.
- Choosing which seasonings go on your food will get easier in a later version.

---

## [2.1.6]

The tree now keeps up with your modpack, and the hidden skills got a balance pass that started with player comments.
Every skill icon and node frame has been redrawn, and the stats panel runs faster.

### Highlights

- New frames for minor, notable, keystone, class hub and gateway nodes.
- 135 skill icons redrawn in a more detailed pixel art style, plus 7 new ones for skills that used to share an icon.
- The stats panel costs about 40% less time per frame. In our benchmark the tree with the panel open went from 81 to
  98 fps.

![Node frames in 2.1.5 and 2.1.6](https://raw.githubusercontent.com/LesteOFF/mod-descriptions/main/celestial-skill-tree/images/changelog/frames-2.1.6.png)

![Skill icons in 2.1.5 and 2.1.6](https://raw.githubusercontent.com/LesteOFF/mod-descriptions/main/celestial-skill-tree/images/changelog/icons-2.1.6.png)

### New

- The tree grows with the modpack. Each player's damage and survival skills get stronger as the monsters they kill and are
  hit by get stronger, starting from a floor set by the monsters the installed mods add. With the defaults, a 0.5% damage
  skill is worth about 4% against monsters with 500,000 health. Drawbacks and utility skills stay as they are, and skill
  texts keep showing the original numbers. Set `enabled` to false under `attunement` in the server config to turn it off.
- Attunement also covers the hidden skills. Their chances grow more than ordinary ones, so Vampiric Grip can reach 10%
  lifesteal, and their powers last longer. Powers without a cooldown are held back: Stigma of Flesh heals once every 4
  seconds, and Stigma of Metabolism works once every 10 seconds and starts as a small meal, so the two now work together.
- `/celestialskilltree inspect` shows the player's attunement.
- New admin commands, under `/celestialskilltree` or its `/celestial` shortcut. Where a command takes `grant_cost`,
  it also gives the player the points it spends.
  - `player <targets> node unlock all [grant_cost]` learns every skill the player can reach, every rank included. It
    keeps the normal rules: where skills exclude each other it takes the first by id, and hidden skills only count once
    revealed, so run `player <targets> reveal all` before it to include them.
  - `player <targets> node unlock <node> path [grant_cost]` learns a skill along with the cheapest path to it.
  - `player <targets> node unlock random <count> [grant_cost]` learns up to 200 random skills the player is allowed to
    take. Without `grant_cost` it only picks skills the player can pay for.
  - `player <targets> points set max` sets the player's points so their total matches the server's point limit.
  - `player <targets> sign set random` gives each player a random birth sign.
  - `world community set|add all <xp>` sets or adds XP for every community star at once.
  - `validate fix` repairs online players whose point totals don't add up.
  - `inspect export` saves the points, skills, sign and discoveries of every online player to a CSV file in
    `<world>/celestialskilltree/`.
- Skills and stats that borrowed the halo or crystal icon have their own now: Zenith, Sun Spirit's Blessing,
  Crowned, Starlit Plating, Aureal Flow, and the Forbidden Arcanus aureal regeneration, Curios ring and Curios charm
  rows in the stats panel. Headless Fury uses the Cornered icon.

### Changed

- Nine hidden skills are stronger: Vampiric Grip, Lyra's Song, Mark of Nihility, Mark of Desire, Mark of Chaos, Yeti Pelt,
  Phantom Guard, Captain's Flourish and Shipbreaker Survivor.
- The minor, notable, keystone, class hub and gateway frames are new, and the black hole, focus ring, rank pip, portal
  link and glow ring textures were redrawn to match. Frames are drawn at a higher resolution and line up with the
  screen's pixel grid, so their edges stay sharp at any zoom.
- 135 skill icons were redrawn, including every class hub, keystone and spell school icon. All icons now come from one
  texture atlas, which makes the tree cheaper to draw.
- Icons grow with the frame in smaller steps. At some zoom levels an icon used to drop to half the size of its frame;
  now it fills the frame.
- Icons stay visible when you zoom far out. Below their real size they're drawn smoothed, so they don't break into
  stray pixels.
- When the tree opens on the whole constellation, it no longer starts zoomed out past 0.4, so the nodes stay readable.
- The stats panel sends its text to the GPU in one batch per frame. It used to send each line separately.
- The admin commands are grouped under six names: `open`, `validate`, `inspect`, `player`, `world` and `regenerate`.
  Everything that changes players now starts with `player <targets>`, and every node command accepts several players.
  Scripts and command blocks that use the old names need updating:

  | Before                                              | Now                                                                                           |
  | --------------------------------------------------- | --------------------------------------------------------------------------------------------- |
  | `audit <player> [lines]`                            | `inspect <player> [lines]` shows the audit log too                                            |
  | `integrations`                                      | `validate` lists the integrations too                                                         |
  | `points add\|set <targets> ...`                     | `player <targets> points add\|set ...`                                                        |
  | `unlock\|refund\|toggle <player> <node>`            | `player <targets> node unlock\|refund\|toggle <node>`                                         |
  | `reset <targets>`                                   | `player <targets> reset`                                                                      |
  | `cooldowns clear <targets>`                         | `player <targets> reset cooldowns`                                                            |
  | `discoveries clear <targets>`                       | `player <targets> reset discoveries` (`reset all` clears the tree, cooldowns and discoveries) |
  | `discoveries reveal <targets> <key>`                | `player <targets> reveal <key>`                                                               |
  | `sign set\|reroll <targets>`, `extrasign <targets>` | `player <targets> sign set\|reroll\|extra`                                                    |
  | `eclipse start`, `shower start`                     | `world eclipse`, `world shower`                                                               |
  | `eclipse stop`, `shower stop`                       | `world stop`                                                                                  |
  | `star <player>`, `constellate`                      | `world star <player>`, `world constellated`                                                   |
  | `community set\|add`                                | `world community set\|add`                                                                    |

- Falling stars cost less to draw and to send. Their trail follows the Particles setting (three sparks per tick on
  All, one on Decreased, none on Minimal) and stops beyond 128 blocks, while the streak still shows on every setting.
  The server sends a star's position once a second instead of every tick, and the client moves it in between. Landing
  sparks only go to players within 128 blocks.
- Sky and tree animations ease in and out instead of starting and stopping at full speed: the sky darkening during
  eclipses and star showers, the moon fading in, the corona opening, the sparks when a route is confirmed and the sky
  tabs opening.
- The tree resets the GUI colour and blending before it draws its lines and icons. A mod that leaves the colour changed
  can no longer tint the tree or hide it.

### Fixed

- The eclipse no longer shows two suns. The moon used to slide in from the side with its corona already lit, while the
  sun was still visible next to it. Now the moon fades in over the sun, and the corona opens once the sun is covered.
- `/kill` and the void now kill a player whose Shipbreaker Survivor is ready.
- Milk and other drinks that don't feed no longer trigger skills that work when you eat, such as Stigma of Flesh.
- When the server has no valid skill tree, the tree screen shows a message asking an operator to run
  `/celestialskilltree validate`, and the message stays in place of "Loading the skill tree…". It used to flash for a
  moment while the screen kept saying it was loading.
- The tree screen asks the server again every 2 seconds while it loads, so a lost request can't leave it stuck.
- Stigma of Inertia uses the Stone Cage effect from L2Complements, so it now joins the tree only when that mod is
  installed. Without it, a modpack could end up with no tree at all.
- A mod update that renames or removes an attribute or effect no longer leaves the server without a tree. One unknown
  id used to stop the whole tree from loading, which already happened on 1.20.1 with Malum, Forbidden Arcanus and Ice
  and Fire. Now a skill that needs something the installed mod doesn't register is left out with a warning in the
  log, and the rest of the tree loads.
- Relic experience from Relics 0.12 shares XP with the player again. Relics moved its experience event, so the
  integration switched itself off at startup. Older Relics versions still work.

### Local testing

- `./gradlew runClient -Pmedia` records the pictures and GIFs of the mod page: a star shower, an eclipse over a
  village, a Constellated monster, the chart zooming out and a route being confirmed. `-Pshaders` adds Iris and
  Complementary Reimagined to that run only.
- The client run starts with 4 GB of memory and can use up to 10 GB.
- Every `run*` task takes the shader mods out of `run/mods` unless `-Pshaders` is set, so the game test server no
  longer crashes after a capture with shaders.

---

**Spoiler: version 3.0**

![Spoiler of version 3.0, first person](https://raw.githubusercontent.com/LesteOFF/mod-descriptions/main/celestial-skill-tree/images/changelog/spoiler-3.0-1p.gif) ![Spoiler of version 3.0, third person](https://raw.githubusercontent.com/LesteOFF/mod-descriptions/main/celestial-skill-tree/images/changelog/spoiler-3.0-3p.gif)

## [2.1.5]

You can now pan and zoom the community screen like the skill tree. Two more changes come from player comments: a crash with
Constellated monsters is fixed, and the mod runs on an older NeoForge.

### Highlights

- The community screen uses the same camera and shortcuts as the skill tree.
- Panels you close on the community screen go away completely.
- The game no longer crashes when some Constellated monsters despawn, die or unload.
- The mod now runs on NeoForge 21.1.252 and newer 21.1.x versions. It used to require 21.1.256.

### New

- Drag the community screen with the left or middle mouse button, or use WASD. Zoom around the cursor with the scroll
  wheel, or with `=` and `-`. The current zoom shows in the bottom right corner.
- The skill tree shortcuts work there too: F fits the whole constellation, Home centers the selected star, H opens and
  closes the help, and O closes the help or patrons list, or the screen when neither is open.
- There's a Fit button in the community dock. It uses the whole screen while the panels are hidden.

### Changed

- Stars, links and rings on the community screen scale with the zoom, and the stars follow `uiScale`. The lock hides
  when you zoom far out, the background moves with the camera, and the tabs and HUD stay above the constellation.
- Dragging doesn't pick the star under your cursor.
- When you close the star card or the patrons ranking, from the dock or from its own header, it's hidden completely. It
  used to leave a collapsed bar behind.

### Fixed

- The game crashed when a Constellated monster left the world while it wasn't on the `celestialskilltree_constellated`
  team.
- A closed panel on the community screen no longer blocks clicks and tooltips on the stars behind it.
- The See all button hides as soon as the ranking closes.
- The ranking marker shows ▶ when the ranking is open but the screen has no room for its list.

## [2.1.4]

This release has the biggest change to the shared constellation so far. The server used to fill it up in a straight
line. Now you build it together across branches, and some choices can't be undone.

### Highlights

- The shared constellation now has ten stars spread over branches. Pick a star and donate to it; the next one opens
  once it's lit.
- The Forge and the Hunt are rival stars, and so are the Bulwark and the Mirage. Light one and the other closes for
  good, so your server has to decide together.
- The server remembers who donated. Stars show who lit them, the community screen ranks the top five patrons and your
  own place, and the top patron wears a golden ✦ in the player list.

> **Already have a world?** The XP your server donated before moves onto the main path in order (Kindling, Hearth,
> Beacon, then Zenith), so nobody loses the community bonuses they had. Those donations show up as "Earlier patrons and
> basins".

### New

- Six new community stars: Forge, Deep Vein, Hunt, Blood Moon, Bulwark and Mirage.
- The community screen was redesigned to match the skill tree, with the same sky, stars drawn as nodes with icons, a
  side column with the selected star and the patrons ranking, a donation bar, a help panel and the full list of
  patrons. Prefer it on the right? Set `communityPanelSide` in the client config.

### Changed

- The first tab of the bar is now called Skill Tree, and the JEI pages of the Telescope and the Orb of
  Reconfiguration call it that too.
- The Community Basin always feeds the next star on the main path and never picks a fork. The players choose those.
- `/celestialskilltree community set|add` now takes the star: `community set <star> <xp>`.

**For pack makers:** `xp_required` in `skill_community` files is now what that one star needs, and stars take a
`parent`, a `position`, an optional `exclusive` group and an optional `icon` (a skill icon texture, or a star when left
out). `communityTierUnlocked` (KubeJS) and `CommunityTierUnlocked` fire once for each star that lights.

### Fixed

- The Skill Tree tab on the community screen takes you back to the main tree, even if you came from the Hidden Sky.
- The tabs open and close smoothly when you move between the tree and the community screen.
- Zenith's description now says what it really gives: +2 Max Health and +10% Healing Received.

## [2.1.3]

This update works on the star chart itself, with a proper character sheet, reorganized tabs, advancements and a new
animation when you confirm your skills. It also fixes a nasty freeze when joining new worlds.

### Highlights

- The stats panel is now a character sheet that shows everything about your build in one place.
- There are seven advancements to collect, from your first skill to witnessing an eclipse.
- When you confirm, a golden comet runs along each new link and your skills light up.
- Joining a new world no longer freezes the server.

### New

- Legendary Tabs support: a Celestial Skill Tree tab in your inventory opens the star chart.
- JEI: every item and block has a page saying where it comes from and what it does.
- A Celestial Skill Tree advancement tab: learn your first skill, learn a keystone, learn 50 skills, pick up a Star
  Fragment, slay a Constellated monster, witness an eclipse and donate to the shared constellation. If you already
  reached a skill milestone in an existing world, you get it at your next login.

### Changed

- Hidden Sky and Community are now tabs at the top of the star chart, next to a new Star Chart tab that brings you
  back. The open tab shows its name in its own color, and the community screen shares the same bar. The left dock keeps
  stats, birth sign, home, fit and help.
- The stats panel is now a character sheet in the tooltip style:
  - your name next to your birth sign's constellation;
  - your points at a glance (total = spent + to spend + free, where free already leaves out what you have selected);
  - attributes grouped into Defense, Offense and Utility, each with its own icon;
  - the tree's share in its own column, and your pending selection previewed on the attribute it changes;
  - conditional bonuses, triggered effects and keystones listed by skill name;
  - skills learned more than once shown once with their count (×2) and their bonus added up the way the game applies
    it.

  It scrolls with the mouse wheel or a scrollbar, shows the full name when one is cut short, and no longer covers the
  Cancel button.

- Constellated monsters are rolled faster, and tamed creatures that inherit the tree only update when their owner's
  tree changes.
- Confirming skills plays a new animation: a small golden comet runs along each new link and the skill lights up with
  a thin ring and four sparkles, in place of the old white blur.

### Fixed

- Joining a new world could freeze the server forever. A mob spawning with a chunk was checked for a spawner under its
  feet before the chunk finished loading, so the server ended up waiting on itself. Constellated mobs are now
  empowered on the next tick, which also keeps scripts and addons from running in the middle of a chunk load.
- A shooting star no longer makes the server wait for a chunk that's still generating.
- Switching between the Star Chart and Hidden Sky tabs fades the sky out and back in instead of jumping.
- Esc on the community screen or the birth chart closes the star chart like it does on the tree, and asks first if
  you have a selection pending. Back and the tabs still return to the tree.
- Leaving a world forgets the boss bars of its Constellated monsters, so they don't come back stale.
- With Enhanced Boss Bars 1.1 or newer, Constellated monsters get their own boss bar frame again: a new constellation
  design with a golden star.

## [2.1.2]

This update is for Astral Sorcery players. Its eclipses, constellations and research now feed into your skill tree.

### Highlights

- The eclipse follows Astral Sorcery's solar eclipse, and the star shower follows its lunar eclipse.
- Each research tier and each memorized constellation gives you Star Fragments.
- Three new keystones and three new themes only exist with Astral Sorcery.
- Each birth sign doubles its bonus once you discover its paired constellation.

> **Already have a world?** A world keeps the tree it was drawn with, so the new Astral Sorcery skills only show up
> after an operator runs `/celestialskilltree regenerate confirm`. It draws the whole tree again from the current
> catalog. Skills that stay in the tree and stay connected stay learned; anything that leaves the tree or loses its
> connection is refunded at the price paid (offline players at their next login). Nobody loses points, and new worlds
> get the new skills on their own.

### New

- Astral Sorcery: each new research tier gives Star Fragments (`astralTierFragments`, 2 per tier), and each memorized
  constellation gives more (`astralConstellationFragments`, 1).
- Astral Sorcery: the star shower happens on the night of its lunar eclipse (`starShowerFollowsAstralSorcery`), and
  the eclipse follows its solar eclipse (`eclipseFollowsAstralSorcery`).
- Three keystones that only exist with Astral Sorcery: Starborn (arcanist), Armara's Bulwark (guardian) and Radiant
  Sight (marksman).
- Three Astral Sorcery themes that spread minor skills along the branches and put a notable at a branch tip:
  Starlit Plating with Resonant Aegis (guardian), Bootes' Hunt with Guiding Star (marksman) and Starlight Lore with
  Illuminated Draughts (arcanist).
- With Astral Sorcery installed, the Orb of Reconfiguration is made in its Starlight Infuser from an eye of ender, and
  the crafting table, Create and Ice and Fire recipes turn off.
- The birth chart tooltip is now a card like the skill tooltips: your sign's constellation twinkles in the header, a
  counter shows how many bonuses are active, and each bonus says whether you've discovered it yet.

**For pack makers:** the `astral_tier` condition (`tier`: `shimmer` to `radiance`), the `astral_attuned` and
`astral_discovered` conditions (`astral_attuned` without a `constellation` matches any attunement), and
`bonus_effects` in birth sign files, where every entry whose mod is installed adds its effects and text. There are
also game tests for the Astral Sorcery and No Man's Land integrations, run with the mods in `run-pack/mods`.

### Fixed

- No Man's Land's sun dogs no longer shine around an eclipsed sun.
- With No Man's Land installed, the eclipse darkens the clouds and brings the stars back again.
- With Cirrus' angled sun orbit, the eclipse disc covers the sun again, Cirrus' clouds lose their sunlight and its sky
  no longer brightens the fog during an eclipse.
- The birth chart gallery shot shows all twelve signs again, and the eclipse shot always clears the weather first.

## [2.1.1]

This update redraws every icon and frame in the tree and puts a new sky behind it.

### Highlights

- Skill, HUD and tooltip marker icons were all redrawn.
- Each node type has its own frame, dim until you learn the skill and lit once you do.
- The background and planet are new, and dimmed so the tree stands out.

### Changed

- Rings, rank pips, lock, conflict and sealed marks were redrawn to match the new frames.
- The search bar and the tool dock are bigger, so their icons show at full size.
- Black holes show a single purple swirl around the node instead of stacked layers.
- The arrows between two linked astral gates only show while one of the gates is selected.
- Hiding the game interface (F1) also hides the skill tree HUD, for clean screenshots.
- Skills are now unlearned only through a full reset with the Orb of Reconfiguration. Server owners can bring
  single-skill refunds back with `allowSingleSkillRefunds = true`.

### Fixed

- Skill icons no longer spill out of their frames, the astral gate included.
- Sealed skills show their mark again instead of a missing texture.

## [2.1.0]

Nostalgia Skills is now called Celestial Skill Tree. This release also adds a class for spellcasters and a floating
glass HUD, and the tree renders faster.

### Highlights

- With the new name, the mod id is now `celestialskilltree`, the command `/celestialskilltree` (or just `/celestial`)
  and the config files `celestialskilltree-*.toml`.
- The new Mage class, for Ars Nouveau, Malum and Iron's Spells 'n Spellbooks, has its own themes and keystones.
- The HUD is now floating astral glass, with search filters, a help panel, undo and redo, rebindable shortcuts and an
  in-game config screen.

### New

- Bonus summaries in weapon and tool tooltips.
- New models and textures for the telescope, the stellar condenser, the community basin, the living fragment and the
  stellar ammo.
- Admin commands for audit, refund, toggle, cooldown, discovery, birth sign and community, all with player selectors.
- Optional integrations, links, logo and credits in the mod list.

**For pack makers:** cancellable pre-events and more API events, `schema_version` in every data file, and a shipped
`skill_rules/main.json`.

### Changed

- Ranks, black hole multipliers, healing and potion bonuses were rebalanced.
- Reloading the server config re-prices the tree and re-applies the caps.
- Faster tree rendering, sky events, reconcile and point purchases.
- The skill tree background is open space now: the stone platform and floating ruins are gone.
- The QA harness and game tests are no longer in the released jar.

### Fixed

- Wallet experience is charged before skill points are granted.
- Cheat death runs before other death handlers and works like a totem.
- Stolen skills, ranks and switched off keystones survive logout, death and build swaps.
- Request flooding, permission levels for economy commands, claims in boon actions and spawner fragment farms.

## [2.0.0]

Skills can now be ranked, exclusive keystone pairs make you choose one, and black holes appear in the sky.

- Skill tooltips as cards, and a command to draw the tree again.
- Sounds, the opening wave and confirm sparks in the skill tree.
- Pack game tests for the integrations.
