package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 이웃 한 곳이 플레이어 한 명을 대하는 마음과 약속. */
public final class Relation {
    public static final int LIMIT = 100;
    public static final int TRADE = 15;
    public static final int ALLY = 50;
    public static final int HOSTILE = -30;

    /** 이웃이 잊지 않는 일. 사람이 바뀌어도 이야기로 남는다. */
    public enum Memory {
        GIFTS, HELPED, SPARED, KIN, BETRAYED, MURDER, CONQUERED, BURNED_NEIGHBOR, UNJUST_WAR;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Memory byKey(String key) {
            for (Memory memory : values()) {
                if (memory.key().equals(key)) {
                    return memory;
                }
            }
            return null;
        }
    }

    /** 바라는 것 하나를 들어주기로 한 약속. */
    public static final class Favor {
        /** 이만큼씩 어긋나게 새로 바라서, 한 마을의 바라는 것이 한꺼번에 바뀌지 않는다. */
        private static final int STAGGER = 2;

        private final int line;
        /** 들어주기로 한 것의 차례. 없으면 -1. */
        public long turn = -1;
        /** 알아 오거나 다녀오기로 한 일을 마쳤는지. */
        public boolean seen;
        /** 마지막으로 들어주었거나 그만둔 차례. */
        public long last = -1;

        private Favor(int line) {
            this.line = line;
        }

        private long now(long day) {
            return Math.floorDiv(day + (long) line * STAGGER, Want.DAYS);
        }

        public boolean taken() {
            return turn >= 0;
        }

        /** 그날 이 이웃이 바라는 것의 차례. 새로 바랄 때까지 기다려야 하면 -1. */
        public long wanting(long day) {
            return taken() ? turn : now(day) > last ? now(day) : -1;
        }

        /** 바라는 것을 들어주었거나 그만두었다. 이번 차례가 끝날 때까지 새로 바라지 않는다. */
        public void close(long day) {
            last = now(day);
            turn = -1;
            seen = false;
        }
    }

    public int opinion;
    public boolean allied;
    /** 혼인으로 맺어졌는지. */
    public boolean kin;
    public War war;
    /** 이 날까지는 서로 싸우지 않는다. */
    public long truce;
    /** 마지막으로 사절을 보낸 날. */
    public long envoy = -1;
    /** 참이면 플레이어가 이 이웃을 섬긴다. 열흘마다 금을 내고, 이웃의 병사가 플레이어의 힘에 든다. */
    public boolean homage;
    /** 마지막으로 섬기는 금을 낸 날. */
    public long homageDay;
    /** 이 이웃이 바라는 것마다의 약속. 뒤에서부터는 favor로 불러야 생긴다. */
    public final List<Favor> favors = new ArrayList<>();
    /** 지금까지 들어준 부탁의 수. */
    public int helped;
    public final List<Memory> memories = new ArrayList<>();

    public Relation(int opinion) {
        this.opinion = opinion;
    }

    public void change(int amount) {
        opinion = Math.max(-LIMIT, Math.min(LIMIT, opinion + amount));
        if (opinion < 0) {
            allied = false;
        }
    }

    public void remember(Memory memory) {
        if (!memories.contains(memory)) {
            memories.add(memory);
        }
    }

    /** 몇 번째로 바라는 것에 대한 약속. */
    public Favor favor(int line) {
        while (favors.size() <= line) {
            favors.add(new Favor(favors.size()));
        }
        return favors.get(line);
    }

    public boolean hostile() {
        return war != null || opinion <= HOSTILE;
    }

    /** 이 이웃에게 싸움을 걸 명분. 없으면 NONE. */
    public War.Cause cause(double distance, double border) {
        return memories.contains(Memory.MURDER) || memories.contains(Memory.BETRAYED) ? War.Cause.REVENGE
                : opinion <= HOSTILE ? War.Cause.INSULT : kin ? War.Cause.BLOOD : distance <= border ? War.Cause.BORDER : War.Cause.NONE;
    }
}
