package dev.lesteoff.celestialskilltree.entity;

import dev.lesteoff.celestialskilltree.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class SoulSigil extends Entity {
    public static final int LIFETIME_TICKS = 40;
    private static final int WHITE = 0xFFFFFF;
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(SoulSigil.class, EntityDataSerializers.INT);

    public SoulSigil(EntityType<? extends SoulSigil> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void spawn(ServerLevel level, Vec3 position, int color) {
        SoulSigil sigil = new SoulSigil(ModEntities.SOUL_SIGIL.get(), level);
        sigil.setPos(position);
        sigil.entityData.set(COLOR, color);
        level.addFreshEntity(sigil);
    }

    public int color() {
        return entityData.get(COLOR);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount >= LIFETIME_TICKS) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COLOR, WHITE);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
