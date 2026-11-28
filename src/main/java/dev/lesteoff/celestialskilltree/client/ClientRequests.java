package dev.lesteoff.celestialskilltree.client;

import net.minecraft.client.Minecraft;
import dev.lesteoff.celestialskilltree.network.NetworkSetup;

import java.util.UUID;

public final class ClientRequests {
    private ClientRequests() {
    }

    public static void send(Object payload) {
        if (Minecraft.getInstance().getConnection() != null) {
            NetworkSetup.sendToServer(payload);
        }
    }

    public static UUID newRequest() {
        UUID requestId = UUID.randomUUID();
        ClientSkillState.markInFlight(requestId);
        return requestId;
    }
}
