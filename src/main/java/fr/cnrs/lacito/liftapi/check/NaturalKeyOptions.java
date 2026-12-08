package fr.cnrs.lacito.liftapi.check;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/// What [NaturalKeyCheck] checks.
///
/// @param keys the natural keys checked, at least one. [NaturalKey#FORM_GLOSS] and
///        [NaturalKey#FORM_POS_GLOSS] together are allowed, but every duplicate of the
///        second is one of the first
/// @param formSource which form of an entry the keys take
/// @param objectLanguages the languages of the forms checked; empty for all the object
///        languages of the dictionary
/// @param metaLanguages the languages of the glosses checked; empty for all the meta
///        languages of the dictionary
/// @param normalization how forms and glosses are compared
public record NaturalKeyOptions(
    Set<NaturalKey> keys,
    FormSource formSource,
    Set<String> objectLanguages,
    Set<String> metaLanguages,
    TextNormalization normalization
) {

    /// Key [NaturalKey#FORM_GLOSS], forms from
    /// [FormSource#CITATION_OR_LEXICAL_UNIT] (the headword, as a printed dictionary and the
    /// homograph check see it), all the languages, [TextNormalization#WHITESPACE_NFC].
    ///
    /// [NaturalKey#FORM_GLOSS] is the stricter of the gloss keys, and each of its
    /// duplicates says whether the parts of speech are the same
    /// ([SenseKeyDuplicate#samePartOfSpeech()]): one run shows both.
    public static final NaturalKeyOptions DEFAULT = new NaturalKeyOptions(
        EnumSet.of(NaturalKey.FORM_GLOSS),
        FormSource.CITATION_OR_LEXICAL_UNIT, Set.of(), Set.of(), TextNormalization.WHITESPACE_NFC);

    /// Checks the components and copies the sets; `null` language sets mean all languages.
    ///
    /// @throws IllegalArgumentException if no key is given
    public NaturalKeyOptions {
        Objects.requireNonNull(keys, "keys");
        Objects.requireNonNull(formSource, "formSource");
        Objects.requireNonNull(normalization, "normalization");
        if (keys.isEmpty()) {
            throw new IllegalArgumentException("At least one natural key is needed");
        }
        keys = Set.copyOf(keys);
        objectLanguages = objectLanguages == null ? Set.of() : Set.copyOf(objectLanguages);
        metaLanguages = metaLanguages == null ? Set.of() : Set.copyOf(metaLanguages);
    }

    /// These options, with these natural keys.
    ///
    /// @param keys the keys checked, at least one
    /// @return new options
    public NaturalKeyOptions withKeys(Set<NaturalKey> keys) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }

    /// These options, with these natural keys.
    ///
    /// @param first a key checked
    /// @param others the other keys checked
    /// @return new options
    public NaturalKeyOptions withKeys(NaturalKey first, NaturalKey... others) {
        return withKeys(EnumSet.of(first, others));
    }

    /// These options, with this form source.
    ///
    /// @param formSource which form of an entry the keys take
    /// @return new options
    public NaturalKeyOptions withFormSource(FormSource formSource) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }

    /// These options, with these object languages.
    ///
    /// @param objectLanguages the languages of the forms; empty for all
    /// @return new options
    public NaturalKeyOptions withObjectLanguages(Set<String> objectLanguages) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }

    /// These options, with these meta languages.
    ///
    /// @param metaLanguages the languages of the glosses; empty for all
    /// @return new options
    public NaturalKeyOptions withMetaLanguages(Set<String> metaLanguages) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }

    /// These options, with this normalization.
    ///
    /// @param normalization how forms and glosses are compared
    /// @return new options
    public NaturalKeyOptions withNormalization(TextNormalization normalization) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }
}
