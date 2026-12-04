package fr.cnrs.lacito.liftapi.cli;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.LoadDiagnostic;
import fr.cnrs.lacito.liftapi.LoadOptions;
import fr.cnrs.lacito.liftapi.check.Finding;
import fr.cnrs.lacito.liftapi.check.FormSource;
import fr.cnrs.lacito.liftapi.check.NaturalKey;
import fr.cnrs.lacito.liftapi.check.NaturalKeyCheck;
import fr.cnrs.lacito.liftapi.check.NaturalKeyDuplicate;
import fr.cnrs.lacito.liftapi.check.NaturalKeyOptions;
import fr.cnrs.lacito.liftapi.check.Severity;
import fr.cnrs.lacito.liftapi.check.TextNormalization;
import java.io.File;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/**
 * {@code lift-api check <file>}: everything reported about a dictionary, on the standard
 * output: what the reader noticed while loading it (as {@code info} prints it), then the
 * entries and senses that share a natural key.
 */
@Command(name = "check",
    description = {
        "Print what the reader noticed while loading a LIFT dictionary (as info does), then the natural keys"
            + " that are not unique: senses sharing (form, gloss) or (form, part of speech, gloss),"
            + " homographs without distinct homograph numbers.",
        "Exit codes: 0 nothing found at the severity printed; 1 cannot be read; 2 bad command line or"
            + " unknown language; 3 saving it would lose part of the file; 4 natural-key duplicates found."},
    footer = {
        "",
        "Examples:",
        "  lift-api check dict.lift",
        "  lift-api check --key form-pos-gloss --meta-lang fr dict.lift",
        "  lift-api check --no-load-diagnostics --format tsv dict.lift > duplicates.tsv"})
final class CheckCommand implements Callable<Integer> {

    static final int EXIT_DUPLICATES = 4;

    @Spec
    private CommandSpec spec;

    @Parameters(index = "0", arity = "1", description = "Path to a LIFT dictionary")
    private File dictionaryFile;

    @Option(names = "--key", paramLabel = "<key>", converter = KeyConverter.class,
        description = "A natural key to check: form-gloss, form-pos-gloss or form-homograph; repeatable"
            + " (default: form-gloss and form-homograph).")
    private List<NaturalKey> keys = new ArrayList<>();

    @Option(names = "--form-source", paramLabel = "<source>", converter = FormSourceConverter.class,
        description = "The form of an entry: citation-or-lexical-unit (default: the citation form where there"
            + " is one, else the lexical unit), lexical-unit, or citation.")
    private FormSource formSource = FormSource.CITATION_OR_LEXICAL_UNIT;

    @Option(names = "--object-lang", paramLabel = "<lang>", split = ",",
        description = "Check the forms in this object language only; repeatable (default: all).")
    private List<String> objectLanguages = new ArrayList<>();

    @Option(names = "--meta-lang", paramLabel = "<lang>", split = ",",
        description = "Check the glosses in this meta language only; repeatable (default: all).")
    private List<String> metaLanguages = new ArrayList<>();

    @Option(names = "--normalize", paramLabel = "<how>", converter = NormalizationConverter.class,
        description = "How texts are compared: default (Unicode NFC, white space trimmed and collapsed),"
            + " exact, or ignore-case.")
    private TextNormalization normalization = TextNormalization.WHITESPACE_NFC;

    @Option(names = "--min-severity", paramLabel = "<severity>", converter = SeverityConverter.class,
        description = "Print only what is at least this serious: info (default), warning or error.")
    private Severity minSeverity = Severity.INFO;

    @Option(names = "--no-load-diagnostics", description = "Do not print what the reader noticed while loading the file.")
    private boolean noLoadDiagnostics;

    @Option(names = "--format", paramLabel = "<format>", converter = FormatConverter.class,
        description = "text (default): one line each; tsv: a header row, then a row per entry or sense"
            + " of each duplicate and per load diagnostic.")
    private Format format = Format.TEXT;

    @Option(names = "--strict", description = "Fail on the first problem that saving the dictionary would lose.")
    private boolean strict;

    enum Format { TEXT, TSV }

    @Override
    public Integer call() {
        LiftDictionary dictionary = Main.load(spec, dictionaryFile, LoadOptions.defaults().withStrict(strict));
        NaturalKeyOptions options = NaturalKeyOptions.DEFAULT
            .withFormSource(formSource)
            .withObjectLanguages(new HashSet<>(objectLanguages))
            .withMetaLanguages(new HashSet<>(metaLanguages))
            .withNormalization(normalization);
        if (!keys.isEmpty()) {
            options = options.withKeys(EnumSet.copyOf(keys));
        }
        List<NaturalKeyDuplicate> duplicates;
        try {
            duplicates = NaturalKeyCheck.find(dictionary, options);
        } catch (IllegalArgumentException e) {
            throw new CommandLine.ParameterException(spec.commandLine(), e.getMessage());
        }
        List<Finding> findings = new ArrayList<>();
        if (!noLoadDiagnostics) {
            findings.addAll(dictionary.getLoadDiagnostics());
        }
        findings.addAll(duplicates);
        findings.removeIf(f -> f.severity().compareTo(minSeverity) < 0);

        PrintWriter out = spec.commandLine().getOut();
        Path main = dictionaryFile.getAbsoluteFile().toPath();
        if (format == Format.TSV) {
            FindingPrinter.writeTsvHeader(out);
        }
        for (Finding f : findings) {
            if (format == Format.TSV) {
                FindingPrinter.writeTsv(out, f);
            } else {
                out.println(FindingPrinter.describe(f, main));
            }
        }
        out.flush();

        // The exit code says what was printed.
        boolean losesData = findings.stream().anyMatch(f -> f instanceof LoadDiagnostic && f.losesDataOnSave())
            || (!noLoadDiagnostics && minSeverity.compareTo(Severity.WARNING) <= 0 && dictionary.losesDataOnSave());
        if (losesData) return InfoCommand.EXIT_DATA_NOT_SAVED;
        if (findings.stream().anyMatch(f -> f instanceof NaturalKeyDuplicate)) return EXIT_DUPLICATES;
        return 0;
    }

    /** Converts a lower-case, hyphenated name of a table, as the command line spells it. */
    private abstract static class NameConverter<T> implements ITypeConverter<T> {
        private final Map<String, T> names;

        NameConverter(Map<String, T> names) {
            this.names = names;
        }

        @Override
        public T convert(String value) {
            T t = names.get(value.toLowerCase(Locale.ROOT));
            if (t == null) {
                throw new CommandLine.TypeConversionException(
                    "'" + value + "' is not one of " + String.join(", ", new LinkedHashSet<>(names.keySet())));
            }
            return t;
        }
    }

    static final class KeyConverter extends NameConverter<NaturalKey> {
        KeyConverter() {
            super(Map.of("form-gloss", NaturalKey.FORM_GLOSS, "form-pos-gloss", NaturalKey.FORM_POS_GLOSS,
                "form-homograph", NaturalKey.FORM_HOMOGRAPH_NUMBER, "form-homograph-number", NaturalKey.FORM_HOMOGRAPH_NUMBER));
        }
    }

    static final class FormSourceConverter extends NameConverter<FormSource> {
        FormSourceConverter() {
            super(Map.of("lexical-unit", FormSource.LEXICAL_UNIT, "citation", FormSource.CITATION,
                "citation-or-lexical-unit", FormSource.CITATION_OR_LEXICAL_UNIT));
        }
    }

    static final class NormalizationConverter extends NameConverter<TextNormalization> {
        NormalizationConverter() {
            super(Map.of("default", TextNormalization.WHITESPACE_NFC, "exact", TextNormalization.EXACT,
                "ignore-case", TextNormalization.IGNORE_CASE));
        }
    }

    static final class SeverityConverter extends NameConverter<Severity> {
        SeverityConverter() {
            super(Map.of("info", Severity.INFO, "warning", Severity.WARNING, "error", Severity.ERROR));
        }
    }

    static final class FormatConverter extends NameConverter<Format> {
        FormatConverter() {
            super(Map.of("text", Format.TEXT, "tsv", Format.TSV));
        }
    }
}
