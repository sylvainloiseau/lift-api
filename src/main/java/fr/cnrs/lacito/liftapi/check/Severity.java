package fr.cnrs.lacito.liftapi.check;

/// How serious a [Finding] is.
public enum Severity {
    /// Worth knowing, not a problem: for a load diagnostic, what the file uses without
    /// declaring it (kept, and written back as read).
    INFO,
    /// A problem in the dictionary or in the file read. For a load diagnostic, the load
    /// went on, and what [fr.cnrs.lacito.liftapi.LoadDiagnostic.Kind#losesDataOnSave()]
    /// is not saved.
    WARNING,
    /// An error: for a load diagnostic, a recoverable error of the XML parser (the file is
    /// not well-formed or not valid XML at that point, and the parser went on).
    ERROR
}
