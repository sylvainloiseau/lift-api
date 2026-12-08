package fr.cnrs.lacito.liftapi.builder;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.model.HasAnnotation;
import fr.cnrs.lacito.liftapi.model.LiftAnnotation;
import fr.cnrs.lacito.liftapi.model.Feature;

/**
 * Builder for creating LiftAnnotation instances with a fluent API.
 *
 * Usage:
 * <pre>
 *   LiftAnnotation annotation = Builders.annotation("name")
 *       .withValue("true")
 *       .withWho("john@example.com")
 *       .withWhen("2024-01-15")
 *       .build();
 * </pre>
 */
public class AnnotationBuilder extends AbstractLiftElementBuilder<LiftAnnotation, HasAnnotation> {

    /**
     * Create an annotation builder.
     *
     * @param dictionary the dictionary the component is built for
     * @param parent the component the new one is added to
     */
    protected AnnotationBuilder(LiftDictionary dictionary, HasAnnotation parent) {
        this(dictionary, parent, "default");
    }

    /**
     * Create an annotation builder with the given name.
     *
     * @param dictionary the dictionary the component is built for
     * @param parent the component the new one is added to
     * @param name the name
     */
    protected AnnotationBuilder(LiftDictionary dictionary, HasAnnotation parent, String name) {
        super(new LiftAnnotation(), dictionary, parent);
        this.withType(name);
    }

    /**
     * The type (name) of the annotation.
     *
     * @param type an id of the annotation-type range
     * @return this builder
     */
    public AnnotationBuilder withType(String type) {
        // An empty name is a valid attribute value: files have such annotations.
        if (type == null) throw new IllegalArgumentException("Type cannot be null.");
        // Create the annotation type on demand, as NoteBuilder and RelationBuilder do:
        // getFeature() throws, which made addAnnotation() always fail on a fresh dictionary.
        Feature f = typeFeature(dictionary
            .getHeader()
            .getAnnotationTypeManager(), type);
        super.withType(f);
        return this;
    }

    /**
     * Set the annotation value.
     *
     * @param value the value
     * @return this builder
     */
    public AnnotationBuilder withValue(String value) {
        if (value != null) {
            element.setValue(value);
        }
        return this;
    }

    /**
     * Set who added this annotation.
     *
     * @param who who made the annotation
     * @return this builder
     */
    public AnnotationBuilder withWho(String who) {
        if (who != null) {
            element.setWho(who);
        }
        return this;
    }

    /**
     * Set when this annotation was added.
     *
     * @param when when the annotation was made
     * @return this builder
     */
    public AnnotationBuilder withWhen(String when) {
        if (when != null) {
            element.setWhen(when);
        }
        return this;
    }

    /**
     * Build the annotation.
     */
    @Override
    public LiftAnnotation build() {
        super.attach();
        return element;
    }
}
