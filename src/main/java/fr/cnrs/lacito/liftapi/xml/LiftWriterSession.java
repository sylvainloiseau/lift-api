package fr.cnrs.lacito.liftapi.xml;

import fr.cnrs.lacito.liftapi.LiftVersion;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.model.GrammaticalInfo;
import fr.cnrs.lacito.liftapi.model.LiftAnnotation;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import fr.cnrs.lacito.liftapi.model.LiftEtymology;
import fr.cnrs.lacito.liftapi.model.LiftExample;
import fr.cnrs.lacito.liftapi.model.LiftField;
import fr.cnrs.lacito.liftapi.model.LiftFieldAndTraitDefinition;
import fr.cnrs.lacito.liftapi.model.LiftHeader;
import fr.cnrs.lacito.liftapi.model.FeatureSet;
import fr.cnrs.lacito.liftapi.model.Feature;
import fr.cnrs.lacito.liftapi.model.LiftIllustration;
import fr.cnrs.lacito.liftapi.model.LiftMedia;
import fr.cnrs.lacito.liftapi.model.LiftPronunciation;
import fr.cnrs.lacito.liftapi.model.LiftRelation;
import fr.cnrs.lacito.liftapi.model.LiftReversal;
import fr.cnrs.lacito.liftapi.model.LiftSense;
import fr.cnrs.lacito.liftapi.model.LiftTrait;
import fr.cnrs.lacito.liftapi.model.LiftVariant;
import fr.cnrs.lacito.liftapi.model.MultiText;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.List;
import java.util.logging.Logger;
import javax.xml.stream.FactoryConfigurationError;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

/**
 * Facade for serializing a LiftDictionary to XML.
 *
 * Manages XML serialization session with proper resource lifecycle.
 *
 * The document is written to a temporary file next to the requested output and
 * moved into place by {@link #close()} only once {@link #marshall(LiftDictionary)}
 * has completed. A failure part way through therefore leaves any pre-existing
 * file untouched instead of destroying it.
 *
 * Use {@link LiftDictionary#save()} or call directly:
 *
 * <pre>
 *   LiftDictionary dict = LiftDictionary.loadDictionaryWithFile(inputFile);
 *   // ... modify dictionary ...
 *   try (LiftWriterSession session = new LiftWriterSession(outputFile)) {
 *       session.marshall(dict);
 *   }
 * </pre>
 *
 * Handles stream creation, closing, and high-level serialization operations.
 */
public class LiftWriterSession implements AutoCloseable {

    private static final Logger LOGGER = Logger.getLogger(
        LiftWriterSession.class.getName()
    );
    private static final String NEW_LINE = "\n";
    private static final String XML_VERSION = "1.0";

    /** The file written, or null when writing to a caller's stream. */
    private final File outputFile;
    /** The temporary file promoted to {@link #outputFile}; null when writing to a stream. */
    private final Path temporaryFile;
    /** The directory the {@code href}s of external ranges are relative to. */
    private final Path baseDirectory;
    private XMLStreamWriter out;
    private OutputStream outputStream;

    /**
     * Whether the document was serialized in full. Only then is the temporary
     * file promoted to {@link #outputFile}.
     */
    private boolean complete = false;

    /** The part of the header written; {@code null} for all of it. */
    private HeaderSelection selection;

    /** The LIFT version being written; several elements are spelled differently per version. */
    private LiftVersion version = LiftVersion.V0_15;

    public LiftWriterSession(File outputFile) throws IOException {
        if (outputFile == null) {
            throw new IllegalArgumentException("outputFile cannot be null");
        }
        this.outputFile = outputFile;
        Path target = outputFile.toPath().toAbsolutePath();
        Path directory = target.getParent();
        if (directory == null || !Files.isDirectory(directory)) {
            throw new FileNotFoundException(
                "Output directory does not exist: " + directory
            );
        }
        this.temporaryFile = Files.createTempFile(
            directory,
            target.getFileName().toString(),
            ".tmp"
        );
        this.outputStream = Files.newOutputStream(temporaryFile);
        this.baseDirectory = directory;
    }

    /**
     * Write to a stream, which {@link #close()} flushes but does not close.
     *
     * @param out the stream written
     * @param baseDirectory the directory the {@code href}s of external ranges are written
     *        relative to: the dictionary's own, so that they name the same files
     */
    public LiftWriterSession(OutputStream out, Path baseDirectory) {
        if (out == null || baseDirectory == null) {
            throw new IllegalArgumentException("out and baseDirectory cannot be null");
        }
        this.outputFile = null;
        this.temporaryFile = null;
        this.outputStream = out;
        this.baseDirectory = baseDirectory;
    }

    /**
     * Marshall a dictionary to XML.
     */
    public void marshall(LiftDictionary d) throws Exception {
        marshall(d, e -> true);
    }

    /**
     * Marshall a dictionary to XML, with only the entries {@code entries} accepts. The
     * header is written in full.
     */
    public void marshall(LiftDictionary d, java.util.function.Predicate<LiftEntry> entries) throws Exception {
        List<LiftEntry> selected = new java.util.ArrayList<>();
        List<LiftEntry> all = d.getLiftDictionaryRegistry().getEntries();
        if (all != null) {
            for (LiftEntry e : all) {
                if (e != null && entries.test(e)) {
                    selected.add(e);
                }
            }
        }
        marshall(d, selected, List.of(), null);
    }

    /**
     * Marshall an extract ({@code LiftDictionary.extract}): these entries in this order, then
     * stubs of entries referred to (LIFT id, forms, senses' ids and glosses), and the part of
     * the header {@code header} selects ({@code null}: all of it).
     */
    void marshall(LiftDictionary d, List<LiftEntry> entries, List<LiftEntry> stubs, HeaderSelection header)
        throws Exception {
        this.selection = header;
        try {
            initializeWriter();

            out.writeStartDocument(
                StandardCharsets.UTF_8.name(),
                XML_VERSION
            );
            this.version = d.getLiftVersion();
            out.writeStartElement(LiftVocabulary.LIFT_LOCAL_NAME);
            out.writeAttribute(
                LiftVocabulary.VERSION_ATTRIBUTE,
                LiftVocabulary.versionAttributeValue(version)
            );
            out.writeAttribute(
                LiftVocabulary.PRODUCER_ATTRIBUTE,
                d.getLiftProducer()
            );

            LiftHeader liftHeader = d.getHeader();
            if (liftHeader != null) {
                writeHeader(liftHeader);
            }
            out.writeCharacters(NEW_LINE);

            for (LiftEntry e : entries) {
                writeEntry(e);
            }
            for (LiftEntry e : stubs) {
                writeStub(e);
            }
            out.writeCharacters(NEW_LINE);

            out.writeEndElement(); // </lift>
            out.writeEndDocument();
            out.flush();
            complete = true;
        } catch (XMLStreamException | FactoryConfigurationError e) {
            LOGGER.log(
                java.util.logging.Level.SEVERE,
                "Unable to write the LIFT document",
                e
            );
            throw e;
        }
    }

    /**
     * Close all resources and, if the document was written in full, replace the
     * output file with it.
     *
     * A failure to flush or close is reported rather than logged and dropped: a
     * lost final flush is lost data.
     */
    @Override
    public void close() throws IOException {
        IOException failure = null;
        if (out != null) {
            try {
                out.close();
            } catch (XMLStreamException e) {
                complete = false;
                failure = new IOException("Error closing XML writer", e);
            }
        }
        if (temporaryFile == null) {
            // A caller's stream: flushed, left open.
            if (outputStream != null) {
                try {
                    outputStream.flush();
                } catch (IOException e) {
                    if (failure == null) failure = e;
                    else failure.addSuppressed(e);
                }
            }
            if (failure != null) throw failure;
            return;
        }
        if (outputStream != null) {
            try {
                outputStream.close();
            } catch (IOException e) {
                complete = false;
                if (failure == null) failure = e;
                else failure.addSuppressed(e);
            }
        }

        try {
            if (complete) {
                commit();
            } else {
                Files.deleteIfExists(temporaryFile);
            }
        } catch (IOException e) {
            if (failure == null) failure = e;
            else failure.addSuppressed(e);
        }

        if (failure != null) throw failure;
    }

    private void commit() throws IOException {
        Path target = outputFile.toPath().toAbsolutePath();
        try {
            Files.move(
                temporaryFile,
                target,
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            );
        } catch (AtomicMoveNotSupportedException e) {
            // Some filesystems (and cross-device moves) cannot do this atomically.
            Files.move(
                temporaryFile,
                target,
                StandardCopyOption.REPLACE_EXISTING
            );
        }
    }

    private void initializeWriter()
        throws XMLStreamException, FactoryConfigurationError {
        out = XMLOutputFactory.newInstance().createXMLStreamWriter(
            new OutputStreamWriter(outputStream, StandardCharsets.UTF_8)
        );
    }

    private void writeHeader(LiftHeader header) throws Exception {
        out.writeStartElement(LiftVocabulary.HEADER_LOCAL_NAME);

        writeMultiTextElement(
            out,
            LiftVocabulary.HEADER_DESCRIPTION_LOCAL_NAME,
            header.getDescription()
        );

        // Sorted by id, so that the output is stable. A built-in set the file did not
        // declare is not written: its values come back on reload, from the components that
        // use them.
        List<FeatureSet> ranges = AbstractPropertyWriters.sortedBy(header.getFeatureSets(), FeatureSet::getId)
            .stream().filter(FeatureSet::isDeclared)
            .filter(fs -> selection == null || selection.sets().contains(fs)).toList();
        if (!ranges.isEmpty()) {
            out.writeStartElement(LiftVocabulary.HEADER_RANGES_LOCAL_NAME);
            for (FeatureSet r : ranges) {
                writeHeaderRange(out, r);
            }
            out.writeEndElement();
        }

        Collection<LiftFieldAndTraitDefinition> fields = AbstractPropertyWriters.sortedBy(
            header.getFieldsAndTraitsDefinitions(), LiftFieldAndTraitDefinition::getName)
            .stream().filter(fd -> selection == null || selection.definitions().contains(fd)).toList();
        if (fields != null && !fields.isEmpty()) {
            out.writeStartElement(
                LiftVocabulary.HEADER_FIELDS_DEFINITION_LOCAL_NAME
            );
            for (LiftFieldAndTraitDefinition f : fields) {
                writeHeaderFieldDescription(f);
            }
            out.writeEndElement();
        }

        out.writeEndElement();
    }

    /**
     * Write a {@code <range>} of the header.
     *
     * A set defined in an external ranges file is written as the reference
     * ({@code id} and {@code href}), followed by what the {@code .lift} file declared
     * inline - which overrides the external file - and nothing else: the ranges file is
     * never written. Its {@code href} is written as read, unless the dictionary is saved in
     * another directory, from which it no longer names the same file (see
     * {@link ExternalRangesFiles#hrefForSaving}).
     */
    private void writeHeaderRange(XMLStreamWriter w, FeatureSet range) throws Exception {
        w.writeStartElement(LiftVocabulary.HEADER_RANGE_LOCAL_NAME);
        w.writeAttribute(LiftVocabulary.ID_ATTRIBUTE, range.getId());
        // An extract copies an external range into itself: only what the entries use.
        if (range.isExternallyDefined() && selection == null) {
            w.writeAttribute(
                LiftVocabulary.HREF_ATTRIBUTE,
                ExternalRangesFiles.hrefForSaving(
                    range.getHref().orElseThrow(),
                    range.getExternalDefinitionFile().orElse(null),
                    baseDirectory
                )
            );
            writeInlineContent(w, range);
            w.writeEndElement();
            return;
        }
        if (range.getGuid().isPresent()) {
            w.writeAttribute(
                LiftVocabulary.GUID_ATTRIBUTE,
                range.getGuid().get()
            );
        }
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(w, range);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(
            w,
            range,
            version
        );
        writeMultiTextElement(
            w,
            LiftVocabulary.HEADER_DESCRIPTION_LOCAL_NAME,
            range.getDescription()
        );
        writeMultiTextElement(
            w,
            LiftVocabulary.LABEL_LOCAL_NAME,
            range.getLabel()
        );
        writeMultiTextElement(
            w,
            LiftVocabulary.HEADER_RANGE_ABBREV_LOCAL_NAME,
            range.getAbbrev()
        );
        // The values the range does not declare are not written: the reload creates them
        // from the components that use them.
        for (Feature e : AbstractPropertyWriters.sortedBy(range.getFeatures().values(), Feature::getId)) {
            if (e.isDeclared() && (selection == null || selection.features().contains(e))) {
                writeHeaderRangeElement(w, e);
            }
        }
        w.writeEndElement();
    }

    /** What the {@code .lift} file declared inline in the {@code <range>} of an external set. */
    private void writeInlineContent(XMLStreamWriter w, FeatureSet range) throws Exception {
        for (LiftAnnotation a : range.getAnnotations()) {
            if (range.isDeclaredInline(a)) {
                AbstractPropertyWriters.writeAnnotation(w, a);
            }
        }
        for (LiftTrait t : range.getTraits()) {
            if (range.isDeclaredInline(t)) {
                AbstractPropertyWriters.writeTrait(w, t);
            }
        }
        for (LiftField f : AbstractPropertyWriters.sortedBy(range.getFields().values(), LiftField::getName)) {
            if (range.isDeclaredInline(f)) {
                AbstractPropertyWriters.writeField(w, f, version);
            }
        }
        if (range.isDeclaredInline(range.getDescription())) {
            writeMultiTextElement(w, LiftVocabulary.HEADER_DESCRIPTION_LOCAL_NAME, range.getDescription());
        }
        if (range.isDeclaredInline(range.getLabel())) {
            writeMultiTextElement(w, LiftVocabulary.LABEL_LOCAL_NAME, range.getLabel());
        }
        if (range.isDeclaredInline(range.getAbbrev())) {
            writeMultiTextElement(w, LiftVocabulary.HEADER_RANGE_ABBREV_LOCAL_NAME, range.getAbbrev());
        }
        for (Feature e : AbstractPropertyWriters.sortedBy(range.getFeatures().values(), Feature::getId)) {
            if (e.isDeclaredInline()) {
                writeHeaderRangeElement(w, e);
            }
        }
    }

    private void writeHeaderRangeElement(XMLStreamWriter w, Feature el)
        throws Exception {
        w.writeStartElement(LiftVocabulary.HEADER_RANGE_ELEMENT_LOCAL_NAME);
        w.writeAttribute(LiftVocabulary.ID_ATTRIBUTE, el.getId());
        if (el.getSuperOrdinateFeature().isPresent()) {
            w.writeAttribute(
                LiftVocabulary.PARENT_ATTRIBUTE,
                el.getSuperOrdinateFeature().get().getId()
            );
        }
        if (el.getGuid().isPresent()) {
            w.writeAttribute(LiftVocabulary.GUID_ATTRIBUTE, el.getGuid().get());
        }
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(w, el);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(w, el, version);

        writeMultiTextElement(
            w,
            LiftVocabulary.HEADER_DESCRIPTION_LOCAL_NAME,
            el.getDescription()
        );
        writeMultiTextElement(w, LiftVocabulary.LABEL_LOCAL_NAME, el.getLabel());
        writeMultiTextElement(
            w,
            LiftVocabulary.HEADER_RANGE_ABBREV_LOCAL_NAME,
            el.getAbbrev()
        );

        w.writeEndElement();
    }

    /**
     * Write {@code <name>multitext</name>}, or nothing when the multitext is empty.
     *
     * description, label and abbrev are all optional in {@code range-content} and
     * {@code range-element-content}; emitting them empty only adds noise.
     */
    private static void writeMultiTextElement(
        XMLStreamWriter w,
        String elementName,
        MultiText mt
    ) throws Exception {
        if (mt == null || (mt.isEmpty() && !mt.hasAnnotations())) return;
        w.writeStartElement(elementName);
        MultiTextWriters.writeMultiText(w, mt);
        w.writeEndElement();
    }

    private void writeHeaderFieldDescription(LiftFieldAndTraitDefinition f)
        throws Exception {
        out.writeStartElement(LiftVocabulary.fieldDefinitionElement(version));
        out.writeAttribute(
            LiftVocabulary.fieldDefinitionNameAttribute(version),
            f.getName()
        );
        if (f.getTargets().size() > 0) {
            out.writeAttribute(
                LiftVocabulary.CLASS_ATTRIBUTE,
                f.getTargetAsString()
            );
        }
        if (f.getDeclaredTypeStr().isPresent()) {
            out.writeAttribute(
                LiftVocabulary.TYPE_ATTRIBUTE,
                f.getDeclaredTypeStr().get()
            );
        }
        if (f.getResolvedFeatureSet().isPresent()) {
            out.writeAttribute(
                LiftVocabulary.OPTION_RANGE_ATTRIBUTE,
                f.getResolvedFeatureSet().get().getId()
            );
        }
        if (f.getWritingSystem().isPresent()) {
            out.writeAttribute(
                LiftVocabulary.WRITING_SYSTEM_ATTRIBUTE,
                f.getWritingSystem().get()
            );
        }

        if (version == LiftVersion.V0_13) {
            // 0.13 field-defn-content is plain multitext-content: no wrapper elements.
            MultiTextWriters.writeMultiText(out, f.getDescription());
        } else {
            writeMultiTextElement(
                out,
                LiftVocabulary.HEADER_DESCRIPTION_LOCAL_NAME,
                f.getDescription()
            );
            writeMultiTextElement(
                out,
                LiftVocabulary.LABEL_LOCAL_NAME,
                f.getLabel()
            );
        }

        out.writeEndElement();
    }

    private void writeEntry(LiftEntry entry) throws Exception {
        out.writeStartElement(LiftVocabulary.ENTRY_LOCAL_NAME);
        if (entry.getDateDeleted().isPresent()) {
            out.writeAttribute(
                LiftVocabulary.DATE_DELETED_ATTRIBUTE,
                entry.getDateDeleted().get()
            );
        }
        if (entry.getOrder().isPresent()) {
            out.writeAttribute(
                LiftVocabulary.ORDER_ATTRIBUTE,
                entry.getOrder().get().toString()
            );
        }
        AbstractPropertyWriters.writeAbstractIdentifiable(out, entry);
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(out, entry);
        AbstractPropertyWriters.writeAbstractNotable(out, entry, version);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(out, entry, version);

        out.writeStartElement(LiftVocabulary.LEXICAL_UNIT_LOCAL_NAME);
        MultiTextWriters.writeMultiText(out, entry.getForms());
        out.writeEndElement();

        if (!entry.getCitations().isEmpty()) {
            out.writeStartElement(LiftVocabulary.CITATION_LOCAL_NAME);
            MultiTextWriters.writeMultiText(out, entry.getCitations());
            out.writeEndElement();
        }

        entry.getPronunciations().forEach(unchecked(this::writePronunciation));
        entry.getVariants().forEach(unchecked(this::writeVariant));
        entry.getRelations().forEach(unchecked(this::writeRelation));
        entry.getEtymologies().forEach(unchecked(this::writeEtymology));
        entry.getSenses().forEach(unchecked(this::writeSense));

        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writePronunciation(LiftPronunciation p) throws Exception {
        out.writeStartElement(LiftVocabulary.PRONUNCIATION_LOCAL_NAME);
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(out, p);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(out, p, version);
        MultiTextWriters.writeMultiText(out, p.getPronunciation());
        p.getMedias().forEach(unchecked(this::writeMedia));
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeMedia(LiftMedia m) throws Exception {
        out.writeStartElement(LiftVocabulary.MEDIA_LOCAL_NAME);
        out.writeAttribute(LiftVocabulary.HREF_ATTRIBUTE, m.getHref());
        writeUrlRefLabel(m.getLabel());
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    /**
     * Write the optional {@code <label>} of a {@code URLRef-content} element
     * ({@code <media>}, {@code <illustration>}).
     *
     * The forms must be wrapped in {@code <label>}: written as bare children they
     * are invalid, and on re-read the parser attaches them to the enclosing sense
     * instead of to the media or illustration.
     */
    private void writeUrlRefLabel(MultiText label) throws Exception {
        if (label == null || label.isEmpty()) return;
        out.writeStartElement(LiftVocabulary.LABEL_LOCAL_NAME);
        MultiTextWriters.writeMultiText(out, label);
        out.writeEndElement();
    }

    private void writeVariant(LiftVariant v) throws Exception {
        out.writeStartElement(LiftVocabulary.VARIANT_LOCAL_NAME);
        refAttribute(v.getRefObject(), v.getRefId().orElse(null))
            .ifPresent(unchecked(ref ->
                out.writeAttribute(LiftVocabulary.REF_ATTRIBUTE, ref)
            ));
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(out, v);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(out, v, version);
        v.getPronunciations().forEach(unchecked(this::writePronunciation));
        v.getRelations().forEach(unchecked(this::writeRelation));
        MultiTextWriters.writeMultiText(out, v.getForms());
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeRelation(LiftRelation r) throws Exception {
        out.writeStartElement(LiftVocabulary.RELATION_LOCAL_NAME);
        out.writeAttribute(
            LiftVocabulary.TYPE_ATTRIBUTE,
            r.getType().getId()
        );
        // relation-content makes @ref required: write it even when the target is
        // unknown, rather than emitting a relation the schema (and this reader) reject.
        out.writeAttribute(
            LiftVocabulary.REF_ATTRIBUTE,
            refAttribute(r.getRefObject(), r.getRefId().orElse(null)).orElse("")
        );
        if (r.getOrder().isPresent()) {
            out.writeAttribute(
                LiftVocabulary.ORDER_ATTRIBUTE,
                r.getOrder().get().toString()
            );
        }
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(out, r);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(out, r, version);
        if (!r.getUsage().isEmpty()) {
            out.writeStartElement(LiftVocabulary.USAGE_LOCAL_NAME);
            MultiTextWriters.writeMultiText(out, r.getUsage());
            out.writeEndElement();
        }
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeReversal(LiftReversal rev) throws Exception {
        out.writeStartElement(LiftVocabulary.REVERSAL_LOCAL_NAME);
        if (rev.getType() != null) {
            out.writeAttribute(
                LiftVocabulary.TYPE_ATTRIBUTE,
                rev.getType().getId()
            );
        }
        MultiTextWriters.writeMultiText(out, rev.getForms());
        writeReversalMain(rev.getMain());
        // reversal-content is an interleave: the place of <grammatical-info> is free.
        if (rev.getGrammaticalInfo().isPresent()) {
            writeGrammaticalInfo(rev.getGrammaticalInfo().get());
        }
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    /**
     * Write the {@code <main>} of a reversal.
     *
     * {@code reversal-main} nests {@code <main>} inside {@code <main>}; writing a
     * whole {@code <reversal>} element there instead produced a document this very
     * package could not read back.
     */
    private void writeReversalMain(LiftReversal main) throws Exception {
        if (main == null) return;
        out.writeStartElement(LiftVocabulary.MAIN_LOCAL_NAME);
        MultiTextWriters.writeMultiText(out, main.getForms());
        writeReversalMain(main.getMain());
        if (main.getGrammaticalInfo().isPresent()) {
            writeGrammaticalInfo(main.getGrammaticalInfo().get());
        }
        out.writeEndElement();
    }

    private void writeEtymology(LiftEtymology e) throws Exception {
        out.writeStartElement(LiftVocabulary.ETYMOLOGY_LOCAL_NAME);
        if (e.getType() != null) {
            out.writeAttribute(
                LiftVocabulary.TYPE_ATTRIBUTE,
                e.getType().getId()
            );
        }
        // etymology-content makes @source required, so write it even when empty:
        // omitting it produces a document this package cannot read back.
        out.writeAttribute(
            LiftVocabulary.SOURCE_ATTRIBUTE,
            e.getSource() == null ? "" : e.getSource()
        );
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(out, e);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(out, e, version);

        MultiTextWriters.writeMultiText(out, e.getForms());
        MultiTextWriters.writeMultiText(
            out,
            LiftVocabulary.GLOSS_LOCAL_NAME,
            e.getGlosses()
        );

        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeSense(LiftSense sense) throws Exception {
        writeSense(sense, LiftVocabulary.SENSE_LOCAL_NAME);
    }

    /** The stub of an entry referred to from an extract: its LIFT id, forms, senses' ids and glosses. */
    private void writeStub(LiftEntry entry) throws Exception {
        out.writeStartElement(LiftVocabulary.ENTRY_LOCAL_NAME);
        AbstractPropertyWriters.writeAbstractIdentifiable(out, entry);
        out.writeStartElement(LiftVocabulary.LEXICAL_UNIT_LOCAL_NAME);
        MultiTextWriters.writeMultiText(out, entry.getForms());
        out.writeEndElement();
        for (LiftSense sense : entry.getSenses()) {
            writeStubSense(sense, LiftVocabulary.SENSE_LOCAL_NAME);
        }
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeStubSense(LiftSense sense, String elementName) throws Exception {
        out.writeStartElement(elementName);
        AbstractPropertyWriters.writeAbstractIdentifiable(out, sense);
        MultiTextWriters.writeMultiText(out, LiftVocabulary.GLOSS_LOCAL_NAME, sense.getGlosses());
        for (LiftSense sub : sense.getSenses()) {
            writeStubSense(sub, LiftVocabulary.SUBSENSE_LOCAL_NAME);
        }
        out.writeEndElement();
    }

    /**
     * @param elementName {@code sense} at the top level, {@code subsense} when nested:
     *        {@code sense-content} has no nested {@code <sense>}.
     */
    private void writeSense(LiftSense sense, String elementName) throws Exception {
        out.writeStartElement(elementName);
        if (sense.getOrder().isPresent()) {
            out.writeAttribute(
                LiftVocabulary.ORDER_ATTRIBUTE,
                sense.getOrder().get().toString()
            );
        }
        AbstractPropertyWriters.writeAbstractIdentifiable(out, sense);
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(out, sense);
        AbstractPropertyWriters.writeAbstractNotable(out, sense, version);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(out, sense, version);

        MultiTextWriters.writeMultiText(
            out,
            LiftVocabulary.GLOSS_LOCAL_NAME,
            sense.getGlosses()
        );

        if (!sense.getDefinition().isEmpty()) {
            out.writeStartElement(LiftVocabulary.DEFINITION_LOCAL_NAME);
            MultiTextWriters.writeMultiText(out, sense.getDefinition());
            out.writeEndElement();
        }

        if (sense.getGrammaticalInfo().isPresent()) {
            writeGrammaticalInfo(sense.getGrammaticalInfo().get());
        }

        sense.getRelations().forEach(unchecked(this::writeRelation));
        sense.getExamples().forEach(unchecked(this::writeExample));
        sense.getIllustrations().forEach(unchecked(this::writeIllustration));
        sense.getReversals().forEach(unchecked(this::writeReversal));
        sense.getSenses().forEach(
            unchecked(sub -> writeSense(sub, LiftVocabulary.SUBSENSE_LOCAL_NAME))
        );

        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeGrammaticalInfo(GrammaticalInfo gi) throws Exception {
        out.writeStartElement(LiftVocabulary.GRAM_INFO_LOCAL_NAME);
        out.writeAttribute(LiftVocabulary.VALUE_ATTRIBUTE, gi.getGramInfoValue().getId());
        gi.getTraits().forEach(unchecked(this::writeTrait));
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeExample(LiftExample ex) throws Exception {
        out.writeStartElement(LiftVocabulary.EXAMPLE_LOCAL_NAME);
        if (ex.getSource().isPresent()) {
            String s = ex.getSource().get();
            if (s != null && !s.isBlank()) {
                out.writeAttribute(LiftVocabulary.SOURCE_ATTRIBUTE, s);
            }
        }
        AbstractPropertyWriters.writeAbstractExtensibleWithoutField(out, ex);
        AbstractPropertyWriters.writeAbstractNotable(out, ex, version);
        AbstractPropertyWriters.writeAbstractExtensibleWithField(out, ex, version);

        MultiTextWriters.writeMultiText(out, ex.getExample());

        // Translations are held in a map: sort them by type so that the output is stable.
        new java.util.TreeMap<String, java.util.Map.Entry<Feature, MultiText>>(
            ex.getTranslations().entrySet().stream().collect(java.util.stream.Collectors.toMap(
                t -> t.getKey().getId(), t -> t))
        ).values().forEach(
            unchecked(t -> { Feature type = t.getKey(); MultiText mt = t.getValue();
                out.writeStartElement(LiftVocabulary.TRANSLATION_LOCAL_NAME);
                out.writeAttribute(LiftVocabulary.TYPE_ATTRIBUTE, type.getId());
                MultiTextWriters.writeMultiText(out, mt);
                out.writeEndElement();
            })
        );
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeIllustration(LiftIllustration il) throws Exception {
        out.writeStartElement(LiftVocabulary.ILLUSTRATION_LOCAL_NAME);
        if (il.getHref() != null) {
            out.writeAttribute(LiftVocabulary.HREF_ATTRIBUTE, il.getHref());
        }
        writeUrlRefLabel(il.getLabel());
        out.writeEndElement();
        out.writeCharacters(NEW_LINE);
    }

    private void writeTrait(LiftTrait t) throws Exception {
        AbstractPropertyWriters.writeTrait(out, t);
        out.writeCharacters(NEW_LINE);
    }

    /**
     * The {@code @ref} of a variant or relation.
     *
     * {@code @ref} is required by the schema, so prefer the resolved target's id and
     * fall back to the raw reference read from the document rather than omitting the
     * attribute. Returns empty only when nothing at all is known.
     */
    private static java.util.Optional<String> refAttribute(
        fr.cnrs.lacito.liftapi.model.AbstractIdentifiable target,
        String rawRefId
    ) {
        if (target != null && target.getId().isPresent()) {
            return target.getId();
        }
        if (rawRefId != null && !rawRefId.isBlank()) {
            return java.util.Optional.of(rawRefId);
        }
        return java.util.Optional.empty();
    }

    // Helper for unchecked exceptions in lambdas
    private static <T> java.util.function.Consumer<T> unchecked(
        ThrowingConsumer<T> f
    ) {
        return t -> {
            try {
                f.accept(t);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        };
    }


    @FunctionalInterface
    interface ThrowingConsumer<T> {
        void accept(T t) throws Exception;
    }

}
