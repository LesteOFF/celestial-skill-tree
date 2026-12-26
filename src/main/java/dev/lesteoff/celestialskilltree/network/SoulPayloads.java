package dev.lesteoff.celestialskilltree.network;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.progression.MarkPhase;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.ByIdMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class SoulPayloads {
    private static final StreamCodec<ByteBuf, String> SPECIES = ByteBufCodecs.stringUtf8(256);
    private static final StreamCodec<ByteBuf, Vec3> POSITION = StreamCodec.composite(ByteBufCodecs.DOUBLE, Vec3::x,
            ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    private static final StreamCodec<ByteBuf, MarkPhase> PHASE = ByteBufCodecs.idMapper(
            ByIdMap.continuous(MarkPhase::ordinal, MarkPhase.values(), ByIdMap.OutOfBoundsStrategy.ZERO), MarkPhase::ordinal);

    private SoulPayloads() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, name));
    }

    public record SoulSync(SoulBook book, int usedSlots, SoulRules rules) implements CustomPacketPayload {
        public static final Type<SoulSync> TYPE = typeOf("soul_sync");
        public static final StreamCodec<ByteBuf, SoulSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(StateCodecs.SOULS), SoulSync::book, ByteBufCodecs.VAR_INT, SoulSync::usedSlots,
                ByteBufCodecs.fromCodec(StateCodecs.SOUL_RULES), SoulSync::rules, SoulSync::new);

        public Type<SoulSync> type() {
            return TYPE;
        }
    }

    public record Bestiary(List<String> species) implements CustomPacketPayload {
        public static final Type<Bestiary> TYPE = typeOf("bestiary");
        public static final StreamCodec<ByteBuf, Bestiary> CODEC = SPECIES.apply(ByteBufCodecs.list()).map(Bestiary::new, Bestiary::species);

        public Type<Bestiary> type() {
            return TYPE;
        }
    }

    public record MarkState(int entityId, float progress, MarkPhase phase) implements CustomPacketPayload {
        public static final MarkState NONE = new MarkState(-1, 0, MarkPhase.LOST);
        public static final Type<MarkState> TYPE = typeOf("mark_state");
        public static final StreamCodec<ByteBuf, MarkState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MarkState::entityId, ByteBufCodecs.FLOAT, MarkState::progress,
                PHASE, MarkState::phase, MarkState::new);

        public boolean active() {
            return entityId >= 0 && phase.active();
        }

        public Type<MarkState> type() {
            return TYPE;
        }
    }

    public record Roster(List<Member> members) implements CustomPacketPayload {
        public record Member(int entityId, String species, int health, int maxHealth) {
            private static final StreamCodec<ByteBuf, Member> CODEC = StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, Member::entityId, SPECIES, Member::species, ByteBufCodecs.VAR_INT, Member::health,
                    ByteBufCodecs.VAR_INT, Member::maxHealth, Member::new);
        }

        public static final Roster NONE = new Roster(List.of());
        public static final Type<Roster> TYPE = typeOf("roster");
        public static final StreamCodec<ByteBuf, Roster> CODEC = Member.CODEC.apply(ByteBufCodecs.list()).map(Roster::new, Roster::members);

        public Type<Roster> type() {
            return TYPE;
        }
    }

    public record Raise() implements CustomPacketPayload {
        public static final Type<Raise> TYPE = typeOf("raise");
        public static final StreamCodec<ByteBuf, Raise> CODEC = StreamCodec.unit(new Raise());

        public Type<Raise> type() {
            return TYPE;
        }
    }

    public record UseAbility() implements CustomPacketPayload {
        public static final Type<UseAbility> TYPE = typeOf("use_ability");
        public static final StreamCodec<ByteBuf, UseAbility> CODEC = StreamCodec.unit(new UseAbility());

        public Type<UseAbility> type() {
            return TYPE;
        }
    }

    public record AbilityState(String species, String name, String icon, long readyAt, int cooldownTicks, boolean held) {
        public static final StreamCodec<ByteBuf, AbilityState> CODEC = StreamCodec.composite(
                SPECIES, AbilityState::species, ByteBufCodecs.STRING_UTF8, AbilityState::name, ByteBufCodecs.STRING_UTF8, AbilityState::icon,
                ByteBufCodecs.VAR_LONG, AbilityState::readyAt, ByteBufCodecs.VAR_INT, AbilityState::cooldownTicks,
                ByteBufCodecs.BOOL, AbilityState::held, AbilityState::new);
    }

    public record AbilityBar(List<AbilityState> abilities) implements CustomPacketPayload {
        public static final AbilityBar NONE = new AbilityBar(List.of());
        public static final Type<AbilityBar> TYPE = typeOf("ability_bar");
        public static final StreamCodec<ByteBuf, AbilityBar> CODEC = AbilityState.CODEC.apply(ByteBufCodecs.list())
                .map(AbilityBar::new, AbilityBar::abilities);

        public Type<AbilityBar> type() {
            return TYPE;
        }
    }

    public record ChooseAttack(String species, String attack) implements CustomPacketPayload {
        public static final Type<ChooseAttack> TYPE = typeOf("choose_attack");
        public static final StreamCodec<ByteBuf, ChooseAttack> CODEC = StreamCodec.composite(
                SPECIES, ChooseAttack::species, ByteBufCodecs.STRING_UTF8, ChooseAttack::attack, ChooseAttack::new);

        public Type<ChooseAttack> type() {
            return TYPE;
        }
    }

    public record AllyFocus(int entityId) implements CustomPacketPayload {
        public static final AllyFocus NONE = new AllyFocus(-1);
        public static final Type<AllyFocus> TYPE = typeOf("ally_focus");
        public static final StreamCodec<ByteBuf, AllyFocus> CODEC = ByteBufCodecs.VAR_INT.map(AllyFocus::new, AllyFocus::entityId);

        public Type<AllyFocus> type() {
            return TYPE;
        }
    }

    public record AllyLook(int entityId, int color, long summonedAt, int ownerId, boolean debut) implements CustomPacketPayload {
        public static final Type<AllyLook> TYPE = typeOf("ally_look");
        public static final StreamCodec<ByteBuf, AllyLook> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, AllyLook::entityId, ByteBufCodecs.INT, AllyLook::color, ByteBufCodecs.VAR_LONG, AllyLook::summonedAt,
                ByteBufCodecs.VAR_INT, AllyLook::ownerId, ByteBufCodecs.BOOL, AllyLook::debut, AllyLook::new);

        public Type<AllyLook> type() {
            return TYPE;
        }
    }

    public record SoulConversion(String species, Vec3 position, float yaw, int color, Result result, int playerId)
            implements CustomPacketPayload {
        public record Result(boolean success, boolean cinematic) {
            private static final StreamCodec<ByteBuf, Result> CODEC = StreamCodec.composite(
                    ByteBufCodecs.BOOL, Result::success, ByteBufCodecs.BOOL, Result::cinematic, Result::new);
        }

        public static final Type<SoulConversion> TYPE = typeOf("soul_conversion");
        public static final StreamCodec<ByteBuf, SoulConversion> CODEC = StreamCodec.composite(
                SPECIES, SoulConversion::species, POSITION, SoulConversion::position, ByteBufCodecs.FLOAT, SoulConversion::yaw,
                ByteBufCodecs.INT, SoulConversion::color, Result.CODEC, SoulConversion::result,
                ByteBufCodecs.VAR_INT, SoulConversion::playerId, SoulConversion::new);

        public Type<SoulConversion> type() {
            return TYPE;
        }
    }

    public record BossCorpse(String species, Vec3 position, float yaw, long openedAt, int windowTicks)
            implements CustomPacketPayload {
        public static final Type<BossCorpse> TYPE = typeOf("boss_corpse");
        public static final StreamCodec<ByteBuf, BossCorpse> CODEC = StreamCodec.composite(
                SPECIES, BossCorpse::species, POSITION, BossCorpse::position, ByteBufCodecs.FLOAT, BossCorpse::yaw,
                ByteBufCodecs.VAR_LONG, BossCorpse::openedAt,
                ByteBufCodecs.VAR_INT, BossCorpse::windowTicks, BossCorpse::new);

        public static BossCorpse gone(Vec3 position) {
            return new BossCorpse("", position, 0, 0, 0);
        }

        public long expiresAt() {
            return openedAt + windowTicks;
        }

        public boolean removed() {
            return windowTicks == 0;
        }

        public Type<BossCorpse> type() {
            return TYPE;
        }
    }

    public record AriseCinematic(int playerId, String species, Vec3 corpse, Vec3 ready, Vec3 end, int color, boolean success, int walkDelay)
            implements CustomPacketPayload {
        public static final Type<AriseCinematic> TYPE = typeOf("arise_cinematic");
        public static final StreamCodec<ByteBuf, AriseCinematic> CODEC = StreamCodec.of(AriseCinematic::write, AriseCinematic::read);

        private static void write(ByteBuf buffer, AriseCinematic cinematic) {
            ByteBufCodecs.VAR_INT.encode(buffer, cinematic.playerId);
            SPECIES.encode(buffer, cinematic.species);
            POSITION.encode(buffer, cinematic.corpse);
            POSITION.encode(buffer, cinematic.ready);
            POSITION.encode(buffer, cinematic.end);
            ByteBufCodecs.INT.encode(buffer, cinematic.color);
            ByteBufCodecs.BOOL.encode(buffer, cinematic.success);
            ByteBufCodecs.VAR_INT.encode(buffer, cinematic.walkDelay);
        }

        private static AriseCinematic read(ByteBuf buffer) {
            return new AriseCinematic(ByteBufCodecs.VAR_INT.decode(buffer), SPECIES.decode(buffer), POSITION.decode(buffer),
                    POSITION.decode(buffer), POSITION.decode(buffer), ByteBufCodecs.INT.decode(buffer), ByteBufCodecs.BOOL.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer));
        }

        public Type<AriseCinematic> type() {
            return TYPE;
        }
    }

    public record AriseEnd(int playerId) implements CustomPacketPayload {
        public static final Type<AriseEnd> TYPE = typeOf("arise_end");
        public static final StreamCodec<ByteBuf, AriseEnd> CODEC = ByteBufCodecs.VAR_INT.map(AriseEnd::new, AriseEnd::playerId);

        public Type<AriseEnd> type() {
            return TYPE;
        }
    }

    public record SelectSoul(String species) implements CustomPacketPayload {
        public static final Type<SelectSoul> TYPE = typeOf("select_soul");
        public static final StreamCodec<ByteBuf, SelectSoul> CODEC = StreamCodec.composite(
                SPECIES, SelectSoul::species, SelectSoul::new);

        public Type<SelectSoul> type() {
            return TYPE;
        }
    }

    public record SetSoulColor(int rgb) implements CustomPacketPayload {
        public static final Type<SetSoulColor> TYPE = typeOf("set_soul_color");
        public static final StreamCodec<ByteBuf, SetSoulColor> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, SetSoulColor::rgb, SetSoulColor::new);

        public Type<SetSoulColor> type() {
            return TYPE;
        }
    }

    public record NameSoul(String species, String name) implements CustomPacketPayload {
        public static final int MAX_LENGTH = 24;
        public static final Type<NameSoul> TYPE = typeOf("name_soul");
        public static final StreamCodec<ByteBuf, NameSoul> CODEC = StreamCodec.composite(
                SPECIES, NameSoul::species, ByteBufCodecs.stringUtf8(MAX_LENGTH * 4), NameSoul::name, NameSoul::new);

        public Type<NameSoul> type() {
            return TYPE;
        }
    }

    public record ApproveSoul(String species) implements CustomPacketPayload {
        public static final Type<ApproveSoul> TYPE = typeOf("approve_soul");
        public static final StreamCodec<ByteBuf, ApproveSoul> CODEC = StreamCodec.composite(
                SPECIES, ApproveSoul::species, ApproveSoul::new);

        public Type<ApproveSoul> type() {
            return TYPE;
        }
    }

    public record Order() implements CustomPacketPayload {
        public static final Type<Order> TYPE = typeOf("order");
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.unit(new Order());

        public Type<Order> type() {
            return TYPE;
        }
    }

    public record CycleMode() implements CustomPacketPayload {
        public static final Type<CycleMode> TYPE = typeOf("cycle_mode");
        public static final StreamCodec<ByteBuf, CycleMode> CODEC = StreamCodec.unit(new CycleMode());

        public Type<CycleMode> type() {
            return TYPE;
        }
    }

    public record Summon() implements CustomPacketPayload {
        public static final Type<Summon> TYPE = typeOf("summon");
        public static final StreamCodec<ByteBuf, Summon> CODEC = StreamCodec.unit(new Summon());

        public Type<Summon> type() {
            return TYPE;
        }
    }
}
