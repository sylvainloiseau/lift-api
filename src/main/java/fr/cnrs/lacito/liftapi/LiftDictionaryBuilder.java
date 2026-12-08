package fr.cnrs.lacito.liftapi;

import java.util.function.Consumer;

import fr.cnrs.lacito.liftapi.builder.FeatureSetBuilder;
import fr.cnrs.lacito.liftapi.model.FeatureSet;
import fr.cnrs.lacito.liftapi.model.Feature;
import fr.cnrs.lacito.liftapi.model.Form;
import fr.cnrs.lacito.liftapi.model.LiftFieldAndTraitDefinition;

/**
 * This class offers a fluent API for creating a {@link LiftDictionary}.
 *
 * It allows to create a dictionary by setting its properties one by one.
 *
 * Usage:
 *
 * <pre>
 *   // Create a dictionary :
 *   LiftDictionary dictionary = Builders.dictionary()
 *       .withLiftVersion(LiftVersion.V0_13)
 *       .withProducer("My language documentation project")
 *       .withMetaLanguages("en")
 *       .withObjectLanguages("qyz")
 *       .withDescription("en", "Description of the doculect X (code qyz)")
 *       .build();

 *  // Start adding entry:
 *  Builder builder = dictionary.getComponentBuilder();
 *  builder.entry()
 *      .withForm("en", "Run")
 *      .build();
 * </pre>
 * 
 * This interface also offer to create {@link FeatureSet} and {@link Feature}:
 *
 * <pre>
 *   LiftDictionary dictionary = Builders.dictionary()
 *       .addFeatureSet(
 *           fs -> fs.withAbbreviation("en", "myabbreviation")
 *              .withDescription("en", "my description")
 *              .withLabel("en", "my label")
 *              .addFeature(f -> f.withLabel("en", "foo"), "my category 1")
 *              .addFeature(f -> f.withLabel("en", "bar"), "my category 2"),
 *           "my taxonomy"
 *       )
 *       .build();
 * </pre>
 */
public class LiftDictionaryBuilder {

    private final LiftDictionary dictionary;

    /**
     * Create a dictionary builder.
     */
    protected LiftDictionaryBuilder() {
        this.dictionary = new LiftDictionary();
    }

    /**
     * The LIFT version of the dictionary.
     *
     * @param version the version
     * @return this builder
     */
    public LiftDictionaryBuilder withLiftVersion(LiftVersion version) {
        if (version == null) {
            throw new IllegalArgumentException("version must not be null");
        }
        this.dictionary.liftVersion = version;
        return this;
    }

    /**
     * The producer of the dictionary.
     *
     * @param liftProducer the producer
     * @return this builder
     */
    public LiftDictionaryBuilder withProducer(String liftProducer) {
        if (liftProducer == null) {
            throw new IllegalArgumentException("liftProducer must not be null");
        }
        this.dictionary.liftProducer = liftProducer;
        return this;
    }

    /**
     * A description of the dictionary, in a language.
     *
     * @param lang the language of the description
     * @param description the text
     * @return this builder
     */
    public LiftDictionaryBuilder withDescription(
        String lang,
        String description
    ) {
        if (lang == null || description == null) {
            throw new IllegalArgumentException(
                "lang and description must not be null"
            );
        }
        this.dictionary.header
            .getDescription()
            .add(new Form(lang, description));
        return this;
    }

    /**
     * The dictionary built.
     *
     * @return the dictionary
     */
    public LiftDictionary build() {
        return this.dictionary;
    }

    // ------------------------------------------------------------------
    // languages
    // ------------------------------------------------------------------

    /**
     * Declares meta languages.
     *
     * @param langs the languages
     * @return this builder
     */
    public LiftDictionaryBuilder withMetaLanguages(String... langs) {
        for (String lang : langs)
            this.dictionary.getMetaLanguageManager().addLanguage(lang);
        return this;
    }

    /**
     * Declares object languages.
     *
     * @param langs the languages
     * @return this builder
     */
    public LiftDictionaryBuilder withObjectLanguages(String... langs) {
        for (String lang : langs)
            this.dictionary.getObjectLanguageManager().addLanguage(lang);
        return this;
    }

    // ------------------------------------------------------------------
    // Types for dictionary components
    // ------------------------------------------------------------------

    /**
     * Declares parts of speech, and the built-in range of the parts of speech.
     *
     * @param poss the parts of speech
     * @return this builder
     */
    public LiftDictionaryBuilder withPartOfSpeech(String... poss) {
        addTypes(this.dictionary.getHeader().getGrammaticalInfoManager(), poss);
        return this;
    }

    /**
     * Declares note types, and the built-in range of the note types.
     *
     * @param noteTypes the note types
     * @return this builder
     */
    public LiftDictionaryBuilder withNoteType(String... noteTypes) {
        addTypes(this.dictionary.getHeader().getNoteTypeManager(), noteTypes);
        return this;
    }

    /**
     * Declares parts of speech, and the built-in range of the parts of speech.
     *
     * @param posTypes the parts of speech
     * @return this builder
     */
    public LiftDictionaryBuilder withPartOfSpeechType(String... posTypes) {
        addTypes(this.dictionary.getHeader().getGrammaticalInfoManager(), posTypes);
        return this;
    }


    /**
     * Declares translation types, and the built-in range of the translation types.
     *
     * @param translationTypes the translation types
     * @return this builder
     */
    public LiftDictionaryBuilder withTranslationType(String... translationTypes) {
        addTypes(this.dictionary.getHeader().getTranslationTypeManager(), translationTypes);
        return this;
    }

    /**
     * Declares relation types, and the built-in range of the relation types.
     *
     * @param relationTypes the relation types
     * @return this builder
     */
    public LiftDictionaryBuilder withRelationType(String... relationTypes) {
        addTypes(this.dictionary.getHeader().getRelationTypeManager(), relationTypes);
        return this;
    }

    /**
     * Declares reversal types, and the built-in range of the reversal types.
     *
     * @param reverseTypes the reversal types
     * @return this builder
     */
    public LiftDictionaryBuilder withReverseType(String... reverseTypes) {
        addTypes(this.dictionary.getHeader().getInverseTypeManager(), reverseTypes);
        return this;
    }

    /**
     * Declares annotation types, and the built-in range of the annotation types.
     *
     * @param annotationTypes the annotation types
     * @return this builder
     */
    public LiftDictionaryBuilder withAnnotationType(String... annotationTypes) {
        addTypes(this.dictionary.getHeader().getAnnotationTypeManager(), annotationTypes);
        return this;
    }

    /**
     * Declares etymology types, and the built-in range of the etymology types.
     *
     * @param etymologyTypes the etymology types
     * @return this builder
     */
    public LiftDictionaryBuilder withEtymologyType(String... etymologyTypes) {
        addTypes(this.dictionary.getHeader().getEtymologyTypeManager(), etymologyTypes);
        return this;
    }

    /**
     * Adds types to a built-in feature set, which is declared first: the header creates it
     * undeclared (see {@code FeatureSet.isDeclared()}), and giving it types is declaring it.
     */
    private void addTypes(FeatureSet set, String[] types) {
        if (!set.isDeclared()) {
            this.dictionary.getHeader().declareFeatureSet(set);
        }
        for (String type : types)
            set.addFeature(type);
    }

    // ------------------------------------------------------------------
    // Add FeatureSet
    // ------------------------------------------------------------------

    /**
     * Add a FeatureSet to the dictionary, that will be available later for
     * a {@link LiftFieldAndTraitDefinition}.
     *
     * @param config what to give the feature set
     * @param type the id of the feature set
     * @return this builder
     */
    public LiftDictionaryBuilder addFeatureSet(Consumer<FeatureSetBuilder> config, String type) {
        FeatureSetBuilder fsb = new FeatureSetBuilder(dictionary, type);
        config.accept(fsb);
        fsb.build();
        return this;
    }

}
