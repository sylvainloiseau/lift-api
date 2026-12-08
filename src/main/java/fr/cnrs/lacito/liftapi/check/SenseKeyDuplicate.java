package fr.cnrs.lacito.liftapi.check;

import static fr.cnrs.lacito.liftapi.check.NaturalKeyDuplicate.quote;

import fr.cnrs.lacito.liftapi.model.Feature;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/// Senses that share a key [NaturalKey#FORM_GLOSS] or [NaturalKey#FORM_POS_GLOSS] in one
/// pair of languages: two senses of one entry ([#isWithinEntry()], polysemy), or senses of
/// entries with the same form (homophones).
///
/// @param key [NaturalKey#FORM_GLOSS] or [NaturalKey#FORM_POS_GLOSS]
/// @param objectLanguage the language of the form
/// @param form the form, as compared (normalized)
/// @param metaLanguage the language of the gloss
/// @param gloss the gloss, as compared (normalized)
/// @param partOfSpeech for [NaturalKey#FORM_POS_GLOSS], the part of speech shared, `null`
///        for senses without one; always `null` for [NaturalKey#FORM_GLOSS] (see
///        [#samePartOfSpeech()])
/// @param members the senses, at least two, in document order
public record SenseKeyDuplicate(
    NaturalKey key,
    String objectLanguage,
    String form,
    String metaLanguage,
    String gloss,
    Feature partOfSpeech,
    List<SenseMember> members
) implements NaturalKeyDuplicate {

    /// Checks the components and copies the list of members, which has two at least.
    public SenseKeyDuplicate {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(objectLanguage, "objectLanguage");
        Objects.requireNonNull(form, "form");
        Objects.requireNonNull(metaLanguage, "metaLanguage");
        Objects.requireNonNull(gloss, "gloss");
        members = List.copyOf(members);
        if (members.size() < 2) {
            throw new IllegalArgumentException("A duplicate needs two members at least");
        }
        if (key == NaturalKey.FORM_GLOSS && partOfSpeech != null) {
            throw new IllegalArgumentException("The key (form, gloss) has no part of speech");
        }
    }

    @Override
    public List<LiftEntry> entries() {
        LinkedHashSet<LiftEntry> entries = new LinkedHashSet<>();
        members.forEach(m -> entries.add(m.entry().entry()));
        return List.copyOf(entries);
    }

    /// Whether all the senses are under one entry: two senses of a polysemous form with the
    /// same gloss, rather than homophones.
    ///
    /// @return whether the senses are under one entry
    public boolean isWithinEntry() {
        LiftEntry first = members.getFirst().entry().entry();
        return members.stream().allMatch(m -> m.entry().entry() == first);
    }

    /// Whether all the senses have the same part of speech (none counting as one): under
    /// [NaturalKey#FORM_GLOSS], whether this is also a duplicate of
    /// [NaturalKey#FORM_POS_GLOSS]. Always true under [NaturalKey#FORM_POS_GLOSS].
    ///
    /// @return whether the parts of speech are the same
    public boolean samePartOfSpeech() {
        Feature first = members.getFirst().partOfSpeech();
        return members.stream().allMatch(m -> m.partOfSpeech() == first);
    }

    /// `objectLanguage:form|metaLanguage:gloss`, and `|pos:id` (or `|pos:`) under
    /// [NaturalKey#FORM_POS_GLOSS].
    @Override
    public String subject() {
        String s = objectLanguage + ':' + form + '|' + metaLanguage + ':' + gloss;
        if (key == NaturalKey.FORM_POS_GLOSS) {
            s += "|pos:" + (partOfSpeech == null ? "" : partOfSpeech.getId());
        }
        return s;
    }

    @Override
    public String message() {
        StringBuilder sb = new StringBuilder("Natural key ")
            .append(key == NaturalKey.FORM_GLOSS ? "(form, gloss)" : "(form, part of speech, gloss)")
            .append(" [").append(objectLanguage).append(' ').append(quote(form))
            .append(" / ").append(metaLanguage).append(' ').append(quote(gloss));
        if (key == NaturalKey.FORM_POS_GLOSS) {
            sb.append(" / ").append(partOfSpeech == null ? "no part of speech" : partOfSpeech.getId());
        }
        sb.append("] shared by ").append(members.size()).append(" senses");
        if (isWithinEntry()) {
            EntryMember e = members.getFirst().entry();
            sb.append(" of the entry ").append(entryLabel(e)).append(": ")
                .append(members.stream().map(m -> "sense " + m.label()).collect(Collectors.joining(", ")));
        } else {
            sb.append(" of ").append(entries().size()).append(" entries: ")
                .append(members.stream()
                    .map(m -> entryLabel(m.entry()) + " (sense " + m.label() + ")")
                    .collect(Collectors.joining(", ")));
        }
        if (key == NaturalKey.FORM_GLOSS) {
            if (samePartOfSpeech()) {
                Feature pos = members.getFirst().partOfSpeech();
                sb.append("; same part of speech (").append(pos == null ? "none" : pos.getId()).append(')');
            } else {
                sb.append("; parts of speech differ (")
                    .append(members.stream()
                        .map(m -> m.partOfSpeechId().orElse("none"))
                        .collect(Collectors.joining(", ")))
                    .append(')');
            }
        }
        return sb.append('.').toString();
    }

    static String entryLabel(EntryMember e) {
        return e.label() + e.homographNumber().map(n -> " [homograph " + n + "]").orElse("");
    }
}
