package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.client.SettingsScreen;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

/** 클라이언트에만 있는 등록. */
final class ClientEvents {
    private ClientEvents() {
    }

    static void register() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new SettingsScreen(parent)));
    }
}
