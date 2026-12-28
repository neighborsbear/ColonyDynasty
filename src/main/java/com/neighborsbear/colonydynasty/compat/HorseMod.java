package com.neighborsbear.colonydynasty.compat;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.fml.ModList;

import java.util.List;

/** Icy's Better Horses는 없어도 된다. 그 땅에 사는 품종만 이름으로 물어본다. */
public final class HorseMod {
    private static final String ID = "icys_better_horses";
    private static final String HOME = "icy.betterhorses.net.";
    private static final List<String> UNDEAD = List.of("skeleton", "zombie", "stray", "sculk", "husk", "drowned");
    private static boolean broken;

    public enum Kind {
        HORSE, DONKEY, MULE
    }

    private HorseMod() {
    }

    public static boolean loaded() {
        return ModList.get().isLoaded(ID) && !broken;
    }

    private static String breed(Entity horse) {
        ResourceLocation id = EntityType.getKey(horse.getType());
        return id.getNamespace().equals("icys-better-horses") ? id.getPath() : "";
    }

    /** 그 모드의 당나귀나 노새인지. 그 모드에서는 이들도 바닐라 Horse의 한 종류다. */
    public static boolean donkey(Entity horse) {
        String breed = breed(horse);
        return breed.endsWith("_donkey") || breed.endsWith("_mule");
    }

    /** 그 모드의 죽지 않는 말인지. */
    public static boolean undead(Entity horse) {
        String breed = breed(horse);
        return UNDEAD.stream().anyMatch(kind -> breed.endsWith(kind + "_horse"));
    }

    /** 이 땅의 기후에 사는 품종. 그 모드가 없거나 물어볼 수 없으면 null. */
    public static EntityType<?> breed(ServerLevel level, BlockPos pos, Kind kind, RandomSource random) {
        if (!loaded()) {
            return null;
        }
        try {
            Class<?> entities = Class.forName(HOME + "ModEntities");
            if (kind == Kind.MULE) {
                List<?> mules = (List<?>) entities.getField("MULES").get(null);
                return (EntityType<?>) mules.get(random.nextInt(mules.size()));
            }
            Class<?> breeds = Class.forName(HOME + "HorseBreed");
            Object breed = breeds.getMethod(kind == Kind.DONKEY ? "pickDonkey" : "pickForBiome", Holder.class, RandomSource.class).invoke(null, level.getBiome(pos), random);
            if (breed == null) {
                breed = breeds.getMethod("anySpawning", RandomSource.class).invoke(null, random);
            }
            Object key = Class.forName(HOME + "registry.BhBreeds").getMethod("keyOf", breeds).invoke(null, breed);
            return (EntityType<?>) entities.getMethod("forBreed", ResourceKey.class).invoke(null, key);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            // 그 모드의 모양이 바뀌었다. 말 상인만 쉬고 게임은 계속되어야 한다
            broken = true;
            ColonyDynasty.LOGGER.error("Could not ask Icy's Better Horses for a breed. Horse traders stay closed", error);
            return null;
        }
    }
}
