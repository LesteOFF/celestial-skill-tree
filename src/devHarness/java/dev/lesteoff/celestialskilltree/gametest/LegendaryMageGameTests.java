package dev.lesteoff.celestialskilltree.gametest;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.effects.Triggers;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.LegendaryDefinition;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

@PrefixGameTestTemplate(false)
public final class LegendaryMageGameTests {
    private static final String MAGE = "celestialskilltree:mage";
    private static final String IRONS = "irons_spellbooks";
    private static final String ARS = "ars_nouveau";

    private LegendaryMageGameTests() {
    }

    private static void equipLegendary(Scenario scenario, ServerPlayer player, String legendaryId) {
        Catalog catalog = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
        LegendaryDefinition definition = catalog.legendaries().get(legendaryId);
        scenario.check(definition != null, "legendary exists: " + legendaryId);
        CompiledBuild build = CompiledBuild.compile(scenario.graph(), new PlayerSkillState(),
                Map.of(legendaryId, definition.skill().effects()));
        EffectEngine.apply(player, build);
    }

    private static void equipEffects(Scenario scenario, ServerPlayer player, String key, List<SkillEffect> effects) {
        CompiledBuild build = CompiledBuild.compile(scenario.graph(), new PlayerSkillState(), Map.of(key, effects));
        EffectEngine.apply(player, build);
    }

    private static Cow toughCow(Scenario scenario) {
        Cow cow = scenario.mob(EntityType.COW);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
        cow.setHealth(cow.getMaxHealth());
        return cow;
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void allMageLegendariesLoad(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            Catalog all = RealTree.catalog(scenario.server(), RealTree.EVERY_MOD);
            scenario.same(6, all.legendariesOf(MAGE).size(), "mage has 6 legendaries with all mods");
            Catalog ironsOnly = RealTree.catalog(scenario.server(), IRONS::equals);
            scenario.same(6, ironsOnly.legendariesOf(MAGE).size(), "mage has 6 legendaries with irons_spellbooks");
            Catalog arsOnly = RealTree.catalog(scenario.server(), ARS::equals);
            scenario.same(6, arsOnly.legendariesOf(MAGE).size(), "mage has 6 legendaries with ars_nouveau");
            Catalog none = RealTree.catalog(scenario.server(), mod -> false);
            scenario.same(0, none.legendariesOf(MAGE).size(), "mage has 0 legendaries without magic mods");
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void refundMana(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:mage/endless_well");

            scenario.check(!LegendaryEffects.shouldRefundMana(player), "1st cast spends mana");
            scenario.check(!LegendaryEffects.shouldRefundMana(player), "2nd cast spends mana");
            scenario.check(!LegendaryEffects.shouldRefundMana(player), "3rd cast spends mana");
            scenario.check(LegendaryEffects.shouldRefundMana(player), "4th cast refunds mana");
            scenario.check(!LegendaryEffects.shouldRefundMana(player), "5th cast spends mana again");

            if (ModList.get().isLoaded(IRONS)) {
                LegendaryEffects.forget(player.getUUID());
                equipLegendary(scenario, player, "celestialskilltree:mage/endless_well");
                Object spell = Reflection.callStatic("io.redspace.ironsspellbooks.api.registry.SpellRegistry",
                        "getSpell", "irons_spellbooks:magic_missile");
                Object school = Reflection.call(spell, "getSchoolType");
                Object castSource = Reflection.staticField("io.redspace.ironsspellbooks.api.spells.CastSource", "SPELLBOOK");
                for (int cast = 1; cast <= 4; cast++) {
                    Event event = (Event) Reflection.construct(
                            "io.redspace.ironsspellbooks.api.events.SpellOnCastEvent",
                            player, "irons_spellbooks:magic_missile", 1, 40, school, castSource);
                    MinecraftForge.EVENT_BUS.post(event);
                    int cost = (int) Reflection.call(event, "getManaCost");
                    scenario.same(cast == 4 ? 0 : 40, cost, "irons cast #" + cast + " mana cost");
                }
                scenario.check(!OptionalEvents.disabled().contains(IRONS), "irons_spellbooks compat stays enabled");
            }

            if (ModList.get().isLoaded(ARS)) {
                LegendaryEffects.forget(player.getUUID());
                equipLegendary(scenario, player, "celestialskilltree:mage/endless_well");
                Object spell = Reflection.construct("com.hollingsworth.arsnouveau.api.spell.Spell");
                for (int cast = 1; cast <= 4; cast++) {
                    Object context = Reflection.callStatic("com.hollingsworth.arsnouveau.api.spell.SpellContext",
                            "fromEntity", spell, player, ItemStack.EMPTY);
                    Event event = (Event) Reflection.construct(
                            "com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent",
                            context, 30);
                    MinecraftForge.EVENT_BUS.post(event);
                    int cost = (int) Reflection.field(event, "currentCost");
                    scenario.same(cast == 4 ? 0 : 30, cost, "ars cast #" + cast + " mana cost");
                }
                scenario.check(!OptionalEvents.disabled().contains(ARS), "ars_nouveau compat stays enabled");
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void recastSpell(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipEffects(scenario, player, "test:recast", List.of(new SkillEffect.Special("recast_spell", 1.0, 0.0, 0)));

            scenario.check(LegendaryEffects.tryStartRecast(player), "100% recast starts");
            scenario.check(LegendaryEffects.isRecasting(player), "player marked as recasting");
            scenario.check(!LegendaryEffects.tryStartRecast(player), "nested recast is blocked");
            LegendaryEffects.endRecast(player);
            scenario.check(!LegendaryEffects.isRecasting(player), "recast clears cleanly");

            if (ModList.get().isLoaded(IRONS)) {
                Object magicData = Reflection.callStatic("io.redspace.ironsspellbooks.api.magic.MagicData",
                        "getPlayerMagicData", player);
                Reflection.call(magicData, "setMana", 100f);
                Object spell = Reflection.callStatic("io.redspace.ironsspellbooks.api.registry.SpellRegistry",
                        "getSpell", "irons_spellbooks:magic_missile");
                Object school = Reflection.call(spell, "getSchoolType");
                Object castSource = Reflection.staticField("io.redspace.ironsspellbooks.api.spells.CastSource", "SPELLBOOK");
                int before = player.serverLevel().getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(16),
                        entity -> entity.getType().toString().contains("magic_missile")).size();
                Event event = (Event) Reflection.construct(
                        "io.redspace.ironsspellbooks.api.events.SpellOnCastEvent",
                        player, "irons_spellbooks:magic_missile", 1, 20, school, castSource);
                MinecraftForge.EVENT_BUS.post(event);
                int after = player.serverLevel().getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(16),
                        entity -> entity.getType().toString().contains("magic_missile")).size();
                scenario.check(after > before, "twin cast spawned extra magic missile projectile");
                float manaAfter = (float) Reflection.call(magicData, "getMana");
                scenario.check(Math.abs(manaAfter - 100f) < 0.01f, "recast spent no extra mana: " + manaAfter);
                scenario.check(!OptionalEvents.disabled().contains(IRONS), "irons_spellbooks compat stays enabled");
            }
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 200)
    public static void manaShield(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            Zombie attacker = scenario.mob(EntityType.ZOMBIE);

            scenario.afterSpawnProtection(() -> {
                equipLegendary(scenario, player, "celestialskilltree:mage/mana_shield");
                if (ModList.get().isLoaded(IRONS)) {
                    Object magicData = Reflection.callStatic("io.redspace.ironsspellbooks.api.magic.MagicData",
                            "getPlayerMagicData", player);
                    Reflection.call(magicData, "setMana", 100f);
                    player.setHealth(player.getMaxHealth());
                    float taken = Scenario.strike(player, attacker.damageSources().mobAttack(attacker), 10f);
                    float manaLeft = (float) Reflection.call(magicData, "getMana");
                    scenario.check(Math.abs(taken - 5f) < 0.1f, "mana shield halves damage taken: " + taken);
                    scenario.check(Math.abs(manaLeft - 95f) < 0.1f, "irons mana reduced by 5: " + manaLeft);

                    Reflection.call(magicData, "setMana", 3f);
                    player.setHealth(player.getMaxHealth());
                    float partial = Scenario.strike(player, attacker.damageSources().mobAttack(attacker), 10f);
                    float manaEmpty = (float) Reflection.call(magicData, "getMana");
                    scenario.check(Math.abs(partial - 7f) < 0.1f, "partial mana absorbs only available mana: " + partial);
                    scenario.check(manaEmpty <= 0.01f, "irons mana drained to 0: " + manaEmpty);
                    scenario.check(!OptionalEvents.disabled().contains(IRONS), "irons_spellbooks compat stays enabled");
                    return;
                }

                AtomicReference<Double> pool = new AtomicReference<>(100.0);
                LegendaryEffects.ManaProvider probe = new LegendaryEffects.ManaProvider() {
                    @Override
                    public double getMana(ServerPlayer target) {
                        return target == player ? pool.get() : 0.0;
                    }

                    @Override
                    public double consumeMana(ServerPlayer target, double amount) {
                        if (target != player || amount <= 0.0) {
                            return 0.0;
                        }
                        double used = Math.min(pool.get(), amount);
                        pool.set(pool.get() - used);
                        return used;
                    }
                };
                LegendaryEffects.registerManaProvider("test_probe", probe);
                try {
                    player.setHealth(player.getMaxHealth());
                    float taken = Scenario.strike(player, attacker.damageSources().mobAttack(attacker), 10f);
                    scenario.check(Math.abs(taken - 5f) < 0.1f, "mana shield halves damage taken: " + taken);
                    scenario.check(Math.abs(pool.get() - 95.0) < 0.1, "mana pool reduced by 5: " + pool.get());

                    pool.set(3.0);
                    player.setHealth(player.getMaxHealth());
                    float partial = Scenario.strike(player, attacker.damageSources().mobAttack(attacker), 10f);
                    scenario.check(Math.abs(partial - 7f) < 0.1f, "partial mana absorbs only 3: " + partial);
                    scenario.check(pool.get() <= 0.01, "mana pool drained to 0: " + pool.get());

                    pool.set(100.0);
                    float nanResult = LegendaryEffects.absorbDamageWithMana(player, Float.NaN);
                    float infResult = LegendaryEffects.absorbDamageWithMana(player, Float.POSITIVE_INFINITY);
                    scenario.check(Float.isNaN(nanResult), "NaN damage is ignored without draining mana");
                    scenario.check(Float.isInfinite(infResult), "infinite damage is ignored without draining mana");
                    scenario.check(Math.abs(pool.get() - 100.0) < 0.01, "non-finite damage drains 0 mana");

                    float hugeResult = LegendaryEffects.absorbDamageWithMana(player, Float.MAX_VALUE);
                    scenario.check(Float.isFinite(hugeResult), "huge damage stays finite");
                    scenario.check(100.0 - pool.get() <= player.getMaxHealth() + 0.01,
                            "mana drained per hit is capped by max health: " + (100.0 - pool.get()));
                } finally {
                    LegendaryEffects.unregisterManaProvider("test_probe");
                }
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY, timeoutTicks = 250)
    public static void leyline(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            scenario.afterSpawnProtection(() -> {
                equipLegendary(scenario, player, "celestialskilltree:mage/leyline");
                LegendaryEffects.tickLeyline(player);
                scenario.check(!LegendaryEffects.inLeyline(player), "leyline starts inactive");

                scenario.afterSpawnProtection(() -> {
                    LegendaryEffects.tickLeyline(player);
                    scenario.check(LegendaryEffects.inLeyline(player), "standing still 40 ticks activates leyline");
                    scenario.check(Math.abs(LegendaryEffects.leylineMagicDamageBonus(player) - 0.3) < 0.001,
                            "leyline gives +30% magic damage");

                    Cow target = toughCow(scenario);
                    float magicHit = Scenario.strike(target, player.damageSources().indirectMagic(player, player), 10f);
                    scenario.check(Math.abs(magicHit - 13f) < 0.1f, "magic hit gets +30% inside leyline: " + magicHit);

                    if (ModList.get().isLoaded(IRONS)) {
                        BuiltInRegistries.ATTRIBUTE.getOptional(new ResourceLocation("irons_spellbooks:mana_regen"))
                                .ifPresent(attribute -> {
                                    AttributeInstance instance = player.getAttribute(attribute);
                                    scenario.check(instance != null && instance.getValue() >= instance.getBaseValue() * 1.99,
                                            "irons mana_regen is doubled inside leyline");
                                });
                    }

                    if (ModList.get().isLoaded(ARS)) {
                        Event event = (Event) Reflection.construct(
                                "com.hollingsworth.arsnouveau.api.event.ManaRegenCalcEvent", player, 10.0);
                        MinecraftForge.EVENT_BUS.post(event);
                        double regen = (double) Reflection.call(event, "getRegen");
                        scenario.check(Math.abs(regen - 20.0) < 0.01, "ars mana regen doubled inside leyline: " + regen);
                    }

                    player.setPos(player.getX() + 10.0, player.getY(), player.getZ());
                    LegendaryEffects.tickLeyline(player);
                    scenario.check(!LegendaryEffects.inLeyline(player), "leaving circle deactivates leyline");
                    scenario.check(LegendaryEffects.leylineMagicDamageBonus(player) == 0.0, "magic damage bonus clears outside leyline");
                });
            });
        });
    }

    @GameTest(templateNamespace = CelestialSkillTree.MODID, template = Scenario.EMPTY)
    public static void arcaneSurgeAndSpellSiphon(GameTestHelper helper) {
        Scenario.run(helper, scenario -> {
            ServerPlayer player = scenario.blankPlayer();
            equipLegendary(scenario, player, "celestialskilltree:mage/arcane_surge");

            if (ModList.get().isLoaded(IRONS)) {
                Object magicData = Reflection.callStatic("io.redspace.ironsspellbooks.api.magic.MagicData",
                        "getPlayerMagicData", player);
                Reflection.call(magicData, "setMana", 20f);
                Reflection.call(magicData, "setMana", 0f);
            } else {
                Triggers.fire(player, Triggers.ON_MANA_EMPTY, null);
            }
            scenario.check(player.hasEffect(MobEffects.REGENERATION), "arcane surge grants Regeneration");
            scenario.check(player.hasEffect(MobEffects.MOVEMENT_SPEED), "arcane surge grants Speed");
            scenario.check(player.hasEffect(MobEffects.DAMAGE_RESISTANCE), "arcane surge grants Resistance");

            equipLegendary(scenario, player, "celestialskilltree:mage/spell_siphon");
            player.setHealth(10f);
            Cow target = toughCow(scenario);
            if (ModList.get().isLoaded(IRONS)) {
                Object spell = Reflection.callStatic("io.redspace.ironsspellbooks.api.registry.SpellRegistry",
                        "getSpell", "irons_spellbooks:magic_missile");
                Object damageSource = Reflection.callStatic("io.redspace.ironsspellbooks.damage.SpellDamageSource",
                        "source", player, spell);
                Event event = (Event) Reflection.construct(
                        "io.redspace.ironsspellbooks.api.events.SpellDamageEvent", target, 5f, damageSource);
                MinecraftForge.EVENT_BUS.post(event);
            } else {
                Triggers.fire(player, Triggers.ON_SPELL_RESOLVE, target);
            }
            scenario.check(player.getHealth() >= 13.9f, "spell siphon heals 4 HP: " + player.getHealth());
            scenario.check(player.hasEffect(MobEffects.ABSORPTION), "spell siphon grants Absorption");
        });
    }
}
