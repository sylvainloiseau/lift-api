package fr.cnrs.lacito.liftapi.check;

/// What [DictionaryCheck] runs, besides the load diagnostics: each check with its options,
/// or `null` to leave it out.
///
/// @param naturalKeys the options of [NaturalKeyCheck], or `null`
/// @param homographs the options of [HomographCheck], or `null`
public record DictionaryCheckOptions(NaturalKeyOptions naturalKeys, HomographOptions homographs) {

    /// Both checks, with their default options. The homograph check then needs a dictionary
    /// with one object language at most: give the language otherwise
    /// ([#withHomographLanguage(String)]).
    public static final DictionaryCheckOptions DEFAULT =
        new DictionaryCheckOptions(NaturalKeyOptions.DEFAULT, HomographOptions.DEFAULT);

    /// These options, with these natural-key options.
    ///
    /// @param naturalKeys the options of [NaturalKeyCheck], or `null` to leave it out
    /// @return new options
    public DictionaryCheckOptions withNaturalKeys(NaturalKeyOptions naturalKeys) {
        return new DictionaryCheckOptions(naturalKeys, homographs);
    }

    /// These options, with these homograph options.
    ///
    /// @param homographs the options of [HomographCheck], or `null` to leave it out
    /// @return new options
    public DictionaryCheckOptions withHomographs(HomographOptions homographs) {
        return new DictionaryCheckOptions(naturalKeys, homographs);
    }

    /// These options, with the homograph check (its default options if it was left out)
    /// in this language.
    ///
    /// @param language the homograph language
    /// @return new options
    public DictionaryCheckOptions withHomographLanguage(String language) {
        return withHomographs((homographs == null ? HomographOptions.DEFAULT : homographs).withLanguage(language));
    }
}
