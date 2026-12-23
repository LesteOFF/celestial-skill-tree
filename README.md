# Celestial Skill Tree

A NeoForge mod for **Minecraft Java 1.21.1** that turns your progression into a skill tree generated for each world, presented as a constellation
chart inside **The Astral Observatory**. Buy skill points with vanilla experience, plan a route across the
sectors of your world, confirm it in one batch, and reshape your build with the Orb of Reconfiguration.

- 7 sectors without other mods — Duelist, Guardian, Arcanist, Marksman, Artificer, Berserker, Farmer — and a Mage sector when
  Iron's Spells 'n Spellbooks, Ars Nouveau or Malum is installed (any one of them alone brings at least six themes and
  keystones of its own). Every sector has the same shape: a hub, a straight trunk, themed branches that end in a
  notable, and up to 3 keystones at the tip. Together they form a web of up to 100 skills per sector (120 for the Mage,
  which has the most content when every magic mod is present).
- The tree is drawn from a catalog using the world seed, so another world, or another set of mods, gets another tree.
- **Legendary skills:** 48 of them, 6 per sector. Each world draws one per sector, and with luck a second or a third.
  A legendary sits beyond the sector's keystones, unlocks once you own all of them and does something no other skill
  does. Mage legendaries need Iron's Spells 'n Spellbooks or Ars Nouveau.
- **Star of World:** one node at the center of every tree, with random bonuses drawn from the seed. It unlocks once you
  own legendaries in 2 sectors, and then grows with every keystone you buy.
- Worlds created before 2.2.0 keep their tree; `/celestialskilltree legendaries confirm` adds both.
- Every node has a real gameplay effect; keystones trade a strong advantage for a drawback.
- Server-authoritative: the client only previews; the server validates every purchase, allocation and reset.
- English (`en_us`) and Brazilian Portuguese (`pt_br`).

## Requirements

| | Version |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.252 or newer 21.1.x (`[21.1.252,21.2)`) |
| Java | 21 (64-bit) |

Install the jar in `mods/` on **both** the client and the server. No other mods are required; every integration is
optional and used only when its mod is installed.

## License

All Rights Reserved (see [LICENSE](LICENSE)). The data, sounds and code were created for this project; every sound
in `assets/celestialskilltree/sounds/` is synthesized. Most skill icons are redrawn from
[game-icons.net](https://game-icons.net) icons (CC BY 3.0); the authors are listed in [CREDITS.md](CREDITS.md), along
with the mods that inspired this one.
