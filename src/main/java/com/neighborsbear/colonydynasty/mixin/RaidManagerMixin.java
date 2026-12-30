package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.api.colony.colonyEvents.IColonyEvent;
import com.minecolonies.api.colony.managers.interfaces.IEventManager;
import com.minecolonies.api.colony.managers.interfaces.IRaiderManager.RaidSettings;
import com.minecolonies.api.util.constant.ColonyConstants;
import com.minecolonies.core.colony.Colony;
import com.minecolonies.core.colony.events.raid.RaidManager;
import com.neighborsbear.colonydynasty.world.PirateRaid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 마을이 정한 습격 중 일부를 해적선 습격으로 바꾼다. 명령으로 고른 습격은 그대로 둔다. */
@Mixin(value = RaidManager.class, remap = false)
public abstract class RaidManagerMixin {
    @Shadow
    private Colony colony;

    @Shadow
    public abstract RaidManager.RaidHistory getLastRaid();

    /** 이번 습격이 마을이 고른 것인지. 나중에 자리를 바꾸며 설정이 바뀌므로 처음에 적어 둔다. */
    @Unique
    private boolean colonydynasty$fresh;

    @Inject(method = "raiderEvent", at = @At("HEAD"))
    private void colonydynasty$remember(RaidSettings raidSettings, CallbackInfoReturnable<?> cir) {
        colonydynasty$fresh = raidSettings.raidType() == null && raidSettings.location() == null;
    }

    /** 무리마다 한 번씩 지나가는 곳. 해적선 습격이면 그것을 넣는다. */
    @Redirect(method = "raiderEvent", at = @At(value = "INVOKE", target = "Lcom/minecolonies/api/colony/managers/interfaces/IEventManager;addEvent(Lcom/minecolonies/api/colony/colonyEvents/IColonyEvent;)V"))
    private void colonydynasty$addEvent(IEventManager manager, IColonyEvent event) {
        manager.addEvent(colonydynasty$pirates(event));
    }

    private IColonyEvent colonydynasty$pirates(IColonyEvent event) {
        if (!colonydynasty$fresh || !PirateRaid.wanted(colony.getWorld()) || getLastRaid() == null) {
            return event;
        }
        // 무리 수는 나눠서 쓰는 수와 같게 본다. 나눌 수 없으면 바꾸지 않는다.
        int total = getLastRaid().raiderAmount;
        int groups = Math.max(1, total / ColonyConstants.BIG_HORDE_SIZE);
        int amount = (int) Math.ceil((float) total / groups);
        PirateRaid.Spot spot = PirateRaid.find(colony);
        if (amount <= 0 || spot == null) {
            return event;
        }
        return new PirateRaid(colony, spot, amount);
    }
}
