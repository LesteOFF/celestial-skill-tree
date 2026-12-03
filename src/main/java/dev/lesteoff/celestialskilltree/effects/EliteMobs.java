package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.Holdings;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class EliteMobs {
    private static final String ROLLED_KEY = "celestialskilltree_elite_rolled";
    private static final String ELITE_KEY = "celestialskilltree_elite";
    private static final String ORIGINAL_KEY = "celestialskilltree_elite_original";
    private static final String RADAR_TEAM = "celestialskilltree_constellated";
    private static final String MODIFIER_KIND = "elite";
    private static final CompiledBuild.AttributeKey BASE_HEALTH = CompiledBuild.sumKey("minecraft:generic.max_health", "add_multiplied_base");
    private static final CompiledBuild.AttributeKey BASE_DAMAGE = CompiledBuild.sumKey("minecraft:generic.attack_damage", "add_multiplied_base");
    private static final int CONSTELLATION_BUDGET = 1_000;
    private static final Set<MobSpawnType> WILD_SPAWNS = EnumSet.of(MobSpawnType.NATURAL, MobSpawnType.CHUNK_GENERATION,
            MobSpawnType.STRUCTURE, MobSpawnType.PATROL, MobSpawnType.EVENT, MobSpawnType.REINFORCEMENT,
            MobSpawnType.JOCKEY);
    private static final Set<MobSpawnType> SPAWNER_SPAWNS = EnumSet.of(MobSpawnType.SPAWNER, MobSpawnType.TRIAL_SPAWNER);

    private static final List<Predicate<Monster>> RIVAL_CLAIMS = new CopyOnWriteArrayList<>();
    private static final List<ToIntFunction<Monster>> NODE_BONUSES = new CopyOnWriteArrayList<>();

    public enum Stacking {
        EXCLUSIVE, STACK
    }

    private EliteMobs() {
    }

    public static void registerRival(Predicate<Monster> hasClaimed) {
        RIVAL_CLAIMS.add(hasClaimed);
    }

    public static void registerNodeBonus(ToIntFunction<Monster> extraNodes) {
        NODE_BONUSES.add(extraNodes);
    }

    private static int nodeCount(Monster monster) {
        return ServerConfig.ELITE_MOB_NODES.get() + NODE_BONUSES.stream().mapToInt(bonus -> bonus.applyAsInt(monster)).sum();
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        boolean freshMonster = !event.getLevel().isClientSide() && !event.loadedFromDisk() && event.getEntity() instanceof Monster;
        if (!freshMonster || event.getEntity().getPersistentData().contains(ROLLED_KEY)) {
            return;
        }
        Monster monster = (Monster) event.getEntity();
        if (!mayBeConstellated(monster) || monster.getType().is(ModTags.NEVER_CONSTELLATED)) {
            return;
        }
        monster.getPersistentData().putBoolean(ROLLED_KEY, true);
        if (monster.getRandom().nextDouble() >= ServerConfig.ELITE_MOB_CHANCE.get()) {
            return;
        }
        MinecraftServer server = monster.getServer();
        if (server != null) {
            server.tell(new TickTask(server.getTickCount(), () -> empowerUnlessClaimed(monster)));
        }
    }

    private static void empowerUnlessClaimed(Monster monster) {
        boolean claimed = ServerConfig.ELITE_STACKING.get() == Stacking.EXCLUSIVE
                && RIVAL_CLAIMS.stream().anyMatch(hasClaimed -> hasClaimed.test(monster));
        if (monster.isAlive() && !claimed) {
            empower(monster, monster.getRandom(), nodeCount(monster));
        }
    }

    private static boolean mayBeConstellated(Monster monster) {
        return fromSpawner(monster) ? ServerConfig.ELITE_SPAWNER_MOBS.get() : WILD_SPAWNS.contains(monster.getSpawnType());
    }

    private static boolean fromSpawner(Mob mob) {
        return SPAWNER_SPAWNS.contains(mob.getSpawnType()) || standsOnSpawnerBlock(mob);
    }

    private static boolean standsOnSpawnerBlock(Mob mob) {
        BlockPos below = mob.blockPosition().below();
        LevelChunk chunk = mob.level().getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(below.getX()),
                SectionPos.blockToSectionCoord(below.getZ()));
        return chunk != null && chunk.getBlockState(below).is(ModTags.COUNTS_AS_SPAWNER);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        boolean killedByPlayer = BossRewards.isRealPlayer(event.getSource().getEntity()) && !event.getSource().is(ModTags.MACHINE_DAMAGE);
        boolean farmed = entity instanceof Mob mob && fromSpawner(mob) && !ServerConfig.ELITE_SPAWNER_MOBS.get();
        boolean taggedKill = entity.getType().is(ModTags.ALWAYS_DROPS_FRAGMENT) && !farmed;
        if (killedByPlayer && (isElite(entity) || taggedKill)) {
            event.getDrops().add(new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(),
                    new ItemStack(ModItems.STAR_FRAGMENT.get())));
        }
    }

    @SubscribeEvent
    public static void onCopiedElite(EntityJoinLevelEvent event) {
        boolean elite = !event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity living && isElite(living);
        if (!elite) {
            return;
        }
        LivingEntity living = (LivingEntity) event.getEntity();
        if (!living.getPersistentData().hasUUID(ORIGINAL_KEY)) {
            living.getPersistentData().putUUID(ORIGINAL_KEY, living.getUUID());
        } else if (!living.getPersistentData().getUUID(ORIGINAL_KEY).equals(living.getUUID())) {
            demote(living);
        }
    }

    private record EliteModifier(Holder.Reference<Attribute> attribute, AttributeInstance instance, AttributeModifier modifier) {
    }

    private static List<EliteModifier> eliteModifiers(LivingEntity monster) {
        List<EliteModifier> found = new ArrayList<>();
        for (Holder.Reference<Attribute> attribute : BuiltInRegistries.ATTRIBUTE.holders().toList()) {
            AttributeInstance instance = monster.getAttribute(attribute);
            if (instance != null) {
                instance.getModifiers().stream().filter(modifier -> EffectEngine.isOwnModifier(modifier.id(), MODIFIER_KIND))
                        .forEach(modifier -> found.add(new EliteModifier(attribute, instance, modifier)));
            }
        }
        return found;
    }

    private static void demote(LivingEntity copy) {
        eliteModifiers(copy).forEach(owned -> owned.instance().removeModifier(owned.modifier().id()));
        copy.getPersistentData().remove(ELITE_KEY);
        copy.getPersistentData().remove(ORIGINAL_KEY);
        copy.setCustomName(null);
        copy.setHealth(Math.min(copy.getHealth(), copy.getMaxHealth()));
    }

    @SubscribeEvent
    public static void onReloadedElite(EntityJoinLevelEvent event) {
        boolean reloadedElite = !event.getLevel().isClientSide() && event.loadedFromDisk()
                && event.getEntity() instanceof LivingEntity living && isElite(living);
        if (reloadedElite) {
            joinRadarTeam((LivingEntity) event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        boolean tracked = !event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity living && isElite(living);
        if (tracked) {
            Scoreboard scoreboard = event.getLevel().getScoreboard();
            String member = event.getEntity().getScoreboardName();
            PlayerTeam team = scoreboard.getPlayersTeam(member);
            if (team != null && team.getName().equals(RADAR_TEAM)) {
                scoreboard.removePlayerFromTeam(member, team);
            }
        }
    }

    private static void joinRadarTeam(LivingEntity monster) {
        if (!ServerConfig.ELITE_RADAR_TEAM.get() || monster.getTeam() != null) {
            return;
        }
        Scoreboard scoreboard = monster.level().getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(RADAR_TEAM);
        if (team == null) {
            team = scoreboard.addPlayerTeam(RADAR_TEAM);
            team.setColor(ChatFormatting.LIGHT_PURPLE);
        }
        scoreboard.addPlayerToTeam(monster.getScoreboardName(), team);
    }

    public record Bonus(String attribute, AttributeModifier.Operation operation, double amount) {
    }

    public static List<Bonus> bonuses(LivingEntity monster) {
        return eliteModifiers(monster).stream().map(owned -> new Bonus(owned.attribute().key().location().toString(),
                owned.modifier().operation(), owned.modifier().amount())).toList();
    }

    public static boolean isElite(LivingEntity entity) {
        return entity != null && entity.getPersistentData().getBoolean(ELITE_KEY);
    }

    public static boolean constellate(Monster monster) {
        monster.getPersistentData().putBoolean(ROLLED_KEY, true);
        return empower(monster, monster.getRandom(), nodeCount(monster));
    }

    public static boolean empower(Monster monster, RandomSource random, int nodeCount) {
        Optional<SkillGraphSnapshot> graph = SkillTreeManager.graph();
        SkillEvents.EliteSpawning spawning = new SkillEvents.EliteSpawning(monster, nodeCount);
        if (graph.isEmpty() || !SkillEvents.allows(spawning)) {
            return false;
        }
        applyModifier(monster, MODIFIER_KIND, BASE_HEALTH, ServerConfig.ELITE_HEALTH_BONUS.get());
        applyModifier(monster, MODIFIER_KIND, BASE_DAMAGE, ServerConfig.ELITE_DAMAGE_BONUS.get());
        PlayerSkillState constellation = randomConstellation(graph.get(), random, spawning.getNodeCount());
        applyAttributeSums(monster, MODIFIER_KIND, CompiledBuild.compile(graph.get(), constellation).attributeSums());
        monster.setHealth(monster.getMaxHealth());
        monster.setCustomName(Component.translatable("entity.celestialskilltree.elite", monster.getType().getDescription())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        monster.getPersistentData().putBoolean(ELITE_KEY, true);
        monster.getPersistentData().putUUID(ORIGINAL_KEY, monster.getUUID());
        joinRadarTeam(monster);
        SkillEvents.post(new SkillEvents.EliteSpawned(monster));
        return true;
    }

    public static void applyAttributeSums(LivingEntity target, String kind, Map<CompiledBuild.AttributeKey, Double> sums) {
        sums.forEach((sumKey, sum) -> applyModifier(target, kind, sumKey, sum));
    }

    private static void applyModifier(LivingEntity target, String kind, CompiledBuild.AttributeKey key, double amount) {
        ResourceLocation id = EffectEngine.modifierId(kind, key.id());
        BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse(key.attribute())).map(target::getAttribute)
                .ifPresent(instance -> addOrIncrease(instance, id, amount, EffectEngine.op(key.operation())));
    }

    private static void addOrIncrease(AttributeInstance instance, ResourceLocation id, double amount,
                                      AttributeModifier.Operation operation) {
        double existing = Optional.ofNullable(instance.getModifier(id)).map(AttributeModifier::amount).orElse(0.0);
        instance.removeModifier(id);
        instance.addPermanentModifier(new AttributeModifier(id, existing + amount, operation));
    }

    private static PlayerSkillState randomConstellation(SkillGraphSnapshot graph, RandomSource random, int nodeCount) {
        PlayerSkillState constellation = new PlayerSkillState();
        LedgerService.grant(constellation, CONSTELLATION_BUDGET, CONSTELLATION_BUDGET, true);
        List<String> roots = graph.roots();
        AllocationService.confirm(graph, constellation, List.of(roots.get(random.nextInt(roots.size()))));
        for (int i = 0; i < nodeCount; i++) {
            List<String> reachable = reachableNodes(graph, constellation);
            if (reachable.isEmpty()) {
                break;
            }
            AllocationService.confirm(graph, constellation, List.of(reachable.get(random.nextInt(reachable.size()))));
        }
        return constellation;
    }

    private static List<String> reachableNodes(SkillGraphSnapshot graph, PlayerSkillState constellation) {
        Holdings holdings = Holdings.of(graph, constellation);
        Set<String> nextToHeld = new LinkedHashSet<>();
        holdings.nodeIds().forEach(held -> nextToHeld.addAll(graph.neighbours(held)));
        return nextToHeld.stream().filter(id -> !holdings.contains(id)).flatMap(id -> graph.node(id).stream())
                .filter(node -> AllocationService.rejectionOf(graph, node, holdings).isEmpty())
                .map(SkillNodeDefinition::id).toList();
    }
}
