package dev.lesteoff.celestialskilltree.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    private static final String KEY = "celestialskilltree.configuration.";
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue UI_SCALE;
    public static final ForgeConfigSpec.DoubleValue ZOOM_MIN;
    public static final ForgeConfigSpec.DoubleValue ZOOM_MAX;
    public static final ForgeConfigSpec.DoubleValue ZOOM_STEP;
    public static final ForgeConfigSpec.DoubleValue PAN_SPEED;
    public static final ForgeConfigSpec.DoubleValue GLOW_INTENSITY;
    public static final ForgeConfigSpec.DoubleValue UI_SOUND_VOLUME;
    public static final ForgeConfigSpec.BooleanValue BACKGROUND_DECORATIONS;
    public static final ForgeConfigSpec.BooleanValue REDUCED_MOTION;
    public static final ForgeConfigSpec.BooleanValue DETAILED_TOOLTIPS;
    public static final ForgeConfigSpec.BooleanValue HIGH_CONTRAST;
    public static final ForgeConfigSpec.EnumValue<PanelSide> COMMUNITY_PANEL_SIDE;
    public static final ForgeConfigSpec.BooleanValue EDITOR_TOUR_SEEN;

    public enum PanelSide {
        LEFT, RIGHT
    }

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.translation(KEY + "tree").push("tree");
        UI_SCALE = builder.comment("Scale of node frames relative to the default").translation(KEY + "uiScale").defineInRange("uiScale", 1.0, 0.5, 2.0);
        ZOOM_MIN = builder.comment("Lowest interactive zoom; Fit Tree may go lower down to 0.03")
                .translation(KEY + "zoomMin").defineInRange("zoomMin", 0.08, 0.03, 1.0);
        ZOOM_MAX = builder.comment("Highest interactive zoom").translation(KEY + "zoomMax").defineInRange("zoomMax", 3.0, 1.0, 6.0);
        ZOOM_STEP = builder.comment("Zoom factor applied by one scroll notch or one press of the zoom keys")
                .translation(KEY + "zoomStep").defineInRange("zoomStep", 1.15, 1.02, 1.6);
        PAN_SPEED = builder.comment("Screen pixels per second the tree scrolls while a pan key (WASD) is held")
                .translation(KEY + "panSpeed").defineInRange("panSpeed", 320.0, 40.0, 2000.0);
        DETAILED_TOOLTIPS = builder.comment("Always show full node and cooked food tooltips; when off, hold Shift to see them")
                .translation(KEY + "detailedTooltips").define("detailedTooltips", false);
        builder.pop();
        builder.translation(KEY + "look").push("look");
        GLOW_INTENSITY = builder.comment("Brightness of the glow around learned and affordable nodes; 0 turns every glow off")
                .translation(KEY + "glowIntensity").defineInRange("glowIntensity", 1.0, 0.0, 2.0);
        BACKGROUND_DECORATIONS = builder.comment("Draw the Astral Observatory scenery (off = plain dark backdrop)")
                .translation(KEY + "backgroundDecorations").define("backgroundDecorations", true);
        REDUCED_MOTION = builder.comment("Disable parallax, drifting motes and pulsing highlights").translation(KEY + "reducedMotion").define("reducedMotion", false);
        HIGH_CONTRAST = builder.comment("Brighter locked nodes, inactive connections and secondary text").translation(KEY + "highContrast").define("highContrast", false);
        COMMUNITY_PANEL_SIDE = builder.comment("Side of the community screen's panels").translation(KEY + "communityPanelSide").defineEnum("communityPanelSide", PanelSide.LEFT);
        builder.pop();
        builder.translation(KEY + "feedback").push("feedback");
        UI_SOUND_VOLUME = builder.comment("Volume of the skill tree interface sounds; 0 mutes them")
                .translation(KEY + "uiSoundVolume").defineInRange("uiSoundVolume", 0.5, 0.0, 1.0);
        builder.pop();
        builder.push("editor");
        EDITOR_TOUR_SEEN = builder.comment("The tree editor already showed its first-use tour; set to false to see it again")
                .define("tourSeen", false);
        builder.pop();
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
