package fr.cnrs.lacito.liftapi.cli;

import fr.cnrs.lacito.liftapi.LoadDiagnostic;
import fr.cnrs.lacito.liftapi.check.EntryKeyDuplicate;
import fr.cnrs.lacito.liftapi.check.EntryMember;
import fr.cnrs.lacito.liftapi.check.Finding;
import fr.cnrs.lacito.liftapi.check.SenseKeyDuplicate;
import fr.cnrs.lacito.liftapi.check.SenseMember;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/// How the commands print [Finding]s: one line of text each, or rows of TSV.
final class FindingPrinter {

    private FindingPrinter() {}

    /// "warning: message (12 times) [ranges file]": the occurrences and the file only for a
    /// load diagnostic, the file only when it is not the dictionary's.
    static String describe(Finding f, Path main) {
        StringBuilder sb = new StringBuilder(f.severity().name().toLowerCase(Locale.ROOT))
            .append(": ").append(f.message());
        if (f instanceof LoadDiagnostic d) {
            if (d.occurrences() > 1) {
                sb.append(" (").append(d.occurrences()).append(" times)");
            }
            d.getFile().filter(file -> !file.equals(main)).ifPresent(file -> sb.append(" [").append(file.getFileName()).append(']'));
        }
        return sb.toString();
    }

    static final List<String> TSV_COLUMNS = List.of(
        "code", "severity", "subject", "object_language", "form", "meta_language", "gloss",
        "part_of_speech", "entry_id", "homograph_number", "form_source", "sense_id",
        "raw_form", "raw_gloss", "line", "message");

    /// The header row of [#writeTsv].
    static void writeTsvHeader(PrintWriter out) {
        out.println(String.join("\t", TSV_COLUMNS));
    }

    /// One row per entry or sense of a natural-key duplicate, one row for any other
    /// finding; the columns that do not apply are empty.
    static void writeTsv(PrintWriter out, Finding f) {
        switch (f) {
            case SenseKeyDuplicate d -> {
                for (SenseMember m : d.members()) {
                    row(out, f, d.objectLanguage(), d.form(), d.metaLanguage(), d.gloss(),
                        m.partOfSpeechId().orElse(""), m.entry(), m.senseId().orElse(""), m.gloss(), "");
                }
            }
            case EntryKeyDuplicate d -> {
                for (EntryMember m : d.members()) {
                    row(out, f, d.objectLanguage(), d.form(), "", "", "", m, "", "", "");
                }
            }
            case LoadDiagnostic d -> row(out, f, "", "", "", "", "", null, "", "", d.line() > 0 ? Integer.toString(d.line()) : "");
            default -> row(out, f, "", "", "", "", "", null, "", "", "");
        }
    }

    private static void row(PrintWriter out, Finding f, String objectLanguage, String form, String metaLanguage,
            String gloss, String pos, EntryMember entry, String senseId, String rawGloss, String line) {
        List<String> cells = List.of(
            f.code(), f.severity().name().toLowerCase(Locale.ROOT), f.subject() == null ? "" : f.subject(),
            objectLanguage, form, metaLanguage, gloss, pos,
            entry == null ? "" : entry.entryId().orElse(""),
            entry == null ? "" : entry.homographNumber().map(String::valueOf).orElse(""),
            entry == null ? "" : entry.formTakenFrom().name().toLowerCase(Locale.ROOT).replace('_', '-'),
            senseId,
            entry == null ? "" : entry.form(),
            rawGloss, line, f.message());
        out.println(String.join("\t", cells.stream().map(FindingPrinter::cell).toList()));
    }

    /// A TSV cell: no tab, no line break.
    private static String cell(String s) {
        return s.replaceAll("[\\t\\r\\n]+", " ");
    }
}
