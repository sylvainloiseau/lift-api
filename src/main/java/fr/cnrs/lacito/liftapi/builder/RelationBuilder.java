package fr.cnrs.lacito.liftapi.builder;

import java.util.function.Consumer;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.model.AbstractIdentifiable;
import fr.cnrs.lacito.liftapi.model.Form;
import fr.cnrs.lacito.liftapi.model.HasRelations;
import fr.cnrs.lacito.liftapi.model.Feature;
import fr.cnrs.lacito.liftapi.model.LiftRelation;

/**
 * Builder for creating LiftRelation instances with a fluent API.
 *
 * Usage:
 * <pre>
 *   LiftRelation relation = Builders.relation("synonymy")
 *       .withRefId("word-456")
 *       .addUsage("en", "This is synonymous with...")
 *       .build();
 * </pre>
 */
public class RelationBuilder extends AbstractLiftElementWithFieldBuilder<LiftRelation, HasRelations> {

    /**
     * Create a relation builder (requires type to be set later).
     *
     * @param parent the component the relation is added to
     * @param dictionary the dictionary the relation is built for
     */
    protected RelationBuilder(LiftDictionary dictionary, HasRelations parent) {
        super(LiftRelation.create(), dictionary, parent);
    }

    /**
     * Create a relation builder (requires type to be set later).
     *
     * @param type the relation type, an id of the lexical-relation range
     * @param dictionary the dictionary the component is built for
     * @param parent the component the new one is added to
     */
    protected RelationBuilder(LiftDictionary dictionary, HasRelations parent, String type) {
        super(LiftRelation.create(), dictionary, parent);
        if (type == null) {
            throw new IllegalArgumentException("Relation type cannot be null");
        }
        this.element.setType(typeFeature(dictionary.getHeader().getRelationTypeManager(), type));
    }

    /**
     * Set the reference ID (target of the relation).
     *
     * @param target the entry or sense referred to
     * @return this builder
     */
    public RelationBuilder withRef(AbstractIdentifiable target) {
        if (target == null) {
            throw new IllegalArgumentException("Null entry or sense cannot be referenced from a relation");
        } else {
            element.setRefObject(target);
        }
        return this;
    }

    // TODO create systematic type/typeId setter no all HasType builder; check during build that type is set
    /**
     * The type of the relation.
     *
     * @param type an id of the lexical-relation range
     * @return this builder
     */
    public RelationBuilder withType(String type) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Relation type cannot be null or blank");
        }
        // Create the type on demand, as this builder's own constructor already does.
        Feature e = typeFeature(dictionary
            .getHeader()
            .getRelationTypeManager(), type);

        super.withType(e);
        return this;
    }

    /**
     * Set the LIFT id of the entry or sense this relation refers to.
     *
     * The target need not exist yet: the id is recorded, and the relation points to the
     * target object at once if the dictionary already holds it. Otherwise the object is
     * set by {@link LiftDictionary#resolveReferences()}, which the XML reader calls at the
     * end of a file (a relation often refers to an entry further down) and which a batch
     * import creating entries in any order calls once they all exist.
     *
     * @param refId the LIFT id of the target
     * @return this builder
     * @throws IllegalArgumentException if {@code refId} is null or blank
     */
    public RelationBuilder withRefId(String refId) {
        if (refId == null || refId.isBlank()) {
            throw new IllegalArgumentException("The id referred to cannot be null or blank");
        }
        element.setRefId(refId);
        AbstractIdentifiable target = dictionary.getLiftDictionaryRegistry().getEntryOrSenseByLiftId(refId);
        if (target != null) {
            element.setRefObject(target);
        }
        return this;
    }

    /**
     * Set the order of this relation.
     *
     * @param order the {@code order} attribute, or {@code null} for none
     * @return this builder
     */
    public RelationBuilder withOrder(Integer order) {
        if (order != null) {
            element.setOrder(order);
        }
        return this;
    }

    /**
     * Add usage information in the specified language.
     *
     * @param language the language of the text
     * @param text the text
     * @return this builder
     */
    public RelationBuilder addUsage(String language, String text) {
        if (language == null || text == null) {
            throw new IllegalArgumentException(
                "Language and text cannot be null"
            );
        }
        element.getUsage().add(new Form(language, text));
        return this;
    }

    /**
     * Add usage information.
     *
     * @param usage the usage
     * @return this builder
     */
    public RelationBuilder addUsage(Form usage) {
        if (usage == null) {
            throw new IllegalArgumentException("Usage cannot be null");
        }
        element.getUsage().add(usage);
        return this;
    }

    // Override WithField so that the correct type is returned
    
    @Override
    public RelationBuilder addField(String name, String language, String text) {
        super.addField(name, language, text);
        return this;
    }

    @Override
    public RelationBuilder addField(String name, Consumer<FieldBuilder> config) {
        super.addField(name, config);
        return this;
    }

    // Override Trait And Annotation builder in order to return the correct type

    @Override
    public RelationBuilder addTrait(String name, String value) {
        super.addTrait(name, value);
        return this;
    }

    @Override
    public RelationBuilder addTrait(
        String name,
        String value,
        Consumer<TraitBuilder> config
    ) {
        super.addTrait(name, value, config);
        return this;
    }

    @Override
    public RelationBuilder addAnnotation(
        String name,
        String value
    ) {
        super.addAnnotation(name, value);
        return this;
    }

    /**
     * Build the relation.
     */
    @Override
    public LiftRelation build() {
        if (element.getType() == null) {
            throw new IllegalStateException("Relation must have a type");
        }
        super.attach();
        return element;
    }
}
