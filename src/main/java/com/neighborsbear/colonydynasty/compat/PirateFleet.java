package com.neighborsbear.colonydynasty.compat;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/** 해적선 모드의 배를 반사로만 부른다. 컴파일에는 그 모드가 필요 없다. 실패하면 로그 한 줄을 남기고 모두 끈다. */
public final class PirateFleet {
    private static final String ID = "notsofriendlyships";
    private static final String PACKAGE = "com.neighborsbear.notsofriendlyships.";
    private static final String SHIP = "com.talhanation.smallships.world.entity.ship.Ship";
    /** 바다 높이에서 몇 칸 위부터 물을 찾을지. */
    private static final double SURFACE_LOOK = 3.0;
    private static boolean broken;
    private static Api api;

    private PirateFleet() {
    }

    /** 해적선 모드가 있고 아직 잘 되고 있는지. */
    public static boolean available() {
        return !broken && ModList.get().isLoaded(ID);
    }

    /** 배를 띄운다. 가까운 선원 묶음 하나. 실패하면 null. 배는 모드의 목록에서 빼서 그 모드가 몰지 않게 한다. */
    @SuppressWarnings("unchecked")
    public static Object launch(ServerLevel level, double x, double y, double z, float yaw) {
        if (!available()) {
            return null;
        }
        try {
            Api a = api();
            String climate = (String) a.climate.invoke(null, level, BlockPos.containing(x, y, z));
            Object crew = a.pick.invoke(null, climate, level.isNight(), level.isThundering() || level.isRaining(), level.getRandom());
            if (crew == null) {
                return null;
            }
            List<?> ships = (List<?>) a.crewShips.invoke(crew);
            if (ships.isEmpty()) {
                return null;
            }
            ResourceLocation id = (ResourceLocation) ships.get(level.getRandom().nextInt(ships.size()));
            Object ship = a.launch.invoke(null, level, crew, id, x, y, z, yaw, a.climateIndex.invoke(null, climate));
            // 목록에서 빼면 그 모드가 더는 이 배를 몰지 않는다
            List<Object> fleet = (List<Object>) a.fleetShips.invoke(a.fleetOf.invoke(null, level));
            fleet.remove(ship);
            return ship;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return null;
        }
    }

    /** 배의 몸통(엔티티). */
    public static Entity hull(Object pirateShip) {
        try {
            return (Entity) api().shipField.get(pirateShip);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return null;
        }
    }

    /** 키를 잡고 목표로 몬다. sails는 돛 0~4. 목표에 닿았는지는 호출하는 쪽이 본다. */
    public static void sail(Object pirateShip, Vec3 goal, int sails) {
        try {
            Api a = api();
            Object helm = a.helm.invoke(pirateShip);
            a.sail.invoke(helm, goal, null, sails, List.of());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** 배가 막혀 있는지. */
    public static boolean stuck(Object pirateShip) {
        try {
            Api a = api();
            return (boolean) a.isStuck.invoke(a.helm.invoke(pirateShip));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** 돛을 내리고 닻을 던진다. */
    public static void heaveTo(Object pirateShip) {
        try {
            Api a = api();
            a.heaveTo.invoke(a.helm.invoke(pirateShip));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** 배 위의 선원. 죽은 선원도 들어 있다. */
    @SuppressWarnings("unchecked")
    public static List<Mob> crew(Object pirateShip) {
        try {
            return (List<Mob>) api().crew.invoke(pirateShip);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return List.of();
        }
    }

    /** 배를 없앤다. */
    public static void vanish(Object pirateShip) {
        try {
            api().vanish.invoke(pirateShip);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** 아직 해적 표시(빼앗기지 않은 해적선)인지. */
    public static boolean pirate(Entity hull) {
        try {
            Api a = api();
            return (byte) a.markOf.invoke(null, hull) == a.active;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** 가라앉고 있는지. */
    public static boolean sinking(Entity hull) {
        try {
            return (boolean) api().isSinking.invoke(hull);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    /** 해적 표시를 빼앗을 수 있는 상태로 바꾸고, 그 시각을 배에 적는다. */
    public static void beaten(Entity hull, long gameTime) {
        try {
            Api a = api();
            a.markSet.invoke(null, hull, a.beaten);
            CompoundTag tag = (CompoundTag) a.persistentData.invoke(hull);
            tag.putLong(a.beatenAt, gameTime);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** 바닷물의 높이. 물이 없으면 Integer.MIN_VALUE. */
    public static int waterAt(ServerLevel level, double x, double z) {
        try {
            return (int) api().waterAt.invoke(null, level, x, level.getSeaLevel() + SURFACE_LOOK, z);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return Integer.MIN_VALUE;
        }
    }

    /** 물 높이 waterY의 해도. 없으면 null. */
    public static Object chart(ServerLevel level, int waterY) {
        try {
            return api().chartCtor.newInstance(level, waterY, 3);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return null;
        }
    }

    /** 해도에서 (x, z) 둘레 r칸이 열린 물인지. */
    public static boolean open(Object chart, double x, double z, double r) {
        try {
            return chart != null && (boolean) api().open.invoke(chart, x, z, r);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** 두 점 사이가 배가 지나갈 수 있는 열린 물로 이어지는지. */
    public static boolean straight(Object chart, double ax, double az, double bx, double bz) {
        try {
            return chart != null && (boolean) api().straight.invoke(chart, ax, az, bx, bz, 4.0);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private static Api api() throws ReflectiveOperationException {
        if (api == null) {
            api = new Api();
        }
        return api;
    }

    private static void fail(Throwable e) {
        if (!broken) {
            ColonyDynasty.LOGGER.warn("Cannot sail with Not So Friendly Ships, pirate raids go on without ships");
        }
        broken = true;
        api = null;
    }

    /** 한 번 찾은 메서드와 필드. */
    private static final class Api {
        final Class<?> pirateShip = Class.forName(PACKAGE + "ship.PirateShip");
        final Class<?> crewProfile = Class.forName(PACKAGE + "ship.CrewProfile");
        final Class<?> encounters = Class.forName(PACKAGE + "sea.Encounters");
        final Class<?> fleet = Class.forName(PACKAGE + "ship.Fleet");
        final Class<?> helmClass = Class.forName(PACKAGE + "sail.Helm");
        final Class<?> chartClass = Class.forName(PACKAGE + "sail.SeaChart");
        final Class<?> mark = Class.forName(PACKAGE + "ship.PirateMark");
        final Class<?> ship = Class.forName(SHIP);
        final Method climate = encounters.getMethod("climate", ServerLevel.class, BlockPos.class);
        final Method climateIndex = encounters.getMethod("climateIndex", String.class);
        final Method pick = crewProfile.getMethod("pick", String.class, boolean.class, boolean.class, RandomSource.class);
        final Method crewShips = crewProfile.getMethod("ships");
        final Method launch = pirateShip.getMethod("launch", ServerLevel.class, crewProfile, ResourceLocation.class, double.class, double.class, double.class, float.class, int.class);
        final Method fleetOf = fleet.getMethod("of", ServerLevel.class);
        final Method fleetShips = fleet.getMethod("ships");
        final Field shipField = pirateShip.getField("ship");
        final Method helm = pirateShip.getMethod("helm");
        final Method crew = pirateShip.getMethod("crew");
        final Method vanish = pirateShip.getMethod("vanish");
        final Method sail = helmClass.getMethod("sail", Vec3.class, Float.class, int.class, List.class);
        final Method heaveTo = helmClass.getMethod("heaveTo");
        final Method isStuck = helmClass.getMethod("isStuck");
        final Constructor<?> chartCtor = chartClass.getConstructor(ServerLevel.class, int.class, int.class);
        final Method open = chartClass.getMethod("open", double.class, double.class, double.class);
        final Method straight = chartClass.getMethod("straight", double.class, double.class, double.class, double.class, double.class);
        final Method waterAt = chartClass.getMethod("waterAt", ServerLevel.class, double.class, double.class, double.class);
        final Method markOf = mark.getMethod("of", ship);
        final Method markSet = mark.getMethod("set", ship, byte.class);
        final byte active = mark.getField("ACTIVE").getByte(null);
        final byte beaten = mark.getField("BEATEN").getByte(null);
        final String beatenAt = (String) fleet.getField("BEATEN_AT").get(null);
        final Method isSinking = ship.getMethod("isSinking");
        final Method persistentData = ship.getMethod("getPersistentData");

        Api() throws ReflectiveOperationException {
        }
    }
}
