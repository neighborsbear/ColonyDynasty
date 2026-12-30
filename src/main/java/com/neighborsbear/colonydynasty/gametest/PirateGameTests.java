package com.neighborsbear.colonydynasty.gametest;

import com.minecolonies.api.MinecoloniesAPIProxy;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.PirateFleet;
import com.neighborsbear.colonydynasty.world.PirateRaid;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.colonyEvents.EventStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** 해적 습격의 자동 테스트. 해적선 모드 없이 돈다. */
@GameTestHolder(ColonyDynasty.MOD_ID)
@PrefixGameTestTemplate(false)
public class PirateGameTests {
    private static final String EMPTY = DynastyGameTests.EMPTY;

    /** 해적 습격 종류가 마인콜로니에 등록되어 있다. 저장된 습격을 되살리려면 이것이 있어야 한다. */
    @GameTest(template = EMPTY, batch = "worldPirates")
    public static void pirateRaidTypeIsRegistered(GameTestHelper helper) {
        if (MinecoloniesAPIProxy.getInstance().getColonyEventRegistry().get(PirateRaid.TYPE_ID) == null) {
            helper.fail("The pirate raid type is not registered with MineColonies");
        }
        helper.succeed();
    }

    /** 해적선 모드가 없으면 해적선 습격을 쓰지 않는다. 그러면 원래 습격이 온다. */
    @GameTest(template = EMPTY, batch = "worldPirates")
    public static void noPirateModNoPirateRaid(GameTestHelper helper) {
        if (ModList.get().isLoaded("notsofriendlyships")) {
            helper.succeed();
            return;
        }
        if (PirateFleet.available() || PirateRaid.wanted(helper.getLevel())) {
            helper.fail("Pirate raids are used without Not So Friendly Ships");
        }
        helper.succeed();
    }

    /** 해적선 모드가 함께 있을 때만 본다. 배가 와서 서고, 선원이 내리고, 다 잡으면 끝나고, 배가 떠난다. */
    @GameTest(template = EMPTY, timeoutTicks = 6000, batch = "worldPirateLanding")
    public static void piratesLandFromTheSea(GameTestHelper helper) {
        if (!PirateFleet.available()) {
            helper.succeed();
            return;
        }
        DynastyGameTests.Scene s = DynastyGameTests.scene(helper);
        ServerLevel level = s.level();
        IColony colony = s.colony();
        BlockPos center = colony.getCenter();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        int sea = level.getSeaLevel();
        for (int x = -3; x <= 17; x++) {
            for (int z = -5; z <= 5; z++) {
                level.setChunkForced((center.getX() >> 4) + x, (center.getZ() >> 4) + z, true);
            }
        }
        // 땅 위에 바닷가를 만든다. 가까운 쪽은 뭍이고 그 너머는 세 칸 깊이의 바다다
        for (BlockPos pos : BlockPos.betweenClosed(center.getX() + 16, sea - 4, center.getZ() - 48, center.getX() + 250, sea + 36, center.getZ() + 48)) {
            boolean shore = pos.getX() < center.getX() + 40;
            Block block = pos.getY() > sea ? Blocks.AIR : shore || pos.getY() < sea - 3 ? Blocks.STONE : Blocks.WATER;
            level.setBlock(pos, block.defaultBlockState(), 2);
        }
        PirateRaid[] raid = new PirateRaid[1];
        PirateRaid.Spot[] spot = new PirateRaid.Spot[1];
        int[] seen = new int[2];
        helper.runAfterDelay(100, () -> {
            spot[0] = PirateRaid.find(colony);
            s.check(spot[0] != null, "No place to land was found, sea level " + sea + ", center " + center);
            raid[0] = new PirateRaid(colony, spot[0], 9);
            colony.getEventManager().addEvent(raid[0]);
            raid[0].onStart();
            s.check(raid[0].getStatus() == EventStatus.PREPARING, "The ship did not set sail");
        });
        helper.onEachTick(() -> {
            if (raid[0] == null || helper.getTick() % 20 != 0) {
                return;
            }
            List<Mob> landed = raiders(level, center);
            Entity ship = ship(level, center);
            if (raid[0].getStatus() == EventStatus.PROGRESSING && seen[0] == 0 && !landed.isEmpty()) {
                seen[0] = landed.size();
                double off = ship == null ? -1 : Math.hypot(ship.getX() - spot[0].anchor().getX(), ship.getZ() - spot[0].anchor().getZ());
                ColonyDynasty.LOGGER.info("Pirates landed at tick {}: {} raiders, ship {} blocks from its anchor", helper.getTick(), landed.size(), off);
                s.check(off >= 0 && off < 12, "The ship did not reach its anchor: " + off);
                CompoundTag saved = raid[0].serializeNBT(level.registryAccess());
                s.check(saved.getInt("waiting") + saved.getInt("alive") == 9, "Some pirates were lost: " + saved);
                CompoundTag again = PirateRaid.load(colony, saved, level.registryAccess()).serializeNBT(level.registryAccess());
                s.check(again.getInt("waiting") == 9 && again.getString("status").equals("PROGRESSING"), "The raid did not survive a save: " + again);
            }
            if (seen[0] > 0) {
                seen[1] += (int) landed.stream().filter(LivingEntity::isAlive).count();
                landed.forEach(LivingEntity::kill);
            }
        });
        helper.succeedWhen(() -> {
            if (raid[0] == null || raid[0].getStatus() != EventStatus.DONE) {
                helper.fail("The raid is not over");
            }
            s.check(seen[1] == 9, "Wrong number of pirates landed: " + seen[1]);
            if (seen[0] < 100) {
                seen[0] = 100;
                raid[0].onFinish();
            }
            if (ship(level, center) != null) {
                helper.fail("The ship did not leave");
            }
            for (int x = -3; x <= 17; x++) {
                for (int z = -5; z <= 5; z++) {
                    level.setChunkForced((center.getX() >> 4) + x, (center.getZ() >> 4) + z, false);
                }
            }
            WorldGameTests.done(s);
        });
    }

    private static List<Mob> raiders(ServerLevel level, BlockPos center) {
        return level.getEntitiesOfClass(Mob.class, new AABB(center).inflate(300), mob -> mob.getTags().contains(PirateRaid.RAIDER_TAG) && mob.isAlive());
    }

    private static Entity ship(ServerLevel level, BlockPos center) {
        return level.getEntitiesOfClass(Entity.class, new AABB(center).inflate(500),
                entity -> BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("smallships") || PirateGameTests.crewed(entity)).stream().findFirst().orElse(null);
    }

    /** 다른 모드가 더한 배도 선원이 타고 있으면 배로 본다. */
    private static boolean crewed(Entity entity) {
        return entity.getPassengers().stream().anyMatch(rider -> BuiltInRegistries.ENTITY_TYPE.getKey(rider.getType()).getNamespace().equals("notsofriendlyships"));
    }
}
