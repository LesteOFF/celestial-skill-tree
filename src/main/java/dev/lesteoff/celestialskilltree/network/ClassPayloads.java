package dev.lesteoff.celestialskilltree.network;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.progression.ClassProgress;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ClassPayloads {
    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(256);
    private static final StreamCodec<ByteBuf, String> JSON = ByteBufCodecs.stringUtf8(1 << 20);

    private ClassPayloads() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, name));
    }

    public record ClassSync(ClassProgress progress) implements CustomPacketPayload {
        public static final Type<ClassSync> TYPE = typeOf("class_sync");
        public static final StreamCodec<ByteBuf, ClassSync> CODEC =
                ByteBufCodecs.fromCodec(StateCodecs.CLASSES).map(ClassSync::new, ClassSync::progress);

        public Type<ClassSync> type() {
            return TYPE;
        }
    }

    public record ClassTreesSync(Map<String, String> trees, String ascension, List<String> milestones) implements CustomPacketPayload {
        public static final Type<ClassTreesSync> TYPE = typeOf("class_trees_sync");
        public static final StreamCodec<ByteBuf, ClassTreesSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(HashMap::new, ID, JSON), ClassTreesSync::trees, JSON, ClassTreesSync::ascension,
                ID.apply(ByteBufCodecs.list()), ClassTreesSync::milestones, ClassTreesSync::new);

        public Type<ClassTreesSync> type() {
            return TYPE;
        }
    }

    public record DeactivateClass(String classId) implements CustomPacketPayload {
        public static final Type<DeactivateClass> TYPE = typeOf("deactivate_class");
        public static final StreamCodec<ByteBuf, DeactivateClass> CODEC = ID.map(DeactivateClass::new, DeactivateClass::classId);

        public Type<DeactivateClass> type() {
            return TYPE;
        }
    }

    public record UnlockClass(String classId) implements CustomPacketPayload {
        public static final Type<UnlockClass> TYPE = typeOf("unlock_class");
        public static final StreamCodec<ByteBuf, UnlockClass> CODEC = ID.map(UnlockClass::new, UnlockClass::classId);

        public Type<UnlockClass> type() {
            return TYPE;
        }
    }

    public record ActivateClass(String classId) implements CustomPacketPayload {
        public static final Type<ActivateClass> TYPE = typeOf("activate_class");
        public static final StreamCodec<ByteBuf, ActivateClass> CODEC = ID.map(ActivateClass::new, ActivateClass::classId);

        public Type<ActivateClass> type() {
            return TYPE;
        }
    }

    public record BuyClassNode(String classId, String nodeId) implements CustomPacketPayload {
        public static final Type<BuyClassNode> TYPE = typeOf("buy_class_node");
        public static final StreamCodec<ByteBuf, BuyClassNode> CODEC = StreamCodec.composite(
                ID, BuyClassNode::classId, ID, BuyClassNode::nodeId, BuyClassNode::new);

        public Type<BuyClassNode> type() {
            return TYPE;
        }
    }
}
