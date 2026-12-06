package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiFunction;

final class ShadowBuffers implements MultiBufferSource {
    private static final int INITIAL_BYTES = 4096;
    private static final Map<RenderType, ByteBufferBuilder> MEMORY = new HashMap<>();
    private final Map<RenderType, BufferBuilder> started = new LinkedHashMap<>();
    private final BiFunction<RenderType, VertexConsumer, VertexConsumer> mask;

    ShadowBuffers() {
        this((type, consumer) -> consumer);
    }

    ShadowBuffers(BiFunction<RenderType, VertexConsumer, VertexConsumer> mask) {
        this.mask = mask;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return mask.apply(type, started.computeIfAbsent(type,
                key -> new BufferBuilder(MEMORY.computeIfAbsent(key, unused -> new ByteBufferBuilder(INITIAL_BYTES)), key.mode(), key.format())));
    }

    boolean isEmpty() {
        return started.isEmpty();
    }

    void discard() {
        started.values().forEach(builder -> {
            MeshData mesh = builder.build();
            if (mesh != null) {
                mesh.close();
            }
        });
        started.clear();
    }

    void draw() {
        started.forEach((type, builder) -> {
            MeshData mesh = builder.build();
            if (mesh != null) {
                if (type.sortOnUpload()) {
                    mesh.sortQuads(MEMORY.get(type), RenderSystem.getVertexSorting());
                }
                type.draw(mesh);
            }
        });
        started.clear();
    }
}
