package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeLayoutTest {
    private static final int[] NONE = {};
    private final List<TreeLayout.Kin> family = new ArrayList<>();

    private int add(int[] parents, int[] guardians, int... partners) {
        family.add(new TreeLayout.Kin(parents, guardians, partners));
        return family.size() - 1;
    }

    private int child(int a, int b) {
        return add(new int[]{a, b}, NONE);
    }

    /** 상자가 겹치지 않고, 부모가 위에 있고, 이어진 사람이 모두 선으로 닿는지 본다. */
    private TreeLayout check() {
        TreeLayout tree = new TreeLayout(family);
        for (int i = 0; i < family.size(); i++) {
            for (int j = i + 1; j < family.size(); j++) {
                assertTrue(tree.y[i] != tree.y[j] || Math.abs(tree.x[i] - tree.x[j]) >= TreeLayout.WIDTH, i + " and " + j + " overlap");
            }
            for (int parent : family.get(i).parents()) {
                assertTrue(tree.y[parent] < tree.y[i], parent + " is not above " + i);
                assertTrue(shares(tree, parent, i, TreeLayout.Kind.BLOOD), parent + " is not joined to " + i);
            }
            for (int guardian : family.get(i).guardians()) {
                assertTrue(shares(tree, guardian, i, TreeLayout.Kind.ADOPTED), guardian + " did not adopt " + i);
            }
            for (int partner : family.get(i).partners()) {
                assertTrue(shares(tree, partner, i, null), partner + " is not married to " + i);
            }
            // 헤어진 사이와 애인은 자기 종류의 선을 가진다. 한 쌍에 여러 관계가 있으면 더 강한 선 하나가 그 자리를 대신한다
            for (int ex : family.get(i).exes()) {
                assertTrue(shares(tree, ex, i, TreeLayout.Kind.DIVORCED) || shares(tree, ex, i, TreeLayout.Kind.MARRIED), ex + " has no line to " + i);
            }
            for (int lover : family.get(i).lovers()) {
                assertTrue(shares(tree, lover, i, TreeLayout.Kind.LOVER) || shares(tree, lover, i, TreeLayout.Kind.MARRIED)
                        || shares(tree, lover, i, TreeLayout.Kind.DIVORCED), lover + " has no line to " + i);
            }
        }
        for (int b = 0; b < tree.bonds.size(); b++) {
            joined(tree, b);
        }
        return tree;
    }

    private static boolean shares(TreeLayout tree, int a, int b, TreeLayout.Kind kind) {
        return tree.bonds.stream().anyMatch(bond -> (kind == null || bond.kind() == kind) && bond.has(a) && bond.has(b));
    }

    /** 한 집안의 선은 끊기지 않고 그 사람들 모두에게 닿는다. */
    private static void joined(TreeLayout tree, int bond) {
        List<TreeLayout.Line> left = new ArrayList<>(tree.lines.stream().filter(l -> l.bond() == bond).toList());
        List<TreeLayout.Line> reached = new ArrayList<>(List.of(left.remove(0)));
        for (int i = 0; i < reached.size(); i++) {
            TreeLayout.Line at = reached.get(i);
            left.removeIf(line -> touches(at, line.x1(), line.y1(), line.x2(), line.y2(), 0) && reached.add(line));
        }
        assertTrue(left.isEmpty(), "Bond " + tree.bonds.get(bond) + " is broken");
        Set<Integer> people = new HashSet<>(tree.bonds.get(bond).upper());
        people.addAll(tree.bonds.get(bond).lower());
        // 나란한 부부는 가운데의 혼인선으로 이어진다
        boolean couple = tree.bonds.stream().anyMatch(b -> (b.kind() == TreeLayout.Kind.MARRIED || b.kind() == TreeLayout.Kind.DIVORCED
                || b.kind() == TreeLayout.Kind.LOVER || b.kind() == TreeLayout.Kind.PARENTS) && b.upper().equals(tree.bonds.get(bond).upper()));
        for (int person : people) {
            assertTrue(couple && tree.bonds.get(bond).upper().contains(person) || reached.stream().anyMatch(l -> touches(l, tree.x[person], tree.y[person], tree.x[person] + TreeLayout.WIDTH, tree.y[person] + TreeLayout.HEIGHT, 0)),
                    person + " is not reached by " + tree.bonds.get(bond));
        }
    }

    private static boolean touches(TreeLayout.Line line, int x1, int y1, int x2, int y2, int slack) {
        return Math.max(line.x1(), line.x2()) >= Math.min(x1, x2) - slack && Math.min(line.x1(), line.x2()) <= Math.max(x1, x2) + slack
                && Math.max(line.y1(), line.y2()) >= Math.min(y1, y2) - slack && Math.min(line.y1(), line.y2()) <= Math.max(y1, y2) + slack;
    }

    @Test
    void spousesStandTogether() {
        int king = add(NONE, NONE);
        int first = add(NONE, NONE, king);
        int second = add(NONE, NONE, king);
        int third = add(NONE, NONE, king);
        child(king, first);
        child(king, first);
        child(king, second);
        TreeLayout tree = check();
        assertEquals(1, Set.of(tree.y[king]).size());
        for (int wife : new int[]{first, second, third}) {
            assertEquals(tree.y[king], tree.y[wife]);
        }
    }

    @Test
    void tangledFamilies() {
        int a = add(NONE, NONE);
        int b = add(NONE, NONE, a);
        int son = child(a, b);
        int daughter = child(a, b);
        int stranger = add(NONE, NONE, son);
        int niece = child(son, stranger);
        // 고모와 조카, 삼촌과 조카의 혼인
        int nephew = child(son, stranger);
        int knot = child(daughter, nephew);
        // 조부모가 손주를 입양하고, 그 손주가 증조부의 양부모가 된다
        family.set(niece, new TreeLayout.Kin(family.get(niece).parents(), new int[]{a, b}, new int[]{knot}));
        family.set(a, new TreeLayout.Kin(NONE, new int[]{knot}, NONE));
        // 할머니와 손자의 혼인
        child(b, knot);
        check();
        assertEquals(8 + 1, family.size());
    }

    @Test
    void bigRandomFamilies() {
        for (int seed = 0; seed < 60; seed++) {
            family.clear();
            Random random = new Random(seed);
            int size = seed == 0 ? 1000 : 5 + random.nextInt(80);
            for (int i = 0; i < size; i++) {
                int reach = Math.min(i, 40);
                int[] parents = i < 4 || random.nextInt(4) == 0 ? NONE : random.ints(2, i - reach, i).distinct().toArray();
                int[] guardians = i > 4 && random.nextInt(8) == 0 ? random.ints(1, 0, size).filter(g -> g < family.size()).toArray() : NONE;
                int[] partners = i > 2 && random.nextInt(3) == 0 ? random.ints(1 + random.nextInt(2), i - reach, i).distinct().toArray() : NONE;
                int[] exes = i > 2 && random.nextInt(5) == 0 ? random.ints(1, i - reach, i).distinct().toArray() : NONE;
                int[] lovers = i > 2 && random.nextInt(5) == 0 ? random.ints(1 + random.nextInt(2), i - reach, i).distinct().toArray() : NONE;
                family.add(new TreeLayout.Kin(parents, guardians, partners, exes, lovers));
            }
            long start = System.nanoTime();
            check();
            assertTrue(System.nanoTime() - start < 20_000_000_000L);
        }
    }

    @Test
    void exesAndLoversKeepTheirOwnLines() {
        int first = add(NONE, NONE);
        int second = add(NONE, NONE);
        int lover = add(NONE, NONE);
        // 헤어진 사이에도 아이가 남고, 애인은 따로 있다
        child(first, second);
        family.set(first, new TreeLayout.Kin(NONE, NONE, NONE, new int[]{second}, new int[]{lover}));
        TreeLayout tree = check();
        assertTrue(tree.bonds.stream().anyMatch(b -> b.kind() == TreeLayout.Kind.DIVORCED && b.has(first) && b.has(second)), "No divorce line");
        assertTrue(tree.bonds.stream().anyMatch(b -> b.kind() == TreeLayout.Kind.LOVER && b.has(first) && b.has(lover)), "No lover line");
    }

    @Test
    void plainFamiliesDoNotCross() {
        int a = add(NONE, NONE);
        int b = add(NONE, NONE, a);
        for (int i = 0; i < 4; i++) {
            int kid = child(a, b);
            int mate = add(NONE, NONE, kid);
            child(kid, mate);
            child(kid, mate);
        }
        TreeLayout tree = check();
        // 손주는 자기 부모 밑에 모여 있어서 옆 집안의 가로선과 겹치지 않는다
        List<TreeLayout.Line> level = tree.lines.stream().filter(l -> l.y1() == l.y2() && l.y1() > tree.y[2] + TreeLayout.HEIGHT).toList();
        for (TreeLayout.Line one : level) {
            for (TreeLayout.Line other : level) {
                assertTrue(one == other || one.x2() < other.x1() || other.x2() < one.x1(), "Families cross");
            }
        }
    }
}
