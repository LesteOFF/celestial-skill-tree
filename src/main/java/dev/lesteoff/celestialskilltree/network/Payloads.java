package dev.lesteoff.celestialskilltree.network;

import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.generation.StarDraw;
import dev.lesteoff.celestialskilltree.graph.CommunityParser;
import dev.lesteoff.celestialskilltree.graph.GraphCodec;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.SkillSign;
import dev.lesteoff.celestialskilltree.progression.AllocationService;
import dev.lesteoff.celestialskilltree.progression.CommunityProgress;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.progression.XpCurve;
import dev.lesteoff.celestialskilltree.registry.StateCodecs;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

public final class Payloads {
    static final int NODE_ID_LENGTH = 64;

    private Payloads() {
    }

    static String readNodeId(FriendlyByteBuf buf) {
        return buf.readUtf(NODE_ID_LENGTH);
    }

    static void writeNodeId(FriendlyByteBuf buf, String nodeId) {
        buf.writeUtf(nodeId, NODE_ID_LENGTH);
    }

    static <T> List<T> readList(FriendlyByteBuf buf, int max, FriendlyByteBuf.Reader<T> reader) {
        int size = buf.readVarInt();
        if (size > max) {
            throw new DecoderException(size + " elements exceed the limit of " + max);
        }
        List<T> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(reader.apply(buf));
        }
        return list;
    }

    static <T> void writeList(FriendlyByteBuf buf, List<T> list, int max, FriendlyByteBuf.Writer<T> writer) {
        if (list.size() > max) {
            throw new EncoderException(list.size() + " elements exceed the limit of " + max);
        }
        buf.writeCollection(list, writer);
    }

    static void writeCurve(FriendlyByteBuf buf, XpCurve curve) {
        buf.writeVarInt(curve.base());
        buf.writeVarInt(curve.linear());
        buf.writeVarInt(curve.quadratic());
        buf.writeDouble(curve.discount());
    }

    static XpCurve readCurve(FriendlyByteBuf buf) {
        return new XpCurve(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readDouble());
    }

    static void writeState(FriendlyByteBuf buf, PlayerSkillState state) {
        buf.writeNbt((CompoundTag) StateCodecs.STATE.encodeStart(NbtOps.INSTANCE, state)
                .getOrThrow(false, error -> {
                }));
    }

    static PlayerSkillState readState(FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        if (tag == null) {
            throw new DecoderException("Missing skill state");
        }
        return StateCodecs.STATE.parse(NbtOps.INSTANCE, tag).result()
                .orElseThrow(() -> new DecoderException("Failed to decode skill state"));
    }

    public record RequestSync(String knownFingerprint) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUtf(knownFingerprint, 64);
        }

        public static RequestSync decode(FriendlyByteBuf buf) {
            return new RequestSync(buf.readUtf(64));
        }
    }

    public record BuyPoint(UUID requestId, long expectedStateRevision, int count) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeVarLong(expectedStateRevision);
            buf.writeVarInt(count);
        }

        public static BuyPoint decode(FriendlyByteBuf buf) {
            return new BuyPoint(buf.readUUID(), buf.readVarLong(), buf.readVarInt());
        }
    }

    public record DonateXp(UUID requestId, long expectedStateRevision, String starId, int amount) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeVarLong(expectedStateRevision);
            writeNodeId(buf, starId);
            buf.writeVarInt(amount);
        }

        public static DonateXp decode(FriendlyByteBuf buf) {
            return new DonateXp(buf.readUUID(), buf.readVarLong(), readNodeId(buf), buf.readVarInt());
        }
    }

    public record ConfirmAllocation(UUID requestId, long expectedStateRevision, int expectedGraphRevision, List<String> nodes) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeVarLong(expectedStateRevision);
            buf.writeVarInt(expectedGraphRevision);
            writeList(buf, nodes, AllocationService.MAX_BATCH, Payloads::writeNodeId);
        }

        public static ConfirmAllocation decode(FriendlyByteBuf buf) {
            return new ConfirmAllocation(buf.readUUID(), buf.readVarLong(), buf.readVarInt(),
                    readList(buf, AllocationService.MAX_BATCH, Payloads::readNodeId));
        }
    }

    public record RequestReset(UUID requestId, long expectedStateRevision, int expectedGraphRevision) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeVarLong(expectedStateRevision);
            buf.writeVarInt(expectedGraphRevision);
        }

        public static RequestReset decode(FriendlyByteBuf buf) {
            return new RequestReset(buf.readUUID(), buf.readVarLong(), buf.readVarInt());
        }
    }

    public record RequestRefund(UUID requestId, long expectedStateRevision, int expectedGraphRevision, String nodeId) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeVarLong(expectedStateRevision);
            buf.writeVarInt(expectedGraphRevision);
            writeNodeId(buf, nodeId);
        }

        public static RequestRefund decode(FriendlyByteBuf buf) {
            return new RequestRefund(buf.readUUID(), buf.readVarLong(), buf.readVarInt(), readNodeId(buf));
        }
    }

    public record ToggleNode(UUID requestId, long expectedStateRevision, int expectedGraphRevision, String nodeId) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeVarLong(expectedStateRevision);
            buf.writeVarInt(expectedGraphRevision);
            writeNodeId(buf, nodeId);
        }

        public static ToggleNode decode(FriendlyByteBuf buf) {
            return new ToggleNode(buf.readUUID(), buf.readVarLong(), buf.readVarInt(), readNodeId(buf));
        }
    }

    public record EditorOpen(byte[] files, int treeRevision, boolean unsaved) {
        public EditorOpen(byte[] files, int treeRevision) {
            this(files, treeRevision, false);
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeByteArray(files);
            buf.writeVarInt(treeRevision);
            buf.writeBoolean(unsaved);
        }

        public static EditorOpen decode(FriendlyByteBuf buf) {
            return new EditorOpen(buf.readByteArray(EditorCodec.MAX_PACKED_BYTES), buf.readVarInt(), buf.readBoolean());
        }
    }

    public record EditorChooseStart() {
        public void encode(FriendlyByteBuf buf) {
        }

        public static EditorChooseStart decode(FriendlyByteBuf buf) {
            return new EditorChooseStart();
        }
    }

    public record EditorConfirmSwitch() {
        public void encode(FriendlyByteBuf buf) {
        }

        public static EditorConfirmSwitch decode(FriendlyByteBuf buf) {
            return new EditorConfirmSwitch();
        }
    }

    public record EditorStart(boolean fromScratch) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(fromScratch);
        }

        public static EditorStart decode(FriendlyByteBuf buf) {
            return new EditorStart(buf.readBoolean());
        }
    }

    public record EditorSwitchAccepted() {
        public void encode(FriendlyByteBuf buf) {
        }

        public static EditorSwitchAccepted decode(FriendlyByteBuf buf) {
            return new EditorSwitchAccepted();
        }
    }

    public record EditorApply(UUID requestId, int expectedTreeRevision, byte[] changedFiles) {
        public List<EditorApplyPart> parts() {
            int count = Math.max(1, (changedFiles.length + EditorApplyPart.MAX_BYTES - 1) / EditorApplyPart.MAX_BYTES);
            return IntStream.range(0, count).mapToObj(index -> new EditorApplyPart(requestId, expectedTreeRevision, index, count,
                    Arrays.copyOfRange(changedFiles, index * EditorApplyPart.MAX_BYTES,
                            Math.min(changedFiles.length, (index + 1) * EditorApplyPart.MAX_BYTES)))).toList();
        }
    }

    public record EditorApplyPart(UUID requestId, int expectedTreeRevision, int index, int count, byte[] bytes) {
        public static final int MAX_BYTES = 30_000;
        public static final int MAX_PARTS = (EditorCodec.MAX_PACKED_BYTES + MAX_BYTES - 1) / MAX_BYTES;

        public boolean last() {
            return index == count - 1;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeVarInt(expectedTreeRevision);
            buf.writeVarInt(index);
            buf.writeVarInt(count);
            buf.writeByteArray(bytes);
        }

        public static EditorApplyPart decode(FriendlyByteBuf buf) {
            EditorApplyPart part = new EditorApplyPart(buf.readUUID(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readByteArray(MAX_BYTES));
            if (part.count < 1 || part.count > MAX_PARTS || part.index < 0 || part.index >= part.count) {
                throw new DecoderException("Part " + part.index + " of " + part.count + " is out of range");
            }
            return part;
        }
    }

    public record EditorResult(UUID requestId, boolean ok, List<String> errors, List<String> warnings) {
        public static final int MAX_LINES = 64;
        public static final int MAX_LINE = 512;

        public static EditorResult of(UUID requestId, boolean ok, List<String> errors, List<String> warnings) {
            return new EditorResult(requestId, ok, fit(errors), fit(warnings));
        }

        private static List<String> fit(List<String> lines) {
            return lines.stream().limit(MAX_LINES).map(line -> line.length() > MAX_LINE ? line.substring(0, MAX_LINE) : line).toList();
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeBoolean(ok);
            writeLines(buf, errors);
            writeLines(buf, warnings);
        }

        public static EditorResult decode(FriendlyByteBuf buf) {
            return new EditorResult(buf.readUUID(), buf.readBoolean(), readLines(buf), readLines(buf));
        }

        private static void writeLines(FriendlyByteBuf buf, List<String> lines) {
            writeList(buf, lines, MAX_LINES, (out, line) -> out.writeUtf(line, MAX_LINE));
        }

        private static List<String> readLines(FriendlyByteBuf buf) {
            return readList(buf, MAX_LINES, in -> in.readUtf(MAX_LINE));
        }
    }

    public record EditorClose() {
        public void encode(FriendlyByteBuf buf) {
        }

        public static EditorClose decode(FriendlyByteBuf buf) {
            return new EditorClose();
        }
    }

    public record EditorGrant(String nodeId, boolean owned, boolean withPrevious) {
        public void encode(FriendlyByteBuf buf) {
            writeNodeId(buf, nodeId);
            buf.writeBoolean(owned);
            buf.writeBoolean(withPrevious);
        }

        public static EditorGrant decode(FriendlyByteBuf buf) {
            return new EditorGrant(readNodeId(buf), buf.readBoolean(), buf.readBoolean());
        }
    }

    public record EditorReload() {
        public static final UUID REQUEST_ID = new UUID(0, 0);

        public void encode(FriendlyByteBuf buf) {
        }

        public static EditorReload decode(FriendlyByteBuf buf) {
            return new EditorReload();
        }
    }

    public record GraphSync(int revision, byte[] data) {
        public void encode(FriendlyByteBuf buf) {
            if (data.length > GraphCodec.MAX_BYTES) {
                throw new EncoderException(data.length + " bytes exceed the limit of " + GraphCodec.MAX_BYTES);
            }
            buf.writeVarInt(revision);
            buf.writeByteArray(data);
        }

        public static GraphSync decode(FriendlyByteBuf buf) {
            return new GraphSync(buf.readVarInt(), buf.readByteArray(GraphCodec.MAX_BYTES));
        }
    }

    public record Economy(int nextPointCost, int pointLimit, boolean xpPurchaseEnabled, boolean orbRequired,
                          boolean nodeRefundsEnabled, boolean orbRequiredForNodeRefund, long walletXp) {
        public Economy(int nextPointCost, int pointLimit, boolean xpPurchaseEnabled, boolean orbRequired,
                       boolean nodeRefundsEnabled, boolean orbRequiredForNodeRefund) {
            this(nextPointCost, pointLimit, xpPurchaseEnabled, orbRequired, nodeRefundsEnabled, orbRequiredForNodeRefund, 0);
        }

        public Economy withWalletXp(long stored) {
            return new Economy(nextPointCost, pointLimit, xpPurchaseEnabled, orbRequired, nodeRefundsEnabled,
                    orbRequiredForNodeRefund, stored);
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(nextPointCost);
            buf.writeVarInt(pointLimit);
            buf.writeBoolean(xpPurchaseEnabled);
            buf.writeBoolean(orbRequired);
            buf.writeBoolean(nodeRefundsEnabled);
            buf.writeBoolean(orbRequiredForNodeRefund);
            buf.writeVarLong(walletXp);
        }

        public static Economy decode(FriendlyByteBuf buf) {
            return new Economy(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                    buf.readBoolean(), buf.readVarLong());
        }
    }

    public record Position(float x, float y) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeFloat(x);
            buf.writeFloat(y);
        }

        public static Position decode(FriendlyByteBuf buf) {
            return new Position(buf.readFloat(), buf.readFloat());
        }
    }

    public record TierInfo(String id, long xpRequired, String parent, String exclusive, String icon, Position position) {
        public float x() {
            return position.x();
        }

        public float y() {
            return position.y();
        }

        public boolean rivals(TierInfo other) {
            return !id.equals(other.id) && !exclusive.isEmpty() && exclusive.equals(other.exclusive);
        }

        public void encode(FriendlyByteBuf buf) {
            writeNodeId(buf, id);
            buf.writeVarLong(xpRequired);
            writeNodeId(buf, parent);
            writeNodeId(buf, exclusive);
            buf.writeUtf(icon);
            position.encode(buf);
        }

        public static TierInfo decode(FriendlyByteBuf buf) {
            return new TierInfo(readNodeId(buf), buf.readVarLong(), readNodeId(buf), readNodeId(buf), buf.readUtf(),
                    Position.decode(buf));
        }
    }

    public record Patron(String name, long xp) {
        private static final int MAX_NAME_LENGTH = 16;

        public boolean anonymous() {
            return name.isEmpty();
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeUtf(name, MAX_NAME_LENGTH);
            buf.writeVarLong(xp);
        }

        public static Patron decode(FriendlyByteBuf buf) {
            return new Patron(buf.readUtf(MAX_NAME_LENGTH), buf.readVarLong());
        }
    }

    public record StarProgress(String id, long donated, CommunityProgress.StarStatus status, List<Patron> patrons) {
        public static final int MAX_PATRONS = 3;

        public void encode(FriendlyByteBuf buf) {
            writeNodeId(buf, id);
            buf.writeVarLong(donated);
            buf.writeVarInt(status.ordinal());
            writeList(buf, patrons, MAX_PATRONS, (out, patron) -> patron.encode(out));
        }

        public static StarProgress decode(FriendlyByteBuf buf) {
            return new StarProgress(readNodeId(buf), buf.readVarLong(), CommunityProgress.StarStatus.byId(buf.readVarInt()),
                    readList(buf, MAX_PATRONS, Patron::decode));
        }
    }

    public record Community(List<StarProgress> stars, List<Patron> ranking, int ownRank, long ownTotal, long anonymousXp,
                            int patronCount) {
        public static final int MAX_RANKING = 256;
        public static final int SHORT_RANKING = 5;
        public static final Community NONE = new Community(List.of(), List.of(), 0, 0, 0, 0);

        public Optional<StarProgress> progress(String starId) {
            return stars.stream().filter(star -> star.id().equals(starId)).findFirst();
        }

        public CommunityProgress.StarStatus status(String starId) {
            return progress(starId).map(StarProgress::status).orElse(CommunityProgress.StarStatus.LOCKED);
        }

        public long donated() {
            return stars.stream().mapToLong(StarProgress::donated).sum();
        }

        public long litCount() {
            return stars.stream().filter(star -> star.status() == CommunityProgress.StarStatus.LIT).count();
        }

        public void encode(FriendlyByteBuf buf) {
            writeList(buf, stars, CommunityParser.MAX_STARS, (out, star) -> star.encode(out));
            writeList(buf, ranking, MAX_RANKING, (out, patron) -> patron.encode(out));
            buf.writeVarInt(ownRank);
            buf.writeVarLong(ownTotal);
            buf.writeVarLong(anonymousXp);
            buf.writeVarInt(patronCount);
        }

        public static Community decode(FriendlyByteBuf buf) {
            return new Community(readList(buf, CommunityParser.MAX_STARS, StarProgress::decode), readList(buf, MAX_RANKING, Patron::decode),
                    buf.readVarInt(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt());
        }
    }

    public record SignBonus(String descriptionKey, boolean active) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUtf(descriptionKey);
            buf.writeBoolean(active);
        }

        public static SignBonus decode(FriendlyByteBuf buf) {
            return new SignBonus(buf.readUtf(), buf.readBoolean());
        }
    }

    public record SignInfo(String id, String descriptionKey, List<SignBonus> bonuses) {
        public static final int MAX_BONUSES = 8;

        public static MutableComponent describe(List<String> descriptionKeys) {
            MutableComponent description = Component.empty();
            for (int i = 0; i < descriptionKeys.size(); i++) {
                if (i > 0) {
                    description.append(" ");
                }
                description.append(Component.translatable(descriptionKeys.get(i)));
            }
            return description;
        }

        public void encode(FriendlyByteBuf buf) {
            writeNodeId(buf, id);
            buf.writeUtf(descriptionKey);
            writeList(buf, bonuses, MAX_BONUSES, (out, bonus) -> bonus.encode(out));
        }

        public static SignInfo decode(FriendlyByteBuf buf) {
            return new SignInfo(readNodeId(buf), buf.readUtf(), readList(buf, MAX_BONUSES, SignBonus::decode));
        }
    }

    public record StarInfo(List<StarDraw.StarBonus> bonuses, double sectorShare, String displayName) {
        public static final int MAX_BONUSES = 8;
        public static final StarInfo NONE = new StarInfo(List.of(), 0.0, "");

        public void encode(FriendlyByteBuf buf) {
            writeList(buf, bonuses, MAX_BONUSES, (out, bonus) -> {
                out.writeUtf(bonus.attribute());
                out.writeDouble(bonus.percent());
            });
            buf.writeDouble(sectorShare);
            buf.writeUtf(displayName);
        }

        public static StarInfo decode(FriendlyByteBuf buf) {
            return new StarInfo(readList(buf, MAX_BONUSES, in -> new StarDraw.StarBonus(in.readUtf(), in.readDouble())),
                    buf.readDouble(), buf.readUtf());
        }
    }

    public record WorldRules(SkyEvent skyEvent, List<TierInfo> communityTiers, Community community, List<SignInfo> signs,
                             StarInfo star) {
        public static final int MAX_SIGNS = 64;
        public static final WorldRules NONE = new WorldRules(SkyEvent.NONE, List.of(), Community.NONE, List.of(), StarInfo.NONE);

        public WorldRules(SkyEvent skyEvent, List<TierInfo> communityTiers, Community community, List<SignInfo> signs) {
            this(skyEvent, communityTiers, community, signs, StarInfo.NONE);
        }

        public List<String> signIds() {
            return signs.stream().map(SignInfo::id).toList();
        }

        public Optional<SignInfo> sign(String signId) {
            return signs.stream().filter(sign -> sign.id().equals(signId)).findFirst();
        }

        public MutableComponent signBaseDescription(String signId) {
            return Component.translatable(sign(signId).map(SignInfo::descriptionKey).orElse(SkillSign.defaultDescriptionKey(signId)));
        }

        public Optional<TierInfo> communityTier(String starId) {
            return communityTiers.stream().filter(tier -> tier.id().equals(starId)).findFirst();
        }

        public WorldRules withCommunity(Community updated) {
            return new WorldRules(skyEvent, communityTiers, updated, signs, star);
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(skyEvent.ordinal());
            writeList(buf, communityTiers, CommunityParser.MAX_STARS, (out, tier) -> tier.encode(out));
            community.encode(buf);
            writeList(buf, signs, MAX_SIGNS, (out, sign) -> sign.encode(out));
            star.encode(buf);
        }

        public static WorldRules decode(FriendlyByteBuf buf) {
            return new WorldRules(SkyEvent.byId(buf.readVarInt()), readList(buf, CommunityParser.MAX_STARS, TierInfo::decode),
                    Community.decode(buf), readList(buf, MAX_SIGNS, SignInfo::decode), StarInfo.decode(buf));
        }
    }

    public record CommunityProgressSync(Community community) {
        public void encode(FriendlyByteBuf buf) {
            community.encode(buf);
        }

        public static CommunityProgressSync decode(FriendlyByteBuf buf) {
            return new CommunityProgressSync(Community.decode(buf));
        }
    }

    public record StateSync(int graphRevision, PlayerSkillState state, Economy economy, XpCurve curve, WorldRules worldRules) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(graphRevision);
            writeState(buf, state);
            economy.encode(buf);
            writeCurve(buf, curve);
            worldRules.encode(buf);
        }

        public static StateSync decode(FriendlyByteBuf buf) {
            return new StateSync(buf.readVarInt(), readState(buf), Economy.decode(buf), readCurve(buf), WorldRules.decode(buf));
        }
    }

    public record TransactionResult(UUID requestId, boolean ok, String messageKey, List<String> arguments) {
        public static final String ALLOCATED = "message.celestialskilltree.allocated";
        public static final String POINT_BOUGHT = "message.celestialskilltree.point_bought";
        public static final String POINTS_BOUGHT = "message.celestialskilltree.points_bought";
        public static final int MAX_ARGUMENTS = 8;
        private static final int MAX_KEY_LENGTH = 128;
        private static final int MAX_ARGUMENT_LENGTH = 256;

        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(requestId);
            buf.writeBoolean(ok);
            buf.writeUtf(messageKey, MAX_KEY_LENGTH);
            writeList(buf, arguments, MAX_ARGUMENTS, (out, argument) -> out.writeUtf(argument, MAX_ARGUMENT_LENGTH));
        }

        public static TransactionResult decode(FriendlyByteBuf buf) {
            return new TransactionResult(buf.readUUID(), buf.readBoolean(), buf.readUtf(MAX_KEY_LENGTH),
                    readList(buf, MAX_ARGUMENTS, in -> in.readUtf(MAX_ARGUMENT_LENGTH)));
        }
    }

    public record TreeViewing(boolean open, String sectorKey) {
        public static final int MAX_SECTOR_KEY_LENGTH = 128;

        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(open);
            buf.writeUtf(sectorKey, MAX_SECTOR_KEY_LENGTH);
        }

        public static TreeViewing decode(FriendlyByteBuf buf) {
            return new TreeViewing(buf.readBoolean(), buf.readUtf(MAX_SECTOR_KEY_LENGTH));
        }
    }

    public record CommunityViewing(boolean open) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(open);
        }

        public static CommunityViewing decode(FriendlyByteBuf buf) {
            return new CommunityViewing(buf.readBoolean());
        }
    }

    public record UseBoon() {
        public void encode(FriendlyByteBuf buf) {
        }

        public static UseBoon decode(FriendlyByteBuf buf) {
            return new UseBoon();
        }
    }

    public record TreeViewer(UUID player, boolean open, String sectorKey) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(player);
            buf.writeBoolean(open);
            buf.writeUtf(sectorKey);
        }

        public static TreeViewer decode(FriendlyByteBuf buf) {
            return new TreeViewer(buf.readUUID(), buf.readBoolean(), buf.readUtf());
        }
    }

    private static void writePoint(FriendlyByteBuf buf, Vec3 point) {
        buf.writeDouble(point.x);
        buf.writeDouble(point.y);
        buf.writeDouble(point.z);
    }

    private static Vec3 readPoint(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public record RageBurst(Vec3 center) {
        public void encode(FriendlyByteBuf buf) {
            writePoint(buf, center);
        }

        public static RageBurst decode(FriendlyByteBuf buf) {
            return new RageBurst(readPoint(buf));
        }
    }

    public record RicochetTrail(Vec3 start, Vec3 end) {
        public void encode(FriendlyByteBuf buf) {
            writePoint(buf, start);
            writePoint(buf, end);
        }

        public static RicochetTrail decode(FriendlyByteBuf buf) {
            return new RicochetTrail(readPoint(buf), readPoint(buf));
        }
    }

    public record Gesture(UUID player, String animation) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(player);
            buf.writeUtf(animation);
        }

        public static Gesture decode(FriendlyByteBuf buf) {
            return new Gesture(buf.readUUID(), buf.readUtf());
        }
    }

    public record Stargaze() {
        public void encode(FriendlyByteBuf buf) {
        }

        public static Stargaze decode(FriendlyByteBuf buf) {
            return new Stargaze();
        }
    }

    public record OpenScreen(boolean resetMode) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(resetMode);
        }

        public static OpenScreen decode(FriendlyByteBuf buf) {
            return new OpenScreen(buf.readBoolean());
        }
    }
}
