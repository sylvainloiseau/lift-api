package fr.cnrs.lacito.liftapi;

import fr.cnrs.lacito.liftapi.builder.DictionaryComponentBuilderFactory;
import fr.cnrs.lacito.liftapi.change.ChangeRecorder;
import fr.cnrs.lacito.liftapi.change.ComponentAdded;
import fr.cnrs.lacito.liftapi.change.ComponentRemoved;
import fr.cnrs.lacito.liftapi.change.ModelChange;
import fr.cnrs.lacito.liftapi.internal.ChangeSupport;
import fr.cnrs.lacito.liftapi.internal.ModelInternals;
import fr.cnrs.lacito.liftapi.internal.DictionaryMutator;
import fr.cnrs.lacito.liftapi.internal.DictionaryRegisters;
import fr.cnrs.lacito.liftapi.model.AbstractIdentifiable;
import fr.cnrs.lacito.liftapi.model.Form;
import fr.cnrs.lacito.liftapi.model.HasRefId;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import fr.cnrs.lacito.liftapi.model.LiftHeader;
import fr.cnrs.lacito.liftapi.model.MultiText;
import fr.cnrs.lacito.liftapi.model.TextSpan;
import fr.cnrs.lacito.liftapi.xml.LiftDictionaryXmlReader;
import fr.cnrs.lacito.liftapi.xml.LiftWriterSession;
import java.io.File;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javafx.util.Subscription;

/// The entry point for working with a LIFT dictionary.
///
/// # Functionality offered by this class
///
/// Functionalities include:
///
/// - create dictionary from an XML document ([LiftDictionary#loadDictionaryFromFile(File f)]) or from scratch ([LiftDictionary#makeBuilder()])
/// - add components to the dictionary with the fluent API ([LiftDictionary#getComponentBuilder()]) or with the `addX` methods of the components themselves, delete them with the matching `deleteX` methods ([LiftDictionary#addEntry(LiftEntry)] and [LiftDictionary#removeEntry(LiftEntry)] for entries, which have no parent)
/// - lookup into dictionary content ([LiftDictionary#getEntryByForm(String lang, String form)], [LiftDictionary#searchInMetaLanguage(String lang, String searched)], [LiftDictionary#searchInObjectLanguage(String lang, String searched)])
/// - manage languages ([LiftDictionary#getObjectLanguageManager()], [LiftDictionary#getMetaLanguageManager()])
/// - check the content: natural keys that are not unique ([LiftDictionary#findNaturalKeyDuplicates()]), homograph numbers ([LiftDictionary#findHomographNumberingIssues()]), and everything reported about the dictionary ([LiftDictionary#check()])
///
/// # General overview on mutating a dictionary
///
/// In order to mutate the dictionary, you can:
///
/// - use the fluent API ([LiftDictionary#getComponentBuilder()])
/// - instantiate manually a component in the [fr.cnrs.lacito.liftapi.model] package and
///   then use the `addX` and `deleteX` methods of another component
///   in order to wire the created component to a parent.
///   - If this parent already belongs to the dictionary, the component will be
///     automatically added to it;
///   - if not, the component will be added when one of its
///     parents will be added to the dictionary.
///     - In order to add an entry to the dictionary,
///       use the [LiftDictionary#addEntry(LiftEntry entry)] method.
///
/// Internaly, components of the dictionary are linked in two ways:
///
/// - with links from parent node to child node and from child node to parent
/// - by managing list and map of components of a given type
///
/// Creating, adding or removing a component from the dictionary implies taking
/// care of these two aspects. Using either the fluent API or manual instantiation and addX methods
///  will automatically take care of these two aspects.
///
/// Methods are distributed between this class and other classes in the same package
/// (such as [LiftDictionaryRegistry], [DictionaryComponentBuilderFactory], [LiftDictionaryLanguagesManager], ...).
/// Each dictionary owns one instance of each of them - they are not singletons and must
/// not be shared between dictionaries - reachable from here through [LiftDictionary#getLiftDictionaryRegistry()],
/// [LiftDictionary#getComponentBuilder()],
/// [LiftDictionary#getObjectLanguageManager()] and [LiftDictionary#getMetaLanguageManager()], etc.
///
///
public final class LiftDictionary {

    // Constants

    /// The LIFT version of a new dictionary.
    protected LiftVersion DEFAULT_VERSION = LiftVersion.V0_15;
    /// The producer written in a new dictionary.
    protected String DEFAULT_PRODUCER = "fr.cnrs.lacito.liftapi";

    // Utils

    private static final Logger LOGGER = Logger.getLogger(
        LiftDictionary.class.getName()
    );

    // Fields

    private final DictionaryComponentBuilderFactory componentBuilder;

    private File source;

    /// The header: the ranges and the field and trait definitions.
    protected final LiftHeader header;

    /**
     * The indexes over this dictionary's components.
     *
     * They are shared, as one object, between the read-only view handed to callers
     * ({@link #getLiftDictionaryRegistry()}) and the mutation core ({@link #getMutator()}).
     * The type is not exported, so holding it here exposes nothing.
     */
    private final DictionaryRegisters registers;

    private final LiftDictionaryRegistry registry;

    /// The LIFT version of this dictionary.
    protected LiftVersion liftVersion = DEFAULT_VERSION;

    /// The producer of this dictionary (the {@code producer} attribute of {@code <lift>}).
    protected String liftProducer = DEFAULT_PRODUCER;

    private LiftDictionaryLanguagesManager objectLanguagesManager =
        new LiftDictionaryLanguagesManager(this);

    private LiftDictionaryLanguagesManager metaLanguagesManager =
        new LiftDictionaryLanguagesManager(this);

    private final LiftDictionaryCounterManager counter;

    private final DictionaryMutator mutator;

    private final ChangeSupport changeSupport = new ChangeSupport();

    // Getters/Setters

    /// The counts of the uses of features, trait values and annotation types.
    ///
    /// @return the counter manager
    public LiftDictionaryCounterManager getCounter() {
        return counter;
    }

    /**
     * The mutation core of this dictionary.
     *
     * <b>Not public API.</b> {@link DictionaryMutator} lives in a package this module
     * does not export, so this method is unreachable from outside the library - javac
     * rejects any use of the returned value, including through {@code var}. It is
     * {@code public} only so that the {@code builder} and {@code xml} packages can
     * reach it from inside the module.
     *
     * @return the mutator
     */
    public DictionaryMutator getMutator() {
        return mutator;
    }

    /**
     * What the reader noticed while loading the file, in order of first occurrence: the
     * elements and attributes it skipped or will not save, the recoverable XML errors, the
     * declarations made twice, the external ranges it could not find, and what the file uses
     * without declaring it (kept and written back: see {@code FeatureSet.isDeclared()} and
     * {@code Feature.isDeclared()}). The same problem met again is counted
     * ({@link LoadDiagnostic#occurrences()}), not listed again. Empty for a dictionary that
     * was not read from a file.
     *
     * @return a read-only list
     * @see #losesDataOnSave()
     */
    public List<LoadDiagnostic> getLoadDiagnostics() {
        return mutator.loadDiagnostics();
    }

    /**
     * The messages of the {@linkplain #getLoadDiagnostics() load diagnostics}, in order.
     *
     * Kept for the callers of 0.1.0, where it held only the warnings about the header's
     * declarations. It now holds every diagnostic, including those whose content is not
     * saved, which a list of strings cannot tell apart: use {@link #getLoadDiagnostics()}
     * and {@link #losesDataOnSave()}.
     *
     * @return a read-only list of messages
     * @deprecated for removal in the release after the one that adds
     *             {@link #getLoadDiagnostics()}: use that
     */
    @Deprecated(forRemoval = true)
    public List<String> getLoadWarnings() {
        return getLoadDiagnostics().stream().map(LoadDiagnostic::message).toList();
    }

    /**
     * Whether saving this dictionary leaves out part of the file it was read from: whether
     * one of the {@linkplain #getLoadDiagnostics() diagnostics} of the load
     * {@linkplain LoadDiagnostic.Kind#losesDataOnSave() loses data on save}, including
     * those past the limit of {@link LoadOptions#maxDiagnostics()}. An application can
     * check it before overwriting the file read. {@code false} for a dictionary that was not
     * read from a file.
     *
     * @return whether the file saved would differ from the file read
     */
    public boolean losesDataOnSave() {
        return mutator.loadLosesDataOnSave();
    }

    /**
     * The change listeners of this dictionary.
     *
     * <b>Not public API</b>, for the same reason as {@link #getMutator()}: use
     * {@link #addChangeListener(Consumer)} and {@link #recordChanges()}.
     *
     * @return the change support
     */
    public ChangeSupport getChangeSupport() {
        return changeSupport;
    }

    /**
     * Listen to the changes of this dictionary.
     *
     * Every public operation that changes the dictionary - its entries, their
     * components and values, the header, the languages - reports one or more
     * {@link ModelChange}s, after it succeeded, synchronously. Each can be reverted.
     * Loading a file reports nothing: the dictionary is only handed out once loaded.
     * See the {@code fr.cnrs.lacito.liftapi.change} package for the rules.
     *
     * @param listener called with each change; it must not change the dictionary
     * @return the subscription to cancel to stop listening
     */
    public Subscription addChangeListener(Consumer<? super ModelChange> listener) {
        return changeSupport.addListener(listener);
    }

    /**
     * Start recording the changes of this dictionary, as a transaction: see
     * {@link ChangeRecorder}.
     *
     * @return a recorder, to use in a try-with-resources block
     */
    public ChangeRecorder recordChanges() {
        return ChangeRecorder.start(this);
    }

    /// The factory of the builders that create the components of this dictionary.
    ///
    /// @return the builder factory
    public DictionaryComponentBuilderFactory getComponentBuilder() {
        return componentBuilder;
    }

    /// The LIFT version of this dictionary, which the writer follows.
    ///
    /// @return the version
    public LiftVersion getLiftVersion() {
        return liftVersion;
    }

    /// Sets the LIFT version of this dictionary, which the writer follows.
    ///
    /// @param liftVersion the version
    /// @throws IllegalArgumentException if it is {@code null}
    public void setLiftVersion(LiftVersion liftVersion) {
        if (liftVersion == null) {
            throw new IllegalArgumentException("liftVersion cannot be null");
        }
        this.liftVersion = liftVersion;
    }

    /// The header: ranges, field and trait definitions, description.
    ///
    /// @return the header
    public LiftHeader getHeader() {
        return this.header;
    }

    /// The read-only views of the components of this dictionary.
    ///
    /// @return the registry
    public LiftDictionaryRegistry getLiftDictionaryRegistry() {
        return registry;
    }

    /// The object languages: the languages of the forms.
    ///
    /// @return the object-language manager
    public LiftDictionaryLanguagesManager getObjectLanguageManager() {
        return this.objectLanguagesManager;
    }

    /// The meta languages: the languages of glosses, definitions, notes...
    ///
    /// @return the meta-language manager
    public LiftDictionaryLanguagesManager getMetaLanguageManager() {
        return this.metaLanguagesManager;
    }

    /// The producer of this dictionary (the {@code producer} attribute of {@code <lift>}).
    ///
    /// @return the producer
    public String getLiftProducer() {
        return liftProducer;
    }

    /// Sets the producer of this dictionary.
    ///
    /// @param liftProducer the producer
    /// @throws IllegalArgumentException if it is {@code null}
    public void setLiftProducer(String liftProducer) {
        if (liftProducer == null) {
            throw new IllegalArgumentException("liftProducer cannot be null");
        }
        this.liftProducer = liftProducer;
    }

    // Static methods for instantiation

    /**
     * Loads a LIFT file, with the {@linkplain LoadOptions#defaults() default options}: see
     * {@link #loadDictionaryFromFile(File, LoadOptions)}.
     *
     * @param f the {@code .lift} file
     * @return the dictionary
     * @throws LiftDocumentLoadingException if the file cannot be loaded
     */
    public static final LiftDictionary loadDictionaryFromFile(File f)
        throws LiftDocumentLoadingException {
        return loadDictionaryFromFile(f, LoadOptions.defaults());
    }

    /**
     * Loads a LIFT file (version 0.13 or 0.15), and the {@code .lift-ranges} files its
     * header refers to.
     *
     * Refused: a file that is not well-formed XML; a document whose root element is not
     * {@code <lift>} in no namespace ({@link NotALiftDocumentException}, raised at the
     * first start tag); a version other than 0.13 and 0.15; what the model refuses (a
     * duplicate id, a definition taking its values from a range that does not exist...).
     *
     * Reported, and the load goes on ({@link #getLoadDiagnostics()}): an element that is
     * not LIFT (another name, a namespace, a {@code <lift>} other than the root), skipped
     * with all it holds; an attribute LIFT does not define there; a recoverable XML error;
     * a declaration made twice; a missing external range; what the file uses without
     * declaring it. In a {@linkplain LoadOptions#strict() strict} load, the first of them
     * that would be lost on save fails the load instead.
     *
     * @param f the {@code .lift} file
     * @param options strictness, and the limit of the diagnostics listed
     * @return the dictionary
     * @throws LiftDocumentLoadingException if the file cannot be loaded; the message gives
     *         the line when the parser knows it
     */
    public static final LiftDictionary loadDictionaryFromFile(File f, LoadOptions options)
        throws LiftDocumentLoadingException {
        LiftDictionary d = new LiftDictionary();

        LiftDictionaryXmlReader r = new LiftDictionaryXmlReader(
            f,
            d,
            options
        );
        r.parse();
        d.source = f;
        LOGGER.info(
            "Dictionary created with " +
                d.getLiftDictionaryRegistry().nEntries() +
                " entries."
        );
        return d;
    }

    /// A builder of a new, empty dictionary.
    ///
    /// @return the builder
    public static final LiftDictionaryBuilder makeBuilder() {
        return new LiftDictionaryBuilder();
    }

    // Constructors

    /// An empty dictionary.
    protected LiftDictionary() {
        // One set of indexes, two views on it: the registry can only read them, the
        // mutator is the only thing that writes them. The mutator reads the language
        // managers and stamps entries with their owner through the reference to this
        // dictionary; both managers are field initialisers, so they are already in place
        // by the time this constructor body runs.
        this.registers = new DictionaryRegisters();
        this.registry = new LiftDictionaryRegistry(this.registers);
        this.mutator = new DictionaryMutator(this, this.registers);
        this.header = new LiftHeader();
        ModelInternals.get().setDictionary(this.header, this);
        this.componentBuilder = new DictionaryComponentBuilderFactory(this);
        counter = new LiftDictionaryCounterManager(this);
    }

    // Public methods

    // ------------------------------------------------------------------
    // Adding and removing entries
    // ------------------------------------------------------------------

    /**
     * Add an entry, and everything under it, to this dictionary.
     *
     * Every other kind of component joins a dictionary through its parent -
     * {@code sense.addExample(example)} registers the example because the sense is part
     * of a dictionary. An entry has no parent, so this is the one case that needs a
     * method of its own.
     *
     * The entry may be freshly built, or one that was taken out of this dictionary
     * earlier (undoing a deletion), or one built outside any dictionary - the XML
     * reader adds every {@code <entry>} it parses this way.
     *
     * @param entry the entry to add
     * @throws IllegalArgumentException if the entry still belongs to another dictionary
     * @throws fr.cnrs.lacito.liftapi.model.DuplicateIdException if its LIFT id is
     *         already used here
     */
    public void addEntry(LiftEntry entry) {
        if (entry == null) {
            throw new IllegalArgumentException("entry cannot be null");
        }
        boolean registers = entry.getUUID() == null;
        mutator.adoptSubtree(entry);
        reportEntryAdded(entry, registers);
    }

    /**
     * Add an entry at a given position among the entries.
     *
     * Entries keep the order they have in the document, so undoing the deletion of one
     * has to restore where it was, not just that it existed.
     *
     * @param entry the entry to add
     * @param index its position among the entries
     * @throws IllegalArgumentException if the entry is already in a dictionary, or if
     *         {@code index} is past the end of the entry list
     */
    public void addEntry(LiftEntry entry, int index) {
        if (entry == null) {
            throw new IllegalArgumentException("entry cannot be null");
        }
        mutator.adoptEntryAt(entry, index);
        reportEntryAdded(entry, true);
    }

    /**
     * Remove an entry, and everything under it, from this dictionary.
     *
     * The mirror of {@link #addEntry(LiftEntry)}, and the entry-level counterpart of the
     * {@code deleteX} methods on the model. The entry object itself is not destroyed: it
     * comes back UUID-free, with its own children still wired to it, and can be added
     * again here or to another dictionary.
     *
     * @param entry the entry to remove
     * @throws IllegalStateException if some component still refers to it
     */
    public void removeEntry(LiftEntry entry) {
        if (entry == null) {
            throw new IllegalArgumentException("entry cannot be null");
        }
        boolean observed = ChangeSupport.anyObserved() && changeSupport.isObserved()
            && entry.getOwningDictionary() == this;
        OptionalInt position = observed ? entry.positionInParent() : OptionalInt.empty();
        mutator.releaseSubtree(entry);
        if (observed) {
            changeSupport.fire(new ComponentRemoved(this, this, entry, position, true));
        }
    }

    /**
     * Point every relation and variant of the dictionary to the entry or sense its LIFT
     * id names.
     *
     * A relation or a variant built with {@code withRefId} before its target exists
     * records the id only (see {@code RelationBuilder.withRefId}). The XML reader calls
     * this at the end of a file, where every target has been read; a batch import that
     * creates entries in an arbitrary order calls it once they all exist.
     *
     * @throws IllegalArgumentException if an id referred to is neither an entry nor a
     *         sense of this dictionary
     */
    public void resolveReferences() {
        mutator.resolveReferences(false);
    }

    /** The LIFT ids of the entries {@link #extract} added as targets of references; empty otherwise. */
    private java.util.Set<String> referenceStubIds = java.util.Set.of();

    /**
     * A new, standalone dictionary holding deep copies of these entries of this dictionary,
     * with the default options ({@link ExtractOptions#DEFAULT}).
     *
     * @param entries entries of this dictionary
     * @return the new dictionary
     * @see #extract(java.util.Collection, ExtractOptions)
     */
    public LiftDictionary extract(java.util.Collection<LiftEntry> entries) {
        return extract(entries, ExtractOptions.DEFAULT);
    }

    /**
     * A new, standalone dictionary holding deep copies of these entries of this dictionary:
     * a snapshot that later changes to either dictionary do not reach.
     *
     * <ul>
     * <li>The entries are copied in the order given (an entry given twice is copied once),
     * with everything {@link #save(File)} writes of them: LIFT ids and guids are kept; UUIDs
     * are the new dictionary's own.</li>
     * <li>The header: with {@link ExtractOptions.HeaderScope#USED}, the header description,
     * and the ranges, values and field and trait definitions the entries use (a value comes
     * with the values above it); a range read from an external file is copied into the
     * extract itself. With {@link ExtractOptions.HeaderScope#FULL}, the whole header, external
     * ranges read again from their files.</li>
     * <li>A relation or a variant whose target is in the extract points to the copy. A
     * target outside it stays an id ({@link ExtractOptions.ReferenceTargets#IDS_ONLY}), or is
     * given a stub entry with its LIFT id, its forms and its senses' ids and glosses
     * ({@link ExtractOptions.ReferenceTargets#STUBS}; see {@link #isReferenceStub}).</li>
     * <li>The extract shares no object and no listener with this dictionary. It has no source
     * file ({@link #save(File)} needs one), no load diagnostics, the same LIFT version and
     * producer.</li>
     * </ul>
     *
     * The copy goes through this library's writer and reader, in memory, so that it holds
     * exactly what a save and a reload would give. Like the rest of the model, this is not
     * thread-safe: no other thread may use this dictionary meanwhile; the extract may then be
     * handed to another thread.
     *
     * @param entries entries of this dictionary
     * @param options how much of the header, and what becomes of references going out
     * @return the extract
     * @throws IllegalArgumentException if an entry does not belong to this dictionary
     */
    public LiftDictionary extract(java.util.Collection<LiftEntry> entries, ExtractOptions options) {
        java.util.Objects.requireNonNull(entries, "entries");
        java.util.Objects.requireNonNull(options, "options");
        LiftDictionary copy = new LiftDictionary();
        java.util.Set<String> stubs = fr.cnrs.lacito.liftapi.xml.LiftExtractor.extractInto(
            this, entries, options, copy, baseDirectory(), source);
        copy.referenceStubIds = stubs;
        return copy;
    }

    /**
     * The senses that share a natural key, with the default options
     * ({@link fr.cnrs.lacito.liftapi.check.NaturalKeyOptions#DEFAULT}: (form, gloss), the
     * citation form or else the lexical unit, all the languages).
     *
     * @return the duplicates, in document order
     * @see fr.cnrs.lacito.liftapi.check.NaturalKeyCheck
     */
    public List<fr.cnrs.lacito.liftapi.check.NaturalKeyDuplicate> findNaturalKeyDuplicates() {
        return findNaturalKeyDuplicates(fr.cnrs.lacito.liftapi.check.NaturalKeyOptions.DEFAULT);
    }

    /**
     * The senses that share a natural key: (form, gloss) or (form, part of speech, gloss),
     * as the options say. A snapshot: run it again after a change.
     *
     * @param options the keys checked and how they are compared
     * @return the duplicates, in document order
     * @throws IllegalArgumentException if a language of the options is not a language of
     *         this dictionary
     * @see fr.cnrs.lacito.liftapi.check.NaturalKeyCheck
     */
    public List<fr.cnrs.lacito.liftapi.check.NaturalKeyDuplicate> findNaturalKeyDuplicates(
            fr.cnrs.lacito.liftapi.check.NaturalKeyOptions options) {
        return fr.cnrs.lacito.liftapi.check.NaturalKeyCheck.find(this, options);
    }

    /**
     * The issues with the homograph numbers ({@link LiftEntry#getOrder()}) of a dictionary
     * with one object language: the homographs are the entries with the same form in it.
     *
     * @return the issues
     * @throws IllegalArgumentException if this dictionary has several object languages:
     *         give the homograph language then
     *         ({@link #findHomographNumberingIssues(fr.cnrs.lacito.liftapi.check.HomographOptions)})
     * @see fr.cnrs.lacito.liftapi.check.HomographCheck
     */
    public List<fr.cnrs.lacito.liftapi.check.HomographFinding> findHomographNumberingIssues() {
        return findHomographNumberingIssues(fr.cnrs.lacito.liftapi.check.HomographOptions.DEFAULT);
    }

    /**
     * The issues with the homograph numbers ({@link LiftEntry#getOrder()}): in each set of
     * entries with the same form in the homograph language, numbers missing, out of
     * {@code 1..n} or repeated; a number on an entry whose form is unique; the entries without
     * a form in that language. A snapshot: run it again after a change.
     *
     * @param options the homograph language and how forms are compared
     * @return the issues
     * @throws IllegalArgumentException if the language of the options is not an object
     *         language of this dictionary, or is not given while this dictionary has several
     * @see fr.cnrs.lacito.liftapi.check.HomographCheck
     */
    public List<fr.cnrs.lacito.liftapi.check.HomographFinding> findHomographNumberingIssues(
            fr.cnrs.lacito.liftapi.check.HomographOptions options) {
        return fr.cnrs.lacito.liftapi.check.HomographCheck.find(this, options);
    }

    /**
     * Sets the homograph numbers ({@link LiftEntry#getOrder()}) so that the homograph check
     * finds nothing to say about them: the numbers {@code 1..n} in each set of {@code n}
     * homographs, as the options' {@linkplain fr.cnrs.lacito.liftapi.check.RenumberingStrategy
     * strategy} gives them, and no number on an entry whose form is unique. The entries
     * without a form in the homograph language are left as they are.
     *
     * <p>The changes are reported as any {@link LiftEntry#setOrder} (so an application's
     * undo history takes them as one step if it records this call), and made all or
     * nothing.
     *
     * @return the numbers changed, as {@link fr.cnrs.lacito.liftapi.check.HomographCheck#suggestNumbers}
     *         listed them
     * @param options the homograph language, how forms are compared and the renumbering strategy
     * @throws IllegalArgumentException if the language of the options is not an object
     *         language of this dictionary, or is not given while this dictionary has several
     */
    public List<fr.cnrs.lacito.liftapi.check.HomographRenumbering> renumberHomographs(
            fr.cnrs.lacito.liftapi.check.HomographOptions options) {
        List<fr.cnrs.lacito.liftapi.check.HomographRenumbering> changes =
            fr.cnrs.lacito.liftapi.check.HomographCheck.suggestNumbers(this, options);
        if (changes.isEmpty()) {
            return changes;
        }
        try (ChangeRecorder recorder = recordChanges()) {
            for (fr.cnrs.lacito.liftapi.check.HomographRenumbering c : changes) {
                c.entry().setOrder(c.newNumber().orElse(null));
            }
            recorder.commit();
        }
        return changes;
    }

    /**
     * Everything reported about this dictionary, with the default options
     * ({@link fr.cnrs.lacito.liftapi.check.DictionaryCheckOptions#DEFAULT}): the
     * {@linkplain #getLoadDiagnostics() load diagnostics}, the
     * {@linkplain #findNaturalKeyDuplicates() natural-key duplicates}, then the
     * {@linkplain #findHomographNumberingIssues() homograph-number issues}.
     *
     * @return the findings
     * @throws IllegalArgumentException if this dictionary has several object languages: the
     *         homograph check needs its language then
     *         ({@link fr.cnrs.lacito.liftapi.check.DictionaryCheckOptions#withHomographLanguage})
     * @see fr.cnrs.lacito.liftapi.check.DictionaryCheck
     */
    public List<fr.cnrs.lacito.liftapi.check.Finding> check() {
        return check(fr.cnrs.lacito.liftapi.check.DictionaryCheckOptions.DEFAULT);
    }

    /**
     * Everything reported about this dictionary: the load diagnostics, then what the checks
     * the options ask for find.
     *
     * @param options the checks to run, with their options
     * @return the findings, load diagnostics first
     * @throws IllegalArgumentException if a language of the options is not a language of
     *         this dictionary, or the homograph check has no language while this dictionary
     *         has several object languages
     * @see fr.cnrs.lacito.liftapi.check.DictionaryCheck
     */
    public List<fr.cnrs.lacito.liftapi.check.Finding> check(fr.cnrs.lacito.liftapi.check.DictionaryCheckOptions options) {
        return fr.cnrs.lacito.liftapi.check.DictionaryCheck.run(this, options);
    }

    /**
     * Whether an entry of this dictionary is a stub that {@link #extract} added only so that
     * a reference has a target ({@link ExtractOptions.ReferenceTargets#STUBS}): it has the
     * LIFT id, the forms and the senses' ids and glosses of the entry referred to, nothing else.
     *
     * @param entry an entry
     * @return false for every entry of a dictionary that is not an extract
     */
    public boolean isReferenceStub(LiftEntry entry) {
        return entry != null && entry.getOwningDictionary() == this
            && entry.getId().map(referenceStubIds::contains).orElse(false);
    }

    private void reportEntryAdded(LiftEntry entry, boolean registers) {
        if (ChangeSupport.anyObserved() && changeSupport.isObserved()) {
            changeSupport.fire(new ComponentAdded(this, this, entry, entry.positionInParent(), registers));
        }
    }

    /**
     * Save the dictionary at the location it was read.
     * @throws WrittingLiftDocumentException if the file cannot be written
     */
    public void save() throws WrittingLiftDocumentException {
        if (this.source == null) {
            throw new WrittingLiftDocumentException("No source file known");
        }
        save(this.source);
    }

    /**
     * Save the dictionary at the given location using Lift-XML vocabulary.
     * @param f the File to be writed
     * @throws WrittingLiftDocumentException if the file cannot be written
     */
    public void save(File f) throws WrittingLiftDocumentException {
        // try-with-resources so that a failure inside close() is suppressed onto the
        // real cause rather than replacing it. The session only promotes its
        // temporary file over `f` when marshalling completed.
        try (LiftWriterSession liftWriter = new LiftWriterSession(f)) {
            liftWriter.marshall(this);
        } catch (Exception e) {
            throw new WrittingLiftDocumentException(e);
        }
    }

    /**
     * Write the dictionary to a stream, in the Lift-XML vocabulary, as {@link #save(File)}
     * would write it to the file it was read from. The stream is flushed, not closed.
     *
     * <p>The {@code href}s of ranges defined in external files are written relative to the
     * directory of the file the dictionary was read from (the working directory when there
     * is none), so that they name the same files.
     *
     * @param out the stream written
     * @throws WrittingLiftDocumentException if the dictionary cannot be written to the stream
     */
    public void save(OutputStream out) throws WrittingLiftDocumentException {
        try (LiftWriterSession liftWriter = new LiftWriterSession(out, baseDirectory())) {
            liftWriter.marshall(this);
        } catch (Exception e) {
            throw new WrittingLiftDocumentException(e);
        }
    }

    /**
     * The file the dictionary was read from; empty for a dictionary built in memory.
     *
     * @return the source file, if any
     */
    public java.util.Optional<File> getSourceFile() {
        return java.util.Optional.ofNullable(source);
    }

    /** The directory of the file the dictionary was read from, or the working directory. */
    private java.nio.file.Path baseDirectory() {
        java.nio.file.Path dir = source == null ? null : source.getAbsoluteFile().toPath().getParent();
        return dir != null ? dir : java.nio.file.Path.of("").toAbsolutePath();
    }

    // Utility methods

    /// The number of entries.
    ///
    /// @return the number of entries
    /// @deprecated use {@link LiftDictionaryRegistry#nEntries()}
    @Deprecated
    public int entryCount() {
        return this.registers.entriesById.size();
    }

    /// The number of senses with each part of speech, by its id.
    ///
    /// @return the counts
    public Map<String, Long> getGramInfoCounter() {
        Map<String, Long> result = this.registry.getSenses()
            .stream()
            .filter(x -> x.getGrammaticalInfo().isPresent())
            .collect(
                Collectors.groupingBy(
                    x ->
                        x.getGrammaticalInfo().orElseThrow().getGramInfoValue().getId(),
                    Collectors.counting()
                )
            );
        return result;
    }

    /// The number of traits of this name with each value.
    ///
    /// @param traitName the name of the traits
    /// @return the counts, by value
    public Map<String, Long> getValueCounterForTraitName(String traitName) {
        return this.registry.getTraits()
            .stream()
            .filter(t -> t.getName().equals(traitName))
            .collect(
                Collectors.groupingBy(x -> x.getValue(), Collectors.counting())
            );
    }

    /// The languages of the spans of the object-language texts.
    ///
    /// @return the languages
    public Set<String> getLangInObjectTextSpan() {
        List<MultiText> ms =
            this.registry.getObjectText();
        Set<String> langs = new HashSet<>();
        for (MultiText m : ms) {
            for (Form t : m.getForms()) {
                for (TextSpan ts : t.walkTextSpanTree()) {
                    if (ts.getLang().isPresent()) {
                        langs.add(ts.getLang().get());
                    }
                }
            }
        }
        return langs;
    }

    // access to content of the dictionary

    /// The entries whose form (lexical unit) in a language is this text.
    ///
    /// @param lang the language of the form
    /// @param form the form, as plain text
    /// @return the entries
    public List<LiftEntry> getEntryByForm(String lang, String form) {
        return registers.entriesById
            .values()
            .stream()
            .filter(x -> x.getForms().containsLang(lang))
            .filter(x ->
                x.getForms().getForm(lang).orElseThrow().toPlainText().equals(form)
            )
            .toList();
    }

    /// The meta-language texts whose form in a language matches a regular expression.
    ///
    /// @param lang the language of the form
    /// @param regexp the regular expression, which must match the whole plain text
    /// @return the texts
    public List<MultiText> searchInMetaLanguage(String lang, String regexp) {
        return searchInLanguage(lang, regexp, registers.metaTextById);
    }

    /// The object-language texts whose form in a language matches a regular expression.
    ///
    /// @param lang the language of the form
    /// @param regexp the regular expression, which must match the whole plain text
    /// @return the texts
    public List<MultiText> searchInObjectLanguage(
        String lang,
        String regexp
    ) {
        return searchInLanguage(lang, regexp, registers.objectTextById);
    }

    private List<MultiText> searchInLanguage(
        String lang,
        String regexp,
        Map<UUID, MultiText> texts
    ) {
        if (lang == null) throw new IllegalArgumentException(
            "lang must not be null"
        );
        if (regexp == null) throw new IllegalArgumentException(
            "searched string must not be null"
        );
        Pattern p = Pattern.compile(regexp);
        return texts
            .values()
            .stream()
            .filter(x -> x.containsLang(lang))
            .filter(x -> p.matcher(x.getForm(lang).get().toPlainText()).matches())
            .toList();
    }

}
