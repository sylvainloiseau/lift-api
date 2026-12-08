package fr.cnrs.lacito.liftapi.check;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/// How homograph numbers are suggested ([HomographNumberingIssue#suggestedNumbers()],
/// [HomographCheck#suggestNumbers]) and set ([fr.cnrs.lacito.liftapi.LiftDictionary#renumberHomographs]).
///
/// Both give a set of `n` homographs (`n >= 2`) the numbers `1..n`, and take the number
/// away from an entry whose form is unique; a set already numbered right is left as it is.
/// They differ in what they keep of the numbers already there. With the numbers 1, 3, 4 in
/// a set of three, [#MINIMAL_CHANGE] gives 1, 3, 2, and [#PRESERVE_ORDER] 1, 2, 3.
public enum RenumberingStrategy {
    /// Change as few numbers as possible: a number in `1..n` is kept by the first entry that
    /// has it (document order), and the numbers left go, in increasing order, to the other
    /// entries, in document order. The numbers cited elsewhere (a printed edition, cross
    /// references, another database) stay right wherever they can. The default.
    MINIMAL_CHANGE,
    /// Keep the order the numbers give: the entries are sorted by their number (those
    /// without one last; document order between equal ones) and numbered `1..n` in that order.
    PRESERVE_ORDER;

    /// The numbers of the members of a homograph set, in the order of the set.
    ///
    /// @param set the homograph set, in document order
    /// @return the number of each member, in the order of the set; empty for no number
    public List<Optional<Integer>> numbers(List<EntryMember> set) {
        int n = set.size();
        if (n == 1) {
            return List.of(Optional.empty());
        }
        Integer[] numbers = new Integer[n];
        if (this == MINIMAL_CHANGE) {
            BitSet used = new BitSet(n + 1);
            for (int i = 0; i < n; i++) {
                Optional<Integer> k = set.get(i).homographNumber();
                if (k.isPresent() && k.get() >= 1 && k.get() <= n && !used.get(k.get())) {
                    used.set(k.get());
                    numbers[i] = k.get();
                }
            }
            int free = 0;
            for (int i = 0; i < n; i++) {
                if (numbers[i] == null) {
                    free = used.nextClearBit(free + 1);
                    numbers[i] = free;
                }
            }
        } else {
            List<Integer> order = new ArrayList<>(IntStream.range(0, n).boxed().toList());
            order.sort(Comparator.comparing(i -> set.get(i).homographNumber().orElse(Integer.MAX_VALUE)));
            for (int rank = 0; rank < n; rank++) {
                numbers[order.get(rank)] = rank + 1;
            }
        }
        List<Optional<Integer>> result = new ArrayList<>(n);
        for (Integer k : numbers) {
            result.add(Optional.of(k));
        }
        return List.copyOf(result);
    }
}
