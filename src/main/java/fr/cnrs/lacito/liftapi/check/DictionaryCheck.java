package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/// Everything this library reports about a dictionary, as [Finding]s: what the reader
/// noticed while loading it, then what the checks of the model find. What
/// `lift-api check` prints.
///
/// A new check of the model adds its findings here.
public final class DictionaryCheck {

    private DictionaryCheck() {}

    /// The load diagnostics ([LiftDictionary#getLoadDiagnostics()]), then the natural-key
    /// duplicates ([NaturalKeyCheck#find]).
    ///
    /// @throws IllegalArgumentException as [NaturalKeyCheck#find]
    public static List<Finding> run(LiftDictionary dictionary, NaturalKeyOptions options) {
        Objects.requireNonNull(dictionary, "dictionary");
        List<Finding> findings = new ArrayList<>(dictionary.getLoadDiagnostics());
        findings.addAll(NaturalKeyCheck.find(dictionary, options));
        return List.copyOf(findings);
    }
}
