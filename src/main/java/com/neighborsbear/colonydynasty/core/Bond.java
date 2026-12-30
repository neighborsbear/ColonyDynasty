package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** 한 시민이 한 플레이어에게 품은 마음. */
public final class Bond {
    public static final int LIMIT = 100;
    public static final int HUG = 15;
    public static final int FLIRT = 20;
    /** 이만큼 친해지면 선물 취향을 알려 준다. */
    public static final int CONFIDE = 20;
    public static final int FOLLOW = 10;
    /** 약혼반지를 받아 줄 호감도와, 약혼한 사람의 청혼을 받아 줄 호감도. */
    public static final int ENGAGE = 45;
    public static final int PROPOSE = 60;
    public static final int CHILD = 40;

    /** 지금 게임 날수. 기록의 날에 쓴다. */
    public static long clock;
    /** 호감도가 바뀐 까닭 한 줄. why는 번역 키다. */
    public record Note(long day, int amount, int after, String why, int times) {
    }

    /** 최근 기록 40개. 오래된 것부터. */
    public static final int NOTES = 40;
    public final List<Note> notes = new ArrayList<>();

    public int opinion;
    public long day = -1;
    public int talks;
    public boolean gifted;
    /** 왕이 이 혼인을 허락했는지. 왕가 사람과 결혼하려는 시민 플레이어에게만 쓴다. */
    public boolean blessed;

    /** 사진에 찍힌 수와, 세기 시작한 날. */
    public int photos;
    public long photoDay = -1;
    /** 사진을 찍어도 좋다고 한 날. */
    public long photoLeave = -1;
    /** 마지막으로 찍어 달라는 부탁을 들어준 차례. */
    public long photoTurn = -1;
    /** photoDay부터 둘러댄 횟수. */
    public int excuses;

    /** 사진에 찍힌 사람의 마음. */
    public enum Snap {
        /** 찍어 달라고 했다. */
        WISHED(6),
        /** 미리 물어보았다. */
        ALLOWED(1),
        /** 친한 사이라 반긴다. */
        PLEASED(1),
        /** 친하지만 너무 자주 찍는다. */
        TIRED(-3),
        /** 물어보지 않고 찍었다. */
        SURPRISED(-1),
        /** 싫어하는 사람이 찍었다. */
        ANGRY(-3);

        public final int change;

        Snap(int change) {
            this.change = change;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** 이만큼 친하면 묻지 않고 찍어도 반긴다. */
    public static final int PHOTO = 20;
    private static final int PHOTO_DAYS = 3;

    /** 이 사람이 그날 사진을 찍어 달라고 하는지. 사흘마다 여섯에 하나꼴이다. */
    public boolean wishesPhoto(UUID person, long now) {
        long turn = Math.floorDiv(now, PHOTO_DAYS);
        return opinion >= 0 && turn > photoTurn && Math.floorMod((person.getLeastSignificantBits() ^ turn * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L >>> 32, 6) == 0;
    }

    /**
     * 사진에 찍힌 것을 알아챘다.
     *
     * @param often 이 날수 동안 이보다 많이 찍으면 싫어한다
     */
    public Snap snap(UUID person, long now, int often, int days) {
        if (photoDay < 0 || now - photoDay >= days) {
            photoDay = now;
            photos = 0;
            excuses = 0;
        }
        photos++;
        Snap snap = wishesPhoto(person, now) ? Snap.WISHED : photos > often ? Snap.TIRED : photoLeave == now ? Snap.ALLOWED
                : opinion >= PHOTO ? Snap.PLEASED : opinion > -10 ? Snap.SURPRISED : Snap.ANGRY;
        if (snap == Snap.WISHED) {
            photoTurn = Math.floorDiv(now, PHOTO_DAYS);
        }
        change(snap.change, "reason.colonydynasty.photo");
        return snap;
    }

    /** 찍은 게 아니라고 둘러댄 말이 통하는지. far는 코앞이면 0, 알아챌 수 있는 가장 먼 거리면 1이다. 되풀이할수록 안 통한다. */
    public boolean excuse(double far, int wit, RandomGenerator random) {
        double chance = 0.35 + 0.4 * far + opinion / 200.0 + (wit - 50) / 200.0 - 0.25 * excuses++;
        return random.nextDouble() < Math.max(0.05, Math.min(0.95, chance));
    }

    public Bond(int opinion) {
        this.opinion = opinion;
    }

    /** 호감도를 바꾸고, 실제로 바뀐 만큼을 까닭과 함께 적는다. 같은 날 같은 까닭이면 합친다. */
    public void change(int amount, String why) {
        int before = opinion;
        opinion = Math.max(-LIMIT, Math.min(LIMIT, opinion + amount));
        int real = opinion - before;
        if (real == 0) {
            return;
        }
        Note last = notes.isEmpty() ? null : notes.get(notes.size() - 1);
        if (last != null && last.day() == clock && last.why().equals(why) && Integer.signum(last.amount()) == Integer.signum(real)) {
            notes.set(notes.size() - 1, new Note(clock, last.amount() + real, opinion, why, last.times() + 1));
            return;
        }
        notes.add(new Note(clock, real, opinion, why, 1));
        if (notes.size() > NOTES) {
            notes.remove(0);
        }
    }

    /** 날이 바뀌면 다시 이야기할 수 있다. */
    public void today(long now) {
        if (now != day) {
            day = now;
            talks = 0;
            gifted = false;
        }
    }

    public boolean tired(Personality personality) {
        return talks >= personality.patience;
    }

    /** 부모와 자식 사이가 이만큼 나빠지기 전에는 포옹을 마다하지 않는다. */
    public static final int KIN_HUG = -30;

    /** 부모와 자식 사이의 말과 포옹. 남보다 잘 받아 주고, 포옹은 웬만하면 반긴다. */
    public int talkKin(Deed deed, Personality personality, double mood, RandomGenerator random) {
        if (deed != Deed.HUG) {
            return talk(deed, personality, mood, random, 0.15);
        }
        // 안기는 것을 싫어하는 성격이라도 식구는 다르다
        int taste = Math.max(0, personality.taste(deed));
        talks++;
        int change = random.nextDouble() < (opinion < 0 ? 0.75 : 0.97) ? feel(5 + 2 * taste, personality) : 0;
        change(change, "deed.colonydynasty." + deed.key());
        return change;
    }

    public int talk(Deed deed, Personality personality, double mood, RandomGenerator random) {
        return talk(deed, personality, mood, random, 0);
    }

    /** 말을 걸었을 때 호감도의 변화. mood는 시민의 행복도(0~10)이고, 기분이 좋을수록 잘 받아 준다. */
    private int talk(Deed deed, Personality personality, double mood, RandomGenerator random, double ease) {
        int taste = personality == Personality.ODD ? random.nextInt(3) - 1 : personality.taste(deed);
        double chance = (deed == Deed.CHAT ? 0.8 : 0.6) + 0.25 * taste + opinion / 400.0 + (mood - 5) / 40 - 0.06 * talks + personality.ease + ease;
        if (personality == Personality.ANXIOUS && opinion < CONFIDE) {
            chance -= 0.2;
        }
        talks++;
        int change = random.nextDouble() < chance
                ? (deed == Deed.CHAT ? 3 : 5) + 2 * taste
                : deed == Deed.CHAT ? 0 : -3 + 2 * Math.min(0, taste);
        change = feel(change, personality);
        change(change, "deed.colonydynasty." + deed.key());
        return change;
    }

    /** 같은 일도 성격에 따라 크게도 작게도 느낀다. */
    private static int feel(int change, Personality personality) {
        return switch (personality) {
            case SENSITIVE -> change * 2;
            case GLOOMY -> change > 1 ? change - 1 : change;
            case PEACEFUL -> Math.max(-1, change);
            default -> change;
        };
    }

    /** 선물은 하루에 한 번만 받는다. */
    public int gift(int value, int taste, Personality personality) {
        return gift(value, taste, personality, "deed.colonydynasty.gift");
    }

    /** why는 호감도가 바뀐 까닭이다. */
    public int gift(int value, int taste, Personality personality, String why) {
        gifted = true;
        int change = feel(value + taste + 3 * personality.taste(Deed.GIFT), personality);
        change(change, why);

        return change;
    }
}
