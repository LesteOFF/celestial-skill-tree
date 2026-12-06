package dev.lesteoff.celestialskilltree.network;

import dev.lesteoff.celestialskilltree.client.ClientClassState;
import dev.lesteoff.celestialskilltree.client.ClientScreens;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.ClientViewers;
import dev.lesteoff.celestialskilltree.client.PlayerGestures;
import dev.lesteoff.celestialskilltree.client.summon.AriseScene;
import dev.lesteoff.celestialskilltree.client.summon.BossCorpses;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.CorpseEcho;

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

    static void extractionPrompt(SoulPayloads.ExtractionPrompt prompt) {
        ClientSouls.onPrompt(prompt);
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
}
