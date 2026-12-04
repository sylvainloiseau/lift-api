package fr.cnrs.lacito.liftapi.check;

import java.util.Objects;

/// What [HomographCheck] checks.
///
/// @param language the homograph language: the object language whose forms make the
///        homographs. `null` is allowed only for a dictionary with one object language at
///        most, and means that one: the forms in the other object languages play no part, so
///        it is never guessed
/// @param formSource which form of an entry is compared; by default the citation form where
///        there is one, else the lexical unit: the headword
/// @param normalization how the forms are compared
/// @param morphTypeMarking whether the symbols of the entry's morph type are part of the form
public record HomographOptions(
    String language,
    FormSource formSource,
    TextNormalization normalization,
    MorphTypeMarking morphTypeMarking
) {

    /// The only object language of the dictionary, [FormSource#CITATION_OR_LEXICAL_UNIT],
    /// [TextNormalization#WHITESPACE_NFC], [MorphTypeMarking#IGNORE].
    public static final HomographOptions DEFAULT = new HomographOptions(null,
        FormSource.CITATION_OR_LEXICAL_UNIT, TextNormalization.WHITESPACE_NFC, MorphTypeMarking.IGNORE);

    public HomographOptions {
        Objects.requireNonNull(formSource, "formSource");
        Objects.requireNonNull(normalization, "normalization");
        Objects.requireNonNull(morphTypeMarking, "morphTypeMarking");
    }

    /// The default options, for the forms in this language.
    public static HomographOptions forLanguage(String language) {
        return DEFAULT.withLanguage(language);
    }

    public HomographOptions withLanguage(String language) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking);
    }

    public HomographOptions withFormSource(FormSource formSource) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking);
    }

    public HomographOptions withNormalization(TextNormalization normalization) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking);
    }

    public HomographOptions withMorphTypeMarking(MorphTypeMarking morphTypeMarking) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking);
    }
}
