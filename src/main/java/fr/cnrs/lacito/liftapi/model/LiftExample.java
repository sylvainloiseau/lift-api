package fr.cnrs.lacito.liftapi.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import fr.cnrs.lacito.liftapi.change.ModelProperty;
import javafx.beans.property.ReadOnlyMapProperty;
import javafx.beans.property.ReadOnlyMapWrapper;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableMap;

/**
 * An example of a sense ({@code <example>}), with its translations.
 */
public final class LiftExample extends AbstractNotable {

    /**
     * The translation type of a translation without one.
     */
    public static final String DEFAULT_TRANSLATION_TYPE = "";

    // Plain field until a property is asked for (see AbstractExtensibleWithoutField).
    // It used to be both an Optional and a property, which disagreed as soon as the
    // property was set.
    private String source;
    private TrackedStringProperty sourceProperty;

    /*
     * The translations of this example, by type, in document order.
     *
     * This is the source of truth; {@link #translationTexts} mirrors it for the
     * {@code Feature -> MultiText} view handed out by {@link #getTranslations()}.
     */
    private final Map<Feature, LiftTranslation> translations = new LinkedHashMap<>();
    private final ObservableMap<Feature, MultiText> translationTexts =
        FXCollections.observableMap(new LinkedHashMap<>());
    /**
     * Read-only: a translation is a component ({@link LiftTranslation}), added with
     * {@link #addTranslation(LiftTranslation)} or {@link #createTranslation(Feature)} so
     * that it is registered in the dictionary. Putting a bare MultiText in this map
     * would bypass that.
     */
    private final ObservableMap<Feature, MultiText> translationsView =
        FXCollections.unmodifiableObservableMap(translationTexts);

    /**
     * The sense this example belongs to.
     */
    protected LiftSense parent;

    /**
     * An example with this source.
     *
     * @param source the source
     */
    protected LiftExample(String source) {
        this.source = source;
    }

    /**
     * An example without a source.
     */
    public LiftExample() {}

    /**
     * Create a new, empty translation of the given type and add it to this example.
     *
     * @param type the translation type
     * @return return a new empty translation.
     * @throws DuplicateTypeException if the translation type already exists.
     */
    public MultiText createTranslation(Feature type)
        throws DuplicateTypeException {
        if (type == null) throw new IllegalArgumentException(
            "Translation type cannot be null"
        );
        LiftTranslation translation = LiftTranslation.create(type);
        addTranslation(translation);
        return translation.getTranslation();
    }

    /**
     * Add a translation to this example, registering it if this example belongs to a
     * dictionary.
     *
     * @param translation the translation to add
     * @throws DuplicateTypeException if this example already has a translation of the
     *         same type
     */
    public void addTranslation(LiftTranslation translation)
        throws DuplicateTypeException {
        if (translation == null) throw new IllegalArgumentException(
            "Translation cannot be null"
        );
        Feature type = translation.getType();
        if (translations.containsKey(type)) throw new DuplicateTypeException(
            "A translation of type " + type.getId() + " already exists."
        );
        translations.put(type, translation);
        translationTexts.put(type, translation.getTranslation());
        translation.setParent(this);
        adopted(translation);
    }

    /**
     * Remove a translation from this example, unregistering it if this example belongs
     * to a dictionary.
     *
     * @param translation a translation of this example
     */
    public void deleteTranslation(LiftTranslation translation) {
        requireChild(
            translation,
            translation != null && translations.get(translation.getType()) == translation
        );
        removeChild(translation);
    }

    /**
     * Change the type of a translation of this example, re-keying it.
     *
     * @param translation a translation of this example
     * @param type its new type
     * @throws DuplicateTypeException if this example already has another translation of
     *         that type; nothing is changed then
     */
    public void retypeTranslation(LiftTranslation translation, Feature type) {
        requireChild(
            translation,
            translation != null && translations.get(translation.getType()) == translation
        );
        if (type == null) throw new IllegalArgumentException(
            "Translation type cannot be null"
        );
        Feature old = translation.getType();
        if (type == old) return;
        if (translations.containsKey(type)) throw new DuplicateTypeException(
            "A translation of type " + type.getId() + " already exists."
        );
        translations.remove(old);
        translationTexts.remove(old);
        translations.put(type, translation);
        translationTexts.put(type, translation.getTranslation());
        // Last, so that the change is reported once the translation is under its new key.
        translation.assignType(type);
    }

    /**
     * Unlink a translation from the maps of this example; called by
     * {@link AbstractLiftRoot#detach()}.
     */
    void removeTranslation(LiftTranslation translation) {
        translations.remove(translation.getType());
        translationTexts.remove(translation.getType());
    }

    /**
     * Protected: this method is called by the parent when it adopts this LiftExample.
     *
     * @param parent the sense this belongs to, or {@code null} when detaching
     *        (see {@link AbstractLiftRoot#detach()})
     */
    protected void setParent(LiftSense parent) {
        this.parent = parent;
    }

    /**
     * The translation of a type.
     *
     * @param type the translation type
     * @return the translation of the given type.
     * @throws IllegalArgumentException if no translation of this type exists.
     */
    public MultiText getTranslation(Feature type) {
        if (translations.containsKey(type)) {
            return translations.get(type).getTranslation();
        } else {
            throw new IllegalArgumentException(
                "Unknown translation type: " + type.getId()
            );
        }
    }

    /**
     * The text of this example, in object languages.
     *
     * @return the text
     */
    public MultiText getExample() {
        return getMainMultiText();
    }

    /**
     * The source of this example.
     *
     * @return the source, empty when there is none (or it is empty)
     */
    public Optional<String> getSource() {
        String v = sourceProperty != null ? sourceProperty.get() : source;
        return v == null || v.isEmpty() ? Optional.empty() : Optional.of(v);
    }

    /**
     * Sets the source of this example; reported as a change.
     *
     * @param value the source, or {@code null} for none
     */
    public void setSource(String value) {
        if (sourceProperty != null) {
            sourceProperty.set(value);
        } else {
            String old = source;
            source = value;
            Changes.valueChanged(this, ModelProperty.SOURCE, old, value);
        }
    }

    /**
     * The sense this example belongs to.
     *
     * @return the parent, or {@code null} when detached
     */
    public LiftSense getParent() {
        return parent;
    }

    /**
     * The translations of this example, by type.
     *
     * @return an unmodifiable view of the text of each translation, by type
     */
    public ObservableMap<Feature, MultiText> getTranslations() {
        return translationsView;
    }

    /**
     * The translations of this example, as components.
     *
     * @return the translations of this example as components, in document order
     */
    public Collection<LiftTranslation> getTranslationComponents() {
        return Collections.unmodifiableCollection(translations.values());
    }

    /**
     * @return the property
     * @deprecated use {@link #getTranslations()}, which is observable; this returns a
     *             read-only property over it, and will be removed
     */
    @Deprecated(forRemoval = true)
    public ReadOnlyMapProperty<Feature, MultiText> translationsProperty() {
        return new ReadOnlyMapWrapper<>(this, "translations", translationsView).getReadOnlyProperty();
    }

    /**
     * The source; {@code null} when there is none.
     *
     * @return the property
     */
    public StringProperty sourceProperty() {
        if (sourceProperty == null) {
            sourceProperty = new TrackedStringProperty(this, ModelProperty.SOURCE, source);
            source = null;
        }
        return sourceProperty;
    }

    /**
     * A new, detached example.
     *
     * @return the example
     */
    public static LiftExample create() {
        return new LiftExample();
    }

    /**
     * A new, detached example with this source.
     *
     * @param source the source
     * @return the example
     */
    public static LiftExample create(String source) {
        return new LiftExample(source);
    }

    /**
     * The translation of this type, created and added if there is none.
     *
     * @param type the translation type
     * @return the text of the translation
     */
    public MultiText getOrCreateTranslation(Feature type) {
        LiftTranslation existing = translations.get(type);
        return existing != null
            ? existing.getTranslation()
            : createTranslation(type);
    }

    @Override
    public AbstractLiftRoot getParentNode() {
        return parent;
    }
}
