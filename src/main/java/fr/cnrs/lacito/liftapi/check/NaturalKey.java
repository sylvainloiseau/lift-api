package fr.cnrs.lacito.liftapi.check;

/// A natural key: what other tools take as the identity of a sense or of an entry, and
/// what should therefore be unique in a dictionary. See [NaturalKeyCheck].
public enum NaturalKey {
    /// (form, gloss): two senses with the same gloss, under one entry or under two entries
    /// with the same form. Found as [SenseKeyDuplicate].
    FORM_GLOSS,
    /// (form, part of speech, gloss): as [#FORM_GLOSS], with the same part of speech too.
    /// Every duplicate of this key is a duplicate of [#FORM_GLOSS].
    FORM_POS_GLOSS,
    /// (form, homograph number): entries with the same form that their homograph numbers
    /// do not tell apart. Found as [EntryKeyDuplicate].
    FORM_HOMOGRAPH_NUMBER;

    /// The [Finding#code()] of a duplicate of this key: `DUPLICATE_` and the key's name.
    public String duplicateCode() {
        return "DUPLICATE_" + name();
    }
}
