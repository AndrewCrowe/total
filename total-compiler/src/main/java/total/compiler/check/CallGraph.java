package total.compiler.check;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import total.compiler.Diagnostics;
import total.compiler.ast.Ast.Pos;
import total.compiler.check.Symbols.ConstantSymbol;
import total.compiler.check.Symbols.FileSymbol;
import total.compiler.check.Symbols.Member;

/**
 * One call graph across every file and constant. Reports recursion (T301) and cycles through constant
 * initializers (T302), and orders each file's constants so that each is initialized before it is used.
 */
final class CallGraph {
    /** A call or constant reference from one member to another, at {@code pos} in {@code file}. */
    record Edge(Member target, Pos pos, FileSymbol file) {}

    private final Program program;
    private final Diagnostics diags;
    private final Map<Member, List<Edge>> edges;
    private final Checked out;

    CallGraph(Program program, Diagnostics diags, Map<Member, List<Edge>> edges, Checked out) {
        this.program = program;
        this.diags = diags;
        this.edges = edges;
        this.out = out;
    }

    void analyze() {
        for (List<Member> scc : stronglyConnected()) {
            Member first = scc.get(0);
            boolean selfLoop = scc.size() == 1 && targets(first).contains(first);
            if (scc.size() > 1 || selfLoop) {
                reportCycle(scc);
            }
        }
        checkCrossFileInitialization();
        for (FileSymbol f : program.files) {
            out.constantOrder.put(f, orderConstants(f));
        }
    }

    private List<Member> targets(Member m) {
        List<Member> ts = new ArrayList<>();
        for (Edge e : edges.getOrDefault(m, List.of())) {
            ts.add(e.target());
        }
        return ts;
    }

    /** Tarjan's algorithm; members within a component keep declaration order. */
    private List<List<Member>> stronglyConnected() {
        Map<Member, Integer> index = new HashMap<>();
        Map<Member, Integer> low = new HashMap<>();
        Deque<Member> stack = new ArrayDeque<>();
        Set<Member> onStack = new HashSet<>();
        List<List<Member>> result = new ArrayList<>();
        int[] counter = {0};
        for (Member m : edges.keySet()) {
            if (!index.containsKey(m)) {
                strongConnect(m, index, low, stack, onStack, result, counter);
            }
        }
        List<Member> order = new ArrayList<>(edges.keySet());
        for (List<Member> scc : result) {
            scc.sort((a, b) -> Integer.compare(order.indexOf(a), order.indexOf(b)));
        }
        return result;
    }

    private void strongConnect(Member v, Map<Member, Integer> index, Map<Member, Integer> low, Deque<Member> stack,
            Set<Member> onStack, List<List<Member>> result, int[] counter) {
        index.put(v, counter[0]);
        low.put(v, counter[0]);
        counter[0]++;
        stack.push(v);
        onStack.add(v);
        for (Member w : targets(v)) {
            if (!index.containsKey(w)) {
                strongConnect(w, index, low, stack, onStack, result, counter);
                low.put(v, Math.min(low.get(v), low.get(w)));
            } else if (onStack.contains(w)) {
                low.put(v, Math.min(low.get(v), index.get(w)));
            }
        }
        if (low.get(v).equals(index.get(v))) {
            List<Member> scc = new ArrayList<>();
            Member w;
            do {
                w = stack.pop();
                onStack.remove(w);
                scc.add(w);
            } while (w != v);
            result.add(scc);
        }
    }

    /** Reports one cycle in a strongly connected component, starting at its first member in source order. */
    private void reportCycle(List<Member> scc) {
        Member start = scc.get(0);
        List<Edge> path = shortestCycle(start, new HashSet<>(scc));
        boolean crossFile = false;
        for (Member m : scc) {
            crossFile |= m.file() != start.file();
        }
        StringBuilder chain = new StringBuilder(name(start, crossFile));
        for (Edge e : path) {
            chain.append(" -> ").append(name(e.target(), crossFile));
        }
        Edge firstEdge = path.get(0);
        boolean involvesConstant = false;
        for (Member m : scc) {
            involvesConstant |= m instanceof ConstantSymbol;
        }
        if (involvesConstant) {
            diags.error(firstEdge.file().unit().relativePath(), firstEdge.pos(), "T302",
                    "cycle between constant initializers: " + chain,
                    "a constant cannot depend on itself; compute one of them without the other");
        } else {
            diags.error(firstEdge.file().unit().relativePath(), firstEdge.pos(), "T301",
                    "recursive cycle: " + chain, "Total has no recursion; use List.range(...), map, filter or reduce");
        }
    }

    private static String name(Member m, boolean qualified) {
        return qualified ? m.file().className() + "." + m.name() : m.name();
    }

    /** Breadth-first search for the shortest path from {@code start} back to itself within the component. */
    private List<Edge> shortestCycle(Member start, Set<Member> component) {
        Map<Member, Edge> edgeTo = new HashMap<>();
        Map<Member, Member> parent = new HashMap<>();
        Deque<Member> queue = new ArrayDeque<>();
        queue.add(start);
        Set<Member> seen = new HashSet<>();
        while (!queue.isEmpty()) {
            Member m = queue.poll();
            for (Edge e : edges.getOrDefault(m, List.of())) {
                if (!component.contains(e.target())) {
                    continue;
                }
                if (e.target() == start) {
                    List<Edge> path = new ArrayList<>();
                    path.add(e);
                    for (Member cur = m; cur != start; cur = parent.get(cur)) {
                        path.add(0, edgeTo.get(cur));
                    }
                    return path;
                }
                if (seen.add(e.target())) {
                    edgeTo.put(e.target(), e);
                    parent.put(e.target(), m);
                    queue.add(e.target());
                }
            }
        }
        throw new IllegalStateException("no cycle through " + start);
    }

    /** Everything reachable from {@code m} through calls and constant references. */
    private Set<Member> reachable(Member m) {
        Set<Member> seen = new LinkedHashSet<>();
        Deque<Member> work = new ArrayDeque<>(targets(m));
        while (!work.isEmpty()) {
            Member next = work.pop();
            if (seen.add(next)) {
                work.addAll(targets(next));
            }
        }
        return seen;
    }

    /**
     * Java initializes a class's constants when the class is first used. If file A's constants use file B while
     * B's constants use A, one of them can observe the other's constants before they are set. Reports T302.
     */
    private void checkCrossFileInitialization() {
        Map<FileSymbol, Set<FileSymbol>> uses = new LinkedHashMap<>();
        Map<FileSymbol, Map<FileSymbol, ConstantSymbol>> via = new HashMap<>();
        for (FileSymbol f : program.files) {
            Set<FileSymbol> targets = new LinkedHashSet<>();
            for (ConstantSymbol c : f.constants.values()) {
                for (Member m : reachable(c)) {
                    if (m.file() != f && targets.add(m.file())) {
                        via.computeIfAbsent(f, k -> new HashMap<>()).put(m.file(), c);
                    }
                }
            }
            uses.put(f, targets);
        }
        Set<FileSymbol> done = new HashSet<>();
        for (FileSymbol start : program.files) {
            List<FileSymbol> cycle = fileCycle(start, start, uses, new ArrayList<>(), new HashSet<>());
            if (cycle == null || done.contains(start)) {
                continue;
            }
            done.addAll(cycle);
            StringBuilder chain = new StringBuilder(start.className());
            for (FileSymbol f : cycle) {
                chain.append(" -> ").append(f.className());
            }
            ConstantSymbol c = via.get(start).get(cycle.get(0));
            diags.error(start.unit().relativePath(), c.pos(), "T302", "constant initializers depend on each "
                    + "other across files: " + chain,
                    "Java could read a constant before it is set; move the constants into one file");
        }
    }

    /** A path of files from {@code from} back to {@code start} through constant initializers, or null. */
    private static List<FileSymbol> fileCycle(FileSymbol start, FileSymbol from, Map<FileSymbol, Set<FileSymbol>> uses,
            List<FileSymbol> path, Set<FileSymbol> seen) {
        for (FileSymbol next : uses.getOrDefault(from, Set.of())) {
            if (next == start) {
                List<FileSymbol> cycle = new ArrayList<>(path);
                cycle.add(start);
                return cycle;
            }
            if (seen.add(next)) {
                path.add(next);
                List<FileSymbol> found = fileCycle(start, next, uses, path, seen);
                if (found != null) {
                    return found;
                }
                path.remove(path.size() - 1);
            }
        }
        return null;
    }

    /** A topological order of the file's constants by what their initializers use, transitively. */
    private List<ConstantSymbol> orderConstants(FileSymbol f) {
        List<ConstantSymbol> order = new ArrayList<>();
        Set<ConstantSymbol> done = new HashSet<>();
        Set<ConstantSymbol> visiting = new HashSet<>();
        for (ConstantSymbol c : f.constants.values()) {
            visit(c, f, order, done, visiting);
        }
        return order;
    }

    private void visit(ConstantSymbol c, FileSymbol f, List<ConstantSymbol> order, Set<ConstantSymbol> done,
            Set<ConstantSymbol> visiting) {
        if (done.contains(c) || !visiting.add(c)) {
            return;
        }
        for (Member m : reachable(c)) {
            if (m instanceof ConstantSymbol dep && dep.file() == f && dep != c) {
                visit(dep, f, order, done, visiting);
            }
        }
        visiting.remove(c);
        done.add(c);
        order.add(c);
    }
}
