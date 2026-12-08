package fr.cnrs.lacito.liftapi.check;

/// What is wrong with the homograph numbers of a homograph set ([HomographNumberingIssue]).
///
/// The numbers of a set of `n` homographs (`n >= 2`) are right when they are exactly
/// `1..n`, one per entry; an entry whose form is unique has no number.
public enum HomographProblem {
    /// Entries of a set of homographs have no number.
    MISSING("HOMOGRAPH_NUMBER_MISSING"),
    /// Entries of a set of `n` homographs have a number below 1 or above `n`.
    OUT_OF_RANGE("HOMOGRAPH_NUMBER_OUT_OF_RANGE"),
    /// Entries of a set of homographs share a number.
    REPEATED("HOMOGRAPH_NUMBER_REPEATED"),
    /// An entry whose form no other entry has has a number.
    ON_UNIQUE_FORM("HOMOGRAPH_NUMBER_ON_UNIQUE_FORM");

    private final String code;

    HomographProblem(String code) {
        this.code = code;
    }

    /// The [Finding#code()] of an issue of this kind.
    ///
    /// @return the finding code
    public String code() {
        return code;
    }

    /// The [Finding#severity()] of an issue of this kind: all are warnings.
    ///
    /// @return the finding severity
    public Severity severity() {
        return Severity.WARNING;
    }
}
