package dev.lesteoff.celestialskilltree.network;

import dev.lesteoff.celestialskilltree.effects.summon.SoulRequests;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import dev.lesteoff.celestialskilltree.server.EditorSessions;
import dev.lesteoff.celestialskilltree.server.SkillRequests;
import dev.lesteoff.celestialskilltree.server.TreeViewers;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class NetworkSetup {
    public static final String VERSION = "24";

    private NetworkSetup() {
    }

    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar payloadRegistrar = e.registrar(VERSION);
        payloadRegistrar.playToServer(Payloads.RequestSync.TYPE, Payloads.RequestSync.CODEC, SkillRequests::onRequestSync);
        payloadRegistrar.playToServer(Payloads.BuyPoint.TYPE, Payloads.BuyPoint.CODEC, SkillRequests::onBuyPoint);
        payloadRegistrar.playToServer(Payloads.ConfirmAllocation.TYPE, Payloads.ConfirmAllocation.CODEC, SkillRequests::onConfirm);
        payloadRegistrar.playToServer(Payloads.RequestReset.TYPE, Payloads.RequestReset.CODEC, SkillRequests::onReset);
        payloadRegistrar.playToServer(Payloads.RequestRefund.TYPE, Payloads.RequestRefund.CODEC, SkillRequests::onRefund);
        payloadRegistrar.playToServer(Payloads.ToggleNode.TYPE, Payloads.ToggleNode.CODEC, SkillRequests::onToggle);
        payloadRegistrar.playToServer(Payloads.DonateXp.TYPE, Payloads.DonateXp.CODEC, SkillRequests::onDonate);
        payloadRegistrar.playToServer(Payloads.TreeViewing.TYPE, Payloads.TreeViewing.CODEC, TreeViewers::onViewing);
        payloadRegistrar.playToServer(Payloads.CommunityViewing.TYPE, Payloads.CommunityViewing.CODEC, TreeViewers::onCommunityViewing);
        payloadRegistrar.playToServer(Payloads.UseBoon.TYPE, Payloads.UseBoon.CODEC, SkillRequests::onUseBoon);
        payloadRegistrar.playToServer(SoulPayloads.Summon.TYPE, SoulPayloads.Summon.CODEC, SoulRequests::onSummon);
        payloadRegistrar.playToServer(SoulPayloads.Order.TYPE, SoulPayloads.Order.CODEC, SoulRequests::onOrder);
        payloadRegistrar.playToServer(SoulPayloads.CycleMode.TYPE, SoulPayloads.CycleMode.CODEC, SoulRequests::onCycleMode);
        payloadRegistrar.playToServer(SoulPayloads.UseAbility.TYPE, SoulPayloads.UseAbility.CODEC, SoulRequests::onAbility);
        payloadRegistrar.playToServer(SoulPayloads.ChooseAttack.TYPE, SoulPayloads.ChooseAttack.CODEC, SoulRequests::onChooseAttack);
        payloadRegistrar.playToServer(SoulPayloads.Raise.TYPE, SoulPayloads.Raise.CODEC, SoulRequests::onRaise);
        payloadRegistrar.playToServer(SoulPayloads.SelectSoul.TYPE, SoulPayloads.SelectSoul.CODEC, SoulRequests::onSelect);
        payloadRegistrar.playToServer(SoulPayloads.SetSoulColor.TYPE, SoulPayloads.SetSoulColor.CODEC, SoulRequests::onColor);
        payloadRegistrar.playToServer(SoulPayloads.NameSoul.TYPE, SoulPayloads.NameSoul.CODEC, SoulRequests::onName);
        payloadRegistrar.playToServer(SoulPayloads.ApproveSoul.TYPE, SoulPayloads.ApproveSoul.CODEC, SoulRequests::onApprove);
        payloadRegistrar.playToServer(ClassPayloads.UnlockClass.TYPE, ClassPayloads.UnlockClass.CODEC, ClassRequests::onUnlock);
        payloadRegistrar.playToServer(ClassPayloads.ActivateClass.TYPE, ClassPayloads.ActivateClass.CODEC, ClassRequests::onActivate);
        payloadRegistrar.playToServer(ClassPayloads.BuyClassNode.TYPE, ClassPayloads.BuyClassNode.CODEC, ClassRequests::onBuy);
        payloadRegistrar.playToServer(ClassPayloads.DeactivateClass.TYPE, ClassPayloads.DeactivateClass.CODEC, ClassRequests::onDeactivate);
        payloadRegistrar.playToClient(ClassPayloads.ClassSync.TYPE, ClassPayloads.ClassSync.CODEC, (msg, ctx) -> ClientHandlers.classes(msg));
        payloadRegistrar.playToClient(ClassPayloads.ClassTreesSync.TYPE, ClassPayloads.ClassTreesSync.CODEC,
                (msg, ctx) -> ClientHandlers.classTrees(msg));
        payloadRegistrar.playToServer(Payloads.EditorApply.TYPE, Payloads.EditorApply.CODEC, EditorSessions::onApply);
        payloadRegistrar.playToServer(Payloads.EditorStart.TYPE, Payloads.EditorStart.CODEC, EditorSessions::onStart);
        payloadRegistrar.playToServer(Payloads.EditorSwitchAccepted.TYPE, Payloads.EditorSwitchAccepted.CODEC, EditorSessions::onSwitchAccepted);
        payloadRegistrar.playToServer(Payloads.EditorGrant.TYPE, Payloads.EditorGrant.CODEC, EditorSessions::onGrant);
        payloadRegistrar.playToServer(Payloads.EditorReload.TYPE, Payloads.EditorReload.CODEC, EditorSessions::onReload);
        payloadRegistrar.playToClient(Payloads.EditorClose.TYPE, Payloads.EditorClose.CODEC, (msg, ctx) -> ClientHandlers.editorClose());
        payloadRegistrar.playToClient(Payloads.EditorOpen.TYPE, Payloads.EditorOpen.CODEC, (msg, ctx) -> ClientHandlers.editorOpen(msg));
        payloadRegistrar.playToClient(Payloads.EditorChooseStart.TYPE, Payloads.EditorChooseStart.CODEC, (msg, ctx) -> ClientHandlers.editorChooseStart());
        payloadRegistrar.playToClient(Payloads.EditorConfirmSwitch.TYPE, Payloads.EditorConfirmSwitch.CODEC, (msg, ctx) -> ClientHandlers.editorConfirmSwitch());
        payloadRegistrar.playToClient(Payloads.EditorResult.TYPE, Payloads.EditorResult.CODEC, (msg, ctx) -> ClientHandlers.editorResult(msg));
        payloadRegistrar.playToClient(Payloads.TreeViewer.TYPE, Payloads.TreeViewer.CODEC, (msg, ctx) -> ClientHandlers.viewer(msg));
        payloadRegistrar.playToClient(Payloads.LegendaryCounts.TYPE, Payloads.LegendaryCounts.CODEC, (msg, ctx) -> ClientHandlers.legendaryCounts(msg));
        payloadRegistrar.playToClient(Payloads.RageBurst.TYPE, Payloads.RageBurst.CODEC, (msg, ctx) -> ClientHandlers.rageBurst(msg));
        payloadRegistrar.playToClient(Payloads.RicochetTrail.TYPE, Payloads.RicochetTrail.CODEC, (msg, ctx) -> ClientHandlers.ricochet(msg));
        payloadRegistrar.playToClient(Payloads.Gesture.TYPE, Payloads.Gesture.CODEC, (msg, ctx) -> ClientHandlers.gesture(msg));
        payloadRegistrar.playToClient(Payloads.Stargaze.TYPE, Payloads.Stargaze.CODEC, (msg, ctx) -> ClientHandlers.stargaze());
        payloadRegistrar.playToClient(Payloads.GraphSync.TYPE, Payloads.GraphSync.CODEC, (msg, ctx) -> ClientHandlers.graph(msg));
        payloadRegistrar.playToClient(Payloads.StateSync.TYPE, Payloads.StateSync.CODEC, (msg, ctx) -> ClientHandlers.state(msg));
        payloadRegistrar.playToClient(Payloads.CommunityProgressSync.TYPE, Payloads.CommunityProgressSync.CODEC,
                (msg, ctx) -> ClientHandlers.community(msg));
        payloadRegistrar.playToClient(Payloads.TransactionResult.TYPE, Payloads.TransactionResult.CODEC, (msg, ctx) -> ClientHandlers.result(msg));
        payloadRegistrar.playToClient(Payloads.OpenScreen.TYPE, Payloads.OpenScreen.CODEC, (msg, ctx) -> ClientHandlers.open(msg));
        payloadRegistrar.playToClient(SoulPayloads.SoulSync.TYPE, SoulPayloads.SoulSync.CODEC, (msg, ctx) -> ClientHandlers.souls(msg));
        payloadRegistrar.playToClient(SoulPayloads.Bestiary.TYPE, SoulPayloads.Bestiary.CODEC, (msg, ctx) -> ClientHandlers.bestiary(msg));
        payloadRegistrar.playToClient(SoulPayloads.MarkState.TYPE, SoulPayloads.MarkState.CODEC, (msg, ctx) -> ClientHandlers.markState(msg));
        payloadRegistrar.playToClient(SoulPayloads.Roster.TYPE, SoulPayloads.Roster.CODEC, (msg, ctx) -> ClientHandlers.roster(msg));
        payloadRegistrar.playToClient(SoulPayloads.AllyLook.TYPE, SoulPayloads.AllyLook.CODEC, (msg, ctx) -> ClientHandlers.allyLook(msg));
        payloadRegistrar.playToClient(SoulPayloads.AbilityBar.TYPE, SoulPayloads.AbilityBar.CODEC, (msg, ctx) -> ClientHandlers.abilityBar(msg));
        payloadRegistrar.playToClient(SoulPayloads.AllyFocus.TYPE, SoulPayloads.AllyFocus.CODEC, (msg, ctx) -> ClientHandlers.allyFocus(msg));
        payloadRegistrar.playToClient(SoulPayloads.SoulConversion.TYPE, SoulPayloads.SoulConversion.CODEC,
                (msg, ctx) -> ClientHandlers.soulConversion(msg));
        payloadRegistrar.playToClient(SoulPayloads.BossCorpse.TYPE, SoulPayloads.BossCorpse.CODEC, (msg, ctx) -> ClientHandlers.bossCorpse(msg));
        payloadRegistrar.playToClient(SoulPayloads.AriseCinematic.TYPE, SoulPayloads.AriseCinematic.CODEC,
                (msg, ctx) -> ClientHandlers.ariseCinematic(msg));
        payloadRegistrar.playToClient(SoulPayloads.AriseEnd.TYPE, SoulPayloads.AriseEnd.CODEC, (msg, ctx) -> ClientHandlers.ariseEnd(msg));
    }
}
