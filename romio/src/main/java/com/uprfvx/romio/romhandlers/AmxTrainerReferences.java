package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026.
 * AMX instruction formats documented by Pawn and BlastSlimey's XAMX (GPL-3.0).
 * https://github.com/BlastSlimey/XAMX
 */

import com.uprfvx.romio.ctr.AMX;
import java.util.*;

/** Conservative literal trainer references, through validated battle wrappers and AMX call graphs. */
final class AmxTrainerReferences {
    private AmxTrainerReferences() { }

    private static final int[] CELLS = {
        1,2,2,2,2,2,2,2,2,1,2,2,2,2,2,2,2,2,2,2,2,2,2,1,2,1,2,1,2,2,2,2,
        2,1,1,1,1,1,2,2,2,2,1,1,2,2,1,1,1,2,1,2,2,2,2,2,2,2,2,2,2,2,2,2,
        2,1,1,1,2,2,2,2,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,2,2,1,1,2,2,1,1,1,
        1,1,1,1,1,1,1,1,1,2,2,1,1,2,2,1,1,1,2,2,1,2,2,2,2,2,1,2,4,3,5,3,
        1,2,1,1,1,2,1,1,2,1,3,3,3,3,4,4,4,4,5,5,5,5,6,6,6,6,3,3,3,3,1,1,
        1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,
        1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1
    };

    record References(Set<Integer> trainers, Map<Integer, Set<Integer>> scripts,
                      Set<Integer> globalCalls, Map<Integer, Set<Integer>> callsByScript) {
        static References empty() { return new References(Set.of(), Map.of(), Set.of(), Map.of()); }
    }

    private record Instruction(int address, int opcode, int packed, int size, int owner, int[] args) {
        Integer literal() { return opcode == 188 ? packed : opcode == 39 ? args[0] : null; }
        int target() { return Math.addExact(address, args[0]); }
    }

    static List<References> inContainer(byte[] container, int maximum) {
        List<References> result = new ArrayList<>();
        if (container == null) return result;
        for (int p = 0; p + 60 <= container.length; p += 4) {
            if (word(container, p + 4) != 0x0a0af1e0) continue;
            int length = word(container, p);
            if (length < 60 || p + (long) length > container.length) continue;
            result.add(analyze(Arrays.copyOfRange(container, p, p + length), maximum));
            p += (length - 1) / 4 * 4;
        }
        return result;
    }

    static References analyze(byte[] raw, int maximum) {
        try { return new Reader(raw, maximum).read(); }
        catch (Exception malformed) { return References.empty(); }
    }

    private static final class Reader {
        final byte[] code;
        final int main, maximum;
        final Map<Integer, Integer> natives = new HashMap<>();
        final NavigableMap<Integer, Instruction> instructions = new TreeMap<>();
        final Map<Integer, List<Instruction>> functions = new HashMap<>();
        final Map<Integer, Set<Integer>> calls = new HashMap<>(), direct = new HashMap<>();
        final Map<Integer, Integer> trainerCalls = new HashMap<>(), scriptCalls = new HashMap<>();
        final Map<Integer, Set<Integer>> globalCalls = new HashMap<>();

        Reader(byte[] raw, int maximum) throws Exception {
            if (word(raw, 4) != 0x0a0af1e0 || word(raw, 8) >>> 16 != 8) throw new IllegalArgumentException("AMX header");
            int start = word(raw, 12), end = word(raw, 16), heap = word(raw, 20);
            if (start < 60 || start > raw.length || end < start || heap < end || heap - start > 16_000_000)
                throw new IllegalArgumentException("AMX sections");
            code = new AMX(raw).decData;
            main = word(raw, 28); this.maximum = maximum;
            int table = word(raw, 36), tableEnd = word(raw, 40);
            if (table < 60 || tableEnd < table || tableEnd > start || (tableEnd - table) % 8 != 0)
                throw new IllegalArgumentException("AMX natives");
            for (int p = table; p < tableEnd; p += 8) natives.put((p - table) / 8, word(raw, p + 4));
            int owner = -1;
            for (int p = 0; p < end - start;) {
                int cell = word(code, p), op = cell & 65535;
                if (op >= CELLS.length) throw new IllegalArgumentException("Unknown opcode");
                int size = op == 135 ? 12 : op == 130 ? Math.addExact(12, Math.multiplyExact(word(code, p + 4), 8))
                        : CELLS[op] * 4;
                if (size < 4 || p + (long) size > end - start) throw new IllegalArgumentException("Instruction size");
                if (op == 46) owner = p;
                int[] args = new int[size / 4 - 1];
                for (int j = 0; j < args.length; j++) args[j] = word(code, p + 4 + j * 4);
                var instruction = new Instruction(p, op, cell >> 16, size, owner, args);
                instructions.put(p, instruction);
                if (owner >= 0) functions.computeIfAbsent(owner, key -> new ArrayList<>()).add(instruction);
                p += size;
            }
        }

        References read() {
            Set<Integer> wrappers = new HashSet<>();
            for (var function : functions.entrySet()) {
                List<Instruction> body = function.getValue();
                for (int i = 9; i < body.size(); i++) {
                    Instruction call = body.get(i);
                    if (!nativeCall(call, "CallTrainerBattleCore", 32) || !Integer.valueOf(0).equals(body.get(i - 1).literal())) continue;
                    boolean forwards = true;
                    for (int j = 0; j < 7; j++) {
                        Instruction push = body.get(i - 2 - j);
                        forwards &= push.opcode == 190 && push.packed == 12 + 4 * j;
                    }
                    if (forwards) wrappers.add(function.getKey());
                }
            }
            for (var function : functions.entrySet()) {
                List<Instruction> body = function.getValue();
                for (int i = 0; i < body.size(); i++) {
                    Instruction call = body.get(i);
                    if (nativeCall(call, "GlobalCall", 4) && i > 0) {
                        Integer script = body.get(i - 1).literal();
                        if (script != null && script >= 0) {
                            globalCalls.computeIfAbsent(function.getKey(), key -> new HashSet<>()).add(script);
                            scriptCalls.put(call.address, script);
                        }
                    }
                    if (call.opcode != 49) continue;
                    int target = call.target();
                    calls.computeIfAbsent(function.getKey(), key -> new HashSet<>()).add(target);
                    if (!wrappers.contains(target) || i < 8 || !Integer.valueOf(28).equals(body.get(i - 1).literal())) continue;
                    boolean literalArgs = true;
                    for (int j = i - 8; j < i - 1; j++) literalArgs &= body.get(j).literal() != null;
                    Integer trainer = body.get(i - 2).literal();
                    if (literalArgs && trainer != null && trainer > 0 && trainer <= maximum) {
                        direct.computeIfAbsent(function.getKey(), key -> new HashSet<>()).add(trainer);
                        trainerCalls.put(call.address, trainer);
                    }
                }
            }
            Set<Integer> all = closure(main, direct);
            Map<Integer, Set<Integer>> byScript = new TreeMap<>(), callsByScript = new TreeMap<>();
            List<Instruction> root = functions.getOrDefault(main, List.of());
            // The retail dispatcher loads its script-ID global and switches directly on it.
            if (root.size() >= 3 && root.get(0).opcode == 46 && root.get(1).opcode == 162 && root.get(2).opcode == 129) {
                Instruction table = instructions.get(root.get(2).target());
                if (table != null && table.opcode == 130) {
                    for (int j = 0; j < table.args[0]; j++) {
                        int id = table.args[2 + j * 2];
                        int entry = table.address + 12 + j * 8 + table.args[3 + j * 2];
                        if (id < 0) continue;
                        Set<Integer> trainers = caseReferences(entry, false);
                        if (!trainers.isEmpty()) byScript.put(id, Set.copyOf(trainers));
                        Set<Integer> scripts = caseReferences(entry, true);
                        if (!scripts.isEmpty()) callsByScript.put(id, Set.copyOf(scripts));
                    }
                }
            }
            return new References(Set.copyOf(all), Map.copyOf(byScript),
                    Set.copyOf(closure(main, globalCalls)), Map.copyOf(callsByScript));
        }

        Set<Integer> closure(int start, Map<Integer, Set<Integer>> references) {
            Set<Integer> result = new TreeSet<>(), visited = new HashSet<>();
            ArrayDeque<Integer> pending = new ArrayDeque<>(); pending.add(start);
            while (!pending.isEmpty()) {
                int function = pending.removeFirst();
                if (!visited.add(function)) continue;
                result.addAll(references.getOrDefault(function, Set.of()));
                pending.addAll(calls.getOrDefault(function, Set.of()));
            }
            return result;
        }

        Set<Integer> caseReferences(int entry, boolean scripts) {
            Set<Integer> result = new TreeSet<>(), visited = new HashSet<>();
            ArrayDeque<Integer> pending = new ArrayDeque<>(); pending.add(entry);
            while (!pending.isEmpty()) {
                int address = pending.removeFirst();
                if (address == main || !visited.add(address)) continue;
                Instruction instruction = instructions.get(address);
                if (instruction == null || instruction.owner != main) continue;
                int op = instruction.opcode;
                if (scripts && scriptCalls.containsKey(address)) result.add(scriptCalls.get(address));
                if (op == 49) {
                    result.addAll(closure(instruction.target(), scripts ? globalCalls : direct));
                    if (!scripts && trainerCalls.containsKey(address)) result.add(trainerCalls.get(address));
                }
                if (op == 47 || op == 48 || op == 120 || op == 129 || op == 130 || op == 210) continue;
                if (op == 51 || op >= 53 && op <= 64) pending.add(instruction.target());
                if (op != 51) pending.add(address + instruction.size);
            }
            return result;
        }

        boolean nativeCall(Instruction instruction, String name, int argumentBytes) {
            return instruction.opcode == 135 && instruction.args[1] == argumentBytes
                    && natives.getOrDefault(instruction.args[0], 0) == hash(name);
        }
    }

    static Set<Integer> resolveScripts(Collection<Integer> roots, Map<Integer, Set<Integer>> trainers,
                                       Map<Integer, Set<Integer>> calls) {
        Set<Integer> result = new TreeSet<>(), visited = new HashSet<>();
        ArrayDeque<Integer> pending = new ArrayDeque<>(roots);
        while (!pending.isEmpty()) {
            int id = pending.removeFirst();
            if (!visited.add(id)) continue;
            result.addAll(trainers.getOrDefault(id, Set.of()));
            pending.addAll(calls.getOrDefault(id, Set.of()));
        }
        return result;
    }

    private static int hash(String name) {
        int result = 0;
        for (char c : name.toCharArray()) result = result * 131 ^ c;
        return result;
    }

    private static int word(byte[] data, int p) {
        return (data[p] & 255) | (data[p + 1] & 255) << 8 | (data[p + 2] & 255) << 16 | data[p + 3] << 24;
    }
}
