package com.neighborsbear.colonydynasty.mixin.client;

import com.ldtteam.blockui.PaneBuilders;
import com.ldtteam.blockui.controls.ButtonImage;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IVisitorViewData;
import com.minecolonies.core.client.gui.AbstractWindowSkeleton;
import com.minecolonies.core.client.gui.citizen.AbstractWindowCitizen;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.client.ClientViews;
import com.neighborsbear.colonydynasty.client.SealPane;
import com.neighborsbear.colonydynasty.platform.Ids;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 시민 창의 왼쪽 맨 위에 대화 탭을 더하고, 가족 탭을 이 모드의 가계도로 바꾼다. */
@Mixin(value = AbstractWindowCitizen.class, remap = false)
public abstract class AbstractWindowCitizenMixin extends AbstractWindowSkeleton {
    private AbstractWindowCitizenMixin(ResourceLocation resource) {
        super(resource);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void colonydynasty$addTab(ICitizenDataView citizen, ResourceLocation ui, CallbackInfo callback) {
        if (citizen instanceof IVisitorViewData) {
            return;
        }
        ButtonImage tab = colonydynasty$button("colonydynastyTab", Ids.of("minecolonies", "textures/gui/modules/tab_left_side2.png"), 0, 8, 32, 26);
        ButtonImage icon = colonydynasty$button("colonydynastyIcon", Ids.of(ColonyDynasty.MOD_ID, "textures/gui/talk.png"), 7, 13, 16, 16);
        // 종이보다 먼저 그려서 다른 탭처럼 종이 밑에서 나온 것으로 보이게 한다
        addChild(tab, 0);
        addChild(icon, 1);
        registerButton("colonydynastyTab", () -> ClientViews.askCitizen(citizen.getColonyId(), citizen.getId()));
        registerButton("colonydynastyIcon", () -> ClientViews.askCitizen(citizen.getColonyId(), citizen.getId()));
        // 가족 탭은 이 모드의 가계도를 연다
        registerButton("familyTab", () -> ClientViews.askFamily(citizen.getColonyId(), citizen.getId()));
        registerButton("familyIcon", () -> ClientViews.askFamily(citizen.getColonyId(), citizen.getId()));
        PaneBuilders.tooltipBuilder().hoverPane(icon).build().setText(Component.translatable("gui.colonydynasty.talk"));
        // 창의 오른쪽 아래, 붉은 밀랍이 그려진 자리에 시민의 집단 인장을 찍는다. 서버에 인장을 물어 둔다
        SealPane seal = new SealPane(citizen.getColonyId(), citizen.getId());
        // 첫 인장(36칸)이 x 167~203, y 201~237에 놓이게 한다. 붉은 밀랍(170,204, 30칸)의 가운데와 맞춘다
        seal.setPosition(203 - seal.getWidth(), 201);

        addChild(seal);
        ClientViews.askSeal(citizen.getColonyId(), citizen.getId());
    }

    private static ButtonImage colonydynasty$button(String id, ResourceLocation image, int x, int y, int width, int height) {
        ButtonImage button = new ButtonImage();
        button.setID(id);
        button.setImage(image, false);
        button.setSize(width, height);
        button.setPosition(x, y);
        return button;
    }
}
