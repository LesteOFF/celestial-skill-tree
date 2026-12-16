package dev.lesteoff.celestialskilltree.effects.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public final class CookedFoodTag {
    public static final String KEY = "celestialskilltree:cooked";
    private static final Codec<CookedFood.Seasoning> SEASONING = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(CookedFood.Seasoning::id),
            Codec.STRING.fieldOf("effect").forGetter(CookedFood.Seasoning::effect),
            Codec.INT.fieldOf("duration_ticks").forGetter(CookedFood.Seasoning::durationTicks),
            Codec.INT.fieldOf("amplifier").forGetter(CookedFood.Seasoning::amplifier)).apply(instance, CookedFood.Seasoning::new));
    private static final Codec<CookedFood> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("quality").forGetter(CookedFood::quality),
            SEASONING.listOf().fieldOf("seasonings").forGetter(CookedFood::seasonings)).apply(instance, CookedFood::of));

    private CookedFoodTag() {
    }

    public static Optional<CookedFood> read(ItemStack stack) {
        CompoundTag cooked = stack.getTagElement(KEY);
        return cooked == null ? Optional.empty() : CODEC.parse(NbtOps.INSTANCE, cooked).result();
    }

    public static void write(ItemStack stack, CookedFood food) {
        CODEC.encodeStart(NbtOps.INSTANCE, food).result().ifPresent(cooked -> stack.addTagElement(KEY, cooked));
    }
}
