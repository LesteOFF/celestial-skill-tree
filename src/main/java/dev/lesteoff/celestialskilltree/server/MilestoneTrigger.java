package dev.lesteoff.celestialskilltree.server;

import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;

public final class MilestoneTrigger extends SimpleCriterionTrigger<MilestoneTrigger.TriggerInstance> {
    private static final ResourceLocation ID = new ResourceLocation(CelestialSkillTree.MODID, "milestone");
    private static final String MILESTONE = "milestone";

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected TriggerInstance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        return new TriggerInstance(player, GsonHelper.getAsString(json, MILESTONE));
    }

    public void trigger(ServerPlayer player, String milestone) {
        trigger(player, instance -> instance.milestone().equals(milestone));
    }

    public static final class TriggerInstance extends AbstractCriterionTriggerInstance {
        private final String milestone;

        public TriggerInstance(ContextAwarePredicate player, String milestone) {
            super(ID, player);
            this.milestone = milestone;
        }

        public String milestone() {
            return milestone;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.addProperty(MILESTONE, milestone);
            return json;
        }
    }
}
