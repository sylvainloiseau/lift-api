package fr.cnrs.lacito.liftapi.cli;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.LoadOptions;
import fr.cnrs.lacito.liftapi.WrittingLiftDocumentException;
import fr.cnrs.lacito.liftapi.check.HomographCheck;
import fr.cnrs.lacito.liftapi.check.HomographOptions;
import fr.cnrs.lacito.liftapi.check.HomographRenumbering;
import fr.cnrs.lacito.liftapi.check.RenumberingStrategy;
import fr.cnrs.lacito.liftapi.check.TextNormalization;
import java.io.File;
import java.io.PrintWriter;
import java.util.List;
import java.util.concurrent.Callable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/**
 * {@code lift-api renumber-homographs <file>}: sets the homograph numbers so that
 * {@code check} finds nothing wrong with them, and writes the dictionary; lists the numbers
 * changed on the standard output.
 */
@Command(name = "renumber-homographs",
    description = {
        "Number the homographs of a LIFT dictionary 1..n in each set of n entries with the same headword"
            + " (citation form, else lexical unit) in the homograph language, take the number away from an"
            + " entry whose headword is unique, and write the dictionary. Prints the numbers changed.",
        "The homograph language (--homograph-lang) must be given when the dictionary has several object"
            + " languages. A dictionary that saving would not write back whole (see check) is not saved,"
            + " unless --force.",
        "Exit codes: 0 done, or nothing to change; 1 cannot be read or written; 2 bad command line;"
            + " 3 not saved: saving would lose part of the file; 4 with --dry-run, numbers to change."},
    footer = {
        "",
        "Examples:",
        "  lift-api renumber-homographs --dry-run dict.lift",
        "  lift-api renumber-homographs --homograph-lang oc-FR-fonipa -o renumbered.lift dict.lift",
        "  lift-api renumber-homographs --strategy preserve-order --in-place dict.lift"})
final class RenumberHomographsCommand implements Callable<Integer> {

    @Spec
    private CommandSpec spec;

    @Parameters(index = "0", arity = "1", description = "Path to a LIFT dictionary")
    private File dictionaryFile;

    @Option(names = {"-o", "--output"}, paramLabel = "<file>", description = "Where to write the dictionary renumbered.")
    private File output;

    @Option(names = "--in-place", description = "Write the dictionary renumbered over the file read.")
    private boolean inPlace;

    @Option(names = "--dry-run", description = "Print the numbers to change, write nothing.")
    private boolean dryRun;

    @Option(names = "--force", description = "Save even if saving loses part of the file read.")
    private boolean force;

    @Option(names = "--homograph-lang", paramLabel = "<lang>",
        description = "The object language whose forms make the homographs; required when the dictionary"
            + " has several object languages.")
    private String homographLanguage;

    @Option(names = "--homograph-morph-markers",
        description = "Add the leading and trailing symbols of the entry's morph type (FLEx: -ka, ka-) to its"
            + " headword, so that a suffix and a stem are not homographs.")
    private boolean homographMorphMarkers;

    @Option(names = "--normalize", paramLabel = "<how>", converter = CheckCommand.NormalizationConverter.class,
        description = "How headwords are compared: default (Unicode NFC, white space trimmed and collapsed),"
            + " exact, or ignore-case.")
    private TextNormalization normalization = TextNormalization.WHITESPACE_NFC;

    @Option(names = "--strategy", paramLabel = "<strategy>", converter = CheckCommand.StrategyConverter.class,
        description = "minimal-change (default): keep every number that can be kept; preserve-order: keep the"
            + " order the numbers give, renumbering 1..n.")
    private RenumberingStrategy strategy = RenumberingStrategy.MINIMAL_CHANGE;

    @Option(names = "--format", paramLabel = "<format>", converter = CheckCommand.FormatConverter.class,
        description = "text (default): one line per number changed; tsv: a header row, then a row each.")
    private CheckCommand.Format format = CheckCommand.Format.TEXT;

    static final List<String> TSV_COLUMNS = List.of("entry_id", "language", "form", "old_number", "new_number");

    @Override
    public Integer call() {
        if (!dryRun && (output == null) == !inPlace) {
            throw new CommandLine.ParameterException(spec.commandLine(),
                "Give one of -o/--output and --in-place, or --dry-run");
        }
        LiftDictionary dictionary = Main.load(spec, dictionaryFile, LoadOptions.defaults());
        HomographOptions options = CheckCommand.homographOptions(spec, dictionary, homographLanguage,
            homographMorphMarkers, normalization).withRenumbering(strategy);
        List<HomographRenumbering> changes = dryRun
            ? HomographCheck.suggestNumbers(dictionary, options)
            : dictionary.renumberHomographs(options);

        PrintWriter out = spec.commandLine().getOut();
        if (format == CheckCommand.Format.TSV) {
            out.println(String.join("\t", TSV_COLUMNS));
        }
        for (HomographRenumbering c : changes) {
            if (format == CheckCommand.Format.TSV) {
                out.println(String.join("\t", List.of(c.label(), c.language(), c.form(),
                    c.oldNumber().map(String::valueOf).orElse(""), c.newNumber().map(String::valueOf).orElse(""))
                    .stream().map(FindingPrinter::cell).toList()));
            } else {
                out.println(c);
            }
        }
        out.flush();

        if (dryRun) {
            return changes.isEmpty() ? 0 : CheckCommand.EXIT_FINDINGS;
        }
        if (changes.isEmpty()) {
            return 0;
        }
        if (dictionary.losesDataOnSave() && !force) {
            spec.commandLine().getErr().println("Not saved: saving would lose part of " + dictionaryFile
                + " (see lift-api check); use --force to save anyway.");
            return InfoCommand.EXIT_DATA_NOT_SAVED;
        }
        File target = inPlace ? dictionaryFile : output;
        try {
            dictionary.save(target);
        } catch (WrittingLiftDocumentException e) {
            throw new CommandLine.ExecutionException(spec.commandLine(), "Cannot write " + target + ": " + e.getMessage(), e);
        }
        return 0;
    }
}
