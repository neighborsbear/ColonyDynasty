package com.neighborsbear.colonydynasty.mixin;

import com.minecolonies.core.network.messages.server.CreateColonyMessage;
import com.neighborsbear.colonydynasty.world.Realm;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 설정으로 막아 두면 플레이어가 마을 회관에서 정착지를 세우지 못한다. 관리자 명령은 그대로 둔다. */
@Mixin(value = CreateColonyMessage.class, remap = false)
public abstract class CreateColonyMixin {
    @Inject(method = "onExecute", at = @At(value = "INVOKE", target = "Lcom/minecolonies/api/colony/IColonyManager;createColony"), cancellable = true, remap = false)
    private void colonydynasty$mayFound(IPayloadContext context, ServerPlayer player, CallbackInfo callback) {
        if (!Realm.mayFound(player)) {
            callback.cancel();
        }
    }
}
