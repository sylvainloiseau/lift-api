package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.model.LiftEntry;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/// The entries that have no form in the homograph language, from the form source checked:
/// their homograph numbers could not be checked. One finding for all of them (code
/// `HOMOGRAPH_FORM_MISSING`, [Severity#INFO]).
///
/// @param language the homograph language
/// @param entries the entries, at least one, in document order
public record HomographFormMissing(String language, List<LiftEntry> entries) implements HomographFinding {

    /// The most entries [#message()] names.
    static final int NAMED = 10;

    /// Checks the components and copies the list of entries, which must not be empty.
    public HomographFormMissing {
        Objects.requireNonNull(language, "language");
        entries = List.copyOf(entries);
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("No entry");
        }
    }

    @Override
    public Severity severity() {
        return Severity.INFO;
    }

    @Override
    public String code() {
        return "HOMOGRAPH_FORM_MISSING";
    }

    /// The homograph language.
    @Override
    public String subject() {
        return language;
    }

    @Override
    public String message() {
        int n = entries.size();
        String named = entries.stream().limit(NAMED).map(EntryMember::labelOf).collect(Collectors.joining(", "));
        return (n == 1 ? "1 entry has" : n + " entries have") + " no form in " + language
            + ", so " + (n == 1 ? "its homograph number was" : "their homograph numbers were") + " not checked: "
            + named + (n > NAMED ? ", and " + (n - NAMED) + " more" : "") + '.';
    }
}
