package fr.cnrs.lacito.liftapi.model;

import java.util.Optional;

/**
 *
 * The various data type available on a {@link LiftTrait} or a {@link LiftField} element.
 * The data type is one of the feature of a {@link LiftFieldAndTraitDefinition}.
 * 
 * On a LiftField element, the possible values are: 
 *
 * <ul>
 *   <li>{@link #MULTISTRING}</li>
 *   <li>{@link #MULTITEXT}</li>
 * </ul>
 * 
 * On a LiftField element, the possible values are: 
 *
 * <ul>
 *   <li>{@link #DATETIME}</li>
 *   <li>{@link #INTEGER}</li>
 *   <li>{@link #FEATURE} (this correspond to the {@code OPTION} value in Lift-XML)</li>
 *   <li>{@link #FEATURE_SET} (this correspond to the {@code OPTION-COLLECTION} value in Lift-XML)</li>
 *   <li>{@link #FEATURE_LIST} (this correspond to the {@code OPTION-SEQUENCE} value in Lift-XML)</li>
 *   <li>{@link #MULTITEXT}</li>
 * </ul>
 * 
 * @see <a href="https://github.com/sillsdev/lift-standard/blob/master/lift_15.pdf">LIFT spec p.11</a>
 */
public enum LiftFieldAndTraitDefinitionDataModel {

    /**
     * A string ({@code string}).
     */
    STRING("string"),
    /**
     * A date and time ({@code datetime}).
     */
    DATETIME("datetime"),
    /**
     * An integer ({@code integer}).
     */
    INTEGER("integer"),
    /**
     * A feature of a range ({@code option}).
     */
    FEATURE("option"),
    /**
     * A set of features of a range ({@code option-collection}).
     */
    FEATURE_SET("option-collection"),
    /**
     * A sequence of features of a range ({@code option-sequence}).
     */
    FEATURE_LIST("option-sequence"),
    /**
     * A text in several languages ({@code multistring}).
     */
    MULTISTRING("multistring"),
    /**
     * A text in several languages, with markup ({@code multitext}).
     */
    MULTITEXT("multitext");

    private final String str;

    LiftFieldAndTraitDefinitionDataModel(String str) {
        this.str = str;
    }

    /**
     * The LIFT {@code @type} string of this data model.
     *
     * @return the string
     */
    public String toStringValue() {
        return str;
    }

    /**
     * Whether a field may have this data model: {@code multistring} and {@code multitext}.
     *
     * @return whether it is a field's data model
     */
    public boolean isApplicableToAField() {
        return this == MULTISTRING || this == MULTITEXT;
    }

    /**
     * Whether the values are features of a range: {@code option} and its collections.
     *
     * @return whether the values are features
     */
    public boolean takesFeatures() {
        return this == FEATURE || this == FEATURE_SET || this == FEATURE_LIST;
    }

    /**
     * Whether a trait may have this data model: all but those of the fields.
     *
     * @return whether it is a trait's data model
     */
    public boolean isApplicableToATrait() {
        return !isApplicableToAField();
    }

    /**
     * The data model of a LIFT {@code @type} string, in any case.
     *
     * @param value the string; may be {@code null}
     * @return the data model, or empty for a blank or unknown string
     */
    public static Optional<LiftFieldAndTraitDefinitionDataModel> fromStringValue(String value) {
        if (value == null || value.isBlank()) return Optional.empty();
        for (LiftFieldAndTraitDefinitionDataModel t : values()) {
            if (t.str.toLowerCase().equals(value.trim().toLowerCase())) return Optional.of(t);
        }
        return Optional.empty();
    }
}
