package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.random.RandomGenerator;

/** 플레이어의 나라와 이웃 사이의 전쟁. score가 100이면 플레이어가, -100이면 이웃이 이긴다. */
public final class War {
    public static final int END = 100;

    /** 전쟁을 일으킨 까닭. 명분이 없으면 다른 나라의 마음을 잃는다. */
    public enum Cause {
        NONE, INSULT, BORDER, BLOOD, REVENGE, LAND;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Cause byKey(String key) {
            for (Cause cause : values()) {
                if (cause.key().equals(key)) {
                    return cause;
                }
            }
            return NONE;
        }
    }

    public final Cause cause;
    /** 이웃이 먼저 쳐들어왔는지. */
    public final boolean defending;
    public int score;
    /** 지금까지 치른 싸움 수. */
    public int battles;
    /** 다음 싸움까지 남은 틱. 플레이어가 접속해 있을 때만 흐른다. */
    public long ticks;
    /** 이웃이 함락되어 처분을 기다리는지. */
    public boolean fallen;
    /** 지금 치르고 있는 싸움. 없으면 null. */
    public Battle battle;

    public War(Cause cause, boolean defending) {
        this.cause = cause;
        this.defending = defending;
    }

    /** 싸움 하나의 결과. */
    public record Clash(boolean won, int change, double ownLosses, double enemyLosses) {
    }

    /** 하루의 싸움을 숫자로 정한다. 강한 쪽이 이기기 쉽지만 약한 쪽에도 기회가 있다. */
    public Clash fight(double own, double enemy, RandomGenerator random) {
        double odds = odds(own, enemy);
        double roll = random.nextDouble();
        boolean won = roll < odds;
        double edge = won ? own / Math.max(1, enemy) : enemy / Math.max(1, own);
        int change = (int) Math.round(12 + 10 * Math.min(2, edge) + random.nextInt(6));
        score = Math.max(-END, Math.min(END, score + (won ? change : -change)));
        battles++;
        return new Clash(won, change, won ? 0.03 : 0.08, won ? 0.10 : 0.04);
    }

    /** 한 싸움에서 이길 확률. */
    public static double odds(double own, double enemy) {
        double power = Math.pow(Math.max(0.1, own), 1.5);
        return power / (power + Math.pow(Math.max(0.1, enemy), 1.5));
    }

    public boolean won() {
        return fallen || score >= END;
    }

    public boolean lost() {
        return score <= -END;
    }
}
