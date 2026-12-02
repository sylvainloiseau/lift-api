/// Checks of a dictionary's content, and the [fr.cnrs.lacito.liftapi.check.Finding]s they
/// report.
///
/// The reader reports what it noticed in the file ([fr.cnrs.lacito.liftapi.LoadDiagnostic]);
/// the checks of this package report what is questionable in the model itself, on demand:
/// they read the dictionary, build no index and change nothing. Both are
/// [fr.cnrs.lacito.liftapi.check.Finding]s, with a [fr.cnrs.lacito.liftapi.check.Severity],
/// a stable code, a message and a subject, so that an application (or `lift-api check`)
/// lists, filters and prints them the same way: [fr.cnrs.lacito.liftapi.check.DictionaryCheck]
/// gathers them all.
///
/// # Natural keys
///
/// Tools that use a dictionary often identify a sense by (form, gloss) or (form, part of
/// speech, gloss), and an entry by (form, homograph number), rather than by the LIFT ids.
/// [fr.cnrs.lacito.liftapi.check.NaturalKeyCheck] finds where these natural keys are not
/// unique: two senses of a form with the same gloss, two homophones with a sense glossed
/// the same, homographs without distinct numbers. Each is a
/// [fr.cnrs.lacito.liftapi.check.NaturalKeyDuplicate] holding all the entries or senses
/// that share the key.
///
/// A new check adds a `Finding` type here, and its findings to `DictionaryCheck`.
package fr.cnrs.lacito.liftapi.check;
