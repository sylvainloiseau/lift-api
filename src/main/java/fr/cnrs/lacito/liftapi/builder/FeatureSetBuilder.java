package fr.cnrs.lacito.liftapi.builder;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.model.LiftHeader;
import fr.cnrs.lacito.liftapi.model.FeatureSet;
import fr.cnrs.lacito.liftapi.model.Form;
import fr.cnrs.lacito.liftapi.LiftDictionaryBuilder;
import java.util.function.Consumer;

/**
 * Fluent API for creating FeatureSet.
 * 
 * The fluent API can be used either with the {@link LiftDictionaryBuilder}:
 * 
 * <pre>
 *   LiftDictionary dictionary = Builders.dictionary()
 *       .addFeatureSet(
 *           fs -> fs.withAbbreviation("en", "myabbreviation")
 *              .withDescription("en", "my description")
 *              .withLabel("en", "my label")
 *              .addFeature(f -> f.withLabel("en", "foo"), "my category 1")
 *              .addFeature(f -> f.withLabel("en", "bar"), "my category 2"),
 *           "myfeatureset"
 *       )
 *       .build();
 * </pre>
 * 
 * A feature set defined in an external ranges file ({@code <range href>}) is only
 * created by the reader, which has the file's content: an {@code href} without it would
 * be a reference to nothing.
 *
 * Or after a dictionary object creation:
 * 
 * <pre>
 *      new FeatureSetBuilder(
 *          dictionary,
 *          "myfeatureset"
 *      )
 *      .addFeature(f -> f.withLabel("en", "foo"), "my category 1")
 *      .addFeature(f -> f.withLabel("en", "bar"), "my category 2")
 *      .build();
 * </pre>
 * 
 */
public class FeatureSetBuilder
    extends AbstractLiftElementBuilder<FeatureSet, LiftHeader>
{

    /**
     * A builder of a feature set (a range) of the header.
     *
     * @param dictionary the dictionary the feature set is built for
     * @param featureSetId the id of the range
     */
    public FeatureSetBuilder(
        LiftDictionary dictionary,
        String featureSetId
    ) {
        super(new FeatureSet(featureSetId, dictionary.getHeader()), dictionary, dictionary.getHeader());
    }

    /**
     * A label of the feature set, in a meta language.
     *
     * @param lang the language of the text
     * @param text the text
     * @return this builder
     */
    public FeatureSetBuilder withLabel(String lang, String text) {
        element.getLabel().add(new Form(lang, text));
        return this;
    }

    /**
     * An abbreviation of the feature set, in a meta language.
     *
     * @param lang the language of the text
     * @param text the text
     * @return this builder
     */
    public FeatureSetBuilder withAbbreviation(String lang, String text) {
        element.getAbbrev().add(new Form(lang, text));
        return this;
    }

    /**
     * A description of the feature set, in a meta language.
     *
     * @param lang the language of the text
     * @param text the text
     * @return this builder
     */
    public FeatureSetBuilder withDescription(String lang, String text) {
        element.getDescription().add(new Form(lang, text));
        return this;
    }

    /**
     * The guid of the feature set.
     *
     * @param guid the guid
     * @return this builder
     */
    public FeatureSetBuilder withGuid(String guid) {
        element.setGuid(guid);
        return this;
    }

    /**
     * The date the feature set was created (the {@code dateCreated} attribute, a LIFT date or
     * date-time, stored as given).
     *
     * @param date the date
     * @return this builder
     */
    public FeatureSetBuilder dateCreated(String date) {
        element.setDateCreated(date);
        return this;
    }

    /**
     * The date the feature set was last modified (the {@code dateModified} attribute, a LIFT
     * date or date-time, stored as given).
     *
     * @param date the date
     * @return this builder
     */
    public FeatureSetBuilder dateModified(String date) {
        element.setDateModified(date);
        return this;
    }

    /**
     * Add a feature via nested builder configuration.
     *
     * @param type the id of the feature
     * @param config sets up the builder of the new feature
     * @return this builder
     */
    public FeatureSetBuilder addFeature(Consumer<FeatureBuilder> config, String type) {
        FeatureBuilder fb = new FeatureBuilder(dictionary, this.element, type);
        config.accept(fb);
        fb.build();
        return this;
    }

    /**
     * Build the feature set, adding it - with the features built into it - to the
     * header, where its texts and those of its features are registered as meta-language
     * texts.
     *
     * @throws IllegalArgumentException if the header already has a feature set of this id
     */
    @Override
    public FeatureSet build() {
        attach(() -> dictionary.getHeader().addFeatureSet(element));
        return element;
    }
}
