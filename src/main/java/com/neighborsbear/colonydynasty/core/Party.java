package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** 원정 팀 하나의 기억. 사람 목록, 이름, 즐겨찾기, 마지막으로 보낸 날과 곳을 담는다. */
public final class Party {
    /** 즐겨찾기가 아닌 팀을 남기는 최대 수. */
    public static final int RECENT = 20;

    public final long id;
    public String name;
    public boolean favorite;
    /** 마지막으로 보낸 날(게임 날짜). 보낸 적이 없으면 -1이다. */
    public long day = -1;
    /** 마지막으로 보낸 곳. */
    public String to = "";
    public final List<UUID> people = new ArrayList<>();

    public Party(long id, String name) {
        this.id = id;
        this.name = Squad.clip(name);
    }

    /** 사람 목록이 같은지. 순서는 상관없다. */
    public boolean sameAs(List<UUID> others) {
        return people.size() == others.size() && people.containsAll(others) && others.containsAll(people);
    }

    /** 즐겨찾기가 위, 그다음 최근에 보낸 순서. */
    public static final Comparator<Party> ORDER = Comparator.comparing((Party party) -> !party.favorite)
            .thenComparing(Comparator.comparingLong((Party party) -> -party.day));

    /** 즐겨찾기는 모두 두고, 나머지는 최근 RECENT개만 남긴다. 남긴 팀은 ORDER 순서로 돌려준다. */
    public static List<Party> keep(List<Party> parties) {
        List<Party> sorted = new ArrayList<>(parties);
        sorted.sort(ORDER);
        List<Party> kept = new ArrayList<>();
        int recent = 0;
        for (Party party : sorted) {
            if (party.favorite) {
                kept.add(party);
            } else if (recent < RECENT) {
                kept.add(party);
                recent++;
            }
        }
        return kept;
    }
}
