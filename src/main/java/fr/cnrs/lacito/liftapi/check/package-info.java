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
/// speech, gloss), rather than by the LIFT ids.
/// [fr.cnrs.lacito.liftapi.check.NaturalKeyCheck] finds where these natural keys are not
/// unique: two senses of a form with the same gloss, two homophones with a sense glossed
/// the same. Each is a [fr.cnrs.lacito.liftapi.check.NaturalKeyDuplicate] holding all the
/// senses that share the key.
///
/// # Homograph numbers
///
/// An entry is identified by (headword, homograph number), and the homograph number (the
/// `order` attribute) orders homographs in a printed dictionary; it is sometimes called a
/// homophone number, but what is compared is the written form.
/// [fr.cnrs.lacito.liftapi.check.HomographCheck] checks these numbers:
///
/// - The homographs are the entries with the same headword (the citation form, else the
///   lexical unit) in the **homograph language**, and only there: entries with the same
///   form in another object language are not homographs. The language is given
///   ([fr.cnrs.lacito.liftapi.check.HomographOptions#language()]); it is never guessed, and
///   can be left out only for a dictionary with one object language.
/// - In a set of `n` homographs, the numbers are `1..n`, one each; an entry whose headword
///   is unique has none. Each [fr.cnrs.lacito.liftapi.check.HomographProblem] of a set is a
///   [fr.cnrs.lacito.liftapi.check.HomographNumberingIssue] (a warning); the entries without
///   a headword in the language are listed in one
///   [fr.cnrs.lacito.liftapi.check.HomographFormMissing] (information).
/// - With [fr.cnrs.lacito.liftapi.check.MorphTypeMarking#SYMBOLS], the headword takes the
///   `leading-symbol` and `trailing-symbol` traits of the entry's `morph-type` range element,
///   as FLEx does: the suffix `-ka` and the stem `ka` are not homographs.
/// - A [fr.cnrs.lacito.liftapi.check.RenumberingStrategy] gives the right numbers: each
///   issue carries them, [fr.cnrs.lacito.liftapi.check.HomographCheck#suggestNumbers] lists
///   the changes, and [fr.cnrs.lacito.liftapi.LiftDictionary#renumberHomographs] makes them.
/// - [fr.cnrs.lacito.liftapi.check.HomographCheck#headwordOrder] sorts entries by headword,
///   in a collation, then by homograph number.
///
/// A new check adds a `Finding` type here, its findings to `DictionaryCheck`, and its
/// options to `DictionaryCheckOptions`.
package fr.cnrs.lacito.liftapi.check;
