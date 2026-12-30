package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.interactionhandling.InteractionValidatorRegistry;
import com.minecolonies.api.util.constant.TranslationConstants;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/** 플레이어가 주민의 하소연에 "그럴게요!"라고 답한 약속. 하소연의 조건이 풀리면 지킨 것으로 본다. */
public final class Promises {
    private Promises() {
    }

    /** 약속을 적고 알려 준다. 같은 사람과 같은 조건은 한 번만 적는다. */
    public static void note(ServerPlayer player, ICitizenData citizen, Component validator, Component inquiry) {
        IColony colony = citizen.getColony();
        if (colony == null) {
            return;
        }
        DynastyData data = DynastyData.get(player.server);
        String key = Citizens.key(colony);
        String condition = Net.write(validator);
        boolean known = data.promises.stream().anyMatch(p -> p.player().equals(player.getUUID()) && p.colony().equals(key)
                && p.citizen() == citizen.getId() && p.validator().equals(condition));
        if (!known) {
            data.promises.add(new DynastyData.Promise(player.getUUID(), key, citizen.getId(), condition, Net.write(inquiry)));
            data.setDirty();
        }
        player.sendSystemMessage(Whereabouts.link(data, colony, Component.translatable("message.colonydynasty.promised", citizen.getName()).withStyle(style -> style
                .withColor(ChatFormatting.GOLD).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty promises")))));
    }

    /** 이 플레이어가 한 약속들. */
    static List<DynastyData.Promise> mine(DynastyData data, ServerPlayer player) {
        return data.promises.stream().filter(p -> p.player().equals(player.getUUID())).toList();
    }

    /** 약속한 시민이 있는 곳. 엔티티가 있으면 그 자리, 없으면 마지막으로 본 자리, 그것도 없으면 정착지의 가운데다. */
    static BlockPos where(ICitizenData citizen) {
        BlockPos at = citizen.getEntity().map(LivingEntity::blockPosition).orElse(citizen.getLastPosition());
        return at != null ? at : citizen.getColony().getCenter();
    }

    /** 아직 사정이 풀리지 않았는지. 하소연은 날이 지나면 요구로 바뀌어 조건도 바뀌므로 둘을 함께 본다. 모르는 조건이면 null. */
    private static Boolean troubled(ICitizenData citizen, Component validator) {
        Predicate<ICitizenData> valid = InteractionValidatorRegistry.getStandardInteractionValidatorPredicate(validator);
        if (valid == null) {
            return null;
        }
        if (valid.test(citizen)) {
            return true;
        }
        if (!(validator.getContents() instanceof TranslatableContents text)) {
            return false;
        }
        String key = text.getKey();
        String other = key.startsWith(TranslationConstants.NO) ? TranslationConstants.DEMANDS + key.substring(TranslationConstants.NO.length())
                : key.startsWith(TranslationConstants.DEMANDS) ? TranslationConstants.NO + key.substring(TranslationConstants.DEMANDS.length()) : null;
        Predicate<ICitizenData> twin = other == null ? null : InteractionValidatorRegistry.getStandardInteractionValidatorPredicate(Component.translatable(other));
        return twin != null && twin.test(citizen);
    }

    /** 조건이 풀린 약속은 지운다. 시민이 없어진 약속도 말없이 지운다. 지켜진 것은 접속해 있는 플레이어에게 알린다. */
    public static void tick(MinecraftServer server) {
        DynastyData data = DynastyData.get(server);
        if (data.promises.isEmpty()) {
            return;
        }
        for (DynastyData.Promise promise : List.copyOf(data.promises)) {
            IColony colony = Citizens.byKey(promise.colony());
            ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(promise.citizen());
            Boolean left = citizen == null ? null : troubled(citizen, Net.read(promise.validator()));
            if (left == null) {
                data.promises.remove(promise);
                data.setDirty();
                continue;
            }
            if (!left) {
                data.promises.remove(promise);
                data.setDirty();
                ServerPlayer player = server.getPlayerList().getPlayer(promise.player());
                if (player != null) {
                    player.sendSystemMessage(Whereabouts.link(data, colony, Component.translatable("message.colonydynasty.promise_kept", citizen.getName()).withStyle(ChatFormatting.GOLD)));
                }
            }
        }
    }
}
