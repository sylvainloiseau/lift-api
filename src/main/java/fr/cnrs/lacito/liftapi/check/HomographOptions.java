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
/// @param renumbering how the numbers are suggested and set
public record HomographOptions(
    String language,
    FormSource formSource,
    TextNormalization normalization,
    MorphTypeMarking morphTypeMarking,
    RenumberingStrategy renumbering
) {

    /// The only object language of the dictionary, [FormSource#CITATION_OR_LEXICAL_UNIT],
    /// [TextNormalization#WHITESPACE_NFC], [MorphTypeMarking#IGNORE],
    /// [RenumberingStrategy#MINIMAL_CHANGE].
    public static final HomographOptions DEFAULT = new HomographOptions(null,
        FormSource.CITATION_OR_LEXICAL_UNIT, TextNormalization.WHITESPACE_NFC, MorphTypeMarking.IGNORE,
        RenumberingStrategy.MINIMAL_CHANGE);

    /// Checks that no component but the language is `null`.
    public HomographOptions {
        Objects.requireNonNull(formSource, "formSource");
        Objects.requireNonNull(normalization, "normalization");
        Objects.requireNonNull(morphTypeMarking, "morphTypeMarking");
        Objects.requireNonNull(renumbering, "renumbering");
    }

    /// The default options, for the forms in this language.
    ///
    /// @param language the homograph language
    /// @return new options
    public static HomographOptions forLanguage(String language) {
        return DEFAULT.withLanguage(language);
    }

    /// These options, with this homograph language.
    ///
    /// @param language the homograph language, or `null` for the only object language
    /// @return new options
    public HomographOptions withLanguage(String language) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking, renumbering);
    }

    /// These options, with this form source.
    ///
    /// @param formSource which form of an entry is compared
    /// @return new options
    public HomographOptions withFormSource(FormSource formSource) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking, renumbering);
    }

    /// These options, with this normalization.
    ///
    /// @param normalization how the forms are compared
    /// @return new options
    public HomographOptions withNormalization(TextNormalization normalization) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking, renumbering);
    }

    /// These options, with this morph-type marking.
    ///
    /// @param morphTypeMarking whether the symbols of the morph type are part of the form
    /// @return new options
    public HomographOptions withMorphTypeMarking(MorphTypeMarking morphTypeMarking) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking, renumbering);
    }

    /// These options, with this renumbering strategy.
    ///
    /// @param renumbering how the numbers are suggested and set
    /// @return new options
    public HomographOptions withRenumbering(RenumberingStrategy renumbering) {
        return new HomographOptions(language, formSource, normalization, morphTypeMarking, renumbering);
    }
}
