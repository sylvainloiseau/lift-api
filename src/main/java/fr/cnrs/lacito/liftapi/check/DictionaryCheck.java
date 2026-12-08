package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/// Everything this library reports about a dictionary, as [Finding]s: what the reader
/// noticed while loading it, then what the checks of the model find. What
/// `lift-api check` prints.
///
/// A new check of the model adds its findings here, and its options to
/// [DictionaryCheckOptions].
public final class DictionaryCheck {

    private DictionaryCheck() {}

    /// The load diagnostics ([LiftDictionary#getLoadDiagnostics()]), then the natural-key
    /// duplicates ([NaturalKeyCheck#find]), then the homograph-number issues
    /// ([HomographCheck#find]); a check whose options are `null` is left out.
    ///
    /// @param dictionary the dictionary checked
    /// @param options the checks to run, with their options
    /// @return the findings, load diagnostics first
    /// @throws IllegalArgumentException as [NaturalKeyCheck#find] and [HomographCheck#find]:
    ///         in particular when the homograph check has no language and the dictionary
    ///         several object languages
    public static List<Finding> run(LiftDictionary dictionary, DictionaryCheckOptions options) {
        Objects.requireNonNull(dictionary, "dictionary");
        Objects.requireNonNull(options, "options");
        List<Finding> findings = new ArrayList<>(dictionary.getLoadDiagnostics());
        if (options.naturalKeys() != null) {
            findings.addAll(NaturalKeyCheck.find(dictionary, options.naturalKeys()));
        }
        if (options.homographs() != null) {
            findings.addAll(HomographCheck.find(dictionary, options.homographs()));
        }
        return List.copyOf(findings);
    }
}
