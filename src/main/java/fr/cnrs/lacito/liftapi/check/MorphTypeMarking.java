package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.model.Feature;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import fr.cnrs.lacito.liftapi.model.LiftTrait;

/// Whether the homograph key of an entry ([HomographCheck]) takes its morph type into
/// account.
///
/// FLEx numbers the homographs of the headword as it shows it, with the symbols of its
/// morph type: the suffix `-ka`, the prefix `ka-` and the stem `ka` are not homographs. The
/// LIFT lexical unit and citation form do not hold these symbols: FLEx writes the morph
/// type as a trait of the entry, `<trait name="morph-type" value="suffix"/>`, and the
/// symbols as traits of the elements of the `morph-type` range,
/// `<trait name="leading-symbol" value="-"/>` and `<trait name="trailing-symbol" .../>`.
///
/// The symbols are read on the fly, for each entry: two short lists of traits, the entry's
/// and its morph-type feature's (the trait holds the [Feature] itself). It costs less than
/// the normalization of the form, so there is no cache, which would have to follow every
/// change of the morph types and of their symbols.
public enum MorphTypeMarking {
    /// The form as written: the morph type plays no part. The default.
    IGNORE,
    /// The form with the leading and trailing symbols of the entry's morph type. An entry
    /// without a `morph-type` trait, or whose morph type is not a feature of a range (the
    /// trait's name is not declared, the value is not in the range, the ranges file was not
    /// read), or whose feature has no symbol, keeps its bare form; nothing is reported.
    SYMBOLS;

    /// The name of the entry's trait that holds its morph type (FLEx).
    public static final String MORPH_TYPE = "morph-type";
    /// The name of the morph-type feature's trait that holds the symbol written before the form.
    public static final String LEADING_SYMBOL = "leading-symbol";
    /// The name of the morph-type feature's trait that holds the symbol written after the form.
    public static final String TRAILING_SYMBOL = "trailing-symbol";

    /// The form of the entry as the homograph key takes it.
    ///
    /// @param entry the entry whose morph type gives the symbols
    /// @param form the bare form of the entry
    /// @return the form, with the symbols of the morph type if this marking adds them
    public String mark(LiftEntry entry, String form) {
        if (this == IGNORE) {
            return form;
        }
        for (LiftTrait t : entry.getTraits()) {
            if (MORPH_TYPE.equals(t.getName()) && t.getTypedValue() instanceof Feature morphType) {
                return symbol(morphType, LEADING_SYMBOL) + form + symbol(morphType, TRAILING_SYMBOL);
            }
        }
        return form;
    }

    private static String symbol(Feature morphType, String name) {
        for (LiftTrait t : morphType.getTraits()) {
            if (name.equals(t.getName())) {
                return t.getValue();
            }
        }
        return "";
    }
}
