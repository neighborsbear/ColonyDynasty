package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.colonyEvents.EventStatus;
import com.minecolonies.api.colony.colonyEvents.IColonyRaidEvent;
import com.minecolonies.api.colony.colonyEvents.registry.ColonyEventTypeRegistryEntry;
import com.minecolonies.api.sounds.RaidSounds;
import com.minecolonies.api.util.BlockPosUtil;
import com.minecolonies.api.util.MessageUtils;
import com.minecolonies.api.util.MessageUtils.MessagePriority;
import com.minecolonies.api.util.constant.ColonyConstants;
import com.minecolonies.apiimp.CommonMinecoloniesAPIImpl;
import com.minecolonies.core.colony.events.raid.RaidManager;
import com.minecolonies.core.network.messages.client.PlayAudioMessage;
import com.neighborsbear.colonydynasty.compat.PirateFleet;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.minecolonies.api.entity.ModEntities.ARCHERPIRATE;
import static com.minecolonies.api.entity.ModEntities.CHIEFPIRATE;
import static com.minecolonies.api.entity.ModEntities.PIRATE;
import static com.minecolonies.api.util.constant.TranslationConstants.RAID_EVENT_MESSAGE_PIRATE;
import static com.minecolonies.api.util.constant.TranslationConstants.RAID_PIRATE;

/** 해적선이 바다에서 와 해안가 콜로니에 선원을 내린다. 해적선 모드가 없으면 만들지 않는다. */
public class PirateRaid implements IColonyRaidEvent {
    /** 마인콜로니의 습격 종류 이름. 마인콜로니가 이름공간으로 찾는다. */
    public static final ResourceLocation TYPE_ID = ResourceLocation.fromNamespaceAndPath("minecolonies", "colonydynasty_pirates");
    /** 습격자에게 붙이는 태그. 디스크에서 다시 들어오는 습격자를 막는 데 쓴다. */
    public static final String RAIDER_TAG = "colonydynasty.raider";
    private static final String MOD_PIRATE_DECKHAND = "pirate_deckhand";
    private static final String MOD_PIRATE_GUNNER = "pirate_gunner";
    private static final String MOD_PIRATE_CAPTAIN = "pirate_captain";
    private static final String MOD_ID = "notsofriendlyships";
    private static final int DAYS = 3;
    private static final int LANDING_BATCH = 6;
    private static final long LANDING_GAP = 200;
    private static final long SAIL_LIMIT = 60 * 20;
    private static final double ANCHOR_NEAR = 6;
    private static final long TARGET_GAP = 12 * 20;
    private static final long DEPART_TICKS = 30 * 20;
    private static final int LANDING_REACH = 48;
    /** 습격자가 골라 가는 건물 수. 가까운 몇 개를 번갈아 간다. */
    private static final int NEAR_BUILDINGS = 4;
    /** 습격자가 시민을 찾는 거리. */
    private static final double SIGHT = 24;
    /** 자리를 찾을 때 만나야 하는 바다의 넓이. */
    private static final int WATER_RADIUS = 8;
    /** 배가 떠날 때 찾는 바다 쪽 거리. */
    private static final double SEAWARD = 300;
    /** 배가 떠나는 중이면 여기에 둔다. 이 목록은 이벤트가 끝난 뒤에도 돈다. */
    private static final List<Departure> DEPARTING = new ArrayList<>();
    /** 진행 중인 습격. 저장된 것은 콜로니가 다시 알려 줄 때 들어온다. */
    private static final Set<PirateRaid> RUNNING = new LinkedHashSet<>();
    /** 지금 습격자를 세상에 내놓는 중인지. 이때 들어오는 태그 있는 습격자는 막지 않는다. */
    private static boolean placing;

    /** 상륙 자리를 찾은 결과. 닻은 배가 서는 곳, 상륙 자리는 선원이 내리는 곳, 배머리는 배가 처음 나타나는 곳. */
    public record Spot(BlockPos anchor, BlockPos landing, BlockPos bow) {
    }

    private record Departure(Object ship, ServerLevel level, Vec3 goal, long until) {
    }

    private final IColony colony;
    private EventStatus status = EventStatus.STARTING;
    private int id;
    private int daysToGo = DAYS;
    private BlockPos spawnPoint;
    private BlockPos anchor;
    private BlockPos landing;
    private int waiting;
    private int total;
    private boolean captainPending;
    private boolean captainAlive;
    private UUID captainId;
    private final Map<UUID, Mob> members = new HashMap<>();
    private final ServerBossEvent raidBar = new ServerBossEvent(Component.literal("Colony Raid"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private Object ship;
    private long sailStart;
    private long nextLanding;
    private long nextTarget;
    private int step;

    /** 새 습격. 자리와 수는 RaidManagerMixin이 정한다. */
    public PirateRaid(IColony colony, Spot spot, int amount) {
        this(colony);
        this.anchor = spot.anchor();
        this.landing = spot.landing();
        this.spawnPoint = spot.bow();
        this.waiting = amount;
        this.total = amount;
        this.captainPending = true;
    }

    /** 저장된 습격을 읽을 때 쓴다. */
    private PirateRaid(IColony colony) {
        this.colony = colony;
        this.id = colony.getEventManager().getAndTakeNextEventID();
    }

    /** 습격 종류를 마인콜로니에 등록하고, 틱과 입장과 연대기를 붙인다. */
    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> event.register(CommonMinecoloniesAPIImpl.COLONY_EVENT_TYPES,
                helper -> helper.register(TYPE_ID, new ColonyEventTypeRegistryEntry(PirateRaid::load, TYPE_ID, true))));
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, PirateRaid::onJoin);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, PirateRaid::onTick);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            RUNNING.clear();
            DEPARTING.clear();
        });
    }

    /** 이 콜로니에 해적 습격을 바꿔 넣을지. 평화로움이 아니고, 설정이 켜져 있고 해적선 모드가 있을 때만 1/3 확률로. */
    public static boolean wanted(Level level) {
        return level instanceof ServerLevel && level.getDifficulty() != Difficulty.PEACEFUL && ModConfig.pirateRaids()
                && PirateFleet.available() && level.random.nextInt(3) == 0;
    }

    /** 바다에서 상륙 자리를 찾는다. 불러온 청크만 본다. 실패하면 null. */
    public static Spot find(IColony colony) {
        if (!(colony.getWorld() instanceof ServerLevel level) || !PirateFleet.available()) {
            return null;
        }
        BlockPos center = colony.getCenter();
        double edge = 0;
        for (BlockPos building : colony.getServerBuildingManager().getBuildings().keySet()) {
            edge = Math.max(edge, Math.sqrt(building.distSqr(center)));
        }
        int first = level.random.nextInt(24);
        for (int dir = 0; dir < 24; dir++) {
            double angle = (first + dir) * Math.PI / 12;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            for (int k = 24; k <= 160; k += 8) {
                double reach = edge + k;
                int x = center.getX() + (int) (dx * reach);
                int z = center.getZ() + (int) (dz * reach);
                if (!level.hasChunkAt(new BlockPos(x, level.getSeaLevel(), z))) {
                    continue;
                }
                int water = PirateFleet.waterAt(level, x + 0.5, z + 0.5);
                if (water == Integer.MIN_VALUE) {
                    continue;
                }
                Object chart = PirateFleet.chart(level, water);
                if (!PirateFleet.open(chart, x + 0.5, z + 0.5, WATER_RADIUS)) {
                    continue;
                }
                BlockPos anchor = new BlockPos(x, water, z);
                BlockPos landing = findLanding(level, anchor, center, water);
                if (landing == null) {
                    continue;
                }
                // 멀리까지 트인 물이 없으면 작은 연못이나 강이다
                BlockPos bow = findBow(level, anchor, center, water);
                if (bow == null) {
                    continue;
                }
                return new Spot(anchor, landing, bow);
            }
        }
        return null;
    }

    /** 닻에서 마을 쪽으로 걸어가 처음 만나는, 위가 두 칸 빈 단단한 땅. */
    private static BlockPos findLanding(ServerLevel level, BlockPos anchor, BlockPos center, int water) {
        double dx = center.getX() - anchor.getX();
        double dz = center.getZ() - anchor.getZ();
        double length = Math.hypot(dx, dz);
        if (length < 1) {
            return null;
        }
        for (int i = 1; i <= LANDING_REACH; i++) {
            int x = anchor.getX() + (int) Math.round(dx / length * i);
            int z = anchor.getZ() + (int) Math.round(dz / length * i);
            BlockPos column = new BlockPos(x, water, z);
            if (!level.hasChunkAt(column)) {
                return null;
            }
            for (int y = water + 4; y >= water - 4; y--) {
                BlockPos ground = new BlockPos(x, y, z);
                BlockPos feet = ground.above();
                if (level.getBlockState(ground).isSolid() && level.getBlockState(feet).isAir()
                        && level.getBlockState(feet.above()).isAir() && level.getFluidState(feet).isEmpty()) {
                    return feet;
                }
            }
        }
        return null;
    }

    /** 바다 쪽으로 40~80칸 사이에서, 닻과 바로 이어지는 열린 물. 없으면 null. */
    private static BlockPos findBow(ServerLevel level, BlockPos anchor, BlockPos center, int water) {
        double dx = anchor.getX() - center.getX();
        double dz = anchor.getZ() - center.getZ();
        double length = Math.hypot(dx, dz);
        if (length < 1) {
            return null;
        }
        double ux = dx / length;
        double uz = dz / length;
        Object chart = PirateFleet.chart(level, water);
        for (int dist = 40; dist <= 80; dist += 8) {
            for (int turn = -2; turn <= 2; turn++) {
                double angle = turn * Math.PI / 9;
                double rx = ux * Math.cos(angle) - uz * Math.sin(angle);
                double rz = ux * Math.sin(angle) + uz * Math.cos(angle);
                double x = anchor.getX() + 0.5 + rx * dist;
                double z = anchor.getZ() + 0.5 + rz * dist;
                if (PirateFleet.waterAt(level, x, z) != water || !PirateFleet.open(chart, x, z, WATER_RADIUS)
                        || !level.isPositionEntityTicking(BlockPos.containing(x, water, z))) {
                    continue;
                }
                if (PirateFleet.straight(chart, x, z, anchor.getX() + 0.5, anchor.getZ() + 0.5)) {
                    return new BlockPos((int) Math.floor(x), water, (int) Math.floor(z));
                }
            }
        }
        return null;
    }

    /** 습격 종류의 등록 값을 저장된 내용에서 되살린다. */
    public static IColonyRaidEvent load(IColony colony, CompoundTag tag, HolderLookup.Provider provider) {
        PirateRaid raid = new PirateRaid(colony);
        raid.deserializeNBT(provider, tag);
        return raid;
    }

    @Override
    public EventStatus getStatus() {
        return status;
    }

    @Override
    public void setStatus(EventStatus status) {
        this.status = status;
    }

    @Override
    public int getID() {
        return id;
    }

    @Override
    public ResourceLocation getEventTypeID() {
        return TYPE_ID;
    }

    @Override
    public void setColony(IColony colony) {
    }

    @Override
    public void setSpawnPoint(BlockPos spawnPoint) {
        this.spawnPoint = spawnPoint;
    }

    @Override
    public BlockPos getSpawnPos() {
        return spawnPoint;
    }

    @Override
    public EntityType<?> getNormalRaiderType() {
        return PIRATE;
    }

    @Override
    public EntityType<?> getArcherRaiderType() {
        return ARCHERPIRATE;
    }

    @Override
    public EntityType<?> getBossRaiderType() {
        return CHIEFPIRATE;
    }

    @Override
    public void addSpawner(BlockPos pos) {
    }

    @Override
    public List<BlockPos> getWayPoints() {
        return new ArrayList<>();
    }

    /** 배를 띄운다. 배가 없으면 바로 상륙한다. */
    @Override
    public void onStart() {
        if (!(colony.getWorld() instanceof ServerLevel level)) {
            status = EventStatus.CANCELED;
            return;
        }
        ship = PirateFleet.launch(level, spawnPoint.getX() + 0.5, spawnPoint.getY() + 1.0, spawnPoint.getZ() + 0.5, facing(spawnPoint, anchor));
        sailStart = level.getGameTime();
        status = ship != null ? EventStatus.PREPARING : EventStatus.PROGRESSING;
        nextLanding = level.getGameTime();
        nextTarget = level.getGameTime() + TARGET_GAP;
        RUNNING.add(this);
        updateRaidBar();
        MessageUtils.format(RAID_EVENT_MESSAGE_PIRATE + (1 + ColonyConstants.rand.nextInt(3)),
                        BlockPosUtil.calcDirection(colony.getCenter(), anchor).getLongText(), colony.getName())
                .withPriority(MessagePriority.DANGER)
                .sendTo(colony)
                .forManagers();
        PlayAudioMessage audio = new PlayAudioMessage(RaidSounds.WARNING, SoundSource.HOSTILE);
        PlayAudioMessage.sendToAll(colony, false, false, audio);
    }

    /** 마인콜로니가 25초쯤마다 부른다. 배를 몰고 싸우는 일은 매 틱 tick에서 한다. */
    @Override
    public void onUpdate() {
        colony.getRaiderManager().setNightsSinceLastRaid(0);
        RUNNING.add(this);
        updateRaidBar();
        if (colony.getRaiderManager().areSpiesEnabled()) {
            members.values().forEach(mob -> mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 550)));
        }
    }

    /** 진행 중인 습격의 한 틱. */
    private void tick(ServerLevel level) {
        if (status == EventStatus.PREPARING) {
            sail(level);
        }
        if (status != EventStatus.PROGRESSING) {
            return;
        }
        keepMembers();
        land(level);
        if (level.getGameTime() % 20 == 0) {
            moveMembers(level);
            yieldShip(level);
            raidBar.setProgress(progress());
        }
        if (waiting <= 0 && members.isEmpty()) {
            finish(level, true);
        }
    }

    /** 배를 지키던 선원이 다 죽으면 배를 빼앗을 수 있게 한다. 그 모드가 몰지 않는 배라 여기서 한다. */
    private void yieldShip(ServerLevel level) {
        Entity hull = ship == null ? null : PirateFleet.hull(ship);
        if (hull == null) {
            return;
        }
        List<Mob> crew = PirateFleet.crew(ship);
        if (hull.isRemoved() || !PirateFleet.pirate(hull) || PirateFleet.sinking(hull)) {
            ship = null;
        } else if (crew.stream().noneMatch(LivingEntity::isAlive)) {
            PirateFleet.beaten(hull, level.getGameTime());
            ship = null;
        }
    }

    /** 닻에 닿으면 배를 세우고 상륙을 시작한다. 60초가 넘어도 세운다. */
    private void sail(ServerLevel level) {
        if (ship == null) {
            status = EventStatus.PROGRESSING;
            return;
        }
        Entity hull = PirateFleet.hull(ship);
        if (hull == null) {
            status = EventStatus.PROGRESSING;
            return;
        }
        Vec3 goal = new Vec3(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5);
        double near = Math.hypot(hull.getX() - goal.x, hull.getZ() - goal.z);
        if (near <= ANCHOR_NEAR || PirateFleet.stuck(ship) || level.getGameTime() - sailStart > SAIL_LIMIT) {
            PirateFleet.heaveTo(ship);
            status = EventStatus.PROGRESSING;
            return;
        }
        PirateFleet.sail(ship, goal, 4);
    }

    /** 죽은 습격자를 빼고, 청크가 내려가 없어진 것은 상륙 자리에서 다시 낸다. */
    private void keepMembers() {
        Iterator<Mob> iterator = members.values().iterator();
        while (iterator.hasNext()) {
            Mob mob = iterator.next();
            boolean dead = mob.isDeadOrDying();
            if (!dead && !mob.isRemoved()) {
                continue;
            }
            iterator.remove();
            boolean captain = mob.getUUID().equals(captainId);
            Entity.RemovalReason reason = mob.getRemovalReason();
            // 청크가 내려가거나 차원을 넘은 것은 저장되는 까닭으로 사라진다
            boolean back = !dead && reason != null && reason.shouldSave();
            if (back) {
                waiting++;
            }
            if (captain) {
                captainAlive = false;
                captainPending = back;
                captainId = null;
            }
        }
    }

    /** 배에서 상륙 자리로, 한 번에 여섯 명씩 10초마다 내린다. */
    private void land(ServerLevel level) {
        if (waiting <= 0 || level.getGameTime() < nextLanding || !level.hasChunkAt(landing)) {
            return;
        }
        nextLanding = level.getGameTime() + LANDING_GAP;
        for (int i = 0; i < LANDING_BATCH && waiting > 0; i++) {
            spawnLander(level);
        }
    }

    private void spawnLander(ServerLevel level) {
        boolean captain = captainPending && waiting == 1;
        EntityType<?> type = captain ? typeOf(MOD_PIRATE_CAPTAIN) : level.random.nextInt(100) < 60 ? typeOf(MOD_PIRATE_DECKHAND) : typeOf(MOD_PIRATE_GUNNER);
        if (type == null) {
            type = typeOf(MOD_PIRATE_DECKHAND);
        }
        waiting--;
        if (type == null) {
            return;
        }
        BlockPos at = landing.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2);
        Entity entity = type.create(level);
        if (!(entity instanceof Mob mob)) {
            return;
        }
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        mob.addTag(RAIDER_TAG);
        mob.setPersistenceRequired();
        // 문을 열고 지나간다
        if (mob.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        placing = true;
        try {
            level.addFreshEntity(mob);
        } finally {
            placing = false;
        }
        members.put(mob.getUUID(), mob);
        if (captain) {
            captainPending = false;
            captainAlive = true;
            captainId = mob.getUUID();
        }
    }

    /** 표적이 없는 습격자는 가까운 어른 시민을 노리고, 없으면 12초마다 가까운 건물로 간다. */
    private void moveMembers(ServerLevel level) {
        boolean again = level.getGameTime() >= nextTarget;
        if (again) {
            nextTarget = level.getGameTime() + TARGET_GAP;
            step++;
        }
        List<BlockPos> buildings = new ArrayList<>(colony.getServerBuildingManager().getBuildings().keySet());
        for (Mob mob : members.values()) {
            if (mob.getTarget() != null && mob.getTarget().isAlive()) {
                continue;
            }
            AABB around = mob.getBoundingBox().inflate(SIGHT);
            List<AbstractEntityCitizen> citizens = level.getEntitiesOfClass(AbstractEntityCitizen.class, around, citizen -> citizen.isAlive() && citizen.getCitizenData() != null && !citizen.getCitizenData().isChild());
            if (!citizens.isEmpty()) {
                mob.setTarget(citizens.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).get());
            } else if (again && !buildings.isEmpty()) {
                List<BlockPos> near = new ArrayList<>(buildings);
                near.sort(Comparator.comparingDouble(pos -> pos.distSqr(mob.blockPosition())));
                BlockPos goal = near.get(step % Math.min(NEAR_BUILDINGS, near.size()));
                mob.getNavigation().moveTo(goal.getX(), goal.getY(), goal.getZ(), 1.0);
            }
        }
    }

    /** 끝날 때 남은 습격자를 지우고, 빼앗지 않은 해적선은 바다 쪽으로 보낸다. 선원이 다 죽은 배는 빼앗을 수 있게 둔다. */
    @Override
    public void onFinish() {
        if (colony.getWorld() instanceof ServerLevel level) {
            RUNNING.remove(this);
            members.values().forEach(Mob::discard);
            members.clear();
            depart(level);
        }
        raidBar.setVisible(false);
        raidBar.removeAllPlayers();
    }

    private void depart(ServerLevel level) {
        if (ship == null) {
            return;
        }
        Entity hull = PirateFleet.hull(ship);
        if (hull == null || hull.isRemoved() || !PirateFleet.pirate(hull) || PirateFleet.sinking(hull)) {
            return;
        }
        List<Mob> crew = PirateFleet.crew(ship);
        if (crew.stream().noneMatch(Entity::isAlive)) {
            // 선원이 다 죽으면 그 모드의 패배 처리가 돌지 않으므로 여기서 한다
            PirateFleet.beaten(hull, level.getGameTime());
            return;
        }
        Vec3 goal = new Vec3(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5).add(seaward().scale(SEAWARD));
        DEPARTING.add(new Departure(ship, level, goal, level.getGameTime() + DEPART_TICKS));
    }

    /** 날이 다 되면 물러난다. */
    @Override
    public void onNightFall() {
        if (--daysToGo <= 0 && status != EventStatus.DONE) {
            if (colony.getWorld() instanceof ServerLevel level) {
                finish(level, false);
            }
        }
    }

    /** 끝을 알린다. 이기면 연대기에 적는다. */
    private void finish(ServerLevel level, boolean won) {
        status = EventStatus.DONE;
        // 습격 기록이 없으면(명령으로 만든 습격 등) 마인콜로니의 마무리가 오류를 낸다
        if (!(colony.getRaiderManager() instanceof RaidManager raids) || raids.getLastRaid() != null) {
            colony.getRaiderManager().onRaidEventFinished(this);
        }
        if (won) {
            Stories.tell(level.getServer(), "pirates_beaten", colony.getName());
        }
    }

    private float progress() {
        return total > 0 ? Math.min(1, (waiting + members.size()) / (float) total) : 0;
    }

    private void updateRaidBar() {
        Component direction = BlockPosUtil.calcDirection(colony.getCenter(), anchor != null ? anchor : colony.getCenter()).getLongText();
        raidBar.setName(Component.translatableEscape(RAID_PIRATE).append(" - ").append(direction));
        for (ServerPlayer player : colony.getPackageManager().getCloseSubscribers()) {
            raidBar.addPlayer(player);
        }
        raidBar.setVisible(true);
        raidBar.setProgress(progress());
    }

    /** 배가 바다에서 오는 쪽의 방향(마을에서 닻으로). */
    private Vec3 seaward() {
        Vec3 from = new Vec3(colony.getCenter().getX(), 0, colony.getCenter().getZ());
        Vec3 to = new Vec3(anchor.getX(), 0, anchor.getZ());
        Vec3 away = to.subtract(from);
        return away.lengthSqr() < 1 ? new Vec3(1, 0, 0) : away.normalize();
    }

    /** 배머리가 닻을 향하는 각도. */
    private static float facing(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    private static EntityType<?> typeOf(String path) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath(MOD_ID, path)).orElse(null);
    }

    /** 태그 있는 습격자가 디스크에서 들어오면 막는다. 상륙 자리에서 다시 내보내기 때문이다. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (!placing && event.getLevel() instanceof ServerLevel && event.getEntity().getTags().contains(RAIDER_TAG)) {
            event.setCanceled(true);
        }
    }

    /** 끝난 습격의 해적선이 바다 쪽으로 가다가 사라진다. */
    private static void onTick(ServerTickEvent.Post event) {
        for (PirateRaid raid : List.copyOf(RUNNING)) {
            // 콜로니가 사라졌거나 끝난 습격은 뺀다
            if (raid.colony.getEventManager().getEventByID(raid.id) != raid || !(raid.colony.getWorld() instanceof ServerLevel level)) {
                RUNNING.remove(raid);
            } else {
                raid.tick(level);
            }
        }
        Iterator<Departure> iterator = DEPARTING.iterator();
        while (iterator.hasNext()) {
            Departure departure = iterator.next();
            if (departure.level().getGameTime() >= departure.until()) {
                PirateFleet.vanish(departure.ship());
                iterator.remove();
            } else {
                PirateFleet.sail(departure.ship(), departure.goal(), 4);
            }
        }
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("id", id);
        tag.putString("status", status.name());
        tag.putInt("days", daysToGo);
        tag.putLong("anchor", anchor != null ? anchor.asLong() : 0);
        tag.putLong("landing", landing != null ? landing.asLong() : 0);
        tag.putLong("spawn", spawnPoint != null ? spawnPoint.asLong() : 0);
        tag.putInt("waiting", waiting);
        tag.putInt("alive", members.size());
        tag.putInt("total", total);
        tag.putBoolean("captainPending", captainPending);
        tag.putBoolean("captainAlive", captainAlive);
        return tag;
    }

    /** 배는 돌아오지 않는다. 내려서 살아 있던 선원은 상륙 자리에서 다시 낸다. */
    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        id = tag.getInt("id");
        status = EventStatus.valueOf(tag.getString("status"));
        if (status == EventStatus.PREPARING) {
            status = EventStatus.PROGRESSING;
        }
        daysToGo = tag.getInt("days");
        anchor = BlockPos.of(tag.getLong("anchor"));
        landing = BlockPos.of(tag.getLong("landing"));
        spawnPoint = BlockPos.of(tag.getLong("spawn"));
        total = tag.getInt("total");
        waiting = tag.getInt("waiting") + tag.getInt("alive");
        captainPending = tag.getBoolean("captainPending") || tag.getBoolean("captainAlive");
        captainAlive = false;
        members.clear();
    }
}
