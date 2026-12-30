package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.entity.other.SittingEntity;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.platform.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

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
        ThroneSeat seat = ModEntities.THRONE_SEAT.get().create(level);
        if (seat != null && level.getBlockState(pos).hasProperty(HorizontalDirectionalBlock.FACING)) {
            Direction facing = level.getBlockState(pos).getValue(HorizontalDirectionalBlock.FACING);
            seat.moveTo(pos.getX() + 0.5 - facing.getStepX() * ThroneSeat.BACK, pos.getY() + ThroneSeat.HEIGHT, pos.getZ() + 0.5 - facing.getStepZ() * ThroneSeat.BACK, facing.toYRot(), 0);
            seat.setMaxLifeTime(20 * 60 * 20);
            seat.setSittingPos(pos);
            level.addFreshEntity(seat);
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), facing.toYRot(), 5);
            player.startRiding(seat, true);
        }
        crown(player, pos);
    }

    /** 왕관을 쓴 왕이고 아직 대관식을 하지 않았으면 대관식을 연다. 열었으면 true. */
    public static boolean crown(ServerPlayer player, BlockPos pos) {
        IColony colony = Citizens.at(player.serverLevel(), pos);
        DynastyData data = DynastyData.get(player.server);
        if (colony == null) {
            return crownInLand(player, pos, data);
        }
        House throne = data.state.houseOf(Citizens.key(colony));
        Person person = data.played(player.getUUID());
        if (throne == null || person == null || !Realm.isKing(player, colony) || person.id.equals(throne.anointed)
                || !player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.CROWN.get())) {
            return false;
        }
        throne.anointed = person.id;
        DynastyService.addPrestige(colony, data, throne, PRESTIGE);
        person.impress(6);
        colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild())
                .forEach(c -> SocialService.bond(data, person, Citizens.person(data, c)).change(8, "reason.colonydynasty.crown"));
        celebrate(player, pos, person);
        Stories.tell(player.server, "coronation", colony.getName(), person.name, throne.name);
        DynastyService.announce(colony, Component.translatable("story.colonydynasty.coronation", colony.getName(), person.name, throne.name).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** 정착지가 없는 왕은 다스리는 마을에 옥좌를 놓고 왕관을 쓴다. */
    private static boolean crownInLand(ServerPlayer player, BlockPos pos, DynastyData data) {
        WorldData world = WorldData.get(player.server);
        Land land = Lands.at(world, player.serverLevel(), pos, Lands.RADIUS);
        Person person = SocialService.personOf(data, player);
        if (land == null || land.ruined || land.tributary || !player.getUUID().equals(land.owner) || !Nations.colonies(player.server, player.getUUID()).isEmpty()
                || world.lands.values().stream().anyMatch(l -> person.id.equals(l.crowned)) || !player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.CROWN.get())) {
            return false;
        }
        land.crowned = person.id;
        Nations.lands(world, player.getUUID()).forEach(l -> {
            l.relation(player.getUUID()).change(PRESTIGE);
            l.met.keySet().stream().map(data.state::person).filter(p -> p != null && p.alive).forEach(p -> SocialService.bond(data, person, p).change(8, "reason.colonydynasty.crown"));
        });
        world.setDirty();
        data.setDirty();
        celebrate(player, pos, person);
        Stories.tell(player.server, "coronation_land", land.name, person.name);
        player.serverLevel().getPlayers(p -> p.distanceToSqr(player) < 128 * 128).forEach(p -> p.sendSystemMessage(Component.translatable("story.colonydynasty.coronation_land", land.name, person.name).withStyle(ChatFormatting.GOLD)));
        return true;
    }

    private static void celebrate(ServerPlayer player, BlockPos pos, Person person) {
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5, 120, 1.5, 1, 1.5, 0.3);
        level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2, 1);
        level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 2, 1);
        Body.title(player, Component.translatable("message.colonydynasty.coronation"), Component.literal(person.name));
    }
}
