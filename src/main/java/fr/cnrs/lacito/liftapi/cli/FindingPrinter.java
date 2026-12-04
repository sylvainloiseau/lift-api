package fr.cnrs.lacito.liftapi.cli;

import fr.cnrs.lacito.liftapi.LoadDiagnostic;
import fr.cnrs.lacito.liftapi.check.EntryMember;
import fr.cnrs.lacito.liftapi.check.Finding;
import fr.cnrs.lacito.liftapi.check.HomographFormMissing;
import fr.cnrs.lacito.liftapi.check.HomographNumberingIssue;
import fr.cnrs.lacito.liftapi.check.SenseKeyDuplicate;
import fr.cnrs.lacito.liftapi.check.SenseMember;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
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
        "raw_form", "raw_gloss", "concerned", "suggested_number", "line", "message");

    /// The header row of [#writeTsv].
    static void writeTsvHeader(PrintWriter out) {
        out.println(String.join("\t", TSV_COLUMNS));
    }

    /// One row per sense of a natural-key duplicate, per entry of a homograph set (the
    /// whole set, `concerned` saying which have the problem) or of the entries without a
    /// form in the homograph language; one row for any other finding. The columns that do
    /// not apply are empty.
    static void writeTsv(PrintWriter out, Finding f) {
        switch (f) {
            case SenseKeyDuplicate d -> {
                for (SenseMember m : d.members()) {
                    row(out, f, new Row(d.objectLanguage(), d.form(), d.metaLanguage(), d.gloss(),
                        m.partOfSpeechId().orElse(""), m.entry(), "", m.senseId().orElse(""), m.gloss(), "", "", ""));
                }
            }
            case HomographNumberingIssue d -> {
                for (EntryMember m : d.set()) {
                    row(out, f, new Row(d.language(), d.form(), "", "", "", m, "", "", "",
                        d.concerned().contains(m) ? "yes" : "no",
                        d.suggestedNumber(m).map(String::valueOf).orElse(""), ""));
                }
            }
            case HomographFormMissing d -> {
                for (LiftEntry e : d.entries()) {
                    row(out, f, new Row(d.language(), "", "", "", "", null, e.getId().orElse(""), "", "", "", "",
                        ""));
                }
            }
            case LoadDiagnostic d -> row(out, f, Row.EMPTY.withLine(d.line() > 0 ? Integer.toString(d.line()) : ""));
            default -> row(out, f, Row.EMPTY);
        }
    }

    /// The cells of a row that depend on the kind of finding.
    private record Row(String objectLanguage, String form, String metaLanguage, String gloss, String pos,
            EntryMember entry, String entryId, String senseId, String rawGloss, String concerned,
            String suggestedNumber, String line) {
        static final Row EMPTY = new Row("", "", "", "", "", null, "", "", "", "", "", "");

        Row withLine(String line) {
            return new Row(objectLanguage, form, metaLanguage, gloss, pos, entry, entryId, senseId, rawGloss,
                concerned, suggestedNumber, line);
        }
    }

    private static void row(PrintWriter out, Finding f, Row r) {
        EntryMember entry = r.entry();
        List<String> cells = List.of(
            f.code(), f.severity().name().toLowerCase(Locale.ROOT), f.subject() == null ? "" : f.subject(),
            r.objectLanguage(), r.form(), r.metaLanguage(), r.gloss(), r.pos(),
            entry == null ? r.entryId() : entry.entryId().orElse(""),
            entry == null ? "" : entry.homographNumber().map(String::valueOf).orElse(""),
            entry == null ? "" : entry.formTakenFrom().name().toLowerCase(Locale.ROOT).replace('_', '-'),
            r.senseId(),
            entry == null ? "" : entry.form(),
            r.rawGloss(), r.concerned(), r.suggestedNumber(), r.line(), f.message());
        out.println(String.join("\t", cells.stream().map(FindingPrinter::cell).toList()));
    }

    /// A TSV cell: no tab, no line break.
    static String cell(String s) {
        return s.replaceAll("[\\t\\r\\n]+", " ");
    }
}
