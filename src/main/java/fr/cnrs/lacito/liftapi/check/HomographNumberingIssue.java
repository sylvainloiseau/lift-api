package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.model.LiftEntry;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/// A problem with the homograph numbers of a homograph set: one finding per set and
/// [HomographProblem], so that a set with entries both unnumbered and numbered twice gives
/// two findings.
///
/// @param problem what is wrong
/// @param language the homograph language
/// @param form the form shared, as compared (normalized; with the morph-type symbols for
///        [MorphTypeMarking#SYMBOLS])
/// @param set the whole homograph set, in document order, so that every number already
///        used shows: one entry for [HomographProblem#ON_UNIQUE_FORM], two at least otherwise
/// @param concerned the members of the set that have the problem, in document order
public record HomographNumberingIssue(
    HomographProblem problem,
    String language,
    String form,
    List<EntryMember> set,
    List<EntryMember> concerned
) implements HomographFinding {

    public HomographNumberingIssue {
        Objects.requireNonNull(problem, "problem");
        Objects.requireNonNull(language, "language");
        Objects.requireNonNull(form, "form");
        set = List.copyOf(set);
        concerned = List.copyOf(concerned);
        if (concerned.isEmpty() || !set.containsAll(concerned)) {
            throw new IllegalArgumentException("The members concerned must be members of the set, one at least");
        }
        if ((problem == HomographProblem.ON_UNIQUE_FORM) != (set.size() == 1)) {
            throw new IllegalArgumentException(problem + " with a set of " + set.size());
        }
    }

    @Override
    public Severity severity() {
        return problem.severity();
    }

    @Override
    public String code() {
        return problem.code();
    }

    /// `language:form`.
    @Override
    public String subject() {
        return language + ':' + form;
    }

    /// The entries of the set, in document order.
    public List<LiftEntry> entries() {
        return set.stream().map(EntryMember::entry).toList();
    }

    @Override
    public String message() {
        String key = "[" + language + " " + NaturalKeyDuplicate.quote(form) + "]";
        if (problem == HomographProblem.ON_UNIQUE_FORM) {
            EntryMember m = set.getFirst();
            return "Entry " + m.label() + " has homograph number " + m.homographNumber().map(String::valueOf).orElse("?")
                + ", but no other entry has its form " + key + '.';
        }
        int n = set.size();
        String what = switch (problem) {
            case MISSING -> concerned.size() + (concerned.size() == 1 ? " has no number" : " have no number");
            case OUT_OF_RANGE -> concerned.size() + (concerned.size() == 1 ? " has a number" : " have numbers")
                + " out of 1.." + n;
            case REPEATED -> concerned.size() + " share numbers";
            case ON_UNIQUE_FORM -> throw new AssertionError();
        };
        return "Homographs " + key + ", " + n + " entries: " + what + " ("
            + concerned.stream().map(EntryMember::label).collect(Collectors.joining(", ")) + "); numbers: "
            + set.stream().map(HomographNumberingIssue::numbered).collect(Collectors.joining(", ")) + '.';
    }

    private static String numbered(EntryMember m) {
        return m.label() + " " + m.homographNumber().map(String::valueOf).orElse("-");
    }
}
