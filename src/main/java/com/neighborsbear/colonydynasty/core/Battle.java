package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** 전쟁 중의 싸움 하나. 우리 병사와 적의 수, 사기, 우두머리를 셈한다. 마인크래프트와 상관없는 숫자만 다룬다. */
public final class Battle {
    /** 싸움의 종류. FIELD는 들판, SIEGE는 공성, PLUNDER는 약탈, DEFEND는 이웃이 쳐들어온 싸움이다. */
    public enum Kind {
        FIELD, SIEGE, PLUNDER, DEFEND;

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

    /** 우리 병사에게 내린 명령. */
    public enum Order {
        ATTACK, DEFEND, RETREAT;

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
    /** 한 번에 전장에 나와 있는 적의 최대 수. */
    public static final int FRONT = 12;

    public final Kind kind;
    public final String dimension;
    public final int x;
    public final int y;
    public final int z;
    public Phase phase = Phase.MUSTER;
    public Order order = Order.ATTACK;
    /** 준비 시간에 남은 틱. */
    public int ticks = MUSTER_TICKS;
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
    /** 다음에 나오는 적을 우두머리로 세워야 하는지. */
    public boolean bossReady;
    /** 플레이어가 전장에서 떠난 틱. 가까이 있으면 -1. */
    public long away = -1;
    public final List<Troop> troops = new ArrayList<>();

    public Battle(Kind kind, String dimension, int x, int y, int z, int start) {
        this.kind = kind;
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.start = start;
        this.reserve = start;
    }

    /** 이 싸움 종류에 적이 몇 명 오는지. 이웃의 병사 수 army에 따른다. */
    public static int foes(Kind kind, double army) {
        int base = 4 + (int) (army / 6);
        return switch (kind) {
            case FIELD -> Math.min(30, base);
            case SIEGE -> Math.min(30, base * 3 / 2);
            case PLUNDER -> Math.min(30, Math.max(3, base / 2));
            case DEFEND -> Math.min(10, 3 + (int) (army / 12));
        };
    }

    /** 우두머리가 있는 싸움인지. 들판과 공성에만 있다. */
    public boolean hasLeader() {
        return kind == Kind.FIELD || kind == Kind.SIEGE;
    }

    /** 적 하나가 쓰러진다. 우두머리였다면 후계자가 이으면 true를 돌려준다. */
    public boolean foeDown(boolean leaderWasHit, RandomGenerator random) {
        out = Math.max(0, out - 1);
        morale -= 80.0 / Math.max(1, start);
        if (!leaderWasHit) {
            return false;
        }
        if (!heirUsed && random.nextInt(3) == 0) {
            heirUsed = true;
            bossReady = true;
            morale -= 30;
            return true;
        }
        leader = Leader.GONE;
        morale -= 40;
        return false;
    }

    /** 사기가 20 미만이면 남은 적이 달아난다. */
    public boolean broken() {
        return morale < 20;
    }

    /** 이겼는지. 적이 다 없거나, 우두머리가 죽었거나, 사기가 꺾였다. DEFEND에는 우두머리가 없다. */
    public boolean won() {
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

    /** 싸움의 점수. 후퇴는 진 것의 절반이다. */
    public static int score(Kind kind, boolean won, boolean retreat) {
        if (won) {
            return switch (kind) {
                case FIELD -> 35;
                case SIEGE -> War.END;
                case PLUNDER -> 15;
                case DEFEND -> 20;
            };
        }
        int lost = switch (kind) {
            case FIELD -> -35;
            case SIEGE -> -45;
            case PLUNDER -> -15;
            case DEFEND -> -20;
        };
        return retreat ? lost / 2 : lost;
    }

    /** 다치고도 살아남을 확률. 힘과 지혜(0~100)가 높고 병원이 있으면 높다. */
    public static double survival(int might, int wit, boolean hospital) {
        double value = 0.35 + might * 0.003 + wit * 0.0015 + (hospital ? 0.1 : 0);
        return Math.max(0.35, Math.min(0.9, value));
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
    }
}
