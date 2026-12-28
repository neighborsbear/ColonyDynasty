package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.Photos;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.platform.StackData;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** 사진에 찍힌 사람. 누구인지 사진에 적어 두고, 찍힌 것을 알아챈 사람은 한마디 한다. */
public final class Portraits {
    private static final String TAG = "colonydynasty_people";
    /** 사진에 찍힌 사람을 찾는 거리. */
    private static final double RANGE = 64;
    /** 화면 가운데에서 이만큼 벗어나면 우연히 찍힌 것으로 본다(코사인). */
    private static final double AIMED = 0.85;
    private static final int MOST = 8;

    /** 찍힌 사람 하나. id는 가계도의 번호이고, 아직 만나지 않은 이웃 사람도 만나면 이 번호가 된다. */
    record Sitter(UUID id, String name, Component job, String place, LivingEntity entity) {
    }

    private Portraits() {
    }

    /** 사진이 찍혔다. 플레이어가 사진을 받기 바로 전이다. */
    public static void onPhoto(ServerPlayer player, ItemStack stack) {
        Photos.Photo photo = Photos.read(stack);
        if (photo != null) {
            onPhoto(player, stack, photo);
        }
    }

    public static void onPhoto(ServerPlayer player, ItemStack stack, Photos.Photo photo) {
        List<Sitter> sitters = find(player, photo);
        if (sitters.isEmpty()) {
            return;
        }
        long today = Stories.day(player.server);
        ListTag people = new ListTag();
        for (Sitter sitter : sitters.subList(0, Math.min(MOST, sitters.size()))) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("id", sitter.id);
            tag.putString("name", sitter.name);
            tag.putString("job", Net.write(sitter.job));
            tag.putString("place", sitter.place);
            tag.putLong("day", today);
            people.add(tag);
        }
        StackData.setList(stack, TAG, people);
        sitters.stream().filter(s -> notices(player, s.entity)).findFirst().ifPresent(s -> react(player, s));
    }

    /** 사진에 적힌 사람의 번호. */
    public static List<UUID> people(ItemStack stack) {
        return StackData.getList(stack, TAG).stream().map(t -> ((CompoundTag) t).getUUID("id")).toList();
    }

    /** 사진 위에 뜨는 설명. */
    public static void describe(ItemStack stack, List<Component> lines) {
        for (Tag each : StackData.getList(stack, TAG)) {
            CompoundTag tag = (CompoundTag) each;
            lines.add(Component.translatable("text.colonydynasty.portrait", tag.getString("name"), Net.read(tag.getString("job")), tag.getString("place")).withStyle(ChatFormatting.GRAY));
        }
    }

    // ---- 누구인지 ----

    /** 기록에 이름이 있는 사람을 둘레에서 찾는다. 이름이 같으면 화면 가운데에 가까운 쪽이고, 결과도 그 차례다. */
    private static List<Sitter> find(ServerPlayer player, Photos.Photo photo) {
        List<Sitter> around = new ArrayList<>();
        for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE), e -> e instanceof Townsman || e instanceof AbstractEntityCitizen)) {
            Sitter sitter = sitter(player, entity);
            if (sitter != null) {
                around.add(sitter);
            }
        }
        around.sort(Comparator.comparingDouble(s -> -aim(player, s.entity)));
        List<Photos.Named> left = new ArrayList<>(photo.people());
        // 이웃 사람의 이름표에는 직업도 함께 적혀 있다
        return around.stream().filter(s -> left.stream().filter(n -> n.type().equals(s.entity instanceof Townsman ? "colonydynasty:townsman" : "minecolonies:citizen") && n.name().contains(s.name))
                .findFirst().map(left::remove).orElse(false)).toList();
    }

    static Sitter sitter(ServerPlayer player, LivingEntity entity) {
        WorldData data = WorldData.get(player.server);
        if (entity instanceof Townsman townsman) {
            if (townsman instanceof Enemy || townsman.land == null && townsman.job != Folk.ADVENTURER) {
                return null;
            }
            Land land = data.lands.get(townsman.land);
            Component job = Component.translatable("folk.colonydynasty." + townsman.job.key());
            if (townsman.guise != null) {
                return new Sitter(townsman.guise, Wanderers.nameOf(player.server, townsman.guise), job, land == null ? "-" : land.name, townsman);
            }
            return land == null ? null : new Sitter(land.slot(townsman.slot), Villages.nameOf(player.server, land, townsman.slot), job, land.name, townsman);
        }
        ICitizenData citizen = ((AbstractEntityCitizen) entity).getCitizenData();
        if (citizen == null) {
            return null;
        }
        Component job = citizen.getJob() == null ? Component.translatable("text.colonydynasty." + (citizen.isChild() ? "child" : "citizen"))
                : Component.translatable(citizen.getJob().getJobRegistryEntry().getTranslationKey());
        return new Sitter(Citizens.person(DynastyData.get(player.server), citizen).id, citizen.getName(), job, citizen.getColony().getName(), entity);
    }

    /** 바라보는 방향과 얼마나 가까운지. 한가운데면 1이다. */
    private static double aim(ServerPlayer player, LivingEntity entity) {
        return player.getLookAngle().dot(entity.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize());
    }

    /** 가까이서 자기를 겨눈 것을 볼 수 있었는지. 멀거나, 등 뒤거나, 우연히 함께 찍혔으면 모른다. */
    static boolean notices(ServerPlayer player, LivingEntity entity) {
        Vec3 toward = player.getEyePosition().subtract(entity.getEyePosition());
        return toward.length() <= ModConfig.photoDistance() && aim(player, entity) > AIMED && !entity.isSleeping()
                && Vec3.directionFromRotation(0, entity.getYHeadRot()).dot(toward.normalize()) > 0 && entity.hasLineOfSight(player);
    }

    // ---- 마음 ----

    private static void react(ServerPlayer player, Sitter sitter) {
        if (!ModConfig.photoReactions()) {
            return;
        }
        DynastyData data = DynastyData.get(player.server);
        Person other = meet(player, sitter.entity);
        Bond bond = SocialService.bond(data, SocialService.personOf(data, player), other);
        Bond.Snap snap = bond.snap(other.id, Stories.day(player.server), ModConfig.photoOften(), ModConfig.photoDays());
        data.setDirty();
        if (sitter.entity instanceof Townsman townsman && townsman.slot == 0 && townsman.guise == null) {
            // 통치자의 마음은 나라의 마음이 된다
            WorldData.get(player.server).lands.get(townsman.land).relation(player.getUUID()).change(Integer.signum(snap.change));
            WorldData.get(player.server).setDirty();
        }
        player.sendSystemMessage(Component.translatable("rumor.colonydynasty.said", sitter.name, SocialService.say("photo." + snap.key(), new Random(), snap.change)));
    }

    private static Person meet(ServerPlayer player, LivingEntity entity) {
        if (!(entity instanceof Townsman townsman)) {
            return Citizens.person(DynastyData.get(player.server), ((AbstractEntityCitizen) entity).getCitizenData());
        }
        return townsman.guise != null ? Wanderers.meet(player.server, townsman.guise) : Lands.meet(player.server, WorldData.get(player.server).lands.get(townsman.land), townsman.slot);
    }

    static boolean active() {
        return Photos.loaded() && ModConfig.photoReactions();
    }

    /** 사진을 찍어 달라는 말. 바라지 않으면 null. */
    static Component wish(ServerPlayer player, Bond bond, Person person) {
        return active() && bond.wishesPhoto(person.id, Stories.day(player.server)) ? Component.translatable("text.colonydynasty.photo_wish", person.name).withStyle(ChatFormatting.DARK_GREEN) : null;
    }

    /** 찍어도 되는지 물어본다. */
    static Component ask(ServerPlayer player, Bond bond, Random random) {
        boolean yes = bond.opinion >= 0;
        if (yes) {
            bond.photoLeave = Stories.day(player.server);
        }
        return SocialService.say(yes ? "photo.yes" : "photo.no", random, 0);
    }
}
