package fr.cnrs.lacito.liftapi.check;

/// Which form of an entry a natural key takes, in each object language.
public enum FormSource {
    /// The `<lexical-unit>` ([fr.cnrs.lacito.liftapi.model.LiftEntry#getForms()]).
    LEXICAL_UNIT,
    /// The `<citation>` ([fr.cnrs.lacito.liftapi.model.LiftEntry#getCitations()]); an
    /// entry without a citation form in a language has no form there.
    CITATION,
    /// In each language, the citation form if the entry has one, else the lexical unit:
    /// the headword as a printed dictionary shows it.
    CITATION_OR_LEXICAL_UNIT
}
