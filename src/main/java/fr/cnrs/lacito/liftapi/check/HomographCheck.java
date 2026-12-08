package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.LiftDictionaryLanguagesManager;
import fr.cnrs.lacito.liftapi.model.Form;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import fr.cnrs.lacito.liftapi.model.MultiText;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;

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
    /// @param dictionary the dictionary checked
    /// @param options the homograph language and how forms are compared
    /// @return the issues, one per homograph set and problem, then the entries without a form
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
        scan.sets().forEach((form, set) -> found.addAll(issues(language.get(), form, set, options.renumbering())));
        if (!scan.withoutForm().isEmpty()) {
            found.add(new HomographFormMissing(language.get(), scan.withoutForm()));
        }
        return List.copyOf(found);
    }

    /// The homograph numbers to change so that the dictionary has no
    /// [HomographNumberingIssue] left: those the [HomographOptions#renumbering()] strategy
    /// gives and the entry does not have yet. By homograph set (in the order of the first
    /// entry of each), then in document order. Nothing is changed:
    /// [fr.cnrs.lacito.liftapi.LiftDictionary#renumberHomographs] makes the changes.
    ///
    /// The entries without a form in the language keep their number.
    ///
    /// @param dictionary the dictionary checked
    /// @param options the homograph language, how forms are compared and the renumbering strategy
    /// @return the entries whose number changes, with their old and new numbers
    /// @throws IllegalArgumentException as [#find]
    public static List<HomographRenumbering> suggestNumbers(LiftDictionary dictionary, HomographOptions options) {
        Objects.requireNonNull(dictionary, "dictionary");
        Objects.requireNonNull(options, "options");
        Optional<String> language = language(dictionary, options);
        if (language.isEmpty()) {
            return List.of();
        }
        List<HomographRenumbering> changes = new ArrayList<>();
        scan(dictionary, options, language.get()).sets().forEach((form, set) -> {
            List<Optional<Integer>> numbers = options.renumbering().numbers(set);
            for (int i = 0; i < set.size(); i++) {
                EntryMember m = set.get(i);
                if (!m.homographNumber().equals(numbers.get(i))) {
                    changes.add(new HomographRenumbering(m.entry(), language.get(), form, m.homographNumber(), numbers.get(i)));
                }
            }
        });
        return List.copyOf(changes);
    }

    /// The order of the entries in a printed dictionary: by headword (the form the check
    /// compares, [#find]) in the collation of the homograph language
    /// ([Collator#getInstance(Locale)] for its tag; the root rules for a language Java does
    /// not know), then by homograph number (the entries without one first), then in
    /// document order. The entries without a form in the language come last.
    ///
    /// @param dictionary the dictionary whose entries are compared
    /// @param options the homograph language and how headwords are taken
    /// @return a comparator of the entries of the dictionary
    /// @throws IllegalArgumentException as [#find]
    /// @see #headwordOrder(LiftDictionary, HomographOptions, Collator)
    public static Comparator<LiftEntry> headwordOrder(LiftDictionary dictionary, HomographOptions options) {
        Optional<String> language = language(dictionary, options);
        return headwordOrder(dictionary, options,
            Collator.getInstance(language.map(Locale::forLanguageTag).orElse(Locale.ROOT)));
    }

    /// As [#headwordOrder(LiftDictionary, HomographOptions)], with this collation (copied:
    /// a [Collator] is not thread-safe, and may be changed later).
    ///
    /// The headwords are computed on each comparison, which costs little to sort a
    /// dictionary (`n log n` comparisons); the document order is that of the dictionary
    /// when the comparator is made, and an entry added later comes after the others with
    /// the same headword and number. Unlike the check, it does not skip deleted entries.
    ///
    /// @param dictionary the dictionary whose entries are compared
    /// @param options the homograph language and how headwords are taken
    /// @param collator the collation of the headwords
    /// @return a comparator of the entries of the dictionary
    /// @throws IllegalArgumentException as [#find]
    public static Comparator<LiftEntry> headwordOrder(LiftDictionary dictionary, HomographOptions options, Collator collator) {
        Objects.requireNonNull(dictionary, "dictionary");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(collator, "collator");
        Optional<String> language = language(dictionary, options);
        Collator collation = (Collator) collator.clone();
        Map<LiftEntry, Integer> position = new IdentityHashMap<>();
        List<LiftEntry> entries = dictionary.getLiftDictionaryRegistry().getEntries();
        for (int i = 0; i < entries.size(); i++) {
            position.put(entries.get(i), i);
        }
        Function<LiftEntry, String> headword = e -> language
            .flatMap(l -> member(e, options, l))
            .map(m -> options.normalization().apply(m.form()))
            .orElse(null);
        Comparator<String> byForm = Comparator.nullsLast(collation::compare);
        return Comparator.comparing(headword, byForm)
            .thenComparing(e -> e.getOrder().orElse(Integer.MIN_VALUE))
            .thenComparing(e -> position.getOrDefault(e, Integer.MAX_VALUE));
    }

    /// The homograph language the options give: theirs, or the only object language of the
    /// dictionary; empty for a dictionary without object languages (nothing to check).
    ///
    /// @param dictionary the dictionary checked
    /// @param options the options, with or without a language
    /// @return the homograph language; empty when the dictionary has no object language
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
    static List<HomographNumberingIssue> issues(String language, String form, List<EntryMember> set,
            RenumberingStrategy renumbering) {
        int n = set.size();
        if (n == 1) {
            return set.getFirst().homographNumber().isPresent()
                ? List.of(new HomographNumberingIssue(HomographProblem.ON_UNIQUE_FORM, language, form, set, set,
                    renumbering.numbers(set)))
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
        if (missing.isEmpty() && outOfRange.isEmpty() && repeated.isEmpty()) {
            return issues;
        }
        List<Optional<Integer>> suggested = renumbering.numbers(set);
        if (!missing.isEmpty()) issues.add(new HomographNumberingIssue(HomographProblem.MISSING, language, form, set, missing, suggested));
        if (!outOfRange.isEmpty()) issues.add(new HomographNumberingIssue(HomographProblem.OUT_OF_RANGE, language, form, set, outOfRange, suggested));
        if (!repeated.isEmpty()) issues.add(new HomographNumberingIssue(HomographProblem.REPEATED, language, form, set, repeated, suggested));
        return issues;
    }
}
