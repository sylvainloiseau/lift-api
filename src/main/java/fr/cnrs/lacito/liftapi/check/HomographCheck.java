package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.LiftDictionaryLanguagesManager;
import fr.cnrs.lacito.liftapi.model.Form;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import fr.cnrs.lacito.liftapi.model.MultiText;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;

/// Checks the homograph numbers of the entries (the `order` attribute,
/// [LiftEntry#getOrder()]).
///
/// The homograph number tells apart the entries that have the same headword, for the tools
/// that identify an entry by (form, homograph number), and orders them in a printed
/// dictionary. (It is sometimes called a homophone number; what is compared is the written
/// form.)
///
/// # Homographs
///
/// Two entries are homographs when they have the same form in the **homograph language**
/// ([HomographOptions#language()]), and only there: entries with the same form in another
/// object language, but not in that one, are not homographs. The language is given; it can
/// be left out only when the dictionary has one object language at most.
///
/// The form is the citation form where the entry has one, else the lexical unit
/// ([HomographOptions#formSource()]), as plain text, compared after
/// [HomographOptions#normalization()], with the symbols of its morph type for
/// [MorphTypeMarking#SYMBOLS]. Entries with a deletion date are skipped; the entries without
/// a form in the language are listed in one [HomographFormMissing].
///
/// # Right numbers
///
/// The `n` entries of a homograph set (`n >= 2`) have the numbers `1..n`, one each; an entry
/// whose form is unique has none. Each [HomographProblem] of a set is one
/// [HomographNumberingIssue].
///
/// # Results
///
/// The issues, by set in the order of the first entry of each (document order), and in
/// the order of [HomographProblem] within a set; then the [HomographFormMissing], if any.
/// The check reads the dictionary in one pass, builds no index and changes nothing: run it
/// again after a change.
public final class HomographCheck {

    private HomographCheck() {}

    /// The issues with the homograph numbers of the dictionary.
    ///
    /// @throws IllegalArgumentException if the language of the options is not an object
    ///         language of the dictionary, or if it is `null` and the dictionary has several
    ///         object languages
    public static List<HomographFinding> find(LiftDictionary dictionary, HomographOptions options) {
        Objects.requireNonNull(dictionary, "dictionary");
        Objects.requireNonNull(options, "options");
        Optional<String> language = language(dictionary, options);
        if (language.isEmpty()) {
            return List.of();
        }
        Scan scan = scan(dictionary, options, language.get());
        List<HomographFinding> found = new ArrayList<>();
        scan.sets().forEach((form, set) -> found.addAll(issues(language.get(), form, set)));
        if (!scan.withoutForm().isEmpty()) {
            found.add(new HomographFormMissing(language.get(), scan.withoutForm()));
        }
        return List.copyOf(found);
    }

    /// The homograph language the options give: theirs, or the only object language of the
    /// dictionary; empty for a dictionary without object languages (nothing to check).
    ///
    /// @throws IllegalArgumentException as [#find]
    public static Optional<String> language(LiftDictionary dictionary, HomographOptions options) {
        LiftDictionaryLanguagesManager objectLanguages = dictionary.getObjectLanguageManager();
        TreeSet<String> declared = new TreeSet<>(objectLanguages.getLanguages());
        String language = options.language();
        if (language != null) {
            if (!objectLanguages.hasLanguage(language)) {
                throw new IllegalArgumentException("Not an object language of the dictionary: " + language
                    + " (object languages: " + String.join(", ", declared) + ")");
            }
            return Optional.of(language);
        }
        if (declared.size() > 1) {
            throw new IllegalArgumentException("Give the homograph language: the dictionary has "
                + declared.size() + " object languages (" + String.join(", ", declared) + ")");
        }
        return declared.stream().findFirst();
    }

    /// The homograph sets of a dictionary, by normalized form, and the entries without a form.
    ///
    /// @param sets each set in document order; the sets in the order of their first entry
    record Scan(Map<String, List<EntryMember>> sets, List<LiftEntry> withoutForm) {}

    static Scan scan(LiftDictionary dictionary, HomographOptions options, String language) {
        Map<String, List<EntryMember>> sets = new LinkedHashMap<>();
        List<LiftEntry> withoutForm = new ArrayList<>();
        for (LiftEntry entry : dictionary.getLiftDictionaryRegistry().getEntries()) {
            if (entry.getDateDeleted().isPresent()) continue;
            Optional<EntryMember> m = member(entry, options, language);
            if (m.isEmpty()) {
                withoutForm.add(entry);
            } else {
                sets.computeIfAbsent(options.normalization().apply(m.get().form()), k -> new ArrayList<>()).add(m.get());
            }
        }
        return new Scan(sets, withoutForm);
    }

    /// The entry as the check sees it; empty if it has no form in the language.
    static Optional<EntryMember> member(LiftEntry entry, HomographOptions options, String language) {
        FormSource source = options.formSource();
        String cited = text(entry.getCitations(), language);
        FormSource from;
        String form;
        if (source != FormSource.LEXICAL_UNIT && !options.normalization().apply(cited).isEmpty()) {
            from = FormSource.CITATION;
            form = cited;
        } else if (source != FormSource.CITATION) {
            from = FormSource.LEXICAL_UNIT;
            form = text(entry.getForms(), language);
        } else {
            return Optional.empty();
        }
        if (options.normalization().apply(form).isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new EntryMember(entry, entry.getId(), entry.getOrder(),
            options.morphTypeMarking().mark(entry, form), from));
    }

    private static String text(MultiText m, String language) {
        return m.getForm(language).map(Form::toPlainText).orElse("");
    }

    /// The issues of one homograph set.
    static List<HomographNumberingIssue> issues(String language, String form, List<EntryMember> set) {
        int n = set.size();
        if (n == 1) {
            return set.getFirst().homographNumber().isPresent()
                ? List.of(new HomographNumberingIssue(HomographProblem.ON_UNIQUE_FORM, language, form, set, set))
                : List.of();
        }
        Map<Integer, Integer> holders = new HashMap<>();
        set.forEach(m -> m.homographNumber().ifPresent(k -> holders.merge(k, 1, Integer::sum)));
        List<EntryMember> missing = new ArrayList<>();
        List<EntryMember> outOfRange = new ArrayList<>();
        List<EntryMember> repeated = new ArrayList<>();
        for (EntryMember m : set) {
            if (m.homographNumber().isEmpty()) {
                missing.add(m);
                continue;
            }
            int k = m.homographNumber().get();
            if (k < 1 || k > n) outOfRange.add(m);
            if (holders.get(k) > 1) repeated.add(m);
        }
        List<HomographNumberingIssue> issues = new ArrayList<>();
        if (!missing.isEmpty()) issues.add(new HomographNumberingIssue(HomographProblem.MISSING, language, form, set, missing));
        if (!outOfRange.isEmpty()) issues.add(new HomographNumberingIssue(HomographProblem.OUT_OF_RANGE, language, form, set, outOfRange));
        if (!repeated.isEmpty()) issues.add(new HomographNumberingIssue(HomographProblem.REPEATED, language, form, set, repeated));
        return issues;
    }
}
