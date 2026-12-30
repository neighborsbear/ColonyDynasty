package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Life;
import com.minecolonies.api.colony.ICitizenData;
import com.neighborsbear.colonydynasty.compat.McaBridge;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Trait;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 사람마다 하나씩 정해지는 MCA 외형. 처음 필요할 때 만들고 저장한다. */
public final class Looks {
    /** MineColonies 직업에 어울리는 MCA 옷. 없는 직업은 평상복을 입는다. */
    private static final Map<String, String> OUTFITS = Map.ofEntries(
            Map.entry("builder", "minecraft:mason"), Map.entry("stonemason", "minecraft:mason"),
            Map.entry("stonesmeltery", "minecraft:mason"), Map.entry("crusher", "minecraft:mason"),
            Map.entry("concretemixer", "minecraft:mason"), Map.entry("sifter", "minecraft:mason"),
            Map.entry("deliveryman", "minecraft:cartographer"),
            Map.entry("miner", "mca:miner"), Map.entry("quarrier", "mca:miner"), Map.entry("netherworker", "mca:miner"),
            Map.entry("lumberjack", "mca:lumberjack"), Map.entry("sawmill", "mca:lumberjack"),
            Map.entry("farmer", "minecraft:farmer"), Map.entry("florist", "minecraft:farmer"),
            Map.entry("composter", "minecraft:farmer"), Map.entry("planter", "minecraft:farmer"),
            Map.entry("beekeeper", "minecraft:farmer"),
            Map.entry("fisherman", "minecraft:fisherman"),
            Map.entry("baker", "mca:baker"), Map.entry("cook", "mca:baker"), Map.entry("chef", "mca:baker"),
            Map.entry("cookassistant", "mca:baker"),
            Map.entry("shepherd", "minecraft:shepherd"), Map.entry("dyer", "minecraft:shepherd"),
            Map.entry("cowboy", "minecraft:butcher"), Map.entry("swineherder", "minecraft:butcher"),
            Map.entry("chickenherder", "minecraft:butcher"), Map.entry("rabbitherder", "minecraft:butcher"),
            Map.entry("stablemaster", "minecraft:leatherworker"),
            Map.entry("smelter", "minecraft:armorer"), Map.entry("blacksmith", "minecraft:weaponsmith"),
            Map.entry("glassblower", "minecraft:toolsmith"), Map.entry("mechanic", "minecraft:toolsmith"),
            Map.entry("fletcher", "minecraft:fletcher"),
            Map.entry("ranger", "mca:archer"), Map.entry("marksman", "mca:archer"), Map.entry("archertraining", "mca:archer"),
            Map.entry("knight", "mca:guard"), Map.entry("huscarl", "mca:guard"), Map.entry("cavalry", "mca:guard"),
            Map.entry("combattraining", "mca:guard"),
            Map.entry("student", "minecraft:librarian"), Map.entry("researcher", "minecraft:librarian"),
            Map.entry("teacher", "minecraft:librarian"),
            Map.entry("healer", "minecraft:cleric"), Map.entry("enchanter", "minecraft:cleric"),
            Map.entry("alchemist", "minecraft:cleric"), Map.entry("druid", "minecraft:cleric"),
            Map.entry("undertaker", "minecraft:cleric"));

    /** 가문의 아이가 얼마나 자랐는지: 1은 아기, 2는 어린이, 3은 다 자라 가는 아이. */
    public static final String STAGE = "colonydynastyStage";

    private Looks() {
    }

    /** 사람의 외형. 부모의 외형이 있으면 닮는다. */
    public static CompoundTag of(DynastyData data, ServerLevel level, Person person) {
        CompoundTag known = data.looks.get(person.id);
        if (known != null) {
            return known;
        }
        List<CompoundTag> parents = person.parents().map(data.looks::get).filter(p -> p != null).toList();
        CompoundTag look = McaBridge.newLook(level, person.female, parents.isEmpty() ? null : parents.get(0),
                parents.size() < 2 ? null : parents.get(1));
        data.looks.put(person.id, look);
        data.setDirty();
        return look;
    }

    /** 시민의 지금 외형. 직업이 바뀌었으면 옷을 갈아입는다. 영입 전의 방문자도 외형을 갖고, 영입되면 그대로 이어진다. */
    public static CompoundTag of(DynastyData data, ServerLevel level, ICitizenData citizen) {
        PersonHolder holder = (PersonHolder) citizen;
        if (holder.colonydynasty$getPerson() == null) {
            holder.colonydynasty$setPerson(UUID.randomUUID());
            citizen.markDirty(0);
        }
        UUID id = holder.colonydynasty$getPerson();
        Person person = data.state.person(id);
        CompoundTag look = person != null ? of(data, level, person)
                : data.looks.computeIfAbsent(id, k -> McaBridge.newLook(level, citizen.isFemale(), null, null));
        CompoundTag dressed = McaBridge.dress(look, citizen.isFemale(), outfit(person, citizen));
        if (dressed != look) {
            data.looks.put(id, dressed);
            data.setDirty();
        }
        if (citizen.isChild() && person != null && person.house != null) {
            // 저장하는 외형에는 적지 않는다
            dressed = dressed.copy();
            dressed.putInt(STAGE, stage(person));
        }
        return dressed;
    }

    /** 아이의 단계: 1은 아기, 2는 어린이, 3은 청소년 쪽이다. */
    public static int stage(Person person) {
        return person.youth == null ? 1 : person.youth.time < Math.max(1, ModConfig.youthDays()) * Life.DAY / 2 ? 2 : 3;
    }

    /** MCA의 특성과 이 모드의 특성. */
    public static Set<Trait> traits(DynastyData data, Person person) {
        CompoundTag look = person == null ? null : data.looks.get(person.id);
        Set<Trait> traits = EnumSet.noneOf(Trait.class);
        if (look != null) {
            Set<String> names = McaBridge.traits(look);
            Arrays.stream(Trait.values()).filter(trait -> trait.kind == Trait.Kind.MCA && names.contains(trait.key())).forEach(traits::add);
        }
        if (person != null) {
            traits.addAll(person.traits());
        }
        // 치료된 사람에게는 불임이 보이지 않고, 치료했다는 흔적이 남는다. 체질은 MCA 외형에 그대로 있어 자식에게 이어진다
        if (person != null && person.cured && traits.remove(Trait.INFERTILE)) {
            traits.add(Trait.TREATED);
        }
        return traits;
    }

    /** 외형이 없으면 만들고, 그 옷으로 갈아입힌다. 이미 그 옷이면 look을 그대로 돌려준다. */
    static CompoundTag dress(ServerLevel level, CompoundTag look, boolean female, String outfit) {
        return McaBridge.dress(look == null ? McaBridge.newLook(level, female, null, null) : look, female, outfit);
    }

    private static String outfit(Person person, ICitizenData citizen) {
        if (citizen.isChild()) {
            return "mca:child";
        }
        if (person != null && person.service != null) {
            return McaBridge.OWN + person.service.key();
        }
        String job = citizen.getJob() == null ? "" : citizen.getJob().getJobRegistryEntry().getKey().getPath();
        return OUTFITS.getOrDefault(job, "minecraft:none");
    }

    /** 플레이어가 MCA에서 정한 모습을 그 사람의 외형으로 삼는다. 아이가 이 모습을 닮는다. */
    public static void adopt(DynastyData data, ServerPlayer player, Person person) {
        CompoundTag look = McaBridge.playerLook(player);
        if (look != null) {
            look = look.copy();
            // 시민이 되었을 때 이름표가 겹치지 않게 한다
            look.putString("villagerName", "");
            look.remove("CustomName");
            McaBridge.setAge(look, 0);
            data.looks.put(person.id, look);
            data.setDirty();
        }
    }
}
