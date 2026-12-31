package com.neighborsbear.colonydynasty.world;

import net.minecraft.world.item.ItemStack;
import com.neighborsbear.colonydynasty.platform.SealedLetterItem;
import com.minecolonies.api.sounds.EventType;
import com.minecolonies.api.sounds.ModSoundEvents;
import com.minecolonies.api.util.Tuple;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Person;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import java.util.List;
import java.util.Map;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** 이웃 마을에 사는 사람. 플레이어가 가까이 있을 때만 있고 저장하지 않는다. */
public class Townsman extends PathfinderMob {
    /** 정착지 없이 사는 아이인지. 클라이언트도 알아야 아이 모습으로 그린다. */
    private static final EntityDataAccessor<Boolean> LODGER_CHILD = SynchedEntityData.defineId(Townsman.class, EntityDataSerializers.BOOLEAN);
    /** 쓰러짐, 묶임, 그물과 덫 상태를 한 바이트로 보낸다. 클라이언트는 이것으로 눕는 자세를 안다. */
    private static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(Townsman.class, EntityDataSerializers.BYTE);

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LODGER_CHILD, false);
        builder.define(FLAGS, (byte) 0);
    }

    /** 쓰러져 있는 동안 남은 틱. 0이면 서 있다. */
    public int down;
    /** 그물이나 덫에 묶여 움직이지 못하는 남은 틱. */
    public int held;
    /** 약 기운. 쌓이면 쓰러진다. 20초마다 하나씩 빠진다. */
    public int dose;
    /** 맞은 수. 그물에 묶인 뒤나 빈손으로 때린 수를 센다. */
    public int hits;
    /** 같은 편이 붙어서 일으키는 동안 쌓이는 틱. */
    public int aid;
    /** 포박되었는지. */
    public boolean bound;
    /** 포박된 적을 따라 걷게 한 플레이어. 없으면 그 자리에 있다. */
    public UUID captor;
    /** 미는 공성 무기와, 오르고 있는 탑이나 사다리. 저장하지 않는다. */
    public SiegeEngine pushing;
    public SiegeEngine climbing;
    /** 이 틱까지는 무기를 밀러 가지 않는다. 플레이어가 따로 명령을 내린 병사다. */
    public int excused;
    /** 쓰러진 같은 편에게 가는 병사. 없으면 null. */
    public Townsman helpTo;

    /** 의무병인지. 쓰러진 병사를 더 빨리 일으킨다. 의무병이 아니면 거짓이다. */
    public boolean medic() {
        return false;
    }

    @Override
    public boolean isBaby() {
        return this.entityData.get(LODGER_CHILD);
    }

    void setChild(boolean child) {
        this.entityData.set(LODGER_CHILD, child);
    }

    /** 사는 이웃. 우리 정착지로 쳐들어온 병사도 고향을 적는다. */
    public UUID land;
    public int slot;
    public Folk job = Folk.FARMER;
    /** 이야기하고 있는 플레이어. 그동안 걷지 않는다. */
    private Player talking;
    private int talk;
    /** 길을 가거나 길드에 머무는 사람의 정체. 이웃 마을의 사람이면 null. */
    UUID guise;
    /** 길을 가는 사람이 말을 걸면 하는 말. */
    Component words;

    public Townsman(EntityType<? extends Townsman> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.7));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.55, 0.002F));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /** 마을에 나타날 때 하는 일에 맞는 행동을 더한다. */
    public void employ(UUID land, int slot, Folk job) {
        this.land = land;
        this.slot = slot;
        this.job = job;
        if (job == Folk.CLERK || job == Folk.WRANGLER || job == Folk.BANKER || job == Folk.SHIPWRIGHT) {
            goalSelector.removeAllGoals(goal -> goal instanceof RandomStrollGoal);
        }
        if (job == Folk.GUARD) {
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 0.8, true));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            // 크리퍼에게 달려들면 마을이 부서진다
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false, mob -> !(mob instanceof Creeper)));
        } else {
            goalSelector.addGoal(1, new PanicGoal(this, 0.8));
            goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Monster.class, 8, 0.6, 0.8));
        }
    }

    /** 스스로 돌아다니지 않고 시키는 대로만 걷는다. */
    void travel(UUID guise, Folk job, Component words) {
        this.guise = guise;
        this.job = job;
        this.words = words;
        goalSelector.removeAllGoals(goal -> !(goal instanceof FloatGoal) && !(goal instanceof OpenDoorGoal));
        setInvulnerable(true);
    }

    /** 정착지 없이 사는 사람의 몸. 이웃 마을의 자리와 같은 대화를 쓰지만 Households가 다룬다. */
    boolean lodger;

    /** 이 이웃 사람의 사람 기록. 정착지 없이 사는 사람이면 그 사람, 아니면 땅에서 자리에 맞는 사람이다. */
    public Person person(MinecraftServer server) {
        if (guise != null) {
            return DynastyData.get(server).state.person(guise);
        }
        Land found = WorldData.get(server).lands.get(land);
        return found == null ? null : Lands.meet(server, found, this);
    }

    void live(UUID land, UUID guise, Folk job) {
        employ(land, -1, job);
        this.guise = guise;
        this.lodger = true;
    }

    /** 길드에 며칠 머무는 모험가가 된다. */
    void lodge(UUID land, UUID guise) {
        employ(land, -1, Folk.ADVENTURER);
        this.guise = guise;
        setInvulnerable(true);
    }

    void hold(Player player) {
        talking = player;
        talk = 200;
        getNavigation().stop();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (Downed.tick(this)) {
            onFallEnd();
        }
        Downed.help(this);
        if (talk > 0 && talking != null && talking.distanceToSqr(this) < 64 && getTarget() == null) {
            talk--;
            getNavigation().stop();
            getLookControl().setLookAt(talking);
        } else {
            talking = null;
        }
    }

    /** 이웃 사람이 목소리를 낸다. 같은 사람은 늘 같은 소리를 내고, 목소리가 없는 직업이면 아무것도 안 한다. */
    void speak(EventType type) {
        if (level().isClientSide || level().getServer() == null) {
            return;
        }
        MinecraftServer server = level().getServer();
        UUID who;
        boolean female;
        if (guise != null) {
            Person known = DynastyData.get(server).state.person(guise);
            who = guise;
            female = known == null ? Wanderers.female(guise) : known.female;
        } else {
            Land home = WorldData.get(server).lands.get(land);
            if (home == null) {
                return;
            }
            who = home.slot(slot);
            female = home.female(slot);
        }
        Map<EventType, List<Tuple<SoundEvent, SoundEvent>>> byType = ModSoundEvents.CITIZEN_SOUND_EVENTS.getOrDefault(job == Folk.GUARD ? "knight" : "unemployed",
                ModSoundEvents.CITIZEN_SOUND_EVENTS.get("unemployed"));
        List<Tuple<SoundEvent, SoundEvent>> sounds = byType == null ? null : byType.get(type);
        if (sounds == null || sounds.isEmpty()) {
            return;
        }
        Tuple<SoundEvent, SoundEvent> pair = sounds.get(Math.floorMod(who.hashCode(), sounds.size()));
        level().playSound(null, this, female ? pair.getB() : pair.getA(), SoundSource.NEUTRAL, 1, 1);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || land == null && words == null && !level().isClientSide || this instanceof Enemy) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (land == null) {
                serverPlayer.sendSystemMessage(words);
                speak(EventType.GREETING);
                return InteractionResult.SUCCESS;
            }
            // 우클릭은 아이템보다 사람이 먼저 받으므로, 영주에게 건네는 편지는 여기서 넘긴다
            ItemStack held = player.getItemInHand(hand);
            if (SealedLetterItem.is(held) && held.getItem().interactLivingEntity(held, player, this, hand) != InteractionResult.PASS) {
                return InteractionResult.SUCCESS;
            }
            hold(player);
            Board.openFolk(serverPlayer, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level().getServer() != null && lodger) {
            Households.onDeath(this, level().getServer());
        } else if (level().getServer() != null && land != null) {
            Villages.onDeath(this, source.getEntity() instanceof ServerPlayer player ? player : null);
        }
    }

    /** 시작 왕국의 사람은 플레이어가 해칠 수 없다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player && land != null && !(this instanceof Enemy)) {
            Land home = WorldData.get(player.server).lands.get(land);
            if (home != null && home.start && ModConfig.startProtection()) {
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        super.actuallyHurt(source, amount);
        if (source.getEntity() instanceof ServerPlayer player && land != null && !lodger && !(this instanceof Enemy)) {
            Villages.onHurt(this, player);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("folk.colonydynasty." + job.key());
    }

    /** 쓰러짐이나 그물 때문에 움직이지 못하면 걷지 않는다. 포박된 사람은 따라 걸을 수 있다. */
    @Override
    public void travel(Vec3 input) {
        super.travel(down > 0 || held > 0 ? Vec3.ZERO : input);
    }

    /** 쓰러져 있으면 자는 자세로 그린다. 클라이언트는 플래그로 안다. */
    @Override
    public Pose getPose() {
        boolean lying = down > 0 || (entityData.get(FLAGS) & Downed.LYING) != 0;
        return lying ? Pose.SLEEPING : super.getPose();
    }

    /** 상태 플래그를 클라이언트에 보낸다. 바뀐 것만 나간다. */
    void sync() {
        byte flags = 0;
        if (bound) {
            flags |= Downed.BOUND;
        }
        if (down > 0) {
            flags |= Downed.LYING;
        }
        if (held > 0) {
            flags |= Downed.HELD;
        }
        entityData.set(FLAGS, flags);
    }

    /** 쓰러짐이 60초를 채워 끝났다. 병사마다 다르게 처리한다. */
    void onFallEnd() {
    }

    /** 같은 편이 붙어 일어났다. */
    void onRise() {
    }

    /** 같은 편인지. 쓰러진 같은 편을 일으키려고 찾는다. */
    boolean sameSide(Townsman other) {
        return false;
    }

    void settleAt(BlockPos center, int radius) {
        restrictTo(center, radius);
    }
}
