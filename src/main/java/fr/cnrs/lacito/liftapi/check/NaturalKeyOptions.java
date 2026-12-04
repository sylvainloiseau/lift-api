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
///        languages of the dictionary. Not used by [NaturalKey#FORM_HOMOGRAPH_NUMBER]
/// @param normalization how forms, glosses and homograph numbers are compared
public record NaturalKeyOptions(
    Set<NaturalKey> keys,
    FormSource formSource,
    Set<String> objectLanguages,
    Set<String> metaLanguages,
    TextNormalization normalization
) {

    /// Keys [NaturalKey#FORM_GLOSS] and [NaturalKey#FORM_HOMOGRAPH_NUMBER], forms from
    /// [FormSource#CITATION_OR_LEXICAL_UNIT] (the headword, as a printed dictionary and the
    /// homograph check see it), all the languages, [TextNormalization#WHITESPACE_NFC].
    ///
    /// [NaturalKey#FORM_GLOSS] is the stricter of the gloss keys, and each of its
    /// duplicates says whether the parts of speech are the same
    /// ([SenseKeyDuplicate#samePartOfSpeech()]): one run shows both.
    public static final NaturalKeyOptions DEFAULT = new NaturalKeyOptions(
        EnumSet.of(NaturalKey.FORM_GLOSS, NaturalKey.FORM_HOMOGRAPH_NUMBER),
        FormSource.CITATION_OR_LEXICAL_UNIT, Set.of(), Set.of(), TextNormalization.WHITESPACE_NFC);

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

    public NaturalKeyOptions withKeys(Set<NaturalKey> keys) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }

    public NaturalKeyOptions withKeys(NaturalKey first, NaturalKey... others) {
        return withKeys(EnumSet.of(first, others));
    }

    public NaturalKeyOptions withFormSource(FormSource formSource) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }

    public NaturalKeyOptions withObjectLanguages(Set<String> objectLanguages) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }

    public NaturalKeyOptions withMetaLanguages(Set<String> metaLanguages) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }

    public NaturalKeyOptions withNormalization(TextNormalization normalization) {
        return new NaturalKeyOptions(keys, formSource, objectLanguages, metaLanguages, normalization);
    }
}
