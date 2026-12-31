package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.client.SiegeRenderer;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.client.AbilityButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.client.event.ScreenEvent;
import com.mojang.blaze3d.platform.InputConstants;
import com.neighborsbear.colonydynasty.client.ClientViews;
import com.neighborsbear.colonydynasty.client.CommandScreen;
import com.neighborsbear.colonydynasty.client.FolkRenderer;
import com.neighborsbear.colonydynasty.client.SettingsScreen;
import com.neighborsbear.colonydynasty.client.SignetTip;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.LlamaRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import org.lwjgl.glfw.GLFW;

/** 클라이언트에만 있는 등록. */
final class ClientEvents {
    private static final KeyMapping BOARD = new KeyMapping("key.colonydynasty.board", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.colonydynasty");

    private ClientEvents() {
    }

    static void register(IEventBus modBus) {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new SettingsScreen(parent)));
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(BOARD);
            event.register(CommandScreen.KEY);
        });
        // 인장은 바탕 색과 맨 위 문양 색으로 칠한다
        modBus.addListener((RegisterColorHandlersEvent.Item event) -> event.register((stack, layer) -> SignetItem.tint(stack, layer), ModItems.signet()));
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent event) -> event.register(SignetItem.Tip.class, SignetTip::new));
        modBus.addListener((RegisterColorHandlersEvent.Item event) -> event.register((stack, layer) -> SealedLetterItem.tint(stack, layer), ModItems.sealedLetter()));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(ModEntities.TOWNSMAN.get(), FolkRenderer::new);
            event.registerEntityRenderer(ModEntities.SOLDIER.get(), FolkRenderer::new);
            event.registerEntityRenderer(ModEntities.TROOPER.get(), FolkRenderer::new);
            event.registerEntityRenderer(ModEntities.PACK_LLAMA.get(), context -> new LlamaRenderer(context, ModelLayers.LLAMA));
            event.registerEntityRenderer(ModEntities.THRONE_SEAT.get(), NoopRenderer::new);
            event.registerEntityRenderer(ModEntities.HURL.get(), ThrownItemRenderer::new);
            // 공성 무기와 돌의 모양은 다음 조각에서 그린다
            event.registerEntityRenderer(ModEntities.SIEGE_RAM.get(), context -> new SiegeRenderer(context, Engine.RAM));
            event.registerEntityRenderer(ModEntities.SIEGE_CATAPULT.get(), context -> new SiegeRenderer(context, Engine.CATAPULT));
            event.registerEntityRenderer(ModEntities.SIEGE_TOWER.get(), context -> new SiegeRenderer(context, Engine.TOWER));
            event.registerEntityRenderer(ModEntities.SIEGE_LADDER.get(), context -> new SiegeRenderer(context, Engine.LADDER));
            event.registerEntityRenderer(ModEntities.SIEGE_STONE.get(), context -> new ThrownItemRenderer<>(context, 2.5F, false));
            event.registerEntityRenderer(ModEntities.TRADE_SHIP.get(), context -> new BoatRenderer(context, true));
        });
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> {
            if (event.getScreen() instanceof InventoryScreen || event.getScreen() instanceof CreativeModeInventoryScreen) {
                event.addListener(new AbilityButton((AbstractContainerScreen<?>) event.getScreen()));
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            while (event.phase == TickEvent.Phase.END && BOARD.consumeClick()) {
                if (Minecraft.getInstance().player != null) {
                    ClientViews.askBoard("realm");
                }
            }
            while (event.phase == TickEvent.Phase.END && CommandScreen.KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null) {
                    ClientViews.askCommand();
                }
            }
        });
        // 지휘 화면에서는 단추를 가리는 체력, 물건 칸, 조준점을 그리지 않는다. 싸움 막대와 채팅은 남긴다
        MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Pre event) -> {
            if (Minecraft.getInstance().screen instanceof CommandScreen && !event.getOverlay().id().equals(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id()) && !event.getOverlay().id().equals(VanillaGuiOverlay.CHAT_PANEL.id())) {
                event.setCanceled(true);
            }
        });
        // 지휘 화면에서는 손을 그리지 않는다
        MinecraftForge.EVENT_BUS.addListener((RenderHandEvent event) -> {
            if (Minecraft.getInstance().screen instanceof CommandScreen) {
                event.setCanceled(true);
            }
        });
    }
}
