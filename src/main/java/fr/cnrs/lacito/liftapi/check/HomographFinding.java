package fr.cnrs.lacito.liftapi.check;

/// What [HomographCheck] reports: an issue with the numbers of a homograph set
/// ([HomographNumberingIssue]), or the entries it could not check
/// ([HomographFormMissing]).
///
/// It is a snapshot: the entries it holds are live, and may have changed since the check
/// ran.
public sealed interface HomographFinding extends Finding permits HomographNumberingIssue, HomographFormMissing {

    /// The homograph language: the object language whose forms make the homographs.
    ///
    /// @return the homograph language
    String language();
}
