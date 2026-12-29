package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** 불만을 품은 시민의 무리. 이끄는 사람과 그를 따르는 사람들이다. */
public record Faction(Person leader, List<Person> followers, int adults) {
    /** 이만큼이 모이면 왕에게 요구를 내민다. */
    public static final double DEMAND = 0.35;

    /** 시민이 다른 시민에게 품은 마음. 성격과 혈연으로 정하고, 살면서 생긴 마음을 더한다. */
    public static int affinity(Person from, Person to) {
        if (from == to) {
            return 100;
        }
        int score = Math.floorMod(from.id.hashCode() * 31 + to.id.hashCode(), 61) - 30 + from.feelings.getOrDefault(to.id, 0);
        Personality mine = from.personality();
        Personality theirs = to.personality();
        if (mine == theirs) {
            score += 20;
        }
        for (Deed deed : List.of(Deed.CHAT, Deed.JOKE, Deed.STORY, Deed.PRAISE)) {
            score += 6 * mine.taste(deed) * theirs.taste(deed);
        }
        if (to.has(Trait.BEAUTY)) {
            score += 10;
        }
        if (to.id.equals(from.partner)) {
            score += 60;
        }
        if (to.id.equals(from.betrothed)) {
            score += 40;
        }
        if (from.family().anyMatch(to.id::equals) || to.family().anyMatch(from.id::equals)) {
            score += 45;
        } else if (from.family().anyMatch(id -> to.family().anyMatch(id::equals))) {
            score += 25;
        }
        if (from.house != null && from.house.equals(to.house)) {
            score += 10;
        }
        return Math.max(-100, Math.min(100, score));
    }

    /**
     * 가장 큰 무리를 찾는다. 이끄는 사람은 야심이 있는 어른이고, 왕보다 그를 더 따르는 사람들이 모인다.
     *
     * @param opinions 어른마다 왕에게 품은 호감도. adults와 순서가 같다
     * @param watch    첩보관의 도움(0~0.5). 클수록 무리가 모이기 어렵다
     */
    public static Faction find(List<Person> adults, List<Integer> opinions, Collection<Person> loyal, double watch) {
        Faction best = null;
        for (int i = 0; i < adults.size(); i++) {
            Person leader = adults.get(i);
            // 야심: 기지가 뛰어나고 왕을 좋아하지 않는 사람
            if (loyal.contains(leader) || leader.effective(Aptitude.WIT) - opinions.get(i) < 45) {
                continue;
            }
            List<Person> followers = new ArrayList<>();
            for (int j = 0; j < adults.size(); j++) {
                Person person = adults.get(j);
                if (person != leader && !loyal.contains(person) && affinity(person, leader) > opinions.get(j) + 20 + 60 * watch) {
                    followers.add(person);
                }
            }
            if (best == null || followers.size() > best.followers.size()) {
                best = new Faction(leader, followers, adults.size());
            }
        }
        return best == null || best.followers.isEmpty() ? null : best;
    }

    /** 어른 가운데 이 무리의 몫. */
    public double share() {
        return adults == 0 ? 0 : (followers.size() + 1) / (double) adults;
    }

    /** 가까운 순서. 화면에 보여 줄 때 쓴다. */
    public List<Person> closest(int limit) {
        return followers.stream().sorted(Comparator.comparingInt(p -> -affinity(p, leader))).limit(limit).toList();
    }
}
