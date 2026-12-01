package dev.lesteoff.celestialskilltree.registry;

import com.mojang.serialization.Codec;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.progression.Difficulty;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class PlayerSkillData {
    private static final Codec<Set<String>> BOSS_KILLS_CODEC = Codec.STRING.listOf()
            .xmap(list -> (Set<String>) new HashSet<>(list), ArrayList::new);
    private static final Codec<Map<String, Long>> STOLEN_NODES_CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG)
            .xmap(map -> (Map<String, Long>) new HashMap<>(map), Map::copyOf);
    private static final String SKILLS_KEY = "skills";
    private static final String COOLDOWNS_KEY = "cooldowns";
    private static final String BOSS_KILLS_KEY = "boss_kills";
    private static final String STOLEN_NODES_KEY = "stolen_nodes";
    private static final String DIFFICULTY_KEY = "difficulty";

    private PlayerSkillState state = new PlayerSkillState();
    private SkillCooldowns cooldowns = new SkillCooldowns();
    private Set<String> bossKills = new HashSet<>();
    private Map<String, Long> stolenNodes = new HashMap<>();
    private Difficulty difficulty = new Difficulty();

    public PlayerSkillState state() {
        return state;
    }

    public void setState(PlayerSkillState state) {
        this.state = state;
    }

    public SkillCooldowns cooldowns() {
        return cooldowns;
    }

    public Set<String> bossKills() {
        return bossKills;
    }

    public Map<String, Long> stolenNodes() {
        return stolenNodes;
    }

    public Difficulty difficulty() {
        return difficulty;
    }

    public void copyFrom(PlayerSkillData other, boolean includeState) {
        CompoundTag tag = other.save();
        if (!includeState) {
            tag.remove(SKILLS_KEY);
        }
        load(tag);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        put(tag, SKILLS_KEY, StateCodecs.STATE, state);
        put(tag, COOLDOWNS_KEY, SkillCooldowns.CODEC, cooldowns);
        put(tag, BOSS_KILLS_KEY, BOSS_KILLS_CODEC, bossKills);
        put(tag, STOLEN_NODES_KEY, STOLEN_NODES_CODEC, stolenNodes);
        put(tag, DIFFICULTY_KEY, StateCodecs.DIFFICULTY, difficulty);
        return tag;
    }

    public void load(CompoundTag tag) {
        read(tag, SKILLS_KEY, StateCodecs.STATE, value -> state = value);
        read(tag, COOLDOWNS_KEY, SkillCooldowns.CODEC, value -> cooldowns = value);
        read(tag, BOSS_KILLS_KEY, BOSS_KILLS_CODEC, value -> bossKills = value);
        read(tag, STOLEN_NODES_KEY, STOLEN_NODES_CODEC, value -> stolenNodes = value);
        read(tag, DIFFICULTY_KEY, StateCodecs.DIFFICULTY, value -> difficulty = value);
    }

    private static <T> void put(CompoundTag tag, String key, Codec<T> codec, T value) {
        codec.encodeStart(NbtOps.INSTANCE, value).resultOrPartial(CelestialSkillTree.LOGGER::error)
                .ifPresent(encoded -> tag.put(key, encoded));
    }

    private static <T> void read(CompoundTag tag, String key, Codec<T> codec, Consumer<T> target) {
        Tag value = tag.get(key);
        if (value != null) {
            codec.parse(NbtOps.INSTANCE, value).resultOrPartial(CelestialSkillTree.LOGGER::error).ifPresent(target);
        }
    }
}
