package dev.lesteoff.celestialskilltree.client.render;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3f;

import java.util.Set;

public final class SoulSigilModel extends HierarchicalModel<Entity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "soul_sigil"), "main");

    private static final Set<Direction> RING_FACES = Set.of(Direction.DOWN);
    private static final Set<Direction> RUNE_FACES = Set.of(Direction.NORTH, Direction.SOUTH);
    private static final Set<Direction> PILLAR_FACES =
            Set.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);

    private final ModelPart root;
    private final Vector3f animationVector = new Vector3f();

    public SoulSigilModel(ModelPart bakedRoot) {
        root = bakedRoot.getChild("root");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition outer_ring = root.addOrReplaceChild("outer_ring", CubeListBuilder.create(), PartPose.ZERO);
        outer_ring.addOrReplaceChild("outer_01",
                CubeListBuilder.create().texOffs(16, 0).addBox(-2.395F, -0.1F, -0.5F, 4.79F, 0.025F, 1.0F, RING_FACES),
                PartPose.offset(0.0F, 0.0F, 19.42F));
        outer_ring.addOrReplaceChild("outer_02",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-5.02627F, 0.0F, 18.75828F, 0, -0.2618F, 0));
        outer_ring.addOrReplaceChild("outer_03",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-9.71F, 0.0F, 16.81821F, 0, -0.5236F, 0));
        outer_ring.addOrReplaceChild("outer_04",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-13.73201F, 0.0F, 13.73201F, 0, -0.7854F, 0));
        outer_ring.addOrReplaceChild("outer_05",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-16.81821F, 0.0F, 9.71F, 0, -1.0472F, 0));
        outer_ring.addOrReplaceChild("outer_06",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-18.75828F, 0.0F, 5.02627F, 0, -1.309F, 0));
        outer_ring.addOrReplaceChild("outer_07",
                CubeListBuilder.create().texOffs(16, 0).addBox(-2.395F, -0.1F, -0.5F, 4.79F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-19.42F, 0.0F, 0.0F, 0, -1.5708F, 0));
        outer_ring.addOrReplaceChild("outer_08",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-18.75828F, 0.0F, -5.02627F, 0, -1.8326F, 0));
        outer_ring.addOrReplaceChild("outer_09",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-16.81821F, 0.0F, -9.71F, 0, -2.0944F, 0));
        outer_ring.addOrReplaceChild("outer_10",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-13.73201F, 0.0F, -13.73201F, 0, -2.35619F, 0));
        outer_ring.addOrReplaceChild("outer_11",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-9.71F, 0.0F, -16.81821F, 0, -2.61799F, 0));
        outer_ring.addOrReplaceChild("outer_12",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-5.02627F, 0.0F, -18.75828F, 0, -2.87979F, 0));
        outer_ring.addOrReplaceChild("outer_13",
                CubeListBuilder.create().texOffs(16, 0).addBox(-2.395F, -0.1F, -0.5F, 4.79F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(0.0F, 0.0F, -19.42F, 0, -3.14159F, 0));
        outer_ring.addOrReplaceChild("outer_14",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(5.02627F, 0.0F, -18.75828F, 0, -3.40339F, 0));
        outer_ring.addOrReplaceChild("outer_15",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(9.71F, 0.0F, -16.81821F, 0, -3.66519F, 0));
        outer_ring.addOrReplaceChild("outer_16",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(13.73201F, 0.0F, -13.73201F, 0, -3.92699F, 0));
        outer_ring.addOrReplaceChild("outer_17",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(16.81821F, 0.0F, -9.71F, 0, -4.18879F, 0));
        outer_ring.addOrReplaceChild("outer_18",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(18.75828F, 0.0F, -5.02627F, 0, -4.45059F, 0));
        outer_ring.addOrReplaceChild("outer_19",
                CubeListBuilder.create().texOffs(16, 0).addBox(-2.395F, -0.1F, -0.5F, 4.79F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(19.42F, 0.0F, 0.0F, 0, -4.71239F, 0));
        outer_ring.addOrReplaceChild("outer_20",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(18.75828F, 0.0F, 5.02627F, 0, -4.97419F, 0));
        outer_ring.addOrReplaceChild("outer_21",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(16.81821F, 0.0F, 9.71F, 0, -5.23599F, 0));
        outer_ring.addOrReplaceChild("outer_22",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(13.73201F, 0.0F, 13.73201F, 0, -5.49779F, 0));
        outer_ring.addOrReplaceChild("outer_23",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(9.71F, 0.0F, 16.81821F, 0, -5.75959F, 0));
        outer_ring.addOrReplaceChild("outer_24",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.335F, -0.1F, -0.5F, 4.67F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(5.02627F, 0.0F, 18.75828F, 0, -6.02139F, 0));
        PartDefinition inner_ring = root.addOrReplaceChild("inner_ring", CubeListBuilder.create(), PartPose.ZERO);
        inner_ring.addOrReplaceChild("inner_01",
                CubeListBuilder.create().texOffs(16, 4).addBox(-2.075F, -0.1F, -0.5F, 4.15F, 0.025F, 1.0F, RING_FACES),
                PartPose.offset(0.0F, 0.0F, 11.52F));
        inner_ring.addOrReplaceChild("inner_02",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-4.40851F, 0.0F, 10.64309F, 0, -0.3927F, 0));
        inner_ring.addOrReplaceChild("inner_03",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-8.14587F, 0.0F, 8.14587F, 0, -0.7854F, 0));
        inner_ring.addOrReplaceChild("inner_04",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-10.64309F, 0.0F, 4.40851F, 0, -1.1781F, 0));
        inner_ring.addOrReplaceChild("inner_05",
                CubeListBuilder.create().texOffs(16, 4).addBox(-2.075F, -0.1F, -0.5F, 4.15F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-11.52F, 0.0F, 0.0F, 0, -1.5708F, 0));
        inner_ring.addOrReplaceChild("inner_06",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-10.64309F, 0.0F, -4.40851F, 0, -1.9635F, 0));
        inner_ring.addOrReplaceChild("inner_07",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-8.14587F, 0.0F, -8.14587F, 0, -2.35619F, 0));
        inner_ring.addOrReplaceChild("inner_08",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-4.40851F, 0.0F, -10.64309F, 0, -2.74889F, 0));
        inner_ring.addOrReplaceChild("inner_09",
                CubeListBuilder.create().texOffs(16, 4).addBox(-2.075F, -0.1F, -0.5F, 4.15F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(0.0F, 0.0F, -11.52F, 0, -3.14159F, 0));
        inner_ring.addOrReplaceChild("inner_10",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(4.40851F, 0.0F, -10.64309F, 0, -3.53429F, 0));
        inner_ring.addOrReplaceChild("inner_11",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(8.14587F, 0.0F, -8.14587F, 0, -3.92699F, 0));
        inner_ring.addOrReplaceChild("inner_12",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(10.64309F, 0.0F, -4.40851F, 0, -4.31969F, 0));
        inner_ring.addOrReplaceChild("inner_13",
                CubeListBuilder.create().texOffs(16, 4).addBox(-2.075F, -0.1F, -0.5F, 4.15F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(11.52F, 0.0F, 0.0F, 0, -4.71239F, 0));
        inner_ring.addOrReplaceChild("inner_14",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(10.64309F, 0.0F, 4.40851F, 0, -5.10509F, 0));
        inner_ring.addOrReplaceChild("inner_15",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(8.14587F, 0.0F, 8.14587F, 0, -5.49779F, 0));
        inner_ring.addOrReplaceChild("inner_16",
                CubeListBuilder.create().texOffs(0, 4).addBox(-2.015F, -0.1F, -0.5F, 4.03F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(4.40851F, 0.0F, 10.64309F, 0, -5.89049F, 0));
        inner_ring.addOrReplaceChild("star_01",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.2985F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-1.41145F, 0.0F, 7.0555F, 0, -1.1465F, 0));
        inner_ring.addOrReplaceChild("star_02",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.29851F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-5.40452F, 0.0F, 4.7501F, 0, 0.0993F, 0));
        inner_ring.addOrReplaceChild("star_03",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.2985F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-6.81597F, 0.0F, 2.3054F, 0, -2.1937F, 0));
        inner_ring.addOrReplaceChild("star_04",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.2985F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-6.81597F, 0.0F, -2.3054F, 0, -0.94789F, 0));
        inner_ring.addOrReplaceChild("star_05",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.29851F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-5.40452F, 0.0F, -4.7501F, 0, 3.04229F, 0));
        inner_ring.addOrReplaceChild("star_06",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.2985F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(-1.41145F, 0.0F, -7.0555F, 0, -1.99509F, 0));
        inner_ring.addOrReplaceChild("star_07",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.29851F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(1.41145F, 0.0F, -7.0555F, 0, 1.99509F, 0));
        inner_ring.addOrReplaceChild("star_08",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.2985F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(5.40452F, 0.0F, -4.7501F, 0, -3.04229F, 0));
        inner_ring.addOrReplaceChild("star_09",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.29851F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(6.81597F, 0.0F, -2.3054F, 0, 0.94789F, 0));
        inner_ring.addOrReplaceChild("star_10",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.29851F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(6.81597F, 0.0F, 2.3054F, 0, 2.1937F, 0));
        inner_ring.addOrReplaceChild("star_11",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.2985F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(5.40452F, 0.0F, 4.7501F, 0, -0.0993F, 0));
        inner_ring.addOrReplaceChild("star_12",
                CubeListBuilder.create().texOffs(32, 8).addBox(-2.29851F, -0.1F, -0.5F, 4.59701F, 0.025F, 1.0F, RING_FACES),
                PartPose.offsetAndRotation(1.41145F, 0.0F, 7.0555F, 0, 1.1465F, 0));
        PartDefinition runes = root.addOrReplaceChild("runes", CubeListBuilder.create(), PartPose.ZERO);
        runes.addOrReplaceChild("rune_01",
                CubeListBuilder.create().texOffs(0, 20).addBox(-1.0F, -4.0F, -0.5F, 2.0F, 4.0F, 1.0F, RUNE_FACES),
                PartPose.offset(0.0F, -0.1F, 16.0F));
        runes.addOrReplaceChild("rune_02",
                CubeListBuilder.create().texOffs(8, 20).addBox(-1.0F, -4.0F, -0.5F, 2.0F, 4.0F, 1.0F, RUNE_FACES),
                PartPose.offsetAndRotation(-13.85641F, -0.1F, 8.0F, 0, -1.0472F, 0));
        runes.addOrReplaceChild("rune_03",
                CubeListBuilder.create().texOffs(16, 20).addBox(-1.0F, -4.0F, -0.5F, 2.0F, 4.0F, 1.0F, RUNE_FACES),
                PartPose.offsetAndRotation(-13.85641F, -0.1F, -8.0F, 0, -2.0944F, 0));
        runes.addOrReplaceChild("rune_04",
                CubeListBuilder.create().texOffs(24, 20).addBox(-1.0F, -4.0F, -0.5F, 2.0F, 4.0F, 1.0F, RUNE_FACES),
                PartPose.offsetAndRotation(0.0F, -0.1F, -16.0F, 0, -3.14159F, 0));
        runes.addOrReplaceChild("rune_05",
                CubeListBuilder.create().texOffs(32, 20).addBox(-1.0F, -4.0F, -0.5F, 2.0F, 4.0F, 1.0F, RUNE_FACES),
                PartPose.offsetAndRotation(13.85641F, -0.1F, -8.0F, 0, -4.18879F, 0));
        runes.addOrReplaceChild("rune_06",
                CubeListBuilder.create().texOffs(40, 20).addBox(-1.0F, -4.0F, -0.5F, 2.0F, 4.0F, 1.0F, RUNE_FACES),
                PartPose.offsetAndRotation(13.85641F, -0.1F, 8.0F, 0, -5.23599F, 0));
        root.addOrReplaceChild("pillar",
                CubeListBuilder.create().texOffs(0, 38).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 1.0F, 2.0F, PILLAR_FACES),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        KeyframeAnimations.animate(this, SoulSigilAnimation.RISE, Math.round(ageInTicks * 50.0F), 1.0F, animationVector);
    }
}
