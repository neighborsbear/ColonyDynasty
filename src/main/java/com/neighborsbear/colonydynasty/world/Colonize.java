package com.neighborsbear.colonydynasty.world;

import net.minecraft.core.registries.BuiltInRegistries;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import java.util.Set;
import com.ldtteam.structurize.util.BlockInfo;
import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.platform.Blueprints;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 다 자란 이웃을 마인콜로니 정착지로 바꾼다. 사람과 이름과 건물은 그대로 남고, 그 뒤로는 마인콜로니 정착지로 직접 다스린다.
 * 건물은 도면대로 다시 놓고, 집이 있는 건물은 마인콜로니의 건물로 등록한다.
 */
final class Colonize {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final String FALLBACK_PACK = "Medieval Oak";
    /** 도면에만 있는 마인콜로니의 표시. */
    private static final Set<String> MARKS = Set.of("blockwaypoint", "blockconstructiontape");
    private static final String HALL = "hall";
    /** 사람을 찾을 때 볼 가문의 자리(slot) 수. */
    private static final int SLOTS = 40;
    /** 정착지에 데려오는 사람 수의 바닥. 인구가 적어도 이만큼은 온다. */
    private static final int MIN_CREW = 4;

    private Colonize() {
    }

    /** 이웃의 주인에게 보이는 버튼. 작은 마을이나 멀리 있으면 이유를 함께 보여 준다. */
    static void acts(ServerPlayer player, Land land, List<Act> acts) {
        if (land.tributary || land.start || land.ruined || land.relation(player.getUUID()).war != null) {
            return;
        }
        var why = land.scale == Scale.HAMLET ? Act.why("colonize_small") : !ModConfig.playerFounding() ? Act.why("no_colonies") : !Residents.near(player, land) ? Act.why("far") : null;
        acts.add(Act.grave("colonize", why));
    }

    /** 이웃을 정착지로 바꾼다. 실패하면 아무것도 바꾸지 않는다. */
    static Result colonize(ServerPlayer player, Land land) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        DynastyData dynasty = DynastyData.get(server);
        if (!player.getUUID().equals(land.owner) || land.tributary || land.start || land.ruined || land.relation(player.getUUID()).war != null || land.scale == Scale.HAMLET || !ModConfig.playerFounding()) {
            return Result.fail("not_now");
        }
        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().toString().equals(land.dimension) || !Residents.near(player, land)) {
            return Result.fail("far");
        }
        List<Land.Plot> built = land.plots.stream().filter(p -> p.level > 0).sorted(Comparator.comparing(p -> !HALL.equals(p.kind))).toList();
        if (built.stream().anyMatch(p -> !Villages.loaded(level, p.x, p.z, p.width, p.depth))) {
            return Result.fail("far");
        }
        Land.Plot hall = built.stream().filter(p -> HALL.equals(p.kind)).findFirst().orElse(null);
        if (hall == null) {
            return Result.fail("not_now");
        }
        String style = land.style.isEmpty() ? Villages.style(level, land) : land.style;
        if (Villages.design(level, style, HALL, hall.level, hall.rotation) == null) {
            style = FALLBACK_PACK;
        }
        Villages.Design hallDesign = Villages.design(level, style, HALL, hall.level, hall.rotation);
        if (hallDesign == null) {
            return Result.fail("not_now");
        }
        BlockPos center = hut(hall, hallDesign);
        if (center == null) {
            return Result.fail("not_now");
        }
        IColony colony = IColonyManager.getInstance().createColony(level, center, player, land.name, style);
        if (colony == null) {
            return Result.fail("not_now");
        }

        // 서 있는 건물은 건드리지 않고, 지을 때 뺐던 일터의 블록만 놓아 마인콜로니의 건물로 등록한다
        for (Land.Plot plot : built) {
            Villages.Design design = plot == hall ? hallDesign : Villages.design(level, style, plot.kind, plot.level, plot.rotation);
            String path = design == null ? null : Villages.blueprintPath(level, style, plot.kind, plot.level);
            if (path == null) {
                continue;
            }
            try {
                turn(level, colony, plot, design, style, path);
            } catch (RuntimeException error) {
                ColonyDynasty.LOGGER.error("Could not hand {} in {} over to MineColonies", plot.kind, land.name, error);
            }
        }

        // 사람은 인구만큼, 정착지가 감당하는 만큼 온다. 통치자부터 자리의 순서대로 고른다
        colony.getCitizenManager().calculateMaxCitizens();
        int want = Math.min((int) Math.round(land.people), Math.max(MIN_CREW, colony.getCitizenManager().getMaxCitizens()));
        List<Person> crew = new ArrayList<>();
        // 플레이어가 아는 사람은 모두 온다
        land.met.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(e -> dynasty.state.person(e.getKey()))
                .filter(p -> p != null && p.alive && !p.player && land.key().equals(p.colony)).forEach(crew::add);
        for (int slot = 0; slot < SLOTS && crew.size() < want; slot++) {
            Person person = Lands.meet(server, land, slot);
            if (person != null && person.alive && !person.player && !crew.contains(person)) {
                crew.add(person);
            }
        }
        for (Person person : crew) {
            Residents.settle(server, colony, person);
        }

        // 이웃의 것은 정착지의 것으로 옮긴다
        String oldKey = land.key();
        String newKey = Citizens.key(colony);
        for (House house : dynasty.state.houses()) {
            if (oldKey.equals(house.colony)) {
                house.colony = newKey;
            }
        }
        for (Person person : dynasty.state.people()) {
            if (oldKey.equals(person.colony)) {
                person.colony = newKey;
            }
        }
        dynasty.setDirty();
        List.copyOf(Villages.folk(land)).forEach(Townsman::discard);
        level.getEntitiesOfClass(Townsman.class, bounds(land).inflate(32), t -> land.id.equals(t.land)).forEach(Townsman::discard);
        Villages.release(land);
        Iterator<Map.Entry<UUID, com.neighborsbear.colonydynasty.core.Residence>> homes = data.homes.entrySet().iterator();
        while (homes.hasNext()) {
            Map.Entry<UUID, com.neighborsbear.colonydynasty.core.Residence> home = homes.next();
            if (home.getValue().land.equals(land.id)) {
                homes.remove();
                ServerPlayer lodger = server.getPlayerList().getPlayer(home.getKey());
                if (lodger != null) {
                    lodger.sendSystemMessage(Component.translatable("message.colonydynasty.colonize_home", land.name).withStyle(ChatFormatting.GOLD));
                }
            }
        }
        for (Land other : data.lands.values()) {
            if (land.id.equals(other.liege)) {
                other.liege = null;
            }
        }
        data.routes.forEach(route -> route.stops.remove(land.id));
        data.routes.removeIf(route -> route.stops.isEmpty());
        data.lands.remove(land.id);
        data.turned.add(land.id);
        Signets.turn(server, land, colony);
        data.setDirty();
        Secrets.turned(server);

        Stories.tell(server, "colonized", land.name, PlayerService.nameOf(player));
        return Result.ok("colonized", land.name);
    }

    /** 왕조가 없는 플레이어에게 왕조를 여는 화면을 띄운다. */
    static void greet(ServerPlayer player) {
        IColony colony = Citizens.colonyFor(player);
        if (colony != null) {
            Views.askToFound(colony);
        }
    }

    /** 도면에서 오두막의 자리. 블록 정보의 위치를 월드 자리로 바꾼다. */
    private static BlockPos at(Land.Plot plot, Villages.Design design, BlockInfo info) {
        return new BlockPos(plot.x + info.getPos().getX(), plot.y + info.getPos().getY() - design.ground(), plot.z + info.getPos().getZ());
    }

    /** 도면에서 오두막 블록이 놓일 자리. 없으면 null. */
    private static BlockPos hut(Land.Plot plot, Villages.Design design) {
        for (BlockInfo info : design.blocks()) {
            if (info.getState() != null && info.getState().getBlock() instanceof AbstractBlockHut<?>) {
                return at(plot, design, info);
            }
        }
        return null;
    }

    /** 건물 하나를 정착지의 건물로 바꾼다. 이미 선 블록과 플레이어가 고친 곳은 그대로 둔다. */
    private static void turn(ServerLevel level, IColony colony, Land.Plot plot, Villages.Design design, String style, String path) {
        AbstractTileEntityColonyBuilding hut = null;
        for (BlockInfo info : design.blocks()) {
            BlockState state = info.getState();
            if (state == null || state.isAir() || Villages.placed(state)) {
                continue;
            }
            var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            BlockPos pos = at(plot, design, info);
            boolean work = state.getBlock() instanceof AbstractBlockHut<?>;
            if (key.getNamespace().equals("structurize") || MARKS.contains(key.getPath()) || !work && !level.getBlockState(pos).canBeReplaced()) {
                continue;
            }
            level.setBlock(pos, state, FLAGS);
            Villages.fill(level, info, pos);
            if (work && hut == null && level.getBlockEntity(pos) instanceof AbstractTileEntityColonyBuilding entity) {
                hut = entity;
            }
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
        if (hut == null) {
            return;
        }
        hut.setPackName(style);
        hut.setBlueprintPath(path);
        IBuilding made = colony.getServerBuildingManager().addNewBuilding(hut, level);
        if (made == null) {
            return;
        }
        made.setBuildingLevel(plot.level);
        for (BlockInfo info : design.blocks()) {
            BlockPos pos = at(plot, design, info);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                made.registerBlockPosition(state, pos, level);
            }
        }
        made.onUpgradeComplete(Blueprints.read(level, style, path), plot.level);
    }

    /** 이웃이 차지한 모든 자리를 덮는 상자. 그 안의 주민은 새 정착지의 사람으로 바뀌므로 내보낸다. */
    private static AABB bounds(Land land) {
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE;
        for (Land.Plot plot : land.plots) {
            minX = Math.min(minX, plot.x);
            minZ = Math.min(minZ, plot.z);
            maxX = Math.max(maxX, plot.x + plot.width);
            maxZ = Math.max(maxZ, plot.z + plot.depth);
            minY = Math.min(minY, plot.y);
        }
        if (minX == Integer.MAX_VALUE) {
            return new AABB(land.x - 4, land.y - 8, land.z - 4, land.x + 4, land.y + 40, land.z + 4);
        }
        return new AABB(minX, minY - 8, minZ, maxX, minY + 40, maxZ);
    }
}
