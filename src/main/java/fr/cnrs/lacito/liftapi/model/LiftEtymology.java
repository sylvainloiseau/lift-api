package fr.cnrs.lacito.liftapi.model;

import fr.cnrs.lacito.liftapi.change.ModelProperty;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyStringProperty;

/**
 * An etymology of an entry ({@code <etymology>}).
 */
public final class LiftEtymology
    extends AbstractExtensibleWithField
    implements HasGlosses, HasType
{

    /**
     * The glosses of the word the etymological relation is with.
     */
    protected final MultiText glosses = new MultiText(this);

    /**
     * The entry this etymology belongs to.
     */
    protected LiftEntry parent;

    private final TrackedProperty<Feature> typeProperty;
    private final TrackedStringProperty sourcePropertyWrapper;

    /**
     * An etymology of this type and source.
     *
     * @param type the etymology type
     * @param source the source
     */
    public LiftEtymology(Feature type, String source) {
        this.typeProperty = new TrackedProperty<>(this, ModelProperty.TYPE, type);
        this.sourcePropertyWrapper = new TrackedStringProperty(this, ModelProperty.SOURCE, source);
    }

    // Parent -----------------------------------

    /**
     * The entry this etymology belongs to.
     *
     * @return the parent, or {@code null} when detached
     */
    public LiftEntry getParent() {
        return parent;
    }

    /**
     * Protected: this method is called by the parent when it adopts this etymology.
     * 
     * @param parent the entry
     */
    protected void setParent(LiftEntry parent) {
        this.parent = parent;
    }

    // Type -----------------------------------

    /**
     * <cite>
     * Gives the etymological relationship between this sense and
     * some other word in another language. This is a reference to a range-element in
     * the etymology range.
     * </cite>
     * 
     * Lift 0.15 specification, p. 9.
     */
    @Override
    public Feature getType() {
        return typeProperty.get();
    }

    /**
     * Change the type of this etymology, through
     * {@link LiftEntry#retypeEtymology(LiftEtymology, Feature)} when it belongs to an
     * entry.
     */
    @Override
    public void setType(Feature type) {
        if (parent != null) {
            parent.retypeEtymology(this, type);
        } else {
            assignType(type);
        }
    }

    /**
     * Write the type. Called by {@link #setType(Feature)} when this component has no
     * parent, and otherwise by the parent's {@code retype} method once it has checked
     * and re-keyed what depends on the type.
     */
    void assignType(Feature type) {
        // TODO should check that the type belong to the etymology-type range
        this.typeProperty.set(type);
    }

    @Override
    public ReadOnlyObjectProperty<Feature> typeProperty() {
        return typeProperty.getReadOnlyProperty();
    }

    // Source -----------------------------------
    
    /**
     * <cite>
     * Gives the language for the source language of the
     * etymological relation. Where possible a lang type code (RFC 5646) should be
     * used, but proto languages tend not to appear in the Ethnologue and so a
     * uniquely identifying name may be given here.
     * </cite>
     * 
     * Lift 0.15 specification, p. 9.
     * 
     * @return the source
     */
    public String getSource() {
        return sourcePropertyWrapper.get();
    }

    public void setSource(String source) {
        sourcePropertyWrapper.set(source);
    }

    /**
     * The source of this etymology, read-only property: it changes through {@link #setSource(String)}.
     *
     * @return the property
     */
    public ReadOnlyStringProperty sourceProperty() {
        return sourcePropertyWrapper.getReadOnlyProperty();
    }

    // Form -----------------------------------

    /**
     * Adds a form.
     *
     * @param form the form
     */
    public void addForm(Form form) {
        addToMainMultiText(form);
    }

    /**
     * The forms of the word the etymological relation is with.
     *
     * @return the forms
     */
    public MultiText getForms() {
        return getMainMultiText();
    }

    // Gloss -----------------------------------

    @Override
    public void addGloss(Form gloss) {
        glosses.add(gloss);
    }

    /**
     * <cite>Gives glosses of the word that the etymological relationship is with.</cite>
     * 
     * Lift 0.15 specification, p. 9.
     * 
     */
    @Override
    public MultiText getGlosses() {
        return glosses;
    }

    /**
     * A new, detached etymology.
     *
     * @param type the etymology type
     * @param source the source
     * @return the etymology
     */
    public static LiftEtymology create(Feature type, String source) {
        return new LiftEtymology(type, source);
    }

    @Override
    public AbstractLiftRoot getParentNode() {
        return parent;
    }
}
