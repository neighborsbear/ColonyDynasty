package com.neighborsbear.colonydynasty.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;

import java.util.Map;
import java.util.Set;

/**
 * 가계도의 자리. 재혼, 여러 배우자, 입양, 친척끼리의 혼인처럼 꼬인 집안도 사람마다 한 번씩만 놓고 모두 선으로 잇는다.
 * 부모는 늘 자식보다 위에 있고, 배우자는 될 수 있으면 나란히 놓는다. 사람의 상자는 서로 겹치지 않는다.
 */
public final class TreeLayout {
    public static final int WIDTH = 78;
    public static final int HEIGHT = 30;
    private static final int GAP = 10;
    private static final int COUPLE = 14;
    /** 여러 대를 건너는 선이 지나가는 자리의 너비. */
    private static final int THREAD = 6;
    private static final int LANE = 5;
    private static final int MARGIN = 10;
    private static final int SWEEPS = 16;

    /** 한 사람의 가족. 값은 사람의 차례다. exes는 헤어진 배우자, lovers는 애인이다. */
    public record Kin(int[] parents, int[] guardians, int[] partners, int[] exes, int[] lovers) {
        public Kin(int[] parents, int[] guardians, int[] partners) {
            this(parents, guardians, partners, new int[0], new int[0]);
        }
    }

    /** 선의 종류. 짝의 종류는 배우자, 이혼, 애인, 아이만 같이 둔 사이(PARENTS) 가운데 하나다. */
    public enum Kind {
        BLOOD, ADOPTED, MARRIED, DIVORCED, LOVER, PARENTS
    }

    /** 함께 이어진 사람들. 부모(또는 부부)와 그 자식들이다. */
    public record Bond(Kind kind, List<Integer> upper, List<Integer> lower) {
        public boolean has(int person) {
            return upper.contains(person) || lower.contains(person);
        }
    }

    /** 선 한 토막. bond는 bonds의 차례다. tip이면 자식 상자 윗변에 닿는 화살표 자리다. */
    public record Line(int x1, int y1, int x2, int y2, int bond, boolean tip) {
        public Line(int x1, int y1, int x2, int y2, int bond) {
            this(x1, y1, x2, y2, bond, false);
        }
    }

    /** 한 틈(층과 층 사이)을 지나는 선. */
    private record Route(int gap, int bond, List<Integer> upper, List<Integer> lower) {
    }

    /** 사람마다 상자의 왼쪽 위. */
    public final int[] x;
    public final int[] y;
    public final List<Bond> bonds = new ArrayList<>();
    public final List<Line> lines = new ArrayList<>();

    private final int count;
    private final List<Kin> kin;
    private final int[] group;
    private final List<List<Integer>> members = new ArrayList<>();
    private final List<Set<Integer>> down = new ArrayList<>();
    /** 짝과 그 종류. 같은 짝이면 배우자, 이혼, 애인, 부모 순으로 더 가까운 것을 쓴다. */
    private final Map<List<Integer>, Kind> couples = new LinkedHashMap<>();
    private int[] layer;
    /** 사람 다음의 번호는 여러 대를 건너는 선이 지나가는 자리다. */
    private final List<Integer> threadLayer = new ArrayList<>();
    private final List<Integer> threadBond = new ArrayList<>();
    private final List<Route> routes = new ArrayList<>();
    private List<List<List<Integer>>> rows = new ArrayList<>();
    private List<List<Integer>> above;
    private List<List<Integer>> below;
    private double[] middle;

    public TreeLayout(List<Kin> kin) {
        this.kin = kin;
        count = kin.size();
        x = new int[count];
        y = new int[count];
        group = new int[count];
        for (int i = 0; i < count; i++) {
            group[i] = i;
            members.add(new ArrayList<>(List.of(i)));
            down.add(new LinkedHashSet<>());
        }
        if (count == 0) {
            return;
        }
        groups();
        layers();
        connect();
        order();
        spread();
        draw();
    }

    // ---- 누구와 나란히, 누구보다 아래에 놓을지 ----

    private void groups() {
        for (int i = 0; i < count; i++) {
            for (int parent : kin.get(i).parents) {
                down.get(parent).add(i);
            }
        }
        for (int i = 0; i < count; i++) {
            for (int partner : kin.get(i).partners) {
                couple(pair(i, partner), Kind.MARRIED);
            }
            for (int ex : kin.get(i).exes) {
                couple(pair(i, ex), Kind.DIVORCED);
            }
            for (int lover : kin.get(i).lovers) {
                couple(pair(i, lover), Kind.LOVER);
            }
            int[] parents = kin.get(i).parents;
            if (parents.length == 2) {
                couple(pair(parents[0], parents[1]), Kind.PARENTS);
            }
        }
        for (List<Integer> couple : couples.keySet()) {
            int a = group[couple.get(0)];
            int b = group[couple.get(1)];
            // 한쪽이 다른 쪽의 조상인 부부는 나란히 놓을 수 없다
            if (a != b && !leads(a, b) && !leads(b, a)) {
                for (int person : members.get(b)) {
                    group[person] = a;
                }
                members.get(a).addAll(members.get(b));
                members.get(b).clear();
            }
        }
        for (int i = 0; i < count; i++) {
            for (int guardian : kin.get(i).guardians) {
                if (group[i] != group[guardian] && !leads(group[i], group[guardian])) {
                    down.get(guardian).add(i);
                }
            }
        }
    }

    private void couple(List<Integer> pair, Kind kind) {
        couples.merge(pair, kind, (old, now) -> old.ordinal() <= now.ordinal() ? old : now);
    }

    private static List<Integer> pair(int a, int b) {
        return List.of(Math.min(a, b), Math.max(a, b));
    }

    /** from에서 자식을 따라 내려가면 to가 나오는지. */
    private boolean leads(int from, int to) {
        boolean[] seen = new boolean[count];
        Deque<Integer> queue = new ArrayDeque<>(List.of(from));
        seen[from] = true;
        while (!queue.isEmpty()) {
            for (int person : members.get(queue.poll())) {
                for (int child : down.get(person)) {
                    int next = group[child];
                    if (next == to) {
                        return true;
                    }
                    if (!seen[next]) {
                        seen[next] = true;
                        queue.add(next);
                    }
                }
            }
        }
        return false;
    }

    private void layers() {
        int[] waiting = new int[count];
        int[] depth = new int[count];
        for (Set<Integer> children : down) {
            children.forEach(child -> waiting[group[child]]++);
        }
        boolean[] top = new boolean[count];
        Deque<Integer> queue = new ArrayDeque<>();
        List<Integer> sorted = new ArrayList<>();
        for (int g = 0; g < count; g++) {
            if (!members.get(g).isEmpty() && waiting[g] == 0) {
                top[g] = true;
                queue.add(g);
            }
        }
        while (!queue.isEmpty()) {
            int g = queue.poll();
            sorted.add(g);
            for (int person : members.get(g)) {
                for (int child : down.get(person)) {
                    int next = group[child];
                    depth[next] = Math.max(depth[next], depth[g] + 1);
                    if (--waiting[next] == 0) {
                        queue.add(next);
                    }
                }
            }
        }
        // 부모를 모르는 사람은 자식 바로 위에 놓는다
        for (int g : sorted) {
            if (top[g]) {
                members.get(g).stream().flatMap(p -> down.get(p).stream()).mapToInt(c -> depth[group[c]]).min().ifPresent(least -> depth[g] = least - 1);
            }
        }
        int least = sorted.stream().mapToInt(g -> depth[g]).min().orElse(0);
        layer = new int[count];
        for (int i = 0; i < count; i++) {
            layer[i] = depth[group[i]] - least;
        }
    }

    // ---- 무엇을 선으로 이을지 ----

    private void connect() {
        Map<List<Integer>, List<Integer>> blood = new LinkedHashMap<>();
        Map<List<Integer>, List<Integer>> adopted = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            if (kin.get(i).parents.length > 0) {
                blood.computeIfAbsent(sorted(kin.get(i).parents), k -> new ArrayList<>()).add(i);
            }
            List<Integer> over = new ArrayList<>();
            for (int guardian : sorted(kin.get(i).guardians)) {
                if (layer[guardian] < layer[i]) {
                    over.add(guardian);
                } else {
                    // 자기 자손에게 입양된 사람처럼 위에 놓을 수 없으면 나란한 사이처럼 잇는다
                    bond(Kind.ADOPTED, List.of(guardian, i), List.of());
                }
            }
            if (!over.isEmpty()) {
                adopted.computeIfAbsent(over, k -> new ArrayList<>()).add(i);
            }
        }
        blood.forEach((parents, children) -> bond(Kind.BLOOD, parents, children));
        adopted.forEach((parents, children) -> bond(Kind.ADOPTED, parents, children));
        // 배우자, 이혼, 애인은 아이가 있어도 자기 선을 하나 갖는다. 부모만 같이 둔 짝은 아이의 선으로 충분하다
        for (Map.Entry<List<Integer>, Kind> couple : couples.entrySet()) {
            List<Integer> pair = couple.getKey();
            if (layer[pair.get(0)] != layer[pair.get(1)] && (couple.getValue() != Kind.PARENTS || !blood.containsKey(pair))) {
                bond(couple.getValue(), pair, List.of());
            }
        }
    }

    private static List<Integer> sorted(int[] people) {
        return Arrays.stream(people).sorted().distinct().boxed().toList();
    }

    private void bond(Kind kind, List<Integer> upper, List<Integer> lower) {
        int id = bonds.size();
        bonds.add(new Bond(kind, upper, lower));
        int first = lower.isEmpty() ? upper.stream().mapToInt(p -> layer[p]).max().orElseThrow() + 1 : lower.stream().mapToInt(p -> layer[p]).min().orElseThrow();
        int last = lower.stream().mapToInt(p -> layer[p]).max().orElse(first);
        List<Integer> ends = new ArrayList<>();
        for (int person : upper) {
            int at = person;
            for (int l = layer[person] + 1; l < first; l++) {
                int next = thread(l, id);
                routes.add(new Route(l, id, List.of(at), List.of(next)));
                at = next;
            }
            ends.add(at);
        }
        for (int gap = first; gap <= last; gap++) {
            int here = gap;
            List<Integer> to = new ArrayList<>(lower.stream().filter(p -> layer[p] == here).toList());
            if (gap < last) {
                to.add(thread(gap, id));
            }
            routes.add(new Route(gap, id, ends, to));
            ends = to.isEmpty() ? List.of() : List.of(to.get(to.size() - 1));
        }
    }

    private int thread(int at, int bond) {
        threadLayer.add(at);
        threadBond.add(bond);
        return count + threadLayer.size() - 1;
    }

    private int layerOf(int node) {
        return node < count ? layer[node] : threadLayer.get(node - count);
    }

    // ---- 층 안에서의 차례 ----

    private void order() {
        int total = count + threadLayer.size();
        above = lists(total);
        below = lists(total);
        for (Route route : routes) {
            for (int up : route.upper) {
                for (int low : route.lower) {
                    above.get(low).add(up);
                    below.get(up).add(low);
                }
            }
        }
        int deepest = 0;
        for (int i = 0; i < total; i++) {
            deepest = Math.max(deepest, layerOf(i));
        }
        List<List<Integer>> blocks = new ArrayList<>();
        int[] block = new int[total];
        for (List<Integer> people : members) {
            if (!people.isEmpty()) {
                people.forEach(p -> block[p] = blocks.size());
                blocks.add(chain(people));
            }
        }
        for (int i = count; i < total; i++) {
            block[i] = blocks.size();
            blocks.add(List.of(i));
        }
        for (int i = 0; i <= deepest; i++) {
            rows.add(new ArrayList<>());
        }
        // 위에서부터 자식을 따라 내려가며 늘어놓으면 꼬이지 않은 집안은 이것만으로 선이 겹치지 않는다
        boolean[] placed = new boolean[blocks.size()];
        List<Integer> starts = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            starts.add(i);
        }
        starts.sort(Comparator.comparingInt(this::layerOf));
        for (int start : starts) {
            Deque<Integer> stack = new ArrayDeque<>(List.of(block[start]));
            while (!stack.isEmpty()) {
                int at = stack.pop();
                if (placed[at]) {
                    continue;
                }
                placed[at] = true;
                rows.get(layerOf(blocks.get(at).get(0))).add(blocks.get(at));
                List<Integer> next = blocks.get(at).stream().flatMap(n -> below.get(n).stream()).map(n -> block[n]).distinct().toList();
                for (int i = next.size() - 1; i >= 0; i--) {
                    stack.push(next.get(i));
                }
            }
        }
        middle = new double[total];
        rank();
        long fewest = crossings();
        List<List<List<Integer>>> best = copy();
        for (int sweep = 0; sweep < SWEEPS && fewest > 0; sweep++) {
            boolean falling = sweep % 2 == 0;
            for (int i = 0; i <= deepest; i++) {
                List<List<Integer>> row = rows.get(falling ? i : deepest - i);
                List<List<Integer>> near = falling ? above : below;
                Map<List<Integer>, Double> wish = new java.util.IdentityHashMap<>();
                for (int b = 0; b < row.size(); b++) {
                    List<Integer> each = row.get(b);
                    if (pull(each, near) > pull(reversed(each), near)) {
                        each = reversed(each);
                        row.set(b, each);
                    }
                    double at = each.stream().mapToDouble(n -> middle[n]).average().orElse(0);
                    wish.put(each, each.stream().flatMap(n -> near.get(n).stream()).mapToDouble(n -> middle[n]).average().orElse(at));
                }
                row.sort(Comparator.comparingDouble(wish::get));
                rank(row);
            }
            long now = crossings();
            if (now < fewest) {
                fewest = now;
                best = copy();
            }
        }
        rows = best;
    }

    private static List<List<Integer>> lists(int size) {
        List<List<Integer>> lists = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            lists.add(new ArrayList<>());
        }
        return lists;
    }

    private static List<Integer> reversed(List<Integer> list) {
        List<Integer> reversed = new ArrayList<>(list);
        Collections.reverse(reversed);
        return reversed;
    }

    private List<List<List<Integer>>> copy() {
        List<List<List<Integer>>> copy = new ArrayList<>();
        rows.forEach(row -> copy.add(new ArrayList<>(row)));
        return copy;
    }

    /** 배우자끼리 옆에 오도록 늘어놓는다. 배우자가 여럿인 사람은 두 배우자 사이에 온다. */
    private List<Integer> chain(List<Integer> people) {
        Set<Integer> left = new LinkedHashSet<>(people.stream().sorted(Comparator.comparingInt((Integer p) -> mates(p, people).size()).thenComparing(p -> p)).toList());
        List<Integer> chain = new ArrayList<>();
        while (!left.isEmpty()) {
            Integer at = left.iterator().next();
            while (at != null) {
                left.remove(at);
                chain.add(at);
                at = mates(at, people).stream().filter(left::contains).findFirst().orElse(null);
            }
        }
        return chain;
    }

    private List<Integer> mates(int person, List<Integer> people) {
        return couples.keySet().stream().filter(c -> c.contains(person)).map(c -> c.get(0) == person ? c.get(1) : c.get(0)).filter(people::contains).toList();
    }

    /** 늘어놓은 차례를 0~1의 자리로 적는다. */
    private void rank() {
        rows.forEach(this::rank);
    }

    private void rank(List<List<Integer>> row) {
        int size = row.stream().mapToInt(List::size).sum();
        int at = 0;
        for (List<Integer> block : row) {
            for (int node : block) {
                middle[node] = (at++ + 0.5) / size;
            }
        }
    }

    private double pull(List<Integer> block, List<List<Integer>> near) {
        if (block.size() < 2) {
            return 0;
        }
        double sum = 0;
        for (int i = 0; i < block.size(); i++) {
            double wish = near.get(block.get(i)).stream().mapToDouble(n -> middle[n]).average().orElse(Double.NaN);
            sum -= Double.isNaN(wish) ? 0 : wish * i;
        }
        return sum;
    }

    private long crossings() {
        long sum = 0;
        for (int l = 0; l + 1 < rows.size(); l++) {
            List<double[]> edges = new ArrayList<>();
            for (List<Integer> block : rows.get(l)) {
                for (int up : block) {
                    below.get(up).stream().map(low -> middle[low]).sorted().forEach(low -> edges.add(new double[]{middle[up], low}));
                }
            }
            for (int i = 0; i < edges.size(); i++) {
                for (int j = i + 1; j < edges.size(); j++) {
                    if (edges.get(j)[1] < edges.get(i)[1] && edges.get(j)[0] > edges.get(i)[0]) {
                        sum++;
                    }
                }
            }
        }
        return sum;
    }

    // ---- 가로 자리 ----

    private static int width(int node, int count) {
        return node < count ? WIDTH : THREAD;
    }

    /** 이웃한 층의 가족 가까이로 가되 차례와 간격을 지킨다. */
    private void spread() {
        List<int[]> order = new ArrayList<>();
        List<int[]> offsets = new ArrayList<>();
        for (List<List<Integer>> row : rows) {
            int[] nodes = row.stream().flatMap(List::stream).mapToInt(n -> n).toArray();
            int[] offset = new int[nodes.length];
            int at = 0;
            for (List<Integer> block : row) {
                for (int i = 0; i < block.size(); i++) {
                    if (at > 0) {
                        offset[at] = offset[at - 1] + (width(nodes[at - 1], count) + width(nodes[at], count)) / 2 + (i > 0 ? COUPLE : GAP);
                    }
                    middle[nodes[at]] = offset[at];
                    at++;
                }
            }
            order.add(nodes);
            offsets.add(offset);
        }
        for (int round = 0; round < 60; round++) {
            int way = round >= 50 ? 2 : round % 2;
            for (int i = 0; i < order.size(); i++) {
                int l = way == 1 ? order.size() - 1 - i : i;
                settle(order.get(l), offsets.get(l), way);
            }
        }
        double least = Arrays.stream(middle).min().orElse(0);
        for (int i = 0; i < middle.length; i++) {
            middle[i] = Math.floor(middle[i] - least) + WIDTH / 2.0;
        }
        for (int i = 0; i < count; i++) {
            x[i] = (int) middle[i] - WIDTH / 2;
        }
    }

    /** 바라는 자리에서 벗어난 제곱의 합이 가장 작게 놓는다. 겹치는 이웃끼리는 한 덩어리로 움직인다. */
    private void settle(int[] nodes, int[] offset, int way) {
        int size = nodes.length;
        double[] sum = new double[size];
        double[] weight = new double[size];
        int[] length = new int[size];
        int blocks = 0;
        for (int i = 0; i < size; i++) {
            double wish = 0;
            double pull = 0;
            if (way != 1) {
                for (int n : above.get(nodes[i])) {
                    wish += middle[n];
                    pull++;
                }
            }
            if (way != 0) {
                for (int n : below.get(nodes[i])) {
                    wish += middle[n];
                    pull++;
                }
            }
            double heavy = pull == 0 ? 0.05 : nodes[i] < count ? 1 : 2;
            sum[blocks] = ((pull == 0 ? middle[nodes[i]] : wish / pull) - offset[i]) * heavy;
            weight[blocks] = heavy;
            length[blocks++] = 1;
            while (blocks > 1 && sum[blocks - 2] / weight[blocks - 2] > sum[blocks - 1] / weight[blocks - 1]) {
                blocks--;
                sum[blocks - 1] += sum[blocks];
                weight[blocks - 1] += weight[blocks];
                length[blocks - 1] += length[blocks];
            }
        }
        int at = 0;
        for (int b = 0; b < blocks; b++) {
            for (int i = 0; i < length[b]; i++, at++) {
                middle[nodes[at]] = sum[b] / weight[b] + offset[at];
            }
        }
    }

    // ---- 선 ----

    private void draw() {
        Set<List<Integer>> beside = new HashSet<>();
        for (List<List<Integer>> row : rows) {
            for (List<Integer> block : row) {
                for (int i = 0; i + 1 < block.size(); i++) {
                    beside.add(pair(block.get(i), block.get(i + 1)));
                }
            }
        }
        List<Map.Entry<List<Integer>, Kind>> joined = new ArrayList<>();
        for (Map.Entry<List<Integer>, Kind> couple : couples.entrySet()) {
            List<Integer> pair = couple.getKey();
            if (beside.contains(pair)) {
                joined.add(couple);
            } else if (layer[pair.get(0)] == layer[pair.get(1)] && couple.getValue() != Kind.PARENTS) {
                bonds.add(new Bond(couple.getValue(), pair, List.of()));
                routes.add(new Route(layer[pair.get(0)] + 1, bonds.size() - 1, pair, List.of()));
            }
        }

        int gaps = rows.size() + 1;
        List<List<Route>> each = new ArrayList<>();
        for (int i = 0; i < gaps; i++) {
            each.add(new ArrayList<>());
        }
        routes.forEach(route -> each.get(route.gap).add(route));
        // 한 사람에게서 여러 집안의 선이 나가면 조금씩 옆에서 나간다
        Map<Integer, List<Integer>> leaving = new LinkedHashMap<>();
        for (Route route : routes) {
            if (!beside.contains(route.upper)) {
                route.upper.stream().filter(n -> n < count).forEach(n -> leaving.computeIfAbsent(n, k -> new ArrayList<>()).add(route.bond));
            }
        }
        int[] top = new int[gaps];
        int at = 0;
        for (int gap = 0; gap < gaps; gap++) {
            List<Route> here = each.get(gap);
            List<int[]> spans = new ArrayList<>();
            for (Route route : here) {
                int least = Integer.MAX_VALUE;
                int most = Integer.MIN_VALUE;
                for (int end : ends(route, beside, leaving)) {
                    least = Math.min(least, end);
                    most = Math.max(most, end);
                }
                spans.add(new int[]{least, most, 0});
            }
            List<Integer> lanes = new ArrayList<>();
            List<int[]> bySide = new ArrayList<>(spans);
            bySide.sort(Comparator.comparingInt(s -> s[0]));
            for (int[] span : bySide) {
                if (span[0] == span[1]) {
                    continue;
                }
                int lane = 0;
                while (lane < lanes.size() && lanes.get(lane) + 3 > span[0]) {
                    lane++;
                }
                if (lane == lanes.size()) {
                    lanes.add(span[1]);
                } else {
                    lanes.set(lane, span[1]);
                }
                span[2] = lane;
            }
            int room = gap == 0 ? 0 : MARGIN * 2 + Math.max(0, lanes.size() - 1) * LANE;
            for (int i = 0; i < here.size(); i++) {
                route(here.get(i), at, at + MARGIN + spans.get(i)[2] * LANE, at + room, beside, leaving);
            }
            at += room;
            top[gap] = at;
            at += HEIGHT;
        }
        for (int i = 0; i < count; i++) {
            y[i] = top[layer[i]];
        }
        for (int i = 0; i < threadLayer.size(); i++) {
            int from = top[threadLayer.get(i)];
            int across = (int) middle[count + i];
            lines.add(new Line(across, from, across, from + HEIGHT, threadBond.get(i)));
        }
        for (Map.Entry<List<Integer>, Kind> couple : joined) {
            List<Integer> pair = couple.getKey();
            int left = middle[pair.get(0)] < middle[pair.get(1)] ? pair.get(0) : pair.get(1);
            int right = left == pair.get(0) ? pair.get(1) : pair.get(0);
            bonds.add(new Bond(couple.getValue(), pair, List.of()));
            lines.add(new Line(x[left] + WIDTH, y[left] + HEIGHT / 2, x[right], y[left] + HEIGHT / 2, bonds.size() - 1));
        }
        // 같은 줄이지만 나란하지 않은 두 사람을 입양으로 잇는 선은 두 상자의 가운데를 가로지르는 선으로 닿게 한다
        for (int b = 0; b < bonds.size(); b++) {
            Bond bond = bonds.get(b);
            if (bond.kind() != Kind.ADOPTED || !bond.lower().isEmpty() || bond.upper().size() != 2) {
                continue;
            }
            int first = bond.upper().get(0);
            int second = bond.upper().get(1);
            if (layer[first] != layer[second]) {
                continue;
            }
            // 두 사람 가운데 선이 닿지 않은 사람이 있을 때만 긋는다
            int b2 = b;
            boolean lacking = bond.upper().stream().anyMatch(p -> lines.stream().noneMatch(l -> l.bond() == b2 && l.x1() >= x[p] && l.x1() <= x[p] + WIDTH));
            if (!lacking) {
                continue;
            }
            int left = x[first] < x[second] ? first : second;
            int right = left == first ? second : first;
            lines.add(new Line(x[left] + WIDTH, y[left] + HEIGHT / 2, x[right], y[left] + HEIGHT / 2, b));
        }
    }

    /** 이 선이 닿는 가로 자리. 위쪽이 먼저다. */
    private List<Integer> ends(Route route, Set<List<Integer>> beside, Map<Integer, List<Integer>> leaving) {
        List<Integer> ends = new ArrayList<>();
        if (beside.contains(route.upper)) {
            ends.add((int) (middle[route.upper.get(0)] + middle[route.upper.get(1)]) / 2);
        } else {
            for (int node : route.upper) {
                List<Integer> all = leaving.getOrDefault(node, List.of());
                ends.add((int) middle[node] + (node < count ? Math.max(-WIDTH / 2 + 4, Math.min(WIDTH / 2 - 4, all.indexOf(route.bond) * 8 - (all.size() - 1) * 4)) : 0));
            }
        }
        for (int node : route.lower) {
            ends.add((int) middle[node] + (node < count && bonds.get(route.bond).kind == Kind.ADOPTED ? 12 : 0));
        }
        return ends;
    }

    private void route(Route route, int from, int lane, int to, Set<List<Integer>> beside, Map<Integer, List<Integer>> leaving) {
        List<Integer> ends = ends(route, beside, leaving);
        boolean couple = beside.contains(route.upper);
        int upper = couple ? 1 : route.upper.size();
        for (int i = 0; i < ends.size(); i++) {
            int across = ends.get(i);
            // 나란한 부부의 자식은 두 사람을 잇는 선의 가운데에서 내려온다
            if (i < upper) {
                lines.add(new Line(across, couple ? from - HEIGHT / 2 : from, across, lane, route.bond));
            } else {
                // 자식 상자 윗변에 닿는 선에만 화살표를 그린다. 여러 대를 건너는 자리는 빼고
                int node = route.lower.get(i - upper);
                boolean tip = node < count && (bonds.get(route.bond).kind == Kind.BLOOD || bonds.get(route.bond).kind == Kind.ADOPTED);
                lines.add(new Line(across, lane, across, to, route.bond, tip));
            }
        }
        int least = Collections.min(ends);
        int most = Collections.max(ends);
        if (least < most) {
            lines.add(new Line(least, lane, most, lane, route.bond));
        }
    }
}
