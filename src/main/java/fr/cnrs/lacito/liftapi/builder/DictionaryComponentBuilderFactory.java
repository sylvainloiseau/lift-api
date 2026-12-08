package fr.cnrs.lacito.liftapi.builder;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.LiftDictionaryBuilder;
import fr.cnrs.lacito.liftapi.LiftDictionaryRegistry;
import fr.cnrs.lacito.liftapi.model.AbstractLiftRoot;
import fr.cnrs.lacito.liftapi.model.FeatureSet;
import fr.cnrs.lacito.liftapi.model.HasAnnotation;
import fr.cnrs.lacito.liftapi.model.HasGrammaticalInfo;
import fr.cnrs.lacito.liftapi.model.HasField;
import fr.cnrs.lacito.liftapi.model.HasNote;
import fr.cnrs.lacito.liftapi.model.HasPronunciation;
import fr.cnrs.lacito.liftapi.model.HasRelations;
import fr.cnrs.lacito.liftapi.model.HasReversal;
import fr.cnrs.lacito.liftapi.model.HasSense;
import fr.cnrs.lacito.liftapi.model.HasTrait;
import fr.cnrs.lacito.liftapi.model.LiftAnnotation;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import fr.cnrs.lacito.liftapi.model.LiftExample;
import fr.cnrs.lacito.liftapi.model.LiftPronunciation;
import fr.cnrs.lacito.liftapi.model.LiftRelation;
import fr.cnrs.lacito.liftapi.model.LiftReversal;
import fr.cnrs.lacito.liftapi.model.LiftSense;
import fr.cnrs.lacito.liftapi.model.LiftTranslation;
import fr.cnrs.lacito.liftapi.model.LiftVariant;

/**
 * <strong>Entry point</strong> for creating builder instances using fluent API,
 * ensuring that all created objects are consistently registered in
 * a dictionary -- <strong>see doc here</strong>.
 *
 * Usage:
 * <pre>
 *  Builder builder = dictionary.getComponentBuilder();
 *  builder.entry()
 *      .withForm("en", "Dictionary")
 *      .build();
 * </pre>
 * 
 * The builders create components. To add an <em>existing</em> component - one you
 * detached, or built outside any dictionary - wire it to its parent with the model's
 * own method ({@code e.addVariant(v)}): as long as {@code e} belongs to a dictionary,
 * that registers {@code v} and everything under it. See the {@code model} package
 * documentation for the attached/detached contract.
 *
 * The build() method will create and register the new Entry in the dictionary.
 * You may not need to assign the returned value to a variable:
 * 
 * <pre>
 * dictionary.getComponentBuilder().entry().withForm("en", "Dictionary").build();
 * </pre>
 * 
 * @see LiftDictionaryRegistry
 * @see LiftDictionary
 * @see LiftDictionaryBuilder
 */
public class DictionaryComponentBuilderFactory {

    private final LiftDictionary dictionary;

    /**
     * The factory of the builders of a dictionary; see {@link LiftDictionary#getComponentBuilder()}.
     *
     * @param dictionary the dictionary the components are built for
     */
    public DictionaryComponentBuilderFactory(LiftDictionary dictionary) {
        this.dictionary = dictionary;
    }

    /**
     * Create a new entry builder.
     *
     * @return the builder
     */
    public EntryBuilder entry() {
        return new EntryBuilder(dictionary, null);
    }

    /**
     * Create a quick entry with a single form and gloss.
     *
     * @param objectLang the object language of the form
     * @param form the form
     * @param metaLang the meta language of the gloss and the definition
     * @param gloss the gloss
     * @return the new entry, added to the dictionary
     */
    public LiftEntry entry(
        String objectLang,
        String form,
        String metaLang,
        String gloss
    ) {
        return entry()
            .withForm(objectLang, form)
            .addSense(s -> s.withGloss(metaLang, gloss))
            .build();
    }

    /**
     * Create a quick entry with form, gloss, and definition.
     *
     * @param objectLang the object language of the form
     * @param form the form
     * @param metaLang the meta language of the gloss and the definition
     * @param gloss the gloss
     * @param definition the definition
     * @return the new entry, added to the dictionary
     */
    public LiftEntry entry(
        String objectLang,
        String form,
        String metaLang,
        String gloss,
        String definition
    ) {
        return entry()
            .withForm(objectLang, form)
            .addSense(s ->
                s
                    .withGloss(metaLang, gloss)
                    .withDefinition(metaLang, definition)
            )
            .build();
    }

    /**
     * Create a new sense builder.
     *
     * @param parent the component the new one is added to
     * @return the builder
     */
    public SenseBuilder sense(HasSense parent) {
        return new SenseBuilder(dictionary, parent);
    }

    /**
     * Create a quick sense with gloss and definition.
     *
     * @param parent the component the new one is added to
     * @param lang the language of the text
     * @param gloss the gloss
     * @param definition the definition
     * @return the new component, added to its parent
     */
    public LiftSense sense(HasSense parent, String lang, String gloss, String definition) {
        return sense(parent)
            .withGloss(lang, gloss)
            .withDefinition(lang, definition)
            .build();
    }

    /**
     * Create a new variant builder.
     *
     * @param entry the entry
     * @return the builder
     */
    public VariantBuilder variant(LiftEntry entry) {
        return new VariantBuilder(dictionary, entry);
    }

    /**
     * Create a quick variant with a single form.
     *
     * @param entry the entry
     * @param lang the language of the text
     * @param form the form
     * @return the new component, added to its parent
     */
    public LiftVariant variant(LiftEntry entry, String lang, String form) {
        return variant(entry).withForm(lang, form).build();
    }

    /**
     * Create a new pronunciation builder.
     *
     * @param parent the component the new one is added to
     * @return the builder
     */
    public PronunciationBuilder pronunciation(HasPronunciation parent) {
        return new PronunciationBuilder(dictionary, parent);
    }

    /**
     * Create a quick pronunciation with a single language representation.
     *
     * @param parent the component the new one is added to
     * @param language the language of the text
     * @param phoneticForm the pronunciation
     * @return the new component, added to its parent
     */
    public LiftPronunciation pronunciation(
        HasPronunciation parent,
        String language,
        String phoneticForm
    ) {
        return pronunciation(parent)
            .withPronunciation(language, phoneticForm)
            .build();
    }

    /**
     * Create a new example builder.
     *
     * @param parent the component the new one is added to
     * @return the builder
     */
    public ExampleBuilder example(LiftSense parent) {
        return new ExampleBuilder(dictionary, parent);
    }

    /**
     * Create a quick example with example text.
     *
     * @param parent the component the new one is added to
     * @param language the language of the text
     * @param exampleText the text of the example
     * @return the new component, added to its parent
     */
    public LiftExample example(LiftSense parent, String language, String exampleText) {
        return example(parent).withExample(language, exampleText).build();
    }

    /**
     * Create a new translation builder.
     *
     * @param type the translation type, created in the header's translation-type range
     *        if not declared there yet
     *
     * @param parent the component the new one is added to
     * @return the builder
     */
    public TranslationBuilder translation(LiftExample parent, String type) {
        return new TranslationBuilder(dictionary, parent, type);
    }

    /**
     * Create a quick translation with a single text.
     *
     * @param parent the component the new one is added to
     * @param type the type, an id of its range
     * @param language the language of the text
     * @param text the text
     * @return the new component, added to its parent
     */
    public LiftTranslation translation(
        LiftExample parent,
        String type,
        String language,
        String text
    ) {
        return translation(parent, type).addText(language, text).build();
    }

    /**
     * Create a new note builder.
     *
     * @param parent the component the new one is added to
     * @param type the type, an id of its range
     * @return the builder
     */
    public NoteBuilder note(HasNote parent, String type) {
        return new NoteBuilder(dictionary, parent, type);
    }

    /**
     * Create a new field builder.
     *
     * @param parent the component the new one is added to
     * @param name the name
     * @return the builder
     */
    public FieldBuilder field(HasField parent, String name) {
        return new FieldBuilder(dictionary, parent, name);
    }

    /**
     * Create a builder for the grammatical information of a sense, or of a reversal (or
     * the {@code <main>} of a reversal).
     *
     * @param parent the sense or reversal described
     * @param partOfSpeech the part of speech, created in the header's grammatical-info
     *        range if not declared there yet
     *
     * @return the builder
     */
    public GrammaticalInfoBuilder grammaticalInfo(HasGrammaticalInfo parent, String partOfSpeech) {
        return new GrammaticalInfoBuilder(dictionary, parent, partOfSpeech);
    }

    /**
     * Create a new trait builder.
     *
     * @param parent the component the new one is added to
     * @param name the name
     * @param value the value
     * @return the builder
     */
    public TraitBuilder trait(HasTrait parent,String name, String value) {
        return new TraitBuilder(dictionary, parent, name, value);
    }

    /**
     * Create a new annotation builder.
     *
     * @param parent the component the new one is added to
     * @param name the name
     * @return the builder
     */
    public AnnotationBuilder annotation(HasAnnotation parent, String name) {
        return new AnnotationBuilder(dictionary, parent, name);
    }

    /**
     * Create a new annotation builder.
     *
     * @param parent the component the new one is added to
     * @return the builder
     */
    public AnnotationBuilder annotation(HasAnnotation parent) {
        return new AnnotationBuilder(dictionary, parent);
    }

    /**
     * Create a quick annotation with name and value.
     *
     * @param parent the component the new one is added to
     * @param name the name
     * @param value the value
     * @return the new component, added to its parent
     */
    public LiftAnnotation annotation(HasAnnotation parent, String name, String value) {
        return new AnnotationBuilder(dictionary, parent, name).withValue(value).build();
    }

    /**
     * Create a new relation builder with the given type.
     *
     * @param type the type, an id of its range
     * @param parent the component the new one is added to
     * @return the builder
     */
    public RelationBuilder relation(String type, HasRelations parent) {
        return new RelationBuilder(dictionary, parent, type);
    }

    /**
     * Create a quick relation with type and target ID.
     *
     * @param parent the component the new one is added to
     * @param type the type, an id of its range
     * @param targetId the LIFT id of the target
     * @return the new component, added to its parent
     */
    public LiftRelation relation(HasRelations parent, String type, String targetId) {
        return relation(type, parent).withRefId(targetId).build();
    }

    /**
     * Create a new etymology builder.
     *
     * @param parent the component the new one is added to
     * @param type the type, an id of its range
     * @param source the source
     * @return the builder
     */
    public EtymologyBuilder etymology(LiftEntry parent, String type, String source) {
        return new EtymologyBuilder(dictionary, parent, type, source);
    }

    /**
     * Create a builder for a feature set (a {@code <range>}) of the header.
     *
     * @param rangeId the id of the range
     * @return the builder
     */
    public FeatureSetBuilder range(String rangeId) {
        return new FeatureSetBuilder(dictionary, rangeId);
    }

    /**
     * Create a builder for a feature (a {@code <range-element>}) of a feature set.
     *
     * @param parent the component the new one is added to
     * @param id the id
     * @return the builder
     */
    public FeatureBuilder feature(FeatureSet parent, String id) {
        return new FeatureBuilder(dictionary, parent, id);
    }

    /**
     * Create a builder for the definition of a field or a trait in the header.
     *
     * @param name the name
     * @return the builder
     */
    public FieldDefinitionBuilder fieldDefinition(String name) {
        return new FieldDefinitionBuilder(dictionary, name);
    }

    /**
     * Create a builder for a reversal, added to the reversals of {@code parent}.
     *
     * @param parent the component the new one is added to
     * @return the builder
     */
    public ReversalBuilder reversal(HasReversal parent) {
        return new ReversalBuilder(dictionary, parent);
    }

    /**
     * Create a builder for the {@code <main>} of a reversal, which replaces the current
     * one when built.
     *
     * @param parent the component the new one is added to
     * @return the builder
     */
    public ReversalBuilder reversalMain(LiftReversal parent) {
        return ReversalBuilder.main(dictionary, parent);
    }

    /**
     * Create a builder for a media (a sound file) of a pronunciation.
     *
     * @param href the file, required by the LIFT schema
     * @param parent the component the new one is added to
     * @return the builder
     */
    public MediaBuilder media(LiftPronunciation parent, String href) {
        return new MediaBuilder(dictionary, parent, href);
    }

    /**
     * Create a builder for an illustration (a picture) of a sense.
     *
     * @param href the file, required by the LIFT schema
     * @param parent the component the new one is added to
     * @return the builder
     */
    public IllustrationBuilder illustration(LiftSense parent, String href) {
        return new IllustrationBuilder(dictionary, parent, href);
    }
}
