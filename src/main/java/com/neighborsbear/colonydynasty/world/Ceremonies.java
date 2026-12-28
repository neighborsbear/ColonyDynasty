package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.ModEntities;
import com.minecolonies.core.entity.other.SittingEntity;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;

/** 옥좌에 앉는 일과 대관식. */
public final class Ceremonies {
    private static final int PRESTIGE = 25;

    private Ceremonies() {
    }

    /** 옥좌에 앉는다. 왕관을 쓴 왕이 처음 앉으면 대관식이 된다. */
    public static void sit(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        if (player.isPassenger() || SittingEntity.isSittingPosOccupied(pos, level)) {
            return;
        }
        if (ModEntities.SITTINGENTITY.create(level) instanceof SittingEntity seat) {
            seat.setPos(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5);
            seat.setMaxLifeTime(20 * 60 * 20);
            seat.setSittingPos(pos);
            level.addFreshEntity(seat);
            player.startRiding(seat, true);
        }
        crown(player, pos);
    }

    /** 왕관을 쓴 왕이고 아직 대관식을 하지 않았으면 대관식을 연다. 열었으면 true. */
    public static boolean crown(ServerPlayer player, BlockPos pos) {
        IColony colony = Citizens.at(player.serverLevel(), pos);
        DynastyData data = DynastyData.get(player.server);
        House throne = colony == null ? null : data.state.houseOf(Citizens.key(colony));
        Person person = data.played(player.getUUID());
        if (throne == null || person == null || !Realm.isKing(player, colony) || person.id.equals(throne.anointed)
                || !player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.CROWN.get())) {
            return false;
        }
        throne.anointed = person.id;
        DynastyService.addPrestige(colony, data, throne, PRESTIGE);
        colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild())
                .forEach(c -> SocialService.bond(data, person, Citizens.person(data, c)).change(8));
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5, 120, 1.5, 1, 1.5, 0.3);
        level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2, 1);
        level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 2, 1);
        Body.title(player, Component.translatable("message.colonydynasty.coronation"), Component.literal(person.name));
        Stories.tell(player.server, "coronation", colony.getName(), person.name, throne.name);
        DynastyService.announce(colony, Component.translatable("story.colonydynasty.coronation", colony.getName(), person.name, throne.name).withStyle(ChatFormatting.GOLD));
        return true;
    }
}
