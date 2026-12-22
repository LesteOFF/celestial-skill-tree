package dev.lesteoff.celestialskilltree.client;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.effects.CompiledBuild;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.effects.LegendaryEffects;
import dev.lesteoff.celestialskilltree.generation.TreeAssembler;
import dev.lesteoff.celestialskilltree.graph.SkillEffect;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntSupplier;

final class ClipStage {
    static final int DRAW_TICKS = 22;
    private static final String MOD = "celestialskilltree:";
    private static final String MAGIC = "io.redspace.ironsspellbooks.api.";
    private static final int FOREVER = 99_999;
    private static final int POPUP_TICKS = 20;
    private static final double POPUP_RISE = 0.035;
    private static final double POPUP_SIZE = 2.2;
    private static final double POPUP_SIZE_PER_BLOCK = 0.4;
    private static final double POPUP_ROW = 0.27;
    private static final int CRACK_ID = -78;
    private static final double INSTANT_RECHARGE = 40;
    private static final double ARROW_SPEED = 3;

    record View(double from, double angle, double distance, double height, double side, double ahead) {
    }

    private record Popup(Entity above, Entity label, int bornAt) {
    }

    final ServerPlayer player;
    final ServerLevel level;
    final Vec3 center;
    private final String id;
    private final Map<Integer, List<Runnable>> beats = new HashMap<>();
    private final List<Runnable> everyTick = new ArrayList<>();
    private final List<Entity> actors = new ArrayList<>();
    private final List<Popup> popups = new ArrayList<>();
    private final List<View> views = new ArrayList<>();
    private int length = 100;
    private int clock;
    private boolean followsPlayer;
    private boolean firstPerson;

    ClipStage(ServerPlayer player, Vec3 center, String path) {
        this.player = player;
        this.center = center;
        this.level = player.serverLevel();
        this.id = MOD + path;
        view(0, 72, 4.6, 1.1, 0, 1.2);
        resetPlayer();
        equipLegendary();
    }

    private void resetPlayer() {
        player.removeAllEffects();
        player.getInventory().clearContent();
        player.setAbsorptionAmount(0);
        base(ModAttributes.DODGE_CHANCE, 0);
        base(ModAttributes.CRIT_CHANCE, 0);
        base(Attributes.ATTACK_SPEED, INSTANT_RECHARGE);
        base(Attributes.KNOCKBACK_RESISTANCE, 1);
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);
        player.getFoodData().setFoodLevel(20);
        ModAttachments.cooldowns(player).clear();
        LegendaryEffects.forget(player.getUUID());
        player.connection.teleport(center.x, center.y, center.z, 0, 0);
        player.setHealth(player.getMaxHealth());
    }

    boolean hidesLayer(String mod) {
        return mod.equals("ars_nouveau") || mod.equals("irons_spellbooks") && !id.startsWith(MOD + "mage/");
    }

    int length() {
        return length;
    }

    void lasts(int ticks) {
        length = ticks;
    }

    void view(double fromSecond, double angle, double distance, double height, double side, double ahead) {
        views.removeIf(view -> view.from() >= fromSecond);
        views.add(new View(fromSecond, angle, distance, height, side, ahead));
    }

    void followPlayer() {
        followsPlayer = true;
    }

    boolean followsPlayer() {
        return followsPlayer;
    }

    void firstPerson() {
        firstPerson = true;
    }

    boolean isFirstPerson() {
        return firstPerson;
    }

    View viewAt(double second) {
        return views.stream().filter(view -> view.from() <= second).reduce((earlier, later) -> later).orElseThrow();
    }

    void at(int tick, Runnable action) {
        beats.computeIfAbsent(tick, unused -> new ArrayList<>()).add(action);
    }

    void eachTick(Runnable action) {
        everyTick.add(action);
    }

    void tick() {
        clock++;
        beats.getOrDefault(clock, List.of()).forEach(Runnable::run);
        everyTick.forEach(Runnable::run);
        for (Iterator<Popup> all = popups.iterator(); all.hasNext(); ) {
            Popup popup = all.next();
            popup.label().setPos(popup.label().position().add(0, POPUP_RISE, 0));
            if (clock - popup.bornAt() > POPUP_TICKS) {
                popup.label().discard();
                all.remove();
            }
        }
    }

    void close() {
        actors.forEach(Entity::discard);
        popups.forEach(popup -> popup.label().discard());
        level.destroyBlockProgress(CRACK_ID, BlockPos.ZERO, -1);
        player.closeContainer();
        player.stopUsingItem();
        player.setHealth(player.getMaxHealth());
    }

    Vec3 spot(double side, double ahead) {
        return center.add(-side, 0, ahead);
    }

    BlockPos block(int side, int up, int ahead) {
        return BlockPos.containing(center).offset(-side, up, ahead);
    }

    void base(Holder<Attribute> attribute, double value) {
        player.getAttribute(attribute).setBaseValue(value);
    }

    void equipLegendary(SkillEffect... extra) {
        apply(Map.of(TreeAssembler.legendaryNodeId(id), legendaryEffects(), "test:extra", List.of(extra)));
    }

    void equipOnly(SkillEffect... effects) {
        apply(Map.of("test:only", List.of(effects)));
    }

    private void apply(Map<String, List<SkillEffect>> effects) {
        EffectEngine.apply(player, CompiledBuild.compile(SkillTreeManager.graph().orElseThrow(), new PlayerSkillState(), effects));
    }

    private List<SkillEffect> legendaryEffects() {
        return SeedTrees.catalog(player.server, mod -> true).legendaries().get(id).skill().effects();
    }

    ItemStack hold(Item item) {
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    void shield() {
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
    }

    <M extends Mob> M mob(EntityType<M> type, double side, double ahead, double health) {
        M mob = type.create(level);
        Vec3 at = spot(side, ahead);
        float yaw = (float) Math.toDegrees(Math.atan2(at.x - center.x, center.z - at.z));
        mob.moveTo(at.x, at.y, at.z, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setHealth((float) health);
        level.addFreshEntity(mob);
        actors.add(mob);
        return mob;
    }

    Husk husk(double side, double ahead, double health) {
        return mob(EntityType.HUSK, side, ahead, health);
    }

    void showHealth(LivingEntity mob) {
        mob.setCustomNameVisible(true);
        eachTick(() -> {
            mob.setCustomName(Component.literal("❤ " + Math.round(mob.getHealth()) + " / " + Math.round(mob.getMaxHealth())));
            mob.setCustomNameVisible(mob.isAlive());
        });
    }

    void strike(int tick, LivingEntity attacker, float amount) {
        at(tick, () -> {
            attacker.swing(InteractionHand.MAIN_HAND, true);
            player.invulnerableTime = 0;
            player.hurt(attacker.damageSources().mobAttack(attacker), amount);
        });
    }

    void attack(int tick, LivingEntity victim) {
        at(tick, () -> attackNow(victim));
    }

    void attackNow(LivingEntity victim) {
        lookAt(victim.getEyePosition());
        victim.invulnerableTime = 0;
        player.attack(victim);
        player.swing(InteractionHand.MAIN_HAND, true);
    }

    void lookAt(Vec3 point) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, point);
    }

    void press(int from, int to, Function<Minecraft, KeyMapping> key) {
        at(from, () -> setKey(key, true));
        at(to, () -> setKey(key, false));
    }

    private static void setKey(Function<Minecraft, KeyMapping> key, boolean down) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> key.apply(minecraft).setDown(down));
    }

    void use(int from, int to) {
        press(from, to, minecraft -> minecraft.options.keyUse);
    }

    void drink(int from) {
        use(from, from + 34);
    }

    void onClient(int tick, Runnable action) {
        at(tick, () -> Minecraft.getInstance().execute(action));
    }

    void shoot(int tick, LivingEntity victim, double aimUp, boolean fullCharge) {
        int drawn = tick - DRAW_TICKS;
        at(drawn, () -> lookAt(victim.position().add(0, aimUp, 0)));
        use(drawn + 1, tick + 1);
        at(tick, () -> {
            player.stopUsingItem();
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), player.getMainHandItem());
            Vec3 target = victim.position().add(0, aimUp, 0);
            Vec3 path = target.subtract(arrow.position());
            double flight = path.length() / ARROW_SPEED;
            Vec3 lifted = path.add(0, 0.025 * flight * flight, 0);
            arrow.shoot(lifted.x, lifted.y, lifted.z, (float) ARROW_SPEED, 0);
            arrow.setCritArrow(fullCharge);
            level.addFreshEntity(arrow);
            actors.add(arrow);
        });
    }

    void dig(int from, List<BlockPos> blocks) {
        Iterator<BlockPos> queue = blocks.iterator();
        BlockPos[] current = new BlockPos[1];
        float[] progress = new float[1];
        eachTick(() -> {
            if (clock < from || current[0] == null && !queue.hasNext()) {
                return;
            }
            if (current[0] == null) {
                current[0] = queue.next();
                progress[0] = 0;
                lookAt(current[0].getCenter());
            }
            BlockState state = level.getBlockState(current[0]);
            if (clock % 5 == 0) {
                player.swing(InteractionHand.MAIN_HAND, true);
            }
            progress[0] += state.getDestroyProgress(player, level, current[0]);
            level.destroyBlockProgress(CRACK_ID, current[0], (int) (progress[0] * 10) - 1);
            if (progress[0] >= 1) {
                breakNow(current[0], state);
                current[0] = null;
            }
        });
    }

    void breakNow(BlockPos pos, BlockState state) {
        level.levelEvent(2001, pos, Block.getId(state));
        player.gameMode.destroyBlock(pos);
        level.destroyBlockProgress(CRACK_ID, pos, -1);
    }

    void give(Holder<MobEffect> effect, int amplifier) {
        player.addEffect(new MobEffectInstance(effect, FOREVER, amplifier));
    }

    void watchGain(String color, String unit, IntSupplier value) {
        watch(value, change -> change > 0 ? Optional.of(popupText("+" + change + unit, color)) : Optional.empty());
    }

    void watchLoss(String color, String unit, IntSupplier value) {
        watch(value, change -> change < 0 ? Optional.of(popupText(change + unit, color)) : Optional.empty());
    }

    private void watch(IntSupplier value, Function<Integer, Optional<String>> text) {
        int[] previous = {value.getAsInt()};
        eachTick(() -> {
            int now = value.getAsInt();
            text.apply(now - previous[0]).ifPresent(label -> popup(player, label));
            previous[0] = now;
        });
    }

    static String popupText(String text, String color) {
        return "{\"text\":\"" + text + "\",\"color\":\"" + color + "\",\"bold\":true}";
    }

    void popup(Entity above, String text) {
        double lift = above.hasCustomName() ? 0.75 : 0.35;
        Vec3 at = above.position().add(0, above.getBbHeight() + lift, 0);
        double cameraDistance = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        double size = Math.max(POPUP_SIZE, cameraDistance * POPUP_SIZE_PER_BLOCK);
        stackOlderPopups(above, at.y, size * POPUP_ROW);
        String nbt = "{id:\"minecraft:text_display\",billboard:\"center\",shadow:1b,see_through:1b,background:0,teleport_duration:2,"
                + "brightness:{sky:15,block:15},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
                + "translation:[0f,0f,0f],scale:[" + size + "f," + size + "f," + size + "f]},text:'" + text + "'}";
        try {
            Entity label = EntityType.create(TagParser.parseTag(nbt), level).orElseThrow();
            label.setPos(at);
            level.addFreshEntity(label);
            popups.add(new Popup(above, label, clock));
        } catch (CommandSyntaxException malformed) {
            throw new IllegalStateException(malformed);
        }
    }

    private void stackOlderPopups(Entity above, double lowest, double row) {
        double free = lowest;
        for (Popup popup : popups.reversed()) {
            if (popup.above() == above) {
                Vec3 at = popup.label().position();
                free = Math.max(at.y, free + row);
                popup.label().setPos(at.x, free, at.z);
            }
        }
    }

    boolean owns(LivingEntity entity) {
        return entity == player || actors.contains(entity);
    }

    Object mana() {
        return Reflection.callStatic(MAGIC + "magic.MagicData", "getPlayerMagicData", player);
    }

    void setMana(float amount) {
        Reflection.call(mana(), "setMana", amount);
        Minecraft.getInstance().execute(() ->
                Reflection.callStatic("io.redspace.ironsspellbooks.player.ClientMagicData", "setMana", (int) amount));
    }

    void stopManaRegeneration() {
        ResourceLocation regeneration = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "mana_regen");
        base(BuiltInRegistries.ATTRIBUTE.getHolder(regeneration).orElseThrow(), 0);
    }

    int manaLeft() {
        return Math.round((Float) Reflection.call(mana(), "getMana"));
    }

    void cast(int tick, String spell, LivingEntity victim) {
        at(tick, () -> {
            lookAt(victim.position().add(0, 1.2, 0));
            Object found = Reflection.callStatic(MAGIC + "registry.SpellRegistry", "getSpell", "irons_spellbooks:" + spell);
            Reflection.call(Reflection.call(mana(), "getPlayerCooldowns"), "clearCooldowns");
            Object source = Reflection.staticField(MAGIC + "spells.CastSource", "SPELLBOOK");
            Reflection.call(found, "attemptInitiateCast", ItemStack.EMPTY, 1, level, player, source, false, "mainhand");
        });
    }
}
