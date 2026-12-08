package fr.cnrs.lacito.liftapi.model;

import java.util.*;

/**
 * Represents the LIFT element types that a {@code <field-definition>} may apply to,
 * as declared in the {@code @class} attribute (space-separated token list).
 * <p>
 * Example: {@code class="entry sense"} means the field/trait can appear on entries and senses.
 *
 * @see <a href="https://github.com/sillsdev/lift-standard/blob/master/lift_15.pdf">LIFT spec p.11</a>
 */
public enum LiftFieldAndTraitDefinitionTarget {
    /**
     * {@code <entry>}.
     */
    ENTRY("entry"),
    /**
     * {@code <sense>}.
     */
    SENSE("sense"),
    /**
     * {@code <example>}.
     */
    EXAMPLE("example"),
    /**
     * {@code <variant>}.
     */
    VARIANT("variant"),
    /**
     * {@code <pronunciation>}.
     */
    PRONUNCIATION("pronunciation"),
    /**
     * {@code <note>}.
     */
    NOTE("note"),
    /**
     * {@code <etymology>}.
     */
    ETYMOLOGY("etymology"),
    /**
     * {@code <relation>}.
     */
    RELATION("relation"),
    /**
     * {@code <reversal>}.
     */
    REVERSAL("reversal"),
    /**
     * {@code <range>}.
     */
    RANGE("range"),
    /**
     * {@code <range-element>}.
     */
    RANGE_ELEMENT("range-element");

    private final String str;

    LiftFieldAndTraitDefinitionTarget(String str) {
        this.str = str;
    }

    /**
     * The token of this target in the {@code class} attribute.
     *
     * @return the token
     */
    public String toStringValue() {
        return str;
    }

    /**
     * The target of a model class, by its simple name.
     *
     * @param className the simple name of the class
     * @return the target
     * @throws IllegalArgumentException for a class that is not a target
     */
    public static LiftFieldAndTraitDefinitionTarget fromClassName(
        String className
    ) {
        return switch (className) {
            case "LiftEntry" -> ENTRY;
            case "LiftSense" -> SENSE;
            case "LiftExample" -> EXAMPLE;
            case "LiftVariant" -> VARIANT;
            case "LiftPronunciation" -> PRONUNCIATION;
            case "LiftNote" -> NOTE;
            case "LiftEtymology" -> ETYMOLOGY;
            case "LiftRelation" -> RELATION;
            case "LiftReversal" -> REVERSAL;
            case "LiftHeaderRange" -> RANGE;
            case "LiftHeaderRangeElement" -> RANGE_ELEMENT;
            default -> throw new IllegalArgumentException(
                "Unexpected class name: " + className
            );
        };
    }

    /**
     * The target of a component.
     *
     * @param o the component
     * @return the target
     * @throws IllegalArgumentException for a component that is not a target
     */
    public static LiftFieldAndTraitDefinitionTarget fromType(AbstractLiftRoot o) {
        return switch (o) {
            case LiftEntry _ -> ENTRY;
            case LiftSense _ -> SENSE;
            case LiftExample _ -> EXAMPLE;
            case LiftVariant _ -> VARIANT;
            case LiftPronunciation _ -> PRONUNCIATION;
            case LiftNote _ -> NOTE;
            case LiftEtymology _ -> ETYMOLOGY;
            case LiftRelation _ -> RELATION;
            case LiftReversal _ -> REVERSAL;
            case FeatureSet _ -> RANGE;
            case Feature _ -> RANGE_ELEMENT;
            default -> throw new IllegalArgumentException(
                "Unexpected class name: " + o.getClass().getSimpleName()
            );
        };
    }

    /**
     * The target of a token, in any case.
     *
     * @param str the token
     * @return the target
     * @throws IllegalArgumentException for an unknown token
     */
    public static LiftFieldAndTraitDefinitionTarget fromString(String str) {
        return switch (str.toLowerCase()) {
            case "entry" -> ENTRY;
            case "sense" -> SENSE;
            case "example" -> EXAMPLE;
            case "variant" -> VARIANT;
            case "pronunciation" -> PRONUNCIATION;
            case "note" -> NOTE;
            case "etymology" -> ETYMOLOGY;
            case "relation" -> RELATION;
            case "reversal" -> REVERSAL;
            case "headerRange" -> RANGE;
            case "headerRangeElement" -> RANGE_ELEMENT;
            default -> throw new IllegalArgumentException(
                "Unexpected string: " + str
            );
        };
    }

    /**
     * The target of a token of the {@code class} attribute, in any case.
     *
     * @param token the token; may be {@code null}
     * @return the target, or empty for an unknown token
     */
    public static Optional<LiftFieldAndTraitDefinitionTarget> fromLiftValue(
        String token
    ) {
        if (token == null) return Optional.empty();
        String t = token.trim().toLowerCase();
        for (LiftFieldAndTraitDefinitionTarget v : values()) {
            if (v.str.equals(t)) return Optional.of(v);
        }
        return Optional.empty();
    }

    /**
     * Parse a space-separated ({@code @class} attribute) value into a set of targets.
     *
     * @param classAttr the value of the {@code class} attribute; may be {@code null}
     * @return the targets
     */
    public static Set<LiftFieldAndTraitDefinitionTarget> parseTargetString(
        String classAttr
    ) {
        Set<LiftFieldAndTraitDefinitionTarget> result = EnumSet.noneOf(
            LiftFieldAndTraitDefinitionTarget.class
        );

        if (classAttr == null || classAttr.isBlank()) return result;
        for (String token : classAttr.trim().split("\\s+")) {
            result.add(fromString(token));
        }
        return result;
    }

}
