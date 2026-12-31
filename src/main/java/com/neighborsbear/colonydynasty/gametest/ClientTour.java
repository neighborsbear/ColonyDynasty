package com.neighborsbear.colonydynasty.gametest;

import com.ldtteam.structurize.operations.PlaceStructureOperation;
import com.ldtteam.structurize.placement.StructurePlacer;
import com.ldtteam.structurize.storage.StructurePacks;
import com.ldtteam.structurize.api.RotationMirror;
import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.api.util.CreativeBuildingStructureHandler;
import com.minecolonies.core.colony.CitizenDataView;
import com.minecolonies.core.colony.buildings.modules.LivingBuildingModule;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.minecolonies.core.colony.managers.ReproductionManager;
import com.ldtteam.blockui.BOScreen;
import com.ldtteam.blockui.controls.ButtonImage;
import com.minecolonies.core.client.gui.WindowInteraction;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.client.CitizenScreen;
import com.neighborsbear.colonydynasty.client.ClientViews;
import com.neighborsbear.colonydynasty.client.CourtScreen;
import com.neighborsbear.colonydynasty.client.FamilyTreeScreen;
import com.neighborsbear.colonydynasty.client.FoundingScreen;
import com.neighborsbear.colonydynasty.client.Puppets;
import com.neighborsbear.colonydynasty.client.SettingsScreen;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.Archive;
import com.neighborsbear.colonydynasty.world.Looks;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.SocialService;
import com.neighborsbear.colonydynasty.world.Views;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Items;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Genome;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.CourtService;
import com.neighborsbear.colonydynasty.world.DynastyData;
import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.PersonHolder;
import com.mojang.blaze3d.platform.InputConstants;
import com.neighborsbear.colonydynasty.client.BoardScreen;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.Petition;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** 게임 창에서 모드를 처음부터 끝까지 써 보고 장면마다 스크린샷을 찍는다. ./gradlew runTour 로 켠다.
 * 우클릭은 실제 키 입력으로, 화면의 버튼은 실제 클릭과 같은 경로로 한다. 배포 jar에는 들어가지 않는다. */
@EventBusSubscriber(modid = ColonyDynasty.MOD_ID, value = Dist.CLIENT)
public final class ClientTour {
    private static final boolean ON = System.getProperty("colonydynasty.tour") != null;
    /** 이웃 나라를 보는 투어. 진짜 지형과 마을이 있는 월드에서 돈다. */
    private static final boolean WORLD = "world".equals(System.getProperty("colonydynasty.tour"));
    private static final BlockPos CENTER = new BlockPos(0, -60, 0);

    private record Step(int delay, boolean server, Runnable action) {
    }

    private static final Queue<Step> STEPS = new ArrayDeque<>();
    private static final Map<Entity, Vec3> PINS = new HashMap<>();
    private static final List<String> FAILURES = new ArrayList<>();
    private static CompletableFuture<Void> running;
    private static boolean started;
    private static int ticks;
    private static volatile Entity target;
    private static volatile Vec3 look;

    private static IColony colony;
    private static LivingBuildingModule living;
    private static ICitizenData father;
    private static ICitizenData mother;
    private static ICitizenData child;
    private static ICitizenData bride;
    private static ICitizenData heir;
    private static final List<ICitizenData> CREW = new ArrayList<>();

    private ClientTour() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ON) {
            PINS.entrySet().removeIf(e -> e.getKey().isRemoved());
            PINS.forEach((entity, pos) -> {
                entity.moveTo(pos.x, pos.y, pos.z, 0, 0);
                entity.setYHeadRot(0);
                entity.setYBodyRot(0);
            });
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ON) {
            return;
        }
        freeMouse();
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (mc.screen instanceof TitleScreen && ++ticks > 40) {
                started = true;
                ticks = 0;
                if ("roster".equals(System.getProperty("colonydynasty.tour"))) {
                    RosterTour.script();
                } else if ("command".equals(System.getProperty("colonydynasty.tour"))) {
                    CommandTour.script();
                } else if ("siege".equals(System.getProperty("colonydynasty.tour"))) {
                    SiegeTour.script();
                } else if ("law".equals(System.getProperty("colonydynasty.tour"))) {
                    LawTour.script();
                } else if (WORLD) {
                    WorldTour.script();
                } else {
                    script();
                }
                createWorld(mc);
            }
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            return;
        }
        mc.getToasts().clear();
        Entity entity = target == null ? null : mc.level.getEntity(target.getId());
        if (entity != null) {
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, entity.position().add(0, entity.getBbHeight() * 0.75, 0));
        } else if (look != null) {
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, look);
        }
        if (running != null && !running.isDone()) {
            return;
        }
        Step step = STEPS.peek();
        if (step == null || ++ticks < step.delay) {
            return;
        }
        STEPS.remove();
        ticks = 0;
        if (step.server) {
            running = mc.getSingleplayerServer().submit(() -> guarded(step.action));
        } else {
            guarded(step.action);
        }
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        if (ON) {
            freeMouse();
        }
    }

    /** 사용자가 컴퓨터를 쓰는 동안 돌리므로 게임이 마우스를 절대 잡지 못하게 한다. */
    private static void freeMouse() {
        Minecraft mc = Minecraft.getInstance();
        mc.setWindowActive(false); // grabMouse()는 창이 활성일 때만 커서를 잡는다
        long window = mc.getWindow().getWindow();
        if (GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR) != GLFW.GLFW_CURSOR_NORMAL) {
            GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
            FAILURES.add("The game grabbed the mouse");
            ColonyDynasty.LOGGER.error("TOUR FAIL the game grabbed the mouse");
        }
    }

    private static void guarded(Runnable action) {
        try {
            action.run();
        } catch (Throwable error) {
            FAILURES.add(error.toString());
            ColonyDynasty.LOGGER.error("TOUR step failed", error);
        }
    }

    // ---- 도구 ----

    static void client(int wait, Runnable action) {
        STEPS.add(new Step(wait, false, action));
    }

    static void server(int wait, Runnable action) {
        STEPS.add(new Step(wait, true, action));
    }

    static void check(String what, BooleanSupplier condition) {
        server(5, () -> {
            boolean ok = condition.getAsBoolean();
            ColonyDynasty.LOGGER.info("TOUR {} {}", ok ? "PASS" : "FAIL", what);
            if (!ok) {
                FAILURES.add(what);
            }
        });
    }

    static void shot(int wait, String name) {
        client(wait, () -> {
            Minecraft mc = Minecraft.getInstance();
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> ColonyDynasty.LOGGER.info("TOUR shot {}", name));
        });
    }

    static void clearChat() {
        client(2, () -> Minecraft.getInstance().gui.getChat().clearMessages(false));
    }

    static void hold(Supplier<ItemStack> stack) {
        server(2, () -> player().setItemInHand(InteractionHand.MAIN_HAND, stack.get()));
    }

    static void aim(Supplier<Entity> entity) {
        server(2, () -> target = entity.get());
    }

    static void aimAt(Vec3 pos) {
        client(2, () -> {
            target = null;
            look = pos;
        });
    }

    /** 이곳을 바라본다. */
    static void face(Vec3 pos) {
        target = null;
        look = pos;
    }

    /** 사용 키를 실제로 누른 것과 같은 경로로 처리된다. */
    static void rightClick() {
        client(12, () -> KeyMapping.click(Minecraft.getInstance().options.keyUse.getKey()));
    }

    private static void court(CourtEvent event, String name) {
        server(5, () -> {
            if (!CourtService.open(data(), colony, house(), event)) {
                throw new IllegalStateException("No cast for " + event);
            }
        });
        client(5, () -> Minecraft.getInstance().player.connection.sendCommand("dynasty court"));
        expectScreen("the court event opens: " + event.key(), CourtScreen.class);
        shot(12, name);
    }

    private static final List<UUID> GUESTS = new ArrayList<>();

    /** 접속하지 않은 다른 플레이어를 흉내 낸다. house가 있으면 귀족으로 산다. */
    private static void guest(String name, boolean female, String house, Petition.Kind asks) {
        UUID id = UUID.randomUUID();
        GUESTS.add(id);
        DynastyData.Role role = new DynastyData.Role();
        role.person = UUID.randomUUID();
        Person person = data().state.addWild(role.person, name, female, true, Heredity.wild(new java.util.Random(7), 60));
        data().roles.put(id, role);
        if (house != null) {
            person.colony = Citizens.key(colony);
            data().state.foundNoble(UUID.randomUUID(), person.colony, person, house, true, id);
        }
        house().petitions.add(new Petition(id, asks, null));
    }

    static void closeScreen() {
        client(5, () -> Minecraft.getInstance().setScreen(null));
    }

    /** 화면에서 이 글이 적힌 버튼을 찾아 실제 클릭과 같은 경로로 누른다. */
    static void press(int wait, String key) {
        client(wait, () -> {
            Minecraft mc = Minecraft.getInstance();
            String label = Component.translatable(key).getString();
            for (var child : mc.screen.children()) {
                if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(label)) {
                    if (!widget.active) {
                        throw new IllegalStateException("Button is disabled: " + label);
                    }
                    mc.screen.mouseClicked(widget.getX() + 5, widget.getY() + 5, InputConstants.MOUSE_BUTTON_LEFT);
                    ColonyDynasty.LOGGER.info("TOUR PASS pressed {}", key);
                    return;
                }
            }
            throw new IllegalStateException("No button " + label + " on " + mc.screen);
        });
    }

    static void type(String text) {
        client(3, () -> {
            for (char c : text.toCharArray()) {
                Minecraft.getInstance().screen.charTyped(c, 0);
            }
        });
    }

    static void expectScreen(String what, Class<?> type) {
        client(5, () -> {
            Object screen = Minecraft.getInstance().screen;
            boolean ok = type.isInstance(screen);
            ColonyDynasty.LOGGER.info("TOUR {} {}", ok ? "PASS" : "FAIL", what);
            if (!ok) {
                FAILURES.add(what + ": " + screen);
            }
        });
    }

    /** 화면 안의 마우스 위치만 바꾼다. 실제 마우스는 움직이지 않는다. */
    static void hover(double guiX, double guiY) {
        Minecraft mc = Minecraft.getInstance();
        double scale = mc.getWindow().getGuiScale();
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, mc.mouseHandler, guiX * scale, "xpos");
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, mc.mouseHandler, guiY * scale, "ypos");
    }

    static ServerPlayer player() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    static ServerLevel level() {
        return player().serverLevel();
    }

    static DynastyData data() {
        return DynastyData.get(level().getServer());
    }

    private static House house() {
        return data().state.houseOf(Citizens.key(colony));
    }

    private static Person person(ICitizenData citizen) {
        return Citizens.person(data(), citizen);
    }

    private static Entity entity(ICitizenData citizen) {
        return citizen.getEntity().orElseThrow();
    }

    private static void pin(Entity entity, double x, double z) {
        ((Mob) entity).setNoAi(true);
        PINS.put(entity, new Vec3(x, CENTER.getY(), z));
    }

    private static ICitizenData citizen(String name, boolean female, double x, double z, int[] base, int[] grades) {
        ICitizenData citizen = Citizens.create(colony, name, female, false, null);
        UUID id = UUID.randomUUID();
        data().state.addWild(id, name, female, false, new Genome(base, grades)).colony = Citizens.key(colony);
        ((PersonHolder) citizen).colonydynasty$setPerson(id);
        Citizens.spawn(colony, citizen, BlockPos.containing(x, CENTER.getY(), z));
        pin(entity(citizen), x, z);
        return citizen;
    }

    private static IBuilding building(AbstractBlockHut<?> hut, String path, int level, BlockPos pos, Rotation rotation) {
        level().setBlockAndUpdate(pos, hut.defaultBlockState());
        var tile = (AbstractTileEntityColonyBuilding) level().getBlockEntity(pos);
        tile.setPackName("Medieval Oak");
        tile.setBlueprintPath(path + level + ".blueprint");
        IBuilding building = colony.getServerBuildingManager().addNewBuilding(tile, level());
        building.setBuildingLevel(level);
        var handler = new CreativeBuildingStructureHandler(level(), pos, StructurePacks.getBlueprint("Medieval Oak", path + level + ".blueprint", level().registryAccess()),
                RotationMirror.of(rotation, Mirror.NONE), true);
        var operation = new PlaceStructureOperation(new StructurePlacer(handler), player());
        int calls = 0;
        while (!operation.apply(level()) && calls < 20000) {
            calls++;
        }
        ColonyDynasty.LOGGER.info("TOUR building {} blueprint={} calls={}", path, handler.hasBluePrint(), calls);
        return building;
    }

    /** 부부에게서 아이가 태어날 때까지 MineColonies의 출생을 돌린다. */
    private static ICitizenData birth(ICitizenData a, ICitizenData b) {
        // 집에 부부만 있어야 이 부부가 부모로 뽑힌다
        List.copyOf(living.getAssignedCitizen()).forEach(living::removeCitizen);
        living.assignCitizen(a);
        living.assignCitizen(b);
        // 정착지에 저절로 들어온 사람이 부모로 뽑히지 않게 먼저 내보낸다
        for (ICitizenData other : List.copyOf(colony.getCitizenManager().getCitizens())) {
            if (other != father && other != mother && other != child && other != bride && other != heir && !CREW.contains(other)) {
                Citizens.remove(other, level(), CENTER);
            }
        }
        for (int i = 0; i < 40; i++) {
            colony.getCitizenManager().setMaxCitizens(50);
            List<ICitizenData> before = List.copyOf(colony.getCitizenManager().getCitizens());
            ((ReproductionManager) colony.getReproductionManager()).trySpawnChild();
            for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
                if (!before.contains(citizen) && person(citizen).parents().toList().containsAll(List.of(person(a).id, person(b).id))) {
                    return citizen;
                }
                if (!before.contains(citizen)) {
                    Citizens.remove(citizen, level(), CENTER);
                }
            }
        }
        throw new IllegalStateException("No child was born");
    }

    private static void rename(ICitizenData citizen, String name) {
        citizen.setName(name);
        entity(citizen).setCustomName(Component.literal(name));
    }

    private static void grow(ICitizenData citizen) {
        citizen.setIsChild(false);
        ((AbstractEntityCitizen) entity(citizen)).setIsChild(false);
    }

    private static void createWorld(Minecraft mc) {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_SENDCOMMANDFEEDBACK).set(false, null);
        LevelSettings settings = new LevelSettings("tour", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("tour", settings, new WorldOptions(WORLD ? WorldTour.SEED : 7, WORLD, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WORLD ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
    }

    // ---- 장면 ----

    private static void script() {
        // 무대: 실제 MineColonies 정착지와 건물
        server(60, () -> {
            level().setDayTime(3000);
            player().teleportTo(level(), 0.5, CENTER.getY(), 7.5, 180, 0);
            colony = IColonyManager.getInstance().createColony(level(), CENTER.offset(0, 0, -30), player(), "에버하트 마을", "Medieval Oak");
        });
        server(20, () -> {
            building((AbstractBlockHut<?>) ModBlocks.blockHutTownHall, "fundamentals/townhall", 3, CENTER.offset(0, 0, -30), Rotation.NONE);
            IBuilding home = building((AbstractBlockHut<?>) ModBlocks.blockHutHome, "fundamentals/residence", 4, CENTER.offset(-22, 0, -14), Rotation.NONE);
            building((AbstractBlockHut<?>) ModBlocks.blockHutBuilder, "fundamentals/builder", 3, CENTER.offset(22, 0, -14), Rotation.NONE);
            father = citizen("로한 에버하트", false, -1, 4.5, new int[]{78, 60, 52, 44}, new int[]{2, 0, 0, 0});
            mother = citizen("이레네 문", true, 2, 4.5, new int[]{55, 58, 80, 62}, new int[]{0, 0, 2, 1});
            living = home.getFirstModuleOccurance(LivingBuildingModule.class);
        });
        // 직업마다 다른 MCA 옷
        server(20, () -> {
            String[] names = {"가론", "도리스", "헨릭", "마야", "토빈", "엘사"};
            Block[] huts = {ModBlocks.blockHutBuilder, ModBlocks.blockHutFarmer, ModBlocks.blockHutMiner, ModBlocks.blockHutBaker, ModBlocks.blockHutFisherman, ModBlocks.blockHutHospital};
            for (int i = 0; i < names.length; i++) {
                ICitizenData worker = citizen(names[i] + " 밀러", i % 2 == 1, -4 + i * 1.8, -2, new int[]{40, 40, 40, 40}, new int[4]);
                // 일터가 없으면 MineColonies가 직업을 바로 거둬 간다. 카메라 뒤에 일터 블록만 놓는다
                BlockPos pos = CENTER.offset(-10 + i * 4, 0, 30);
                level().setBlockAndUpdate(pos, huts[i].defaultBlockState());
                IBuilding work = colony.getServerBuildingManager().addNewBuilding((AbstractTileEntityColonyBuilding) level().getBlockEntity(pos), level());
                work.setBuildingLevel(5);
                work.getFirstModuleOccurance(WorkerBuildingModule.class).assignCitizen(worker);
                CREW.add(worker);
            }
        });
        // MineColonies가 연말에 씌우는 산타 모자를 끈다
        client(2, () -> ObfuscationReflectionHelper.setPrivateValue(CitizenDataView.class, null, ItemStack.EMPTY, "cachedDisplaySantaHat"));
        aimAt(new Vec3(0.5, -58.6, -4));
        shot(300, "01_citizens_mca_looks");
        client(2, () -> {
            boolean ok = CREW.stream().allMatch(c -> Puppets.ready(Minecraft.getInstance().level.getEntity(entity(c).getId())));
            ColonyDynasty.LOGGER.info("TOUR {} every citizen has an MCA look", ok ? "PASS" : "FAIL");
            if (!ok) {
                FAILURES.add("MCA looks");
            }
        });
        aim(() -> entity(CREW.get(4)));
        server(2, () -> player().teleportTo(level(), 3.2, CENTER.getY(), 0.6, 180, 0));
        shot(20, "02_closeup");
        server(2, () -> player().teleportTo(level(), 0.5, CENTER.getY(), 7.5, 180, 0));

        // 정착지를 처음 만들면 나오는 화면
        server(5, () -> Views.askToFound(colony));
        expectScreen("a new colony asks to found a dynasty", FoundingScreen.class);
        type("에버하트");
        shot(8, "03_founding");
        press(3, "gui.colonydynasty.found.confirm");
        check("the player founds a dynasty as an undying founder", () -> house() != null && house().name.equals("에버하트") && data().state.regent(house()) != null);
        shot(15, "04_founded");

        // 빈손 우클릭: MineColonies 창과 대화 탭
        clearChat();
        hold(() -> ItemStack.EMPTY);
        aim(() -> entity(mother));
        rightClick();
        // 퀘스트나 불만이 있는 시민은 그 창이 먼저 뜬다. 닫으면 시민 창이 나온다
        client(25, () -> {
            if (((BOScreen) Minecraft.getInstance().screen).getWindow() instanceof WindowInteraction interaction) {
                interaction.close();
            }
        });
        shot(10, "05_citizen_window_tab");
        client(5, () -> {
            var window = ((BOScreen) Minecraft.getInstance().screen).getWindow();
            var tab = window.findPaneOfTypeByID("colonydynastyIcon", ButtonImage.class);
            window.click(tab.getX() + 4, tab.getY() + 4);
        });
        expectScreen("the talk tab opens the conversation", CitizenScreen.class);
        press(5, "deed.colonydynasty.chat");
        press(5, "deed.colonydynasty.praise");
        shot(12, "06_talk");
        closeScreen();
        server(5, () -> SocialService.bond(data(), data().played(player().getUUID()), person(mother)).opinion = 72);
        hold(() -> new ItemStack(Items.DIAMOND));
        client(5, () -> ClientViews.askCitizen(colony.getID(), mother.getId()));
        press(12, "deed.colonydynasty.gift");
        press(8, "deed.colonydynasty.propose");
        shot(12, "07_married");
        check("the proposal is accepted", () -> person(mother).id.equals(data().played(player().getUUID()).partner));
        server(5, () -> {
            colony.getCitizenManager().setMaxCitizens(50);
            Views.sendCitizen(player(), mother, null);
        });
        press(3, "deed.colonydynasty.child");
        closeScreen();
        clearChat();
        server(5, () -> {
            colony.getCitizenManager().setMaxCitizens(50);
            data().pregnancies.replaceAll(p -> new DynastyData.Pregnancy(p.player(), p.spouse(), 0));
            PlayerService.tick(level().getServer());
            Person born = data().state.childrenOf(data().played(player().getUUID()).id).get(0);
            child = Citizens.find(colony, born.id);
            rename(child, (child.isFemale() ? "레아" : "레온") + " 에버하트");
            pin(entity(child), 0.8, 4.6);
        });
        aim(() -> entity(child));
        shot(30, "08_child");
        check("the child is a member of the house", () -> house().id.equals(person(child).house) && person(child).houseGeneration == 2);

        // 아이가 자라 왕위에 오르고 혼인한다
        clearChat();
        server(5, () -> grow(child));
        shot(20, "09_crowned");
        check("the grown child is crowned", () -> person(child).id.equals(house().ruler));
        server(5, () -> {
            bride = citizen(child.isFemale() ? "카일 그레이" : "세라 그레이", !child.isFemale(), 2.6, 4.6, new int[]{50, 72, 48, 77}, new int[]{0, 2, 0, 1});
            DynastyService.marry(child, bride);
            for (String name : new String[]{"아델", "로웬", "이든"}) {
                ICitizenData kid = birth(child, bride);
                rename(kid, name + " 에버하트");
                CREW.add(kid);
                heir = heir == null ? kid : heir;
            }
            ICitizenData sibling = Citizens.create(colony, "", true, true, null);
            sibling.setName("마리 에버하트");
            Person me = data().played(player().getUUID());
            Person person = data().state.addChild(UUID.randomUUID(), "마리 에버하트", true, new Genome(new int[]{60, 44, 70, 52}, new int[]{0, 0, 1, 0}), me, person(mother));
            person.colony = Citizens.key(colony);
            ((PersonHolder) sibling).colonydynasty$setPerson(person.id);
            Citizens.spawn(colony, sibling, CENTER.offset(-3, 0, 3));
            CREW.add(sibling);
        });

        // 가계도
        clearChat();
        hold(() -> new ItemStack(ModItems.CHRONICLE.get()));
        aim(() -> entity(child));
        rightClick();
        expectScreen("the chronicle opens the family tree", FamilyTreeScreen.class);
        shot(15, "10_family_tree");
        client(3, () -> hover(Minecraft.getInstance().screen.width / 2.0, Minecraft.getInstance().screen.height / 2.0 + 4));
        shot(5, "11_family_tree_tooltip");
        client(3, () -> hover(2, 2));
        closeScreen();

        // 궁정 사건: 알림을 누른 것과 같은 명령으로 창을 열고 답한다
        clearChat();
        server(5, () -> CREW.stream().filter(c -> c.getName().startsWith("로웬")).forEach(ClientTour::grow));
        court(CourtEvent.INHERITANCE, "21_court_inheritance");
        client(3, () -> hover(Minecraft.getInstance().screen.width / 2.0 - 120, Minecraft.getInstance().screen.height / 2.0 + 60));
        shot(8, "22_court_tooltip");
        client(3, () -> hover(2, 2));
        press(3, "court.colonydynasty.inheritance.settle");
        shot(15, "23_court_answer");
        check("the court event is settled", () -> house().court == null && house().courtTicks > 0);
        press(3, "gui.done");
        court(CourtEvent.AFFAIR, "24_court_affair");
        press(3, "court.colonydynasty.affair.ignore");
        closeScreen();
        court(CourtEvent.ILLNESS, "25_court_illness");
        press(3, "court.colonydynasty.illness.physician");
        closeScreen();

        // 때가 되면 저절로 열리고, 답하지 않으면 저절로 끝난다
        server(5, () -> {
            house().courtTicks = 1;
            PlayerService.tick(level().getServer());
        });
        check("a court event starts on its own", () -> house().court != null && house().courtTicks > Life.DAY);
        shot(5, "26_court_notice");
        server(5, () -> {
            house().courtTicks = 1;
            PlayerService.tick(level().getServer());
        });
        check("an unanswered court event ends on its own", () -> house().court == null && house().courtTicks > Life.DAY);

        // 왕국 화면: 시민 플레이어의 청원을 듣는다. 다른 플레이어는 역할만 만들어 둔다
        server(5, () -> {
            guest("늑대", false, "Wolf", Petition.Kind.OFFICE);
            guest("이슬", true, null, Petition.Kind.SETTLE);
        });
        client(5, () -> Minecraft.getInstance().player.connection.sendCommand("dynasty realm"));
        expectScreen("the realm opens", BoardScreen.class);
        shot(12, "27_realm_petition");
        press(3, "realm.colonydynasty.accept");
        shot(12, "28_realm_answer");
        check("the minister is appointed", () -> house().petitions.size() == 1);
        closeScreen();
        server(5, () -> GUESTS.forEach(id -> {
            data().state.houses().stream().filter(h -> id.equals(h.lord)).toList().forEach(data().state::removeHouse);
            data().roles.remove(id);
            house().petitions.clear();
            colony.getPermissions().removePlayer(id);
        }));

        // 죽지 않고 딸의 삶으로 옮겨 간다
        clearChat();
        server(5, () -> {
            ICitizenData daughter = colony.getCitizenManager().getCitizens().stream().filter(c -> c.getName().startsWith("마리")).findFirst().orElseThrow();
            grow(daughter);
            pin(entity(daughter), -0.6, 3);
            Views.sendCitizen(player(), daughter, null);
        });
        shot(15, "15_become");
        press(3, "deed.colonydynasty.become");
        shot(5, "16_become_confirm");
        press(25, "gui.yes");
        client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(25, "17_become_done");
        client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        check("the living player moves to a child", () -> data().played(player().getUUID()).name.startsWith("마리")
                && colony.getCitizenManager().getCitizens().stream().anyMatch(c -> c.getName().startsWith("Dev")));

        // 수명이 있는 통치자로 바꾸고, 죽어서 후계자를 이어받는다
        clearChat();
        client(5, () -> Minecraft.getInstance().setScreen(new SettingsScreen(null)));
        shot(10, "12_settings");
        client(3, () -> {
            CompoundTag tag = new CompoundTag();
            tag.putString("type", "mortal");
            tag.putBoolean("mortal", true);
            Net.toServer(tag);
        });
        closeScreen();
        check("the role can be changed later", () -> data().roles.get(player().getUUID()).mortal);
        server(10, () -> {
            grow(heir);
            pin(entity(heir), 0.5, 1);
            house().ruler = data().played(player().getUUID()).id;
            house().chosenHeir = person(heir).id;
        });
        server(20, () -> {
            data().played(player().getUUID()).age = 1000 * Life.DAY;
            PlayerService.tick(level().getServer());
        });
        client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        aimAt(new Vec3(0.5, -58, -20));
        server(1, () -> player().setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.CROWN.get())));
        shot(25, "13_new_life");
        client(1, () -> ColonyDynasty.LOGGER.info("TOUR head {}", Minecraft.getInstance().player.getItemBySlot(EquipmentSlot.HEAD)));
        check("the player lives on as the heir", () -> data().played(player().getUUID()).name.equals("아델 에버하트") && Citizens.find(colony, data().played(player().getUUID()).id) == null);
        client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        clearChat();
        hold(() -> new ItemStack(ModItems.CHRONICLE.get()));
        rightClick();
        shot(20, "14_own_tree");
        closeScreen();

        // 12대를 이은 가문에서 휠을 올려 시조까지 본다
        server(5, () -> {
            Person person = data().state.addWild(UUID.randomUUID(), "시조 에버하트", false, false, new Genome(new int[]{50, 50, 50, 50}, new int[4]));
            person.house = house().id;
            person.houseGeneration = 1;
            for (int i = 2; i <= 12; i++) {
                person.alive = false;
                Person spouse = data().state.addWild(UUID.randomUUID(), "배우자" + i + " 문", person.female == false, false, person.genome);
                spouse.alive = false;
                if (i > 9) {
                    spouse = data().state.addChild(UUID.randomUUID(), "손님" + i + " 문", !person.female, person.genome,
                            data().state.addWild(UUID.randomUUID(), "장인" + i + " 문", false, false, person.genome), spouse);
                }
                person = data().state.addChild(UUID.randomUUID(), i + "대손 에버하트", i % 2 == 0, person.genome, person, spouse);
            }
            // 오래전에 죽은 것으로 쳐서 기록을 줄여도 초상화가 그대로인지 함께 본다
            for (Person each : List.copyOf(data().state.people())) {
                Looks.of(data(), level(), each);
            }
            Archive.run(data(), 1, 100);
            int archived = Archive.run(data(), 1 + 100 * Life.DAY, 100);
            ColonyDynasty.LOGGER.info("TOUR archived {}", archived);
            Views.openTree(player(), person);
        });
        shot(15, "18_tree_deep");
        for (int i = 0; i < 12; i++) {
            int step = i < 6 ? -1 : 1;
            client(3, () -> ((FamilyTreeScreen) Minecraft.getInstance().screen).scrolled(step));
        }
        shot(10, "19_tree_ancestors");
        for (int i = 0; i < 40; i++) {
            client(2, () -> ((FamilyTreeScreen) Minecraft.getInstance().screen).scrolled(1));
        }
        shot(10, "20_tree_founder");
        closeScreen();

        finish();
    }

    static void finish() {
        client(20, () -> {
            ColonyDynasty.LOGGER.info("TOUR DONE failures={}", FAILURES);
            Minecraft.getInstance().stop();
        });
    }
}
