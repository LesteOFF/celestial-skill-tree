package dev.lesteoff.celestialskilltree.compat.kubejs;

import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;
import dev.latvian.mods.kubejs.script.ScriptType;
import dev.lesteoff.celestialskilltree.compat.OptionalEvents;

public final class CelestialSkillTreePlugin extends KubeJSPlugin {
    public static final String MOD_ID = "kubejs";
    private static final String BINDING_NAME = "CelestialSkillTree";

    @Override
    public void init() {
        OptionalEvents.guard(MOD_ID, "event forwarding", SkillKubeEvents::forwardAll);
    }

    @Override
    public void registerEvents() {
        OptionalEvents.guard(MOD_ID, "event registration", SkillKubeEvents.GROUP::register);
    }

    @Override
    public void registerBindings(BindingsEvent bindings) {
        OptionalEvents.guard(MOD_ID, "binding registration", () -> {
            if (bindings.getType() == ScriptType.SERVER) {
                bindings.add(BINDING_NAME, SkillsBinding.class);
            }
        });
    }
}
