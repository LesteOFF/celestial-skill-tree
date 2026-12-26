package dev.lesteoff.celestialskilltree.network;

import dev.lesteoff.celestialskilltree.client.ClientClassState;
import dev.lesteoff.celestialskilltree.client.ClientScreens;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.ClientViewers;
import dev.lesteoff.celestialskilltree.client.LegendaryHud;
import dev.lesteoff.celestialskilltree.client.PlayerGestures;
import dev.lesteoff.celestialskilltree.client.summon.AriseScene;
import dev.lesteoff.celestialskilltree.client.summon.BossCorpses;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.CorpseEcho;
import dev.lesteoff.celestialskilltree.client.editor.EditorState;
import dev.lesteoff.celestialskilltree.client.render.RageBurst;
import dev.lesteoff.celestialskilltree.client.render.RicochetTrail;

final class ClientHandlers {
    private ClientHandlers() {
    }

    static void graph(Payloads.GraphSync graphSync) {
        ClientSkillState.onGraph(graphSync);
    }

    static void state(Payloads.StateSync stateSync) {
        ClientSkillState.onState(stateSync);
    }

    static void community(Payloads.CommunityProgressSync progress) {
        ClientSkillState.onCommunityProgress(progress.community());
    }

    static void result(Payloads.TransactionResult transactionResult) {
        ClientSkillState.onResult(transactionResult);
    }

    static void legendaryCounts(Payloads.LegendaryCounts counts) {
        LegendaryHud.show(counts.textBySpecial());
    }

    static void rageBurst(Payloads.RageBurst burst) {
        RageBurst.draw(burst.center());
    }

    static void ricochet(Payloads.RicochetTrail trail) {
        RicochetTrail.draw(trail.start(), trail.end());
    }

    static void gesture(Payloads.Gesture gesture) {
        PlayerGestures.play(gesture.player(), gesture.animation());
    }

    static void stargaze() {
        ClientScreens.stargaze();
    }

    static void viewer(Payloads.TreeViewer viewer) {
        ClientViewers.set(viewer.player(), viewer.open(), viewer.sectorKey());
    }

    static void open(Payloads.OpenScreen openScreen) {
        ClientSkillState.onOpen(openScreen);
    }

    static void classes(ClassPayloads.ClassSync sync) {
        ClientClassState.onProgress(sync.progress());
    }

    static void classTrees(ClassPayloads.ClassTreesSync sync) {
        ClientClassState.onTrees(sync.trees(), sync.ascension(), sync.milestones());
    }

    static void souls(SoulPayloads.SoulSync sync) {
        ClientSouls.onSync(sync);
    }

    static void bestiary(SoulPayloads.Bestiary bestiary) {
        ClientSouls.onBestiary(bestiary);
    }

    static void markState(SoulPayloads.MarkState state) {
        ClientSouls.onMark(state);
    }

    static void roster(SoulPayloads.Roster roster) {
        ClientSouls.onRoster(roster);
    }

    static void allyLook(SoulPayloads.AllyLook look) {
        ClientSouls.onAllyLook(look);
    }

    static void abilityBar(SoulPayloads.AbilityBar bar) {
        ClientSouls.onAbilities(bar);
    }

    static void allyFocus(SoulPayloads.AllyFocus focus) {
        ClientSouls.onFocus(focus);
    }

    static void soulConversion(SoulPayloads.SoulConversion conversion) {
        CorpseEcho.start(conversion);
    }

    static void bossCorpse(SoulPayloads.BossCorpse corpse) {
        BossCorpses.accept(corpse);
    }

    static void ariseCinematic(SoulPayloads.AriseCinematic cinematic) {
        AriseScene.start(cinematic);
    }

    static void ariseEnd(SoulPayloads.AriseEnd end) {
        AriseScene.stop(end.playerId());
    }

    static void editorOpen(Payloads.EditorOpen open) {
        EditorState.onOpen(open);
    }

    static void editorChooseStart() {
        EditorState.onChooseStart();
    }

    static void editorConfirmSwitch() {
        EditorState.onConfirmSwitch();
    }

    static void editorClose() {
        EditorState.onExit();
    }

    static void editorResult(Payloads.EditorResult result) {
        EditorState.onResult(result);
    }
}
