package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.data.McKnownIds;
import dev.lesteoff.celestialskilltree.data.SkillTreeReloadListener;
import dev.lesteoff.celestialskilltree.generation.Catalog;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;
import dev.lesteoff.celestialskilltree.graph.KnownIds;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.function.Predicate;

public final class SeedTrees {
    public static final Predicate<String> NO_MODS = mod -> false;

    private SeedTrees() {
    }

    public static Catalog catalog(MinecraftServer server, Predicate<String> isModLoaded) {
        CatalogSources sources = SkillTreeReloadListener.readCatalog(server.getResourceManager(), new ArrayList<>());
        KnownIds known = isModLoaded == NO_MODS ? McKnownIds.INSTANCE : KnownIds.PERMISSIVE;
        CatalogParser.Outcome outcome = new CatalogParser(known).parse(sources.availableWith(isModLoaded));
        return outcome.catalog().orElseThrow(() -> new IllegalStateException("catalog: " + outcome.report().errors()));
    }

    public static Catalog loaded(MinecraftServer server) {
        CatalogSources sources = SkillTreeReloadListener.readCatalog(server.getResourceManager(), new ArrayList<>());
        CatalogParser.Outcome outcome = SkillTreeReloadListener.parseCatalog(sources);
        return outcome.catalog().orElseThrow(() -> new IllegalStateException("catalog: " + outcome.report().errors()));
    }
}
