package fr.cnrs.lacito.liftapi.cli;

import static org.junit.jupiter.api.Assertions.*;

import fr.cnrs.lacito.liftapi.Utils;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The command line. */
class MainTest {

    record Run(int exit, String out, String err) {}

    static Run run(String... args) {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        int exit = Main.execute(args, new PrintWriter(out, true), new PrintWriter(err, true));
        return new Run(exit, out.toString(), err.toString());
    }

    static String sample() {
        return Utils.resourceFile("lift/latex-sample.lift").toString();
    }

    @Test
    void aFileAloneStillPrintsTheLanguages() {
        Run r = run(sample());
        // The sample has the corpus' FLEx header, which declares a range element and two
        // definitions twice: read, but saving would not keep the duplicates.
        assertEquals(3, r.exit(), r.err());
        assertTrue(r.err().contains("declared twice"), r.err());
        assertTrue(r.out().contains("Entries: 11"));
        assertTrue(r.out().contains("Object languages: oc-FR-fonipa"));
        assertEquals(r.out(), run("info", sample()).out());
    }

    @Test
    void infoPrintsTheLoadDiagnosticsAndSaysWhenSavingWouldLoseData(@TempDir Path dir) throws Exception {
        Path lift = dir.resolve("d.lift");
        Files.writeString(lift, """
            <lift version="0.15" producer="p">
            <entry id="a"><custom/></entry>
            <entry id="b"><custom/></entry>
            </lift>
            """);
        Run r = run("info", lift.toString());
        assertEquals(3, r.exit(), r.err());
        assertTrue(r.out().contains("Entries: 2"), r.out());
        assertTrue(r.err().contains("warning: The element <custom> (line 2)") && r.err().contains("(2 times)"), r.err());

        Run strict = run("info", "--strict", lift.toString());
        assertEquals(1, strict.exit(), strict.err());
        assertTrue(strict.err().contains("custom"), strict.err());
    }

    @Test
    void infoRefusesADocumentThatIsNotLift(@TempDir Path dir) throws Exception {
        Path html = dir.resolve("page.lift");
        Files.writeString(html, "<html><body/></html>");
        Run r = run(html.toString());
        assertEquals(1, r.exit(), r.err());
        assertTrue(r.err().contains("not a LIFT document"), r.err());
        assertEquals("", r.out());
    }

    @Test
    void latexWithOptionsOnly(@TempDir Path dir) throws Exception {
        Path tex = dir.resolve("d.tex");
        Run r = run("latex", sample(), "--title", "Mon lexique", "--no-thematic-dictionary",
            "--language", "fr=french", "--language", "oc-FR-fonipa=occitan", "--sort-language", "fr", "-o", tex.toString());
        assertEquals(0, r.exit(), r.err());
        String s = Files.readString(tex);
        assertTrue(s.contains("\\title{Mon lexique}"));
        assertFalse(s.contains("Thematic dictionary"));
        assertTrue(s.contains("\\setotherlanguage{occitan}"));
    }

    @Test
    void theCommandLineOverridesTheSettingsFile(@TempDir Path dir) throws Exception {
        Path json = dir.resolve("s.json");
        Files.writeString(json, "{\"title\": \"From the file\", \"author\": \"Me\", \"languages\": {\"fr\": \"french\", \"oc-FR-fonipa\": \"occitan\"}}");
        Path tex = dir.resolve("d.tex");
        assertEquals(0, run("latex", sample(), "--config", json.toString(), "-o", tex.toString()).exit());
        assertTrue(Files.readString(tex).contains("\\title{From the file}\\author{Me}"));

        assertEquals(0, run("latex", sample(), "--config", json.toString(), "--title", "From the options",
            "--language", "oc-FR-fonipa=french", "-o", tex.toString()).exit());
        String s = Files.readString(tex);
        assertTrue(s.contains("\\title{From the options}\\author{Me}"));
        assertFalse(s.contains("occitan"), "one language changed, the others kept");
        assertTrue(s.contains("\\setotherlanguage{french}"));
    }

    @Test
    void suggestAndWriteConfig(@TempDir Path dir) throws Exception {
        Path json = dir.resolve("s.json");
        Run r = run("latex", sample(), "--suggest", "--write-config", json.toString());
        assertEquals(0, r.exit(), r.err());
        String s = Files.readString(json);
        assertTrue(s.contains("\"oc-FR-fonipa\" : \"occitan\""), s);
        assertTrue(s.contains("\"sortLanguage\" : \"fr\""), s);
        try (var files = Files.list(dir)) {
            assertEquals(1, files.count(), "no export");
        }
    }

    @Test
    void aSampleToStandardOutput() {
        Run r = run("latex", sample(), "--sample", "1", "--sort-language", "fr");
        assertEquals(0, r.exit(), r.err());
        assertTrue(r.out().contains("\\entry{agyj}"));
        assertFalse(r.out().contains("\\entry{pir}"));
    }

    @Test
    void theExitCodes(@TempDir Path dir) throws Exception {
        Path bad = dir.resolve("bad.json");
        Files.writeString(bad, "{\"makeFigures\": true}");
        Run usage = run("latex", sample(), "--config", bad.toString());
        assertEquals(2, usage.exit());
        assertTrue(usage.err().contains("did you mean makeFigure?"), usage.err());

        assertEquals(2, run("latex", sample(), "--no-such-option").exit());
        assertEquals(2, run("latex", sample(), "--pdf").exit(), "--pdf needs -o");

        Run strict = run("latex", sample(), "--strict", "-o", dir.resolve("d.tex").toString());
        assertEquals(3, strict.exit(), "the languages are not mapped: warnings");
        assertTrue(strict.err().contains("warning: "));
        assertFalse(Files.exists(dir.resolve("d.tex")), "nothing written");

        assertEquals(1, run("latex", dir.resolve("missing.lift").toString()).exit());
    }

    @Test
    void aCustomStylesheetFromTheOptionsOverridesTheSettingsFile(@TempDir Path dir) throws Exception {
        String head = "<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">";
        Files.writeString(dir.resolve("a.xsl"), head + "<xsl:param name=\"title\" select=\"'A'\"/></xsl:stylesheet>");
        Files.writeString(dir.resolve("b.xsl"), head + "<xsl:param name=\"title\" select=\"'B'\"/></xsl:stylesheet>");
        Files.writeString(dir.resolve("s.json"), "{\"customStylesheet\": \"a.xsl\"}");
        Path tex = dir.resolve("d.tex");
        assertEquals(0, run("latex", sample(), "--config", dir.resolve("s.json").toString(), "-o", tex.toString()).exit());
        assertTrue(Files.readString(tex).contains("\\title{A}"));
        assertEquals(0, run("latex", sample(), "--config", dir.resolve("s.json").toString(),
            "--stylesheet", dir.resolve("b.xsl").toString(), "-o", tex.toString()).exit());
        assertTrue(Files.readString(tex).contains("\\title{B}"));
    }

    @Test
    void writeAStartingStylesheetAndCopyTheBundledOnes(@TempDir Path dir) throws Exception {
        Run r = run("latex", "--write-stylesheet", dir.resolve("custom.xsl").toString(),
            "--copy-stylesheets", dir.resolve("xsl").toString());
        assertEquals(0, r.exit(), r.err());
        assertTrue(Files.readString(dir.resolve("custom.xsl")).contains("disabled:template"));
        assertTrue(Files.exists(dir.resolve("xsl/lift2latex.xsl")));
        assertTrue(Files.exists(dir.resolve("xsl/latex.xsl")));
        assertTrue(Files.exists(dir.resolve("xsl/parameters.xsl")));
    }

    @Test
    void anInvalidStylesheetExitsWithOneAndNamesItsLine(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("bad.xsl"), "<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\">\n"
            + "<xsl:template match=\"/\">\n<xsl:value-of select=\"concat(\"/>\n</xsl:template>\n</xsl:stylesheet>\n");
        Run r = run("latex", sample(), "--stylesheet", dir.resolve("bad.xsl").toString(), "-o", dir.resolve("d.tex").toString());
        assertEquals(1, r.exit());
        assertTrue(r.err().contains("bad.xsl, line 3: "), r.err());
    }

    @Test
    void listEngines() {
        Run r = run("latex", "--list-engines");
        assertEquals(0, r.exit(), r.err());
    }

    static String duplicates() {
        return Utils.resourceFile("lift/tinyNaturalKeyDuplicates.lift").toString();
    }

    @Test
    void checkOnACleanFilePrintsNothing(@TempDir Path dir) throws Exception {
        Path lift = dir.resolve("d.lift");
        Files.writeString(lift, """
            <lift version="0.13" producer="p">
            <entry id="a"><lexical-unit><form lang="v"><text>ba</text></form></lexical-unit></entry>
            </lift>
            """);
        Run r = run("check", lift.toString());
        assertEquals(0, r.exit(), r.err());
        assertEquals("", r.out());
    }

    @Test
    void checkPrintsTheLoadDiagnosticsThenTheDuplicates() {
        Run r = run("check", "--form-source", "lexical-unit", duplicates());
        assertEquals(CheckCommand.EXIT_FINDINGS, r.exit(), r.err());
        String[] lines = r.out().split("\\R");
        assertTrue(lines[0].startsWith("info: "), r.out());
        java.util.List<String> warnings = java.util.Arrays.stream(lines).filter(l -> l.startsWith("warning: ")).toList();
        assertEquals(2, warnings.size(), r.out());
        assertTrue(warnings.get(0).contains("[v \"ba\" / fr \"chien\"] shared by 2 senses of 2 entries")
            && warnings.get(0).contains("parts of speech differ (N, V)"), warnings.get(0));
        assertTrue(warnings.get(1).contains("[v \"ba\" / fr \"loup\"] shared by 2 senses of the entry ba1 [homograph 1]")
            && warnings.get(1).contains("same part of speech (N)"), warnings.get(1));
    }

    @Test
    void checkOptions() {
        Run pos = run("check", "--no-load-diagnostics", "--key", "form-pos-gloss", duplicates());
        assertEquals(CheckCommand.EXIT_FINDINGS, pos.exit(), pos.err());
        assertEquals(1, pos.out().lines().count(), pos.out());
        assertTrue(pos.out().contains("loup"), pos.out());

        Run warnings = run("check", "--min-severity", "warning", "--key", "form-gloss",
            "--form-source", "lexical-unit", duplicates());
        assertEquals(2, warnings.out().lines().count(), warnings.out());

        Run none = run("check", "--min-severity", "error", duplicates());
        assertEquals(0, none.exit(), none.out());

        Run unknown = run("check", "--meta-lang", "xx", duplicates());
        assertEquals(2, unknown.exit(), unknown.err());
        assertTrue(unknown.err().contains("xx"), unknown.err());

        Run badKey = run("check", "--key", "form-homograph", duplicates());
        assertEquals(2, badKey.exit(), badKey.err());
    }

    @Test
    void checkWritesTsv() {
        Run r = run("check", "--no-load-diagnostics", "--format", "tsv", "--form-source", "lexical-unit", duplicates());
        assertEquals(CheckCommand.EXIT_FINDINGS, r.exit(), r.err());
        java.util.List<String> lines = r.out().lines().toList();
        assertEquals(String.join("\t", FindingPrinter.TSV_COLUMNS), lines.getFirst());
        // A row per sense: 2 + 2.
        assertEquals(1 + 4, lines.size(), r.out());
        String[] cells = lines.get(1).split("\t", -1);
        assertEquals(FindingPrinter.TSV_COLUMNS.size(), cells.length);
        assertEquals("DUPLICATE_FORM_GLOSS", cells[0]);
        assertEquals("ba1", cells[FindingPrinter.TSV_COLUMNS.indexOf("entry_id")]);
        assertEquals("ba1-s1", cells[FindingPrinter.TSV_COLUMNS.indexOf("sense_id")]);
        assertEquals("N", cells[FindingPrinter.TSV_COLUMNS.indexOf("part_of_speech")]);
    }

    /** Two object languages, v and w: a, b and c are homographs in v; a and d in w. */
    static Path homographs(Path dir) throws Exception {
        Path lift = dir.resolve("homographs.lift");
        Files.writeString(lift, """
            <lift version="0.13" producer="p">
            <entry id="a" order="1"><lexical-unit><form lang="v"><text>ba</text></form><form lang="w"><text>pa</text></form></lexical-unit></entry>
            <entry id="b" order="4"><lexical-unit><form lang="v"><text>ba</text></form></lexical-unit></entry>
            <entry id="c"><lexical-unit><form lang="v"><text>ba</text></form></lexical-unit></entry>
            <entry id="d"><lexical-unit><form lang="v"><text>bo</text></form><form lang="w"><text>pa</text></form></lexical-unit></entry>
            </lift>
            """);
        return lift;
    }

    @Test
    void checkNeedsTheHomographLanguageOfADictionaryWithSeveral(@TempDir Path dir) throws Exception {
        String lift = homographs(dir).toString();
        Run missing = run("check", lift);
        assertEquals(2, missing.exit(), missing.err());
        assertTrue(missing.err().contains("v, w") && missing.err().contains("--homograph-lang"), missing.err());
        Run unknown = run("check", "--homograph-lang", "fr", lift);
        assertEquals(2, unknown.exit(), unknown.err());
        Run none = run("check", "--no-homographs", lift);
        assertEquals(0, none.exit(), none.err());
        assertEquals("", none.out());
    }

    @Test
    void checkPrintsTheHomographIssues(@TempDir Path dir) throws Exception {
        String lift = homographs(dir).toString();
        Run v = run("check", "--homograph-lang", "v", lift);
        assertEquals(CheckCommand.EXIT_FINDINGS, v.exit(), v.err());
        java.util.List<String> lines = v.out().lines().toList();
        assertEquals(2, lines.size(), v.out());
        assertTrue(lines.get(0).startsWith("warning: Homographs [v \"ba\"], 3 entries: 1 has no number (c)"), lines.get(0));
        assertTrue(lines.get(0).contains("a 1, b 4, c -"), lines.get(0));
        assertTrue(lines.get(1).contains("number out of 1..3 (b)"), lines.get(1));

        Run w = run("check", "--homograph-lang", "w", lift);
        assertEquals(CheckCommand.EXIT_FINDINGS, w.exit(), w.err());
        assertTrue(w.out().contains("Homographs [w \"pa\"], 2 entries: 1 has no number (d)"), w.out());
        // b and c have no form in w: listed, as information.
        assertTrue(w.out().contains("info: 2 entries have no form in w"), w.out());

        Run tsv = run("check", "--homograph-lang", "v", "--format", "tsv", lift);
        java.util.List<String> rows = tsv.out().lines().toList();
        // A row per entry of the set, for each of the two issues.
        assertEquals(1 + 6, rows.size(), tsv.out());
        String[] c = rows.get(3).split("\t", -1);
        assertEquals(FindingPrinter.TSV_COLUMNS.size(), c.length);
        assertEquals("HOMOGRAPH_NUMBER_MISSING", c[0]);
        assertEquals("c", c[FindingPrinter.TSV_COLUMNS.indexOf("entry_id")]);
        assertEquals("yes", c[FindingPrinter.TSV_COLUMNS.indexOf("concerned")]);
        // b (4, out of range) takes 2, the first number free; c 3.
        assertEquals("3", c[FindingPrinter.TSV_COLUMNS.indexOf("suggested_number")]);
    }

    @Test
    void renumberHomographs(@TempDir Path dir) throws Exception {
        Path lift = homographs(dir);
        String original = Files.readString(lift);

        Run noTarget = run("renumber-homographs", "--homograph-lang", "v", lift.toString());
        assertEquals(2, noTarget.exit(), noTarget.err());
        Run noLanguage = run("renumber-homographs", "--dry-run", lift.toString());
        assertEquals(2, noLanguage.exit(), noLanguage.err());

        Run dry = run("renumber-homographs", "--dry-run", "--homograph-lang", "v", lift.toString());
        assertEquals(CheckCommand.EXIT_FINDINGS, dry.exit(), dry.err());
        assertEquals(java.util.List.of("b [v \"ba\"]: 4 -> 2", "c [v \"ba\"]: - -> 3"), dry.out().lines().toList());
        Run order = run("renumber-homographs", "--dry-run", "--strategy", "preserve-order", "--format", "tsv",
            "--homograph-lang", "v", lift.toString());
        assertEquals(java.util.List.of(String.join("\t", RenumberHomographsCommand.TSV_COLUMNS),
            "b\tv\tba\t4\t2", "c\tv\tba\t\t3"), order.out().lines().toList());
        assertEquals(original, Files.readString(lift));

        Path out = dir.resolve("out.lift");
        Run done = run("renumber-homographs", "--homograph-lang", "v", "-o", out.toString(), lift.toString());
        assertEquals(0, done.exit(), done.err());
        assertEquals(original, Files.readString(lift));
        Run checked = run("check", "--homograph-lang", "v", out.toString());
        assertEquals(0, checked.exit(), checked.out());
        Run again = run("renumber-homographs", "--homograph-lang", "v", "--in-place", out.toString());
        assertEquals(0, again.exit(), again.err());
        assertEquals("", again.out());
    }
}
