package fr.cnrs.lacito.liftapi.builder;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.internal.BuilderInternals;
import fr.cnrs.lacito.liftapi.internal.DictionaryMutator;
import fr.cnrs.lacito.liftapi.internal.ModelInternals;
import fr.cnrs.lacito.liftapi.model.AbstractLiftRoot;
import fr.cnrs.lacito.liftapi.model.AbstractNotable;
import fr.cnrs.lacito.liftapi.model.Feature;
import fr.cnrs.lacito.liftapi.model.FeatureSet;
import fr.cnrs.lacito.liftapi.model.Form;
import fr.cnrs.lacito.liftapi.model.HasAnnotation;
import fr.cnrs.lacito.liftapi.model.HasField;
import fr.cnrs.lacito.liftapi.model.HasPronunciation;
import fr.cnrs.lacito.liftapi.model.HasRelations;
import fr.cnrs.lacito.liftapi.model.HasSense;
import fr.cnrs.lacito.liftapi.model.HasTrait;
import fr.cnrs.lacito.liftapi.model.HasType;
import fr.cnrs.lacito.liftapi.model.LiftAnnotation;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import fr.cnrs.lacito.liftapi.model.LiftEtymology;
import fr.cnrs.lacito.liftapi.model.LiftExample;
import fr.cnrs.lacito.liftapi.model.LiftField;
import fr.cnrs.lacito.liftapi.model.LiftNote;
import fr.cnrs.lacito.liftapi.model.LiftObject;
import fr.cnrs.lacito.liftapi.model.LiftPronunciation;
import fr.cnrs.lacito.liftapi.model.LiftRelation;
import fr.cnrs.lacito.liftapi.model.LiftSense;
import fr.cnrs.lacito.liftapi.model.LiftTrait;
import fr.cnrs.lacito.liftapi.model.LiftVariant;

/**
 * Abstract base class for all LIFT element builders.
 *
 * Provides common functionality for building LIFT model elements with a fluent API.
 *
 * @param <T> the type of LIFT element being built
 * @param <U> the type of the parent element
 */
public abstract class AbstractLiftElementBuilder<T extends AbstractLiftRoot, U extends LiftObject> {

    static {
        // Hands the XML reader the element under construction (see BuilderInternals).
        BuilderInternals.install(new BuilderInternals.Access() {
            @Override
            public <E extends AbstractLiftRoot> E element(AbstractLiftElementBuilder<E, ?> builder) {
                return builder.element;
            }
        });
    }

    /**
     * The component being built.
     */
    protected final T element;
    /**
     * The dictionary the component is built for.
     */
    protected final LiftDictionary dictionary;
    /**
     * The component the built one is added to; {@code null} for an entry, or for a component built detached.
     */
    protected final U parent;
    private boolean attached = false;

    /**
     * Constructs a new AbstractLiftElementBuilder with the given element, dictionary, and parent.
     *
     * @param element the LIFT element to build
     * @param dictionary the LIFT dictionary this element belongs to
     * @param parent the parent element of this element in the LIFT dictionary
     */
    protected AbstractLiftElementBuilder(T element, LiftDictionary dictionary, U parent) {
        this.element = element;
        this.dictionary = dictionary;
        this.parent = parent;
    }

    /**
     * The feature of the given id in a feature set of types (of notes, relations...),
     * created as a bare feature if the set lacks it - even when the set is defined in an
     * external ranges file, which is otherwise read-only: a component may use a type its
     * range does not declare (FLEx files do), and the reload creates it the same way.
     *
     * @param types the feature set of the types
     * @param id the id
     * @return the feature
     */
    protected static Feature typeFeature(FeatureSet types, String id) {
        return ModelInternals.get().getOrCreateUndeclaredFeature(types, id);
    }

    /**
     * Adds a multitext entry to the element. What the main multitext refers to is depending on the element type.
     *
     * @param lang the language of the text
     * @param text the text to add
     * @return this builder instance
     */
    public AbstractLiftElementBuilder<T, U> addMultitext(String lang, String text) {
        if (lang == null || text == null) {
            throw new IllegalArgumentException("Language and text cannot be null");
        }
        element.getMainMultiText().add(new Form(lang, text));
        return this;
    }

    /**
     * Adds a multitext entry to the element. What the main multitext refers to is depending on the element type.
     *
     * @param text the form to add
     * @return this builder instance
     */
    public AbstractLiftElementBuilder<T, U> addMultitext(Form text) {
        if (text == null) {
            throw new IllegalArgumentException("Text cannot be null");
        }
        element.getMainMultiText().add(text);
        return this;
    }


    /**
     * Set the element type (for  components implementing {@link HasType}).
     *
     * @param type the type to set
     * @throws IllegalArgumentException if the element built is not an instance of {@code HasType}
     * @return this builder instance
     */
    public AbstractLiftElementBuilder<T, U> withType(Feature type) {
        if (element instanceof HasType ht) {
            ht.setType(type);
        } else {
            throw new IllegalArgumentException(
                "Cannot set a type on an component of type: " + element.getClass().getName()
            );
        }
        return this;
    }

    /**
     * Build the element. Subclasses should override to add validation.
     * A subclass must call {@link #attach()} to register the element
     * in the dictionary and add it to its parent.
     *
     * @return the component built, attached to its parent if it has one
     */
    public abstract T build();

    /**
     * Attach the element built by this builder in the dictionary, i.e.:
     * - register into the dictionary and
     * - add it to its parent (the parent takes care of creating the reference from the child towards
     * itself).
     */
    protected void attach() {
        // Registering and wiring to the parent both happen in DictionaryMutator, the
        // single place that knows the correct order (register first, so that a failed
        // registration cannot leave a half-built graph behind).
        attach(() -> dictionary.getMutator().attach(this.element, this.parent));
    }

    /**
     * Attach the element with the given wiring, for the builders whose element does not
     * go into the slot its type designates: the {@code <main>} of a reversal, the
     * components of the header.
     *
     * @param wiring adds the element to its parent
     * @throws IllegalStateException if this builder was already built
     */
    final void attach(Runnable wiring) {
        if (attached) {
            throw new IllegalStateException("This builder has already been used.");
        }
        wiring.run();
        this.attached = true;
    }
}
