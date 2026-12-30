package com.neighborsbear.colonydynasty.compat;

import net.minecraft.nbt.Tag;
import com.neighborsbear.colonydynasty.platform.Net;
import forge.net.conczin.mca.entity.ai.relationship.AgeState;
import forge.net.conczin.mca.Config;
import forge.net.conczin.mca.block.TombstoneBlock;
import forge.net.conczin.mca.entity.EntitiesMCA;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.Genetics;
import forge.net.conczin.mca.entity.ai.Traits;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import forge.net.conczin.mca.cobalt.network.NetworkHandler;
import forge.net.conczin.mca.network.s2c.PlayerDataMessage;
import forge.net.conczin.mca.resources.ClothingList;
import forge.net.conczin.mca.server.world.data.GraveyardManager;
import forge.net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 서버에서 MCA의 외형 데이터를 다룬다. MCA의 패키지 이름이 마인크래프트 버전마다 달라서 여기 모아 둔다. */
public final class McaBridge {
    /** 지금 입은 옷이 어느 직업의 것인지 외형 데이터에 적어 두는 이름. */
    private static final String OUTFIT = "colonydynastyOutfit";

    /** 이 모드가 가진 옷의 앞머리. */
    public static final String OWN = "colonydynasty:";

    /** 묘비를 찾는 거리. */
    private static final int TOMBS = 200;

    private McaBridge() {
    }

    /** 월드에 넣지 않고 외형을 계산하는 데만 쓰는 주민. */
    private static VillagerEntityMCA model(ServerLevel level, boolean female) {
        VillagerEntityMCA villager = Objects.requireNonNull(EntitiesMCA.MALE_VILLAGER.get().create(level));
        villager.getGenetics().setGender(female ? Gender.FEMALE : Gender.MALE);
        return villager;
    }

    private static VillagerEntityMCA model(ServerLevel level, CompoundTag look) {
        VillagerEntityMCA villager = Objects.requireNonNull(EntitiesMCA.MALE_VILLAGER.get().create(level));
        villager.readNbtForConversion(look);
        return villager;
    }

    /** 새 외형을 만든다. 부모의 외형을 알면 유전자를 섞는다. */
    public static CompoundTag newLook(ServerLevel level, boolean female, CompoundTag parentA, CompoundTag parentB) {
        VillagerEntityMCA villager = model(level, female);
        villager.initialize(MobSpawnType.EVENT);
        if (parentA != null || parentB != null) {
            // 한쪽만 알면 다른 쪽은 방금 만든 무작위 유전자다
            VillagerEntityMCA stranger = model(level, villager.toNbtForConversion());
            VillagerEntityMCA a = parentA == null ? stranger : model(level, parentA);
            VillagerEntityMCA b = parentB == null ? stranger : model(level, parentB);
            villager.getGenetics().combine(a.getGenetics(), b.getGenetics());
            villager.getTraits().inherit(a.getTraits());
            villager.getTraits().inherit(b.getTraits());
        }
        // 이 세계에 어울리지 않는 장난 특성이다
        villager.getTraits().removeTrait(Traits.SIRBEN);
        villager.setAge(0);
        CompoundTag look = villager.toNbtForConversion();
        // 이름은 시민의 것을 쓴다. 남겨 두면 MCA가 이름표를 하나 더 그린다
        look.putString("villagerName", "");
        return look;
    }

    /** 외형에 적힌 특성의 이름. */
    public static Set<String> traits(CompoundTag look) {
        CompoundTag traits = look.getCompound("Traits");
        return traits.getAllKeys().stream().filter(traits::getBoolean).map(key -> key.substring(key.indexOf(':') + 1)).collect(Collectors.toSet());
    }

    /** 특성을 하나 더한 외형. */
    public static CompoundTag withTrait(ServerLevel level, CompoundTag look, String trait) {
        VillagerEntityMCA villager = model(level, look);
        villager.getTraits().addTrait(Traits.get(trait).orElseThrow());
        CompoundTag changed = look.copy();
        changed.put("Traits", villager.toNbtForConversion().getCompound("Traits"));
        return changed;
    }

    /** 직업에 맞는 옷으로 갈아입힌다. 이미 그 옷이면 look을 그대로 돌려준다. */
    public static CompoundTag dress(CompoundTag look, boolean female, String profession) {
        if (look.getString(OUTFIT).equals(profession)) {
            return look;
        }
        CompoundTag dressed = look.copy();
        dressed.putString("Clothes", profession.startsWith(OWN) ? OWN + "skins/clothing/normal/" + profession.substring(OWN.length()) + ".png"
                : ClothingList.getInstance().getPool(female ? Gender.FEMALE : Gender.MALE, profession).pickOne());
        dressed.putString(OUTFIT, profession);
        return dressed;
    }

    /** 둘레에 있는, 아직 아무도 없는 묘비. */
    public static List<BlockPos> emptyTombs(ServerLevel level, BlockPos near) {
        return GraveyardManager.get(level).findAll(new AABB(near).inflate(TOMBS), true, false).stream()
                .filter(pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof TombstoneBlock.Data tomb && !tomb.hasEntity()).toList();
    }

    /** 그 사람의 이름이 새겨진 묘비인지. */
    public static boolean isTomb(ServerLevel level, BlockPos pos, String name) {
        return level.getBlockEntity(pos) instanceof TombstoneBlock.Data tomb && String.valueOf(tomb.getEntityName()).contains(name);
    }

    /** 묘비에 이름을 새긴다. */
    public static void bury(ServerLevel level, BlockPos pos, CompoundTag look, UUID id, String name) {
        CompoundTag named = look.copy();
        named.putString("villagerName", name);
        VillagerEntityMCA villager = model(level, named);
        villager.setUUID(id);
        villager.setCustomName(Component.literal(name));
        if (level.getBlockEntity(pos) instanceof TombstoneBlock.Data tomb) {
            tomb.setEntity(villager);
        }
    }

    /** 플레이어가 MCA에서 정한 외형. 정하지 않았으면 null. */
    public static CompoundTag playerLook(ServerPlayer player) {
        PlayerSaveData data = PlayerSaveData.get(player);
        return data.isEntityDataSet() ? data.getEntityData() : null;
    }

    /** 외형에 적힌 플레이어의 이름. MCA의 화면은 CustomName에 적는다. 없으면 빈 글이다. */
    public static String chosenName(CompoundTag look) {
        if (look == null) {
            return "";
        }
        if (look.contains("CustomName", Tag.TAG_STRING)) {
            try {
                String name = Net.read(look.getString("CustomName")).getString().trim();
                if (!name.isEmpty()) {
                    return name;
                }
            } catch (RuntimeException broken) {
                // 읽을 수 없는 이름은 없는 것으로 본다
            }
        }
        return look.getString("villagerName");
    }

    /** 플레이어가 MCA의 첫 화면에서 적은 이름. 적지 않았으면 계정 이름이다. */
    public static String playerName(ServerPlayer player) {
        String chosen = chosenName(playerLook(player));
        return chosen.isEmpty() ? player.getGameProfile().getName() : chosen;
    }

    /** 플레이어가 MCA에서 정한 성별. 정하지 않았으면 남성으로 본다. */
    public static boolean isFemale(ServerPlayer player) {
        CompoundTag look = playerLook(player);
        return look != null && Genetics.readGender(look) == Gender.FEMALE;
    }

    /** MCA가 마을에 들어가거나 가족이 생길 때마다 주는 책을 끈다. */
    public static void keepBooks(boolean give) {
        Config.getInstance().giveAdvancementBooks = give;
    }

    /** 자란 정도에 맞는 MCA의 나이. 어른이면 0이고, 아이는 MCA가 나이 사이를 이어서 키를 정하도록 조금씩 달라진다. */
    private static int age(double grown) {
        return grown >= 1 ? 0 : Math.min(-1, (int) (-AgeState.getMaxAge() * (1 - grown)) + 1);
    }

    /** 플레이어가 MCA의 모습이고 자란 정도에 맞게 보이는지. */
    public static boolean shown(ServerPlayer player, double grown) {
        PlayerSaveData data = PlayerSaveData.get(player);
        if (!data.isEntityDataSet()) {
            return false;
        }
        CompoundTag look = data.getEntityData();
        int age = age(grown);
        return look.getInt("PlayerModel") == 0 && look.getInt("Age") == age && look.getInt("AgeState") == AgeState.byCurrentAge(age).ordinal();
    }

    /** 나이 표시를 한꺼번에 쓴다. AgeState와 GrowthAmount가 남으면 아기 몸이 어른으로 보인다. */
    public static void setAge(CompoundTag tag, int age) {
        tag.putInt("Age", age);
        tag.putInt("GrowthAmount", age);
        tag.putInt("AgeState", AgeState.byCurrentAge(age).ordinal());
    }

    /** 플레이어를 이 외형으로 보이게 한다. look이 null이면 지금 외형을 그대로 쓴다. grown은 자란 정도(1이면 어른)다. */
    public static void wear(ServerPlayer player, CompoundTag look, double grown) {
        PlayerSaveData data = PlayerSaveData.get(player);
        CompoundTag merged = data.getEntityData();
        if (look != null) {
            // 앞서 살던 사람의 특성이 남지 않게 한다. 이름은 플레이어가 정한 것이라 빈 이름으로 덮지 않는다
            String chosen = merged.getString("villagerName");
            merged.remove("Traits");
            merged.merge(look);
            if (look.getString("villagerName").isEmpty() && !chosen.isEmpty()) {
                merged.putString("villagerName", chosen);
            }
        }
        setAge(merged, age(grown));
        merged.putInt("PlayerModel", 0);
        data.setEntityData(merged);
        data.setEntityDataSet(true);
        player.server.getPlayerList().getPlayers().forEach(p -> NetworkHandler.sendToPlayer(new PlayerDataMessage(player.getUUID(), merged), p));
    }
}
