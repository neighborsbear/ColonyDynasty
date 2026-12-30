package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyTest {
    @Test
    void favoritesStayAndOnlyTwentyRecentOnesAreKept() {
        List<Party> parties = new ArrayList<>();
        Party favorite = new Party(1, "즐겨찾기");
        favorite.favorite = true;
        favorite.day = 1;
        parties.add(favorite);
        for (int i = 0; i < 25; i++) {
            Party recent = new Party(10 + i, "팀" + i);
            recent.day = i;
            parties.add(recent);
        }
        List<Party> kept = Party.keep(parties);
        assertEquals(21, kept.size());
        assertTrue(kept.get(0).favorite, "The favorite must come first");
        // 나머지는 최근 날짜 순서다. 가장 오래된 다섯은 빠진다
        assertEquals(24L, kept.get(1).day);
        assertFalse(kept.stream().anyMatch(p -> !p.favorite && p.day < 5));
    }

    @Test
    void sameTeamIsTheSamePeopleInAnyOrder() {
        Party party = new Party(1, "팀");
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        party.people.add(a);
        party.people.add(b);
        assertTrue(party.sameAs(List.of(b, a)));
        assertFalse(party.sameAs(List.of(a)));
    }

    @Test
    void squadNamesAreTrimmedAndLimitedToThirtyTwo() {
        assertEquals("활", Squad.clip("  활  "));
        assertEquals(32, Squad.clip("가".repeat(40)).length());
        assertEquals("분대", Squad.clip("   "));
        Squad squad = new Squad(1, "의무", 18);
        assertEquals(2, squad.color);
        UUID person = UUID.randomUUID();
        squad.add(person);
        squad.add(person);
        assertEquals(1, squad.members.size());
        squad.remove(person);
        assertFalse(squad.has(person));
    }
}
