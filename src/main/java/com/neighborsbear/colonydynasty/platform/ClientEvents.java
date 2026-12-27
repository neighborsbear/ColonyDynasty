package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.client.SettingsScreen;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** 클라이언트에만 있는 등록. */
final class ClientEvents {
    private ClientEvents() {
    }

    static void register(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new SettingsScreen(parent));
    }
}
