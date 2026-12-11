package dev.lesteoff.celestialskilltree.effects.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class CookedFoodCodecs {
    private static final Codec<CookedFood.Seasoning> SEASONING = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(CookedFood.Seasoning::id),
            Codec.STRING.fieldOf("effect").forGetter(CookedFood.Seasoning::effect),
            Codec.INT.fieldOf("duration_ticks").forGetter(CookedFood.Seasoning::durationTicks),
            Codec.INT.fieldOf("amplifier").forGetter(CookedFood.Seasoning::amplifier)).apply(instance, CookedFood.Seasoning::new));
    private static final StreamCodec<ByteBuf, CookedFood.Seasoning> SEASONING_STREAM = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, CookedFood.Seasoning::id, ByteBufCodecs.STRING_UTF8, CookedFood.Seasoning::effect,
            ByteBufCodecs.VAR_INT, CookedFood.Seasoning::durationTicks, ByteBufCodecs.VAR_INT, CookedFood.Seasoning::amplifier,
            CookedFood.Seasoning::new);

    public static final Codec<CookedFood> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("quality").forGetter(CookedFood::quality),
            SEASONING.listOf().fieldOf("seasonings").forGetter(CookedFood::seasonings)).apply(instance, CookedFood::of));
    public static final StreamCodec<ByteBuf, CookedFood> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CookedFood::quality, SEASONING_STREAM.apply(ByteBufCodecs.list()), CookedFood::seasonings,
            CookedFood::of);

    private CookedFoodCodecs() {
    }
}
