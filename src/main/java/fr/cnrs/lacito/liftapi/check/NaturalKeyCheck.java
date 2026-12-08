package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.LiftDictionaryLanguagesManager;
import fr.cnrs.lacito.liftapi.model.Feature;
import fr.cnrs.lacito.liftapi.model.Form;
import fr.cnrs.lacito.liftapi.model.GrammaticalInfo;
import fr.cnrs.lacito.liftapi.model.HasSense;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import fr.cnrs.lacito.liftapi.model.LiftSense;
import fr.cnrs.lacito.liftapi.model.MultiText;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/// Finds the senses that share a natural key ([NaturalKey]).
///
/// Other tools take (form, gloss), or (form, part of speech, gloss), as the identity of a
/// sense. (The identity of an entry, (form, homograph number), is [HomographCheck]'s.) A linguistic
/// description rarely distinguishes two homophonous forms with the same gloss, or two
/// senses of one form with the same gloss; when it seems to, it is usually a duplicate, or
/// a gloss to make more precise.
///
/// # What is compared
///
/// - **Form**: per [FormSource], the lexical unit, the citation form, or the citation form
///   where there is one; one key per object language the entry has a form in.
/// - **Gloss** ([NaturalKey#FORM_GLOSS], [NaturalKey#FORM_POS_GLOSS]): the glosses of all
///   the senses and subsenses of the entry, as plain text (markup ignored), one key per
///   pair (object language of the form, meta language of the gloss): the same two senses
///   can clash in two meta languages, which gives two findings.
/// - **Part of speech** ([NaturalKey#FORM_POS_GLOSS]): the sense's grammatical info; a
///   subsense without one takes the nearest one above it. Senses without any share the
///   "no part of speech" value. Values are compared as [Feature] objects.
/// - Texts are compared after [TextNormalization]; a blank form or gloss is no key (else
///   every sense without a gloss would clash). Entries with a deletion date are skipped.
///
/// # Results
///
/// One [NaturalKeyDuplicate] per key shared, with all its senses, in document
/// order; the duplicates of each key come in the order of [NaturalKey], each sorted by its
/// first member. The check reads the dictionary in one pass, builds no index and changes
/// nothing: run it again after a change.
public final class NaturalKeyCheck {

    private NaturalKeyCheck() {}

    /// The duplicates of the natural keys of the options.
    ///
    /// @param dictionary the dictionary checked
    /// @param options the keys checked and how forms and glosses are compared
    /// @return one duplicate per shared key, in document order
    /// @throws IllegalArgumentException if a language of the options is not a language of
    ///         the dictionary (object languages for the forms, meta languages for the
    ///         glosses): a typo would otherwise give "no duplicates"
    public static List<NaturalKeyDuplicate> find(LiftDictionary dictionary, NaturalKeyOptions options) {
        Objects.requireNonNull(dictionary, "dictionary");
        Objects.requireNonNull(options, "options");
        requireDeclared(options.objectLanguages(), dictionary.getObjectLanguageManager(), "object");
        requireDeclared(options.metaLanguages(), dictionary.getMetaLanguageManager(), "meta");
        return new Run(options).scan(dictionary.getLiftDictionaryRegistry().getEntries());
    }

    private static void requireDeclared(Set<String> languages, LiftDictionaryLanguagesManager manager, String kind) {
        Set<String> unknown = new TreeSet<>();
        for (String l : languages) {
            if (!manager.hasLanguage(l)) unknown.add(l);
        }
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Not " + (unknown.size() == 1 ? "an " + kind + " language" : kind + " languages")
                + " of the dictionary: " + String.join(", ", unknown)
                + " (" + kind + " languages: " + String.join(", ", new TreeSet<>(manager.getLanguages())) + ")");
        }
    }

    private record SenseKey(NaturalKey key, String objectLanguage, String form, String metaLanguage, String gloss, Feature pos) {}

    /// One check: the options, and the maps it fills.
    private static final class Run {
        private final NaturalKeyOptions options;
        private final TextNormalization norm;
        private final boolean formGloss;
        private final boolean formPosGloss;
        // Insertion order is the order of the first member: document order.
        private final Map<SenseKey, List<SenseMember>> senses = new LinkedHashMap<>();

        Run(NaturalKeyOptions options) {
            this.options = options;
            this.norm = options.normalization();
            this.formGloss = options.keys().contains(NaturalKey.FORM_GLOSS);
            this.formPosGloss = options.keys().contains(NaturalKey.FORM_POS_GLOSS);
        }

        List<NaturalKeyDuplicate> scan(List<LiftEntry> entries) {
            for (LiftEntry entry : entries) {
                if (entry.getDateDeleted().isPresent()) continue;
                Map<String, EntryMember> forms = forms(entry);
                if (forms.isEmpty()) continue;
                for (LiftSense sense : entry.getSenses()) {
                    scanSense(sense, null, forms);
                }
            }
            List<NaturalKeyDuplicate> found = new ArrayList<>();
            for (NaturalKey key : new TreeSet<>(options.keys())) {
                senses.forEach((k, members) -> {
                    if (k.key() == key && members.size() > 1) {
                        found.add(new SenseKeyDuplicate(k.key(), k.objectLanguage(), k.form(),
                            k.metaLanguage(), k.gloss(), k.pos(), members));
                    }
                });
            }
            return List.copyOf(found);
        }

        private void scanSense(LiftSense sense, Feature inherited, Map<String, EntryMember> forms) {
            Feature pos = sense.getGrammaticalInfo().map(GrammaticalInfo::getGramInfoValue).orElse(null);
            if (pos == null) pos = inherited;
            MultiText glosses = sense.getGlosses();
            for (String metaLanguage : new TreeSet<>(glosses.getLangs())) {
                if (!options.metaLanguages().isEmpty() && !options.metaLanguages().contains(metaLanguage)) continue;
                String raw = glosses.getForm(metaLanguage).map(Form::toPlainText).orElse("");
                String gloss = norm.apply(raw);
                if (gloss.isEmpty()) continue;
                for (Map.Entry<String, EntryMember> f : forms.entrySet()) {
                    SenseMember member = new SenseMember(f.getValue(), sense, sense.getId(), raw, pos);
                    String form = norm.apply(f.getValue().form());
                    if (formGloss) {
                        add(new SenseKey(NaturalKey.FORM_GLOSS, f.getKey(), form, metaLanguage, gloss, null), member);
                    }
                    if (formPosGloss) {
                        add(new SenseKey(NaturalKey.FORM_POS_GLOSS, f.getKey(), form, metaLanguage, gloss, pos), member);
                    }
                }
            }
            for (LiftSense sub : sense.getSenses()) {
                scanSense(sub, pos, forms);
            }
        }

        private void add(SenseKey key, SenseMember member) {
            senses.computeIfAbsent(key, k -> new ArrayList<>()).add(member);
        }

        /// The forms of an entry the keys take, by object language (sorted), blank ones and
        /// languages left out by the options excepted.
        private Map<String, EntryMember> forms(LiftEntry entry) {
            MultiText lexicalUnit = entry.getForms();
            MultiText citation = entry.getCitations();
            Set<String> languages = new TreeSet<>();
            if (options.formSource() != FormSource.CITATION) languages.addAll(lexicalUnit.getLangs());
            if (options.formSource() != FormSource.LEXICAL_UNIT) languages.addAll(citation.getLangs());
            Map<String, EntryMember> forms = new TreeMap<>();
            for (String l : languages) {
                if (!options.objectLanguages().isEmpty() && !options.objectLanguages().contains(l)) continue;
                FormSource from;
                String text;
                String cited = text(citation, l);
                if (options.formSource() != FormSource.LEXICAL_UNIT && !cited.isBlank()) {
                    from = FormSource.CITATION;
                    text = cited;
                } else if (options.formSource() != FormSource.CITATION) {
                    from = FormSource.LEXICAL_UNIT;
                    text = text(lexicalUnit, l);
                } else {
                    continue;
                }
                if (norm.apply(text).isEmpty()) continue;
                forms.put(l, new EntryMember(entry, entry.getId(), entry.getOrder(), text, from));
            }
            return forms;
        }

        private static String text(MultiText m, String lang) {
            return m.getForm(lang).map(Form::toPlainText).orElse("");
        }
    }
}
