package fr.cnrs.lacito.liftapi.check;

import static fr.cnrs.lacito.liftapi.check.NaturalKeyDuplicate.quote;

import fr.cnrs.lacito.liftapi.model.LiftEntry;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/// A set of homographs that their homograph numbers do not tell apart (key
/// [NaturalKey#FORM_HOMOGRAPH_NUMBER]): entries with the same form in one object language,
/// of which one at least has no homograph number ([#unnumbered()]), or two have the same
/// ([#repeatedNumbers()]).
///
/// @param objectLanguage the language of the form
/// @param form the form, as compared (normalized)
/// @param members the whole homograph set - numbered or not, repeated or not, so that every
///        number already used shows - at least two entries, in document order
/// @param normalization how the homograph numbers were compared
public record EntryKeyDuplicate(
    String objectLanguage,
    String form,
    List<EntryMember> members,
    TextNormalization normalization
) implements NaturalKeyDuplicate {

    public EntryKeyDuplicate {
        Objects.requireNonNull(objectLanguage, "objectLanguage");
        Objects.requireNonNull(form, "form");
        Objects.requireNonNull(normalization, "normalization");
        members = List.copyOf(members);
        if (members.size() < 2) {
            throw new IllegalArgumentException("A duplicate needs two members at least");
        }
    }

    /// Whether these homographs are not told apart by their numbers: whether one has no
    /// number, or two have the same.
    static boolean notToldApart(List<EntryMember> members, TextNormalization normalization) {
        if (members.size() < 2) {
            return false;
        }
        Set<String> seen = new HashSet<>();
        for (EntryMember m : members) {
            String n = number(m, normalization);
            if (n.isEmpty() || !seen.add(n)) {
                return true;
            }
        }
        return false;
    }

    /// The homograph number as compared; empty for none (a blank one counts as none).
    private static String number(EntryMember m, TextNormalization normalization) {
        return normalization.apply(m.homographNumber().orElse(""));
    }

    @Override
    public NaturalKey key() {
        return NaturalKey.FORM_HOMOGRAPH_NUMBER;
    }

    @Override
    public List<LiftEntry> entries() {
        LinkedHashSet<LiftEntry> entries = new LinkedHashSet<>();
        members.forEach(m -> entries.add(m.entry()));
        return List.copyOf(entries);
    }

    /// The members without a homograph number (or with a blank one).
    public List<EntryMember> unnumbered() {
        return members.stream().filter(m -> number(m, normalization).isEmpty()).toList();
    }

    /// The homograph numbers (as compared) held by more than one member, in order of
    /// first occurrence.
    public Set<String> repeatedNumbers() {
        Set<String> seen = new HashSet<>();
        Set<String> repeated = new LinkedHashSet<>();
        for (EntryMember m : members) {
            String n = number(m, normalization);
            if (!n.isEmpty() && !seen.add(n)) {
                repeated.add(n);
            }
        }
        return repeated;
    }

    /// `objectLanguage:form`.
    @Override
    public String subject() {
        return objectLanguage + ':' + form;
    }

    @Override
    public String message() {
        StringBuilder sb = new StringBuilder("Homographs [").append(objectLanguage).append(' ').append(quote(form))
            .append("] not told apart by their homograph numbers: ")
            .append(members.stream()
                .map(m -> m.label() + " (" + m.homographNumber().map(n -> "homograph " + n).orElse("no number") + ")")
                .collect(Collectors.joining(", ")));
        List<EntryMember> unnumbered = unnumbered();
        Set<String> repeated = repeatedNumbers();
        sb.append("; ");
        if (!unnumbered.isEmpty()) {
            sb.append(unnumbered.size()).append(unnumbered.size() == 1 ? " without a number" : " without numbers");
        }
        if (!repeated.isEmpty()) {
            if (!unnumbered.isEmpty()) sb.append(", ");
            sb.append(repeated.size() == 1 ? "number " : "numbers ")
                .append(String.join(", ", repeated)).append(" repeated");
        }
        return sb.append('.').toString();
    }
}
