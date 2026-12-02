package fr.cnrs.lacito.liftapi.check;

/// Something wrong, or worth knowing, about a dictionary: what the reader noticed while
/// loading it ([fr.cnrs.lacito.liftapi.LoadDiagnostic]) or what a check of the model found
/// ([NaturalKeyDuplicate]).
///
/// It is what an application lists, filters and prints without knowing what found it; the
/// implementing types carry the details (positions, components). The interface is
/// deliberately not sealed: a new check adds an implementation, and must not break the
/// code that handles the others. Code that needs the details tests the type.
///
/// @see DictionaryCheck#run(fr.cnrs.lacito.liftapi.LiftDictionary, NaturalKeyOptions)
public interface Finding {

    /// How serious it is.
    Severity severity();

    /// A stable identifier of what was found, for filtering and for an application's own
    /// (translated) messages: `UNKNOWN_ELEMENT`, `DUPLICATE_FORM_GLOSS`...
    String code();

    /// One line of English.
    String message();

    /// What the finding is about, for grouping: an element, an attribute, a range, a value,
    /// a natural key...; `null` if nothing more precise than the message.
    String subject();

    /// Whether saving the dictionary leaves out what this finding is about: the file saved
    /// would not be the file read.
    default boolean losesDataOnSave() {
        return false;
    }
}
