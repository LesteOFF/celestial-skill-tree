package dev.lesteoff.celestialskilltree.data;

import dev.lesteoff.celestialskilltree.generation.DrawJson;
import dev.lesteoff.celestialskilltree.generation.TreeDraw;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.progression.SkyEventSchedule;
import dev.lesteoff.celestialskilltree.progression.WorldClock;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WorldSkillData extends SavedData {
    private static final String FILE_NAME = "celestialskilltree_world";
    private static final String ECLIPSE_DAY = "eclipse_day";
    private static final String SHOWER_DAY = "shower_day";
    private static final String FORCED_EVENT = "forced_event";
    private static final String FORCED_UNTIL = "forced_until";
    private static final String LEGACY_ECLIPSE_FORCED= "eclipse_forced";
    private static final String LEGACY_COMMUNITY_XP = "community_xp";
    private static final String COMMUNITY_STARS = "community_stars";
    private static final String COMMUNITY_PATRONS = "community_patrons";
    private static final String PATRON_ID = "id";
    private static final String PATRON_NAME = "name";
    private static final String PATRON_STARS = "stars";
    private static final String TREE_DRAW = "tree_draw";
    private static final String TREE_LAYOUT = "tree_layout";
    private static final String TREE_EXTRAS = "tree_extras";
    private static final String TREE_SPECIALIZATIONS = "tree_specializations";
    private static final String TREE_BRIDGE_VERSION = "tree_bridge_version";
    private static final String TREE_ORIGIN = "tree_origin";
    private static final String TREE_SIZE = "tree_size";
    private static final String TREE_RINGS = "tree_rings";
    public static final int NO_LIMIT = 0;
    public static final int LEGACY_LAYOUT = 1;
    public static final int SEEDED_LAYOUT = 2;
    public static final int BRIDGES_PENDING = -1;
    public static final int FULL_BRIDGES = 0;
    public static final int PAIRED_BRIDGES = 1;
    public static final int OPEN_INNER_BRIDGES = 2;
    private static final String SKY_DAY = "sky_day";
    private static final String SKY_TIME_OF_DAY = "sky_time_of_day";

    private long eclipseDay = SkyEventSchedule.UNSCHEDULED;
    private long showerDay = SkyEventSchedule.UNSCHEDULED;
    private SkyEvent forcedEvent = SkyEvent.NONE;
    private long forcedUntil;
    private long legacyCommunityXp;
    private Map<String, Long> communityStars = Map.of();
    private final Map<UUID, CommunityProgress.Patron> patrons = new HashMap<>();
    private List<UUID> ranking;
    private String treeDraw = "";
    private DrawJson.Read parsedTreeDraw;
    private int treeLayout = SEEDED_LAYOUT;
    private boolean treeExtras = true;
    private boolean treeSpecializations = true;
    private int treeBridgeVersion = BRIDGES_PENDING;
    private TreeOrigin treeOrigin = TreeOrigin.UNDECIDED;
    private int treeSize = NO_LIMIT;
    private int treeRings = NO_LIMIT;
    private long skyDay = SkyEventSchedule.UNSCHEDULED;
    private long skyTimeOfDay;

    public static WorldSkillData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(WorldSkillData::new, WorldSkillData::load), FILE_NAME);
    }

    public static WorldSkillData loadFromTag(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag, registries);
    }

    private static WorldSkillData load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldSkillData data = new WorldSkillData();
        data.eclipseDay = scheduledDay(tag, ECLIPSE_DAY);
        data.showerDay = scheduledDay(tag, SHOWER_DAY);
        data.forcedEvent = tag.getBoolean(LEGACY_ECLIPSE_FORCED) ? SkyEvent.ECLIPSE : SkyEvent.byName(tag.getString(FORCED_EVENT));
        data.forcedUntil = tag.getLong(FORCED_UNTIL);
        data.legacyCommunityXp = Math.max(0, tag.getLong(LEGACY_COMMUNITY_XP));
        data.communityStars = amounts(tag.getCompound(COMMUNITY_STARS));
        for (Tag entry : tag.getList(COMMUNITY_PATRONS, Tag.TAG_COMPOUND)) {
            CompoundTag patron = (CompoundTag) entry;
            data.patrons.put(patron.getUUID(PATRON_ID),
                    new CommunityProgress.Patron(patron.getString(PATRON_NAME), amounts(patron.getCompound(PATRON_STARS))));
        }
        data.treeDraw = tag.getString(TREE_DRAW);
        data.treeLayout = tag.contains(TREE_LAYOUT)
                ? tag.getInt(TREE_LAYOUT)
                : (data.treeDraw.isEmpty() ? SEEDED_LAYOUT : LEGACY_LAYOUT);
        data.treeExtras = tag.contains(TREE_EXTRAS) && tag.getBoolean(TREE_EXTRAS);
        data.treeOrigin = tag.contains(TREE_ORIGIN)
                ? TreeOrigin.byName(tag.getString(TREE_ORIGIN)).orElseGet(() -> legacyOrigin(data.treeDraw))
                : legacyOrigin(data.treeDraw);
        data.treeSpecializations = tag.contains(TREE_SPECIALIZATIONS) ? tag.getBoolean(TREE_SPECIALIZATIONS)
                : data.treeLayout == SEEDED_LAYOUT && data.treeDraw.isEmpty() && data.treeOrigin == TreeOrigin.UNDECIDED;
        data.treeBridgeVersion = tag.contains(TREE_BRIDGE_VERSION)
                ? tag.getInt(TREE_BRIDGE_VERSION)
                : (data.treeOrigin == TreeOrigin.UNDECIDED && data.treeLayout == SEEDED_LAYOUT && data.treeDraw.isEmpty()
                        ? BRIDGES_PENDING : FULL_BRIDGES);
        data.treeSize = tag.getInt(TREE_SIZE);
        data.treeRings = tag.getInt(TREE_RINGS);
        data.skyDay = scheduledDay(tag, SKY_DAY);
        data.skyTimeOfDay = tag.getLong(SKY_TIME_OF_DAY);
        return data;
    }

    private static Map<String, Long> amounts(CompoundTag tag) {
        Map<String, Long> amounts = new HashMap<>();
        tag.getAllKeys().forEach(key -> amounts.put(key, Math.max(0, tag.getLong(key))));
        return Map.copyOf(amounts);
    }

    private static CompoundTag amountsTag(Map<String, Long> amounts) {
        CompoundTag tag = new CompoundTag();
        amounts.forEach(tag::putLong);
        return tag;
    }

    private static TreeOrigin legacyOrigin(String treeDraw) {
        return treeDraw.isEmpty() ? TreeOrigin.UNDECIDED : TreeOrigin.DRAWN;
    }

    private static long scheduledDay(CompoundTag tag, String key) {
        return tag.contains(key) ? tag.getLong(key) : SkyEventSchedule.UNSCHEDULED;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong(ECLIPSE_DAY, eclipseDay);
        tag.putLong(SHOWER_DAY, showerDay);
        tag.putString(FORCED_EVENT, forcedEvent.id());
        tag.putLong(FORCED_UNTIL, forcedUntil);
        if (legacyCommunityXp > 0) {
            tag.putLong(LEGACY_COMMUNITY_XP, legacyCommunityXp);
        }
        tag.put(COMMUNITY_STARS, amountsTag(communityStars));
        ListTag patronList = new ListTag();
        patrons.forEach((id, patron) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID(PATRON_ID, id);
            entry.putString(PATRON_NAME, patron.name());
            entry.put(PATRON_STARS, amountsTag(patron.stars()));
            patronList.add(entry);
        });
        tag.put(COMMUNITY_PATRONS, patronList);
        tag.putString(TREE_DRAW, treeDraw);
        tag.putInt(TREE_LAYOUT, treeLayout);
        tag.putBoolean(TREE_EXTRAS, treeExtras);
        tag.putBoolean(TREE_SPECIALIZATIONS, treeSpecializations);
        tag.putInt(TREE_BRIDGE_VERSION, treeBridgeVersion);
        tag.putString(TREE_ORIGIN, treeOrigin.serializedName());
        tag.putInt(TREE_SIZE, treeSize);
        tag.putInt(TREE_RINGS, treeRings);
        tag.putLong(SKY_DAY, skyDay);
        tag.putLong(SKY_TIME_OF_DAY, skyTimeOfDay);
        return tag;
    }

    public long eclipseDay() {
        return eclipseDay;
    }

    public void setEclipseDay(long day) {
        eclipseDay = day;
        setDirty();
    }

    public long showerDay() {
        return showerDay;
    }

    public void setShowerDay(long day) {
        showerDay = day;
        setDirty();
    }

    public SkyEvent forcedEvent() {
        return forcedEvent;
    }

    public void forceEvent(SkyEvent event, long until) {
        forcedEvent = event;
        forcedUntil = until;
        setDirty();
    }

    public void endForcedEventAt(long moment) {
        if (forcedEvent != SkyEvent.NONE && moment >= forcedUntil) {
            forceEvent(SkyEvent.NONE, 0);
        }
    }

    public long skyDay(long dayTime) {
        long timeOfDay = WorldClock.timeOfDay(dayTime);
        long today = skyDay == SkyEventSchedule.UNSCHEDULED ? WorldClock.day(dayTime)
                : SkyEventSchedule.dayAfter(skyDay, skyTimeOfDay, timeOfDay);
        if (today != skyDay) {
            setDirty();
        }
        skyDay = today;
        skyTimeOfDay = timeOfDay;
        return today;
    }

    public int treeSize() {
        return treeSize;
    }

    public void setTreeSize(int size) {
        treeSize = size;
        setDirty();
    }

    public int treeRings() {
        return treeRings;
    }

    public void setTreeRings(int rings) {
        treeRings = rings;
        setDirty();
    }

    public TreeOrigin treeOrigin() {
        return treeOrigin;
    }

    public void setTreeOrigin(TreeOrigin origin) {
        treeOrigin = origin;
        setDirty();
    }

    public int treeLayout() {
        return treeLayout;
    }

    public void setTreeLayout(int layout) {
        treeLayout = layout;
        setDirty();
    }

    public boolean treeSpecializations() {
        return treeSpecializations;
    }

    public void setTreeSpecializations(boolean enabled) {
        treeSpecializations = enabled;
        setDirty();
    }

    public boolean treeExtras() {
        return treeExtras;
    }

    public void setTreeExtras(boolean enabled) {
        treeExtras = enabled;
        setDirty();
    }

    public int bridgeVersion() {
        return treeBridgeVersion;
    }

    public void setBridgeVersion(int version) {
        treeBridgeVersion = version;
        setDirty();
    }

    public DrawJson.Read treeDraw() {
        if (parsedTreeDraw == null) {
            parsedTreeDraw = DrawJson.read(treeDraw);
        }
        return parsedTreeDraw;
    }

    public void setSavedTreeDraw(String text) {
        treeDraw = text;
        parsedTreeDraw = null;
        setDirty();
    }

    public void setTreeDraw(TreeDraw draw) {
        String written = DrawJson.write(draw);
        if (!written.equals(treeDraw)) {
            treeDraw = written;
            parsedTreeDraw = null;
            setDirty();
        }
    }

    public long takeLegacyCommunityXp() {
        long legacy = legacyCommunityXp;
        if (legacy > 0) {
            legacyCommunityXp = 0;
            setDirty();
        }
        return legacy;
    }

    public Map<String, Long> communityStars() {
        return communityStars;
    }

    public void setCommunityStars(Map<String, Long> stars) {
        communityStars = Map.copyOf(stars);
        setDirty();
    }

    public Map<UUID, CommunityProgress.Patron> patrons() {
        return Map.copyOf(patrons);
    }

    public void credit(UUID id, String name, String starId, long xp) {
        CommunityProgress.Patron patron = patrons.getOrDefault(id, new CommunityProgress.Patron(name, Map.of()));
        patrons.put(id, patron.credited(name, starId, xp));
        ranking = null;
        setDirty();
    }

    public void clearPatrons() {
        patrons.clear();
        ranking = null;
        setDirty();
    }

    public List<UUID> ranking() {
        if (ranking == null) {
            ranking = CommunityProgress.ranking(patrons);
        }
        return ranking;
    }
}
