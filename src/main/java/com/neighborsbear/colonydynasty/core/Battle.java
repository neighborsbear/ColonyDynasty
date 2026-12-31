package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** 전쟁 중의 싸움 하나. 우리 병사와 적의 수, 사기, 우두머리를 셈한다. 마인크래프트와 상관없는 숫자만 다룬다. */
public final class Battle {
    /** 싸움의 종류. FIELD는 들판, SIEGE는 공성, PLUNDER는 약탈, DEFEND는 이웃이 쳐들어온 싸움, RIVAL은 다른 플레이어와의 싸움이다. */
    public enum Kind {
        FIELD, SIEGE, PLUNDER, DEFEND, RIVAL;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind byKey(String key) {
            for (Kind kind : values()) {
                if (kind.key().equals(key)) {
                    return kind;
                }
            }
            return FIELD;
        }
    }

    public enum Phase {
        MUSTER, FIGHT, WON, LOST
    }

    /** 우리 병사에게 내린 명령. MOVE는 정해 둔 자리로 가는 명령이다. ESCORT는 플레이어 곁에서 따라다니며 가까운 적을 친다. */
    public enum Order {
        ATTACK, DEFEND, RETREAT, MOVE, ESCORT;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Order byKey(String key) {
            for (Order order : values()) {
                if (order.key().equals(key)) {
                    return order;
                }
            }
            return ATTACK;
        }
    }

    /** 플레이어끼리의 싸움에서 맞서는 상대의 싸움. 저장하지 않는다. 이웃과의 싸움에서는 null이다. */
    public Battle rival;
    /** 플레이어끼리의 싸움에서 상대 플레이어. 저장하지 않는다. */
    public UUID lord;
    /** 플레이어끼리의 싸움에서 전쟁을 신청받은 쪽이면 참. 무기의 붉은 깃발을 정한다. 저장하지 않는다. */
    public boolean asked;
    /** 적 우두머리가 아직 서 있는지. */
    public enum Leader {
        UP, GONE
    }

    /** 우리 병사의 상태. OUT은 전장에 나와 있는 병사다. */
    public enum State {
        READY, OUT, HURT, DEAD;

        public static State byKey(String key) {
            for (State state : values()) {
                if (state.name().equalsIgnoreCase(key)) {
                    return state;
                }
            }
            return READY;
        }
    }

    /** 우리 병사 한 명. 몸은 들고 있지 않는다. 시민의 번호와 사람 id로 찾는다. */
    public static final class Troop {
        public final String colony;
        public final int citizen;
        public final UUID person;
        public final String name;
        public final int might;
        public final int wit;
        public State state = State.READY;
        public Origin origin = Origin.GUARD;
        public Role role = Role.MELEE;
        /** 속한 분대의 id. 없으면 0이다. */
        public long squad;
        /** 이 병사에게만 따로 내린 명령. 없으면 null이고 분대나 전체 명령을 따른다. */
        public Order order;
        /** 정해 둔 자리(x, y, z). MOVE는 가고, DEFEND는 지킬 자리다. 없으면 null이다. */
        public int[] spot;
        /** 모병제에서 싸움을 열 때 돈을 받지 못한 지원병. 체력과 피해가 0.85배다. */
        public boolean unpaid;

        public Troop(String colony, int citizen, UUID person, String name, int might, int wit) {
            this.colony = colony;
            this.citizen = citizen;
            this.person = person;
            this.name = name;
            this.might = might;
            this.wit = wit;
        }
    }

    /** 준비 시간. 60초다. */
    public static final int MUSTER_TICKS = 1200;
    /** 우리 병사의 출처. GUARD는 경비병과 치료사, LEVY는 징집된 어른 시민, VOLUNTEER는 스스로 나선 어른 시민이다. */
    public enum Origin {
        GUARD, LEVY, VOLUNTEER;

        public static Origin byKey(String key) {
            for (Origin origin : values()) {
                if (origin.name().equalsIgnoreCase(key)) {
                    return origin;
                }
            }
            return GUARD;
        }
    }

    /** 우리 병사의 병종. ARCHER는 활을 쏘고, HEALER는 싸우지 않고 쓰러진 편을 일으키고 다친 편을 고친다. */
    public enum Role {
        MELEE, ARCHER, HEALER;

        public static Role byKey(String key) {
            for (Role role : values()) {
                if (role.name().equalsIgnoreCase(key)) {
                    return role;
                }
            }
            return MELEE;
        }
    }

    /** 예약한 공성 무기 하나. 몸은 들고 있지 않는다. 저장한다. */
    public static final class Siege {
        /** WAITING은 자리를 기다림, OUT은 전장에 나와 있음, DONE은 끝까지 쓰임(거둔 것 포함), LOST는 부서짐. */
        public enum State {
            WAITING, OUT, DONE, LOST;

            public static State byKey(String key) {
                for (State state : values()) {
                    if (state.name().equalsIgnoreCase(key)) {
                        return state;
                    }
                }
                return WAITING;
            }
        }

        public final int id;
        public final Engine kind;
        /** 자리(x, y, z). */
        public final int[] spot;
        /** 방향 8방(0~7). 0은 +Z 쪽이다. */
        public int facing;
        /** 적의 무기인지. 싸움이 시작되면 스스로 나오고, 플레이어가 거두거나 돌려받지 못한다. */
        public final boolean foe;
        public State state = State.WAITING;
        /** 남은 내구도. */
        public int health;
        /** 투석기의 목표 땅(x, y, z). 정하지 않았으면 null. */
        public int[] aim;
        /** 투석기로 찍은 적. 저장하지 않는다. */
        public java.util.UUID mark;

        public Siege(int id, Engine kind, int[] spot, int facing, boolean foe) {
            this.id = id;
            this.kind = kind;
            this.spot = spot.clone();
            this.facing = facing;
            this.foe = foe;
            this.health = kind.durability;
        }
    }

    /** 예약한 공성 무기 목록. 저장한다. */
    public final List<Siege> engines = new ArrayList<>();
    /** 적의 무기가 오는 쪽(라디안). 방어전에서만 쓴다. */
    public double foeAngle;
    /** 다음 공성 무기의 번호. */
    public int nextEngine = 1;

    public final Kind kind;
    public final String dimension;
    public final int x;
    public final int y;
    public final int z;
    public Phase phase = Phase.MUSTER;
    public Order order = Order.ATTACK;
    /** 준비 시간에 남은 틱. */
    public int ticks = MUSTER_TICKS;
    /** 한 번에 전장에 나와 있는 적의 최대 수. 0이면 제한이 없다. 설정에서 정한다. 저장하지 않는다. */
    public int front;
    /** 아직 나오지 않은 적. */
    public int reserve;
    /** 나와 있는 적. */
    public int out;
    /** 처음 적의 수. */
    public final int start;
    /** 적의 사기. 줄어들수록 흩어진다. */
    public int morale = 100;
    public Leader leader = Leader.UP;
    /** 우두머리의 후계자를 이미 썼는지. */
    public boolean heirUsed;
    /** 분대마다 내린 명령. 여기 없는 분대는 전체 명령을 따른다. */
    public final Map<Long, Order> orders = new HashMap<>();
    /** 방어전에서 마을에 있던 자리에서 싸우는 전투원 수. 싸움 밖에서 세지 않고 막대의 우리 수에만 더한다. */
    public int garrison;
    /** 다음에 나오는 적을 우두머리로 세워야 하는지. */
    public boolean bossReady;
    /** 플레이어가 전장에서 떠난 틱. 가까이 있으면 -1. */
    public long away = -1;
    /** 이 틱부터 항복을 다시 권할 수 있다. 저장하지 않는다. */
    public long yieldAt;
    public final List<Troop> troops = new ArrayList<>();
    /** 한 번이라도 사기를 깎은 적. 같은 적은 두 번 세지 않는다. 저장하지 않는다. */
    private final Set<Object> counted = Collections.newSetFromMap(new IdentityHashMap<>());
    /** 지금 쓰러져 전장에 없는 적. 저장하지 않는다. */
    private final Set<Object> fallen = Collections.newSetFromMap(new IdentityHashMap<>());

    public Battle(Kind kind, String dimension, int x, int y, int z, int start) {
        this.kind = kind;
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.start = start;
        this.reserve = start;
    }

    /** 이 싸움 종류에 적이 몇 명 오는지. 이웃의 병력 army에 따른다. 들판 70%, 공성 전부, 약탈 40%, 방어 50%, 최소 3명. max가 0보다 크면 그 이상 오지 않는다. */
    public static int foes(Kind kind, double army, int max) {
        double share = switch (kind) {
            case FIELD -> 0.7;
            case SIEGE -> 1.0;
            case PLUNDER -> 0.4;
            case DEFEND -> 0.5;
            case RIVAL -> 1.0;
        };
        // 너무 큰 병력이 정수로 넘치지 않게 먼저 자른다
        double raw = Math.max(0, Math.min(1_000_000, army)) * share;
        int count = Math.max(3, (int) Math.min(1_000_000, Math.floor(raw)));
        return max > 0 ? Math.min(count, max) : count;
    }

    /** 이 분대의 명령. 분대 명령이 없으면 전체 명령을 따른다. */
    public Order orderOf(long squad) {
        return squad == 0 ? order : orders.getOrDefault(squad, order);
    }

    /** 우두머리가 있는 싸움인지. 들판과 공성에만 있다. */
    public boolean hasLeader() {
        return kind == Kind.FIELD || kind == Kind.SIEGE;
    }

    /** 서 있던 적 하나가 쓰러지거나 죽는다. 이미 쓰러진 적이면 아무것도 세지 않는다. 우두머리가 죽었으면(leaderWasHit) 후계자가 이으면 true다. */
    public boolean foeDown(Object foe, boolean leaderWasHit, RandomGenerator random) {
        if (!fallen.add(foe)) {
            return false;
        }
        out = Math.max(0, out - 1);
        if (counted.add(foe)) {
            morale -= 80.0 / Math.max(1, start);
        }
        return leaderWasHit && leaderFell(random);
    }

    /** 몸이 없는 적을 셈하는 자리. 시험과 옛 호출이 쓴다. */
    public boolean foeDown(boolean leaderWasHit, RandomGenerator random) {
        return foeDown(new Object(), leaderWasHit, random);
    }

    /** 쓰러졌던 적이 다시 일어난다. 준비된 수가 아니라 전장의 수로 돌아온다. */
    public void foeRise(Object foe) {
        if (fallen.remove(foe)) {
            out++;
        }
    }

    /** 쓰러진 적이 전장을 떠나거나 쓰러진 채 죽는다. 이미 셈했으므로 수는 바뀌지 않는다. */
    public void forget(Object foe) {
        fallen.remove(foe);
    }

    /** 쓰러진 적인지. 쓰러진 적은 전장의 수에 없다. */
    public boolean isFallen(Object foe) {
        return fallen.contains(foe);
    }

    /** 우두머리가 죽었다. 후계자가 있으면 이어지고 true, 아니면 지도자가 간다. */
    public boolean leaderFell(RandomGenerator random) {
        if (!heirUsed && random.nextInt(3) == 0) {
            heirUsed = true;
            bossReady = true;
            morale -= 30;
            return true;
        }
        leaderGone();
        return false;
    }

    /** 우두머리가 쓰러져 있거나 포박되어 지도자가 간다. 60초가 지났을 때도 이렇게 된다. */
    public void leaderGone() {
        leader = Leader.GONE;
        morale -= 40;
    }

    /** 사기가 20 미만이면 남은 적이 달아난다. */
    public boolean broken() {
        return morale < 20;
    }

    /** 이겼는지. 적이 다 없거나, 우두머리가 죽었거나, 사기가 꺾였다. DEFEND에는 우두머리가 없다. RIVAL은 늘 거짓이다. */
    public boolean won() {
        // 플레이어끼리의 싸움은 이기고 지는 것을 lost로만 정한다
        if (kind == Kind.RIVAL) {
            return false;
        }
        return reserve + out == 0 || hasLeader() && leader == Leader.GONE || broken();
    }

    /** 졌는지. 후퇴를 명령했거나, 플레이어가 쓰러졌는데 서 있는 병사가 없다. */
    public boolean lost(boolean playerUp) {
        return order == Order.RETREAT || !playerUp && standing() == 0;
    }

    /** 서 있는 우리 병사 수. 준비 중인 병사도 센다. */
    public int standing() {
        int count = 0;
        for (Troop troop : troops) {
            if (troop.state == State.READY || troop.state == State.OUT) {
                count++;
            }
        }
        return count;
    }

    /** 항복 권유가 통할 확률(0.02~0.9). 사기가 낮고, 남은 적이 적을수록(ratio는 남은 수 / 처음 수), 말솜씨(0~100)가 높을수록 높다. */
    public static double yield(double morale, double ratio, int charm) {
        double low = clamp01((100 - morale) / 100.0);
        double few = clamp01(1 - ratio);
        double talk = clamp01(charm / 100.0);
        return Math.max(0.02, Math.min(0.9, 0.02 + 0.4 * low + 0.3 * few + 0.2 * talk));
    }

    /** 포로에서 탈출할 확률(0.15~0.75). 힘, 지혜, 재주(각 0~100)의 합이 클수록 높다. */
    public static double escape(int might, int wit, int finesse) {
        double sum = clamp100(might) + clamp100(wit) + clamp100(finesse);
        return Math.max(0.15, Math.min(0.75, 0.15 + sum / 300.0 * 0.6));
    }

    /** 경비병이 구출할 확률(0~0.6). 남은 경비병 수와 힘, 지혜에 따른다. */
    public static double rescue(int guards, int might, int wit) {
        double crowd = clamp01(guards / 10.0) * 0.4;
        double skill = (clamp100(might) + clamp100(wit)) / 200.0 * 0.2;
        return Math.max(0, Math.min(0.6, crowd + skill));
    }

    private static double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static double clamp100(int value) {
        return Math.max(0, Math.min(100, value));
    }

    /** 싸움의 점수. 후퇴는 진 것의 절반이다. */
    public static int score(Kind kind, boolean won, boolean retreat) {
        if (won) {
            return switch (kind) {
                case FIELD -> 35;
                case SIEGE -> War.END;
                case PLUNDER -> 15;
                case DEFEND -> 20;
                case RIVAL -> 35;
            };
        }
        int lost = switch (kind) {
            case FIELD -> -35;
            case SIEGE -> -45;
            case PLUNDER -> -15;
            case DEFEND -> -20;
            case RIVAL -> -35;
        };
        return retreat ? lost / 2 : lost;
    }

    /** 다치고도 살아남을 확률. 힘과 지혜(0~100)가 높고, 병원이 있으면, 살아 있는 의무병이 있으면 높다. 0.35~0.95. */
    public static double survival(int might, int wit, boolean hospital, boolean medic) {
        double value = 0.35 + might * 0.003 + wit * 0.0015 + (hospital ? 0.1 : 0) + (medic ? 0.15 : 0);
        return Math.max(0.35, Math.min(0.95, value));
    }

    /** 저장에서 돌아온 뒤. 전장에 나와 있던 병사는 준비 상태로 돌아가고, 나와 있던 적은 아직 나오지 않은 수로 돌아간다. */
    public void resume() {
        for (Troop troop : troops) {
            if (troop.state == State.OUT) {
                troop.state = State.READY;
            }
        }
        reserve += out;
        out = 0;
        // 나와 있던 공성 무기는 다시 나올 수 있게 기다림으로 돌린다. 값은 다시 내지 않는다
        for (Siege siege : engines) {
            if (siege.state == Siege.State.OUT) {
                siege.state = Siege.State.WAITING;
            }
        }
    }
}
