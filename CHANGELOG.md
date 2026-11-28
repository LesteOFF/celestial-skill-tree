# Changelog

## [2.1.4]

**Celestial Skill Tree is on 1.20.1!** This is my first port to Forge 1.20.1, and it's the same mod you play on
1.21.1: the whole star chart, every class, the eclipse, the shooting stars and the shared constellation. If your
favorite modpack is still on 1.20.1 and you've been waiting, this one's for you.

It also comes with the biggest change the shared constellation has had so far. It's no longer a straight line the
server fills up. Now it's a sky you build together, and some choices can't be undone.

### Highlights

- **First 1.20.1 release.** Runs on Forge 47 with Java 17.
- **A constellation for the whole server.** The shared constellation now has ten stars spread over branches. Pick a
  star and donate to it; the next one opens once it's lit.
- **Rival stars.** The Forge and the Hunt are rivals, and so are the Bulwark and the Mirage. Light one and the other
  closes for good, so your server has to decide together.
- **Patrons get the credit.** The server remembers who donated. Stars show who lit them, the community screen ranks
  the top five patrons, and the top one wears a golden ✦ in the player list.

### Playing on 1.20.1

A few things work a little differently here, mostly because some mods aren't on 1.20.1:

- The in-game config screen comes from [Configured](https://www.curseforge.com/minecraft/mc-mods/configured). Without
  it, the Config button in the mod list turns red and tells you to install it. You can always edit
  `config/celestialskilltree-client.toml` by hand.
- Astral Sorcery, Cirrus, Better Mob Combat Reimagined and Iron's Jewelry have no 1.20.1 release, so those
  integrations stay off.
- With L2 Damage Tracker, the Oak sign gives -5% damage taken. The regeneration attribute it used on 1.21.1 doesn't
  exist on 1.20.1.
- Celestial keystone affixes on Apotheosis gear roll as regular stat affixes.
- Percentage attributes from other mods show up as plain numbers in the stats sheet.

> **Already have a world?** The XP your server donated before moves onto the main path in order (Kindling, Hearth,
> Beacon, then Zenith), so nobody loses the community bonuses they had. Those donations show up as "Earlier patrons and
> basins".

### New

- Six new community stars: Forge, Deep Vein, Hunt, Blood Moon, Bulwark and Mirage.
- The community screen got a full makeover to match the skill tree: the same sky, stars drawn as nodes with icons, a
  side column with the selected star and the patrons ranking, a donation bar, a help panel and the full list of
  patrons. Prefer it on the right? Set `communityPanelSide` in the client config.

### Changed

- The first tab of the bar is now called Skill Tree, and the JEI pages of the Telescope and the Orb of
  Reconfiguration call it that too.
- The Community Basin always feeds the next star on the main path. It never picks a fork; that choice belongs to the
  players.
- `/celestialskilltree community set|add` now takes the star: `community set <star> <xp>`.

**For pack makers:** `xp_required` in `skill_community` files is now what that one star needs, and stars take a
`parent`, a `position`, an optional `exclusive` group and an optional `icon` (a skill icon texture, or a star when left
out). `communityTierUnlocked` (KubeJS) and `CommunityTierUnlocked` fire once for each star that lights.

### Fixed

- The Skill Tree tab on the community screen takes you back to the main tree, even if you came from the Hidden Sky.
- The tabs open and close smoothly when you move between the tree and the community screen.
- Zenith's description now says what it really gives: +2 Max Health and +10% Healing Received.

## [2.1.3]

This one is all about feeling at home in the star chart: a proper character sheet, tabs that make sense, advancements
to chase and a much nicer moment when you confirm your skills. It also fixes a nasty freeze when joining new worlds.

### Highlights

- **A real character sheet.** The stats panel shows everything about your build in one place.
- **Advancements.** Seven of them to collect, from your first skill to witnessing an eclipse.
- **A prettier confirm.** A golden comet runs along each new link and your skills light up.
- **No more frozen servers** when joining a new world.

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

Astral Sorcery fans, this one's for you. The two mods now share the same sky: their eclipses, their constellations and
their research all feed into your skill tree.

### Highlights

- **The eclipses line up.** The eclipse follows Astral Sorcery's solar eclipse, and the star shower follows its lunar
  eclipse.
- **Research pays off.** Each research tier and each memorized constellation gives you Star Fragments.
- **New skills.** Three keystones and three themes that only exist with Astral Sorcery.
- **Birth signs grow stronger.** Each sign doubles its bonus once you discover its paired constellation.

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
- Three Astral Sorcery themes that spread minor skills along the branches and crown a branch tip with a notable:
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

A fresh coat of paint for the whole tree. Every icon and frame was redrawn, and the sky behind it is new.

### Highlights

- **Every icon redrawn.** Skills, HUD and tooltip markers.
- **New node frames.** Each node type has its own frame, dim until you learn the skill and lit once you do.
- **A new sky.** New background and planet, dimmed so the tree stands out.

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

**Celestial Skill Tree**. Along with the name came a new class for spellcasters, a
floating glass HUD and a lot of polish under the hood.

### Highlights

- **A new name.** The mod id is now `celestialskilltree`, the command `/celestialskilltree` (or just `/celestial`)
  and the config files `celestialskilltree-*.toml`.
- **The Mage class** for Ars Nouveau, Malum and Iron's Spells 'n Spellbooks, with its own themes and keystones.
- **A floating astral-glass HUD** with search filters, a help panel, undo and redo, rebindable shortcuts and an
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

The tree grows up: skills can now be ranked, some keystones make you choose, and black holes appear in the sky.

- Ranked skills, exclusive keystone pairs and black holes.
- Skill tooltips as cards, and a command to draw the tree again.
- Sounds, the opening wave and confirm sparks in the skill tree.
- Pack game tests for the integrations.
