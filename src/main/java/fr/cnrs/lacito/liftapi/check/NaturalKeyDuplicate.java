package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.model.LiftEntry;
import java.util.List;

/// Senses that share a natural key: one finding per key, holding all of them.
///
/// It is a snapshot: the components it holds are live, and may have changed since the
/// check ran.
///
/// @see NaturalKeyCheck
public sealed interface NaturalKeyDuplicate extends Finding permits SenseKeyDuplicate {

    /// The natural key shared.
    ///
    /// @return the key
    NaturalKey key();

    /// The language of the form.
    ///
    /// @return the object language
    String objectLanguage();

    /// The form, as compared (normalized).
    ///
    /// @return the normalized form
    String form();

    /// The entries concerned, each once, in document order.
    ///
    /// @return the entries
    List<LiftEntry> entries();

    /// A natural key is meant to be unique: its duplicates are warnings.
    @Override
    default Severity severity() {
        return Severity.WARNING;
    }

    @Override
    default String code() {
        return key().duplicateCode();
    }

    /// `"` + text + `"`, the way messages quote forms and glosses.
    ///
    /// @param text the text to quote
    /// @return the text in double quotes
    static String quote(String text) {
        return '"' + text + '"';
    }
}
