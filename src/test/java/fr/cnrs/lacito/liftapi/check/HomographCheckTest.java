package fr.cnrs.lacito.liftapi.check;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.Utils;
import fr.cnrs.lacito.liftapi.change.ChangeRecorder;
import fr.cnrs.lacito.liftapi.change.ModelChange;
import fr.cnrs.lacito.liftapi.model.LiftEntry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link HomographCheck}: the homograph numbers of the entries. */
class HomographCheckTest {

    @TempDir
    Path dir;

    private int files;

    /** A dictionary of this content (LIFT 0.13). */
    private LiftDictionary dictionary(String content) throws IOException {
        Path f = dir.resolve("d" + (files++) + ".lift");
        Files.writeString(f, "<lift version=\"0.13\" producer=\"test\">\n" + content + "\n</lift>\n");
        return Utils.loadDictionaryForTest(f.toFile());
    }

    /** An entry: id, homograph number (null for none), lexical unit in "v". */
    static String entry(String id, String order, String form) {
        return entry(id, order, "<lexical-unit><form lang=\"v\"><text>" + form + "</text></form></lexical-unit>", "");
    }

    static String entry(String id, String order, String forms, String more) {
        return "<entry id=\"" + id + "\"" + (order == null ? "" : " order=\"" + order + "\"") + ">"
            + forms + more + "</entry>";
    }

    private static List<String> ids(List<EntryMember> members) {
        return members.stream().map(EntryMember::label).toList();
    }

    private static List<HomographNumberingIssue> issues(List<HomographFinding> found) {
        return found.stream().filter(HomographNumberingIssue.class::isInstance).map(HomographNumberingIssue.class::cast).toList();
    }

    @Test
    void rightNumbersGiveNothing() throws IOException {
        LiftDictionary d = dictionary(
            entry("a1", "2", "ba") + entry("a2", "1", "ba") + entry("a3", "3", "ba") + entry("b", null, "bo"));
        assertEquals(List.of(), d.findHomographNumberingIssues());
    }

    @Test
    void eachProblemIsOneFinding() throws IOException {
        LiftDictionary d = dictionary(
            entry("m1", "1", "ba") + entry("m2", null, "ba") + entry("m3", null, "ba")
            + entry("o1", "1", "bo") + entry("o2", "4", "bo") + entry("o3", "0", "bo")
            + entry("r1", "1", "bi") + entry("r2", "1", "bi")
            + entry("u", "1", "bu"));
        List<HomographFinding> found = d.findHomographNumberingIssues();
        assertEquals(List.of("v:ba", "v:bo", "v:bi", "v:bu"), found.stream().map(Finding::subject).toList());
        HomographNumberingIssue missing = (HomographNumberingIssue) found.get(0);
        assertEquals(HomographProblem.MISSING, missing.problem());
        assertEquals("HOMOGRAPH_NUMBER_MISSING", missing.code());
        assertEquals(Severity.WARNING, missing.severity());
        assertEquals(List.of("m1", "m2", "m3"), ids(missing.set()));
        assertEquals(List.of("m2", "m3"), ids(missing.concerned()));
        assertTrue(missing.message().contains("2 have no number (m2, m3)"), missing.message());
        assertTrue(missing.message().contains("m1 1, m2 -, m3 -"), missing.message());
        HomographNumberingIssue out = (HomographNumberingIssue) found.get(1);
        assertEquals(HomographProblem.OUT_OF_RANGE, out.problem());
        assertEquals(List.of("o2", "o3"), ids(out.concerned()));
        assertTrue(out.message().contains("out of 1..3"), out.message());
        HomographNumberingIssue repeated = (HomographNumberingIssue) found.get(2);
        assertEquals(HomographProblem.REPEATED, repeated.problem());
        assertEquals(List.of("r1", "r2"), ids(repeated.concerned()));
        HomographNumberingIssue unique = (HomographNumberingIssue) found.get(3);
        assertEquals(HomographProblem.ON_UNIQUE_FORM, unique.problem());
        assertEquals("HOMOGRAPH_NUMBER_ON_UNIQUE_FORM", unique.code());
        assertEquals(Severity.WARNING, unique.severity());
        assertEquals("Entry u has homograph number 1, but no other entry has its form [v \"bu\"].", unique.message());
    }

    @Test
    void aSetCanHaveSeveralProblems() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", "5", "ba") + entry("b", "5", "ba") + entry("c", null, "ba"));
        List<HomographNumberingIssue> found = issues(d.findHomographNumberingIssues());
        assertEquals(List.of(HomographProblem.MISSING, HomographProblem.OUT_OF_RANGE, HomographProblem.REPEATED),
            found.stream().map(HomographNumberingIssue::problem).toList());
        found.forEach(i -> assertEquals(3, i.set().size()));
        assertEquals(List.of("a", "b"), ids(found.get(2).concerned()));
    }

    @Test
    void aUniqueFormWithoutNumberIsRight() throws IOException {
        LiftDictionary d = dictionary(entry("a", null, "ba") + entry("b", null, "bo"));
        assertEquals(List.of(), d.findHomographNumberingIssues());
    }

    /** Two object languages: v (the homograph language) and w. */
    private static String twoForms(String id, String order, String v, String w) {
        return entry(id, order, "<lexical-unit><form lang=\"v\"><text>" + v + "</text></form>"
            + "<form lang=\"w\"><text>" + w + "</text></form></lexical-unit>", "");
    }

    @Test
    void onlyTheHomographLanguageMakesHomographs() throws IOException {
        LiftDictionary d = dictionary(twoForms("a", null, "ba", "pa") + twoForms("b", null, "bo", "pa"));
        // The same form in w, not in v: no homographs.
        assertEquals(List.of(), d.findHomographNumberingIssues(HomographOptions.forLanguage("v")));
        assertEquals(List.of("w:pa"),
            d.findHomographNumberingIssues(HomographOptions.forLanguage("w")).stream().map(Finding::subject).toList());
    }

    @Test
    void theLanguageIsGivenUnlessThereIsOnlyOne() throws IOException {
        LiftDictionary two = dictionary(twoForms("a", null, "ba", "pa"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, two::findHomographNumberingIssues);
        assertTrue(e.getMessage().contains("v, w"), e.getMessage());
        assertThrows(IllegalArgumentException.class, two::check);
        assertEquals(List.of(), two.check(DictionaryCheckOptions.DEFAULT.withHomographLanguage("w")));
        assertEquals(List.of(), two.check(DictionaryCheckOptions.DEFAULT.withHomographs(null)));
        IllegalArgumentException undeclared = assertThrows(IllegalArgumentException.class,
            () -> two.findHomographNumberingIssues(HomographOptions.forLanguage("fr")));
        assertTrue(undeclared.getMessage().contains("fr"), undeclared.getMessage());

        LiftDictionary one = dictionary(entry("a", "1", "ba"));
        assertEquals(1, one.findHomographNumberingIssues().size());

        LiftDictionary none = dictionary("");
        assertEquals(List.of(), none.findHomographNumberingIssues());
        assertEquals(List.of(), none.check());
    }

    @Test
    void theCitationFormComesFirst() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", null, "<lexical-unit><form lang=\"v\"><text>ba</text></form></lexical-unit>",
                "<citation><form lang=\"v\"><text>bal</text></form></citation>")
            + entry("b", null, "bal") + entry("c", null, "ba"));
        HomographNumberingIssue i = (HomographNumberingIssue) d.findHomographNumberingIssues().getFirst();
        assertEquals("bal", i.form());
        assertEquals(List.of("a", "b"), ids(i.set()));
        assertEquals(List.of(FormSource.CITATION, FormSource.LEXICAL_UNIT), i.set().stream().map(EntryMember::formTakenFrom).toList());
        // From the lexical units: a and c.
        HomographOptions lexical = HomographOptions.DEFAULT.withFormSource(FormSource.LEXICAL_UNIT);
        assertEquals(List.of("a", "c"), ids(((HomographNumberingIssue) d.findHomographNumberingIssues(lexical).getFirst()).set()));
    }

    @Test
    void formsAreNormalized() throws IOException {
        String decomposed = "be" + (char) 0x0301;
        String composed = "b" + (char) 0x00e9;
        LiftDictionary d = dictionary(entry("a", null, decomposed) + entry("b", null, composed + " ") + entry("c", null, "Bé"));
        HomographNumberingIssue i = (HomographNumberingIssue) d.findHomographNumberingIssues().getFirst();
        assertEquals(composed, i.form());
        assertEquals(2, i.set().size());
        assertEquals(3, ((HomographNumberingIssue) d.findHomographNumberingIssues(
            HomographOptions.DEFAULT.withNormalization(TextNormalization.IGNORE_CASE)).getFirst()).set().size());
        assertEquals(List.of(), d.findHomographNumberingIssues(HomographOptions.DEFAULT.withNormalization(TextNormalization.EXACT)));
    }

    @Test
    void deletedEntriesAreSkipped() throws IOException {
        LiftDictionary d = dictionary(entry("a", null, "ba")
            + "<entry id=\"x\" dateDeleted=\"2020-01-01T00:00:00Z\"><lexical-unit><form lang=\"v\"><text>ba</text></form></lexical-unit></entry>");
        assertEquals(List.of(), d.findHomographNumberingIssues());
    }

    @Test
    void entriesWithoutAFormInTheLanguageAreListedOnce() throws IOException {
        LiftDictionary d = dictionary(twoForms("a", null, "ba", "pa")
            + entry("b", null, "<lexical-unit><form lang=\"w\"><text>pi</text></form></lexical-unit>", "")
            + entry("c", null, "<lexical-unit><form lang=\"w\"><text>po</text></form></lexical-unit>", "")
            + entry("d", null, "<lexical-unit><form lang=\"v\"><text> </text></form></lexical-unit>", ""));
        List<HomographFinding> found = d.findHomographNumberingIssues(HomographOptions.forLanguage("v"));
        assertEquals(1, found.size());
        HomographFormMissing missing = (HomographFormMissing) found.getFirst();
        assertEquals(Severity.INFO, missing.severity());
        assertEquals("HOMOGRAPH_FORM_MISSING", missing.code());
        assertEquals("v", missing.subject());
        assertEquals(3, missing.entries().size());
        assertEquals("3 entries have no form in v, so their homograph numbers were not checked: b, c, d.", missing.message());
    }

    /** A morph-type range with symbols: suffix "-x", prefix "x-", stem none. */
    private static final String MORPH_TYPES = "<header><ranges><range id=\"morph-type\">"
        + "<range-element id=\"suffix\"><trait name=\"leading-symbol\" value=\"-\"/></range-element>"
        + "<range-element id=\"prefix\"><trait name=\"trailing-symbol\" value=\"-\"/></range-element>"
        + "<range-element id=\"stem\"/>"
        + "</range></ranges></header>";

    private static String typed(String id, String form, String morphType) {
        return entry(id, null, "<lexical-unit><form lang=\"v\"><text>" + form + "</text></form></lexical-unit>",
            morphType == null ? "" : "<trait name=\"morph-type\" value=\"" + morphType + "\"/>");
    }

    @Test
    void theMorphTypeSymbolsTellFormsApart() throws IOException {
        LiftDictionary d = dictionary(MORPH_TYPES
            + typed("suf1", "ka", "suffix") + typed("suf2", "ka", "suffix") + typed("pre", "ka", "prefix")
            + typed("stem", "ka", "stem") + typed("none", "ka", null) + typed("other", "ka", "root"));
        // Without the symbols, the six are homographs.
        assertEquals(6, issues(d.findHomographNumberingIssues()).getFirst().set().size());
        HomographOptions symbols = HomographOptions.DEFAULT.withMorphTypeMarking(MorphTypeMarking.SYMBOLS);
        List<HomographNumberingIssue> found = issues(d.findHomographNumberingIssues(symbols));
        // The suffixes "-ka"; and "ka": the stem, the entry without morph type, the
        // undeclared morph type, all bare. The prefix "ka-" is alone and has no number.
        assertEquals(List.of("v:-ka", "v:ka"), found.stream().map(Finding::subject).toList());
        assertEquals(List.of("suf1", "suf2"), ids(found.get(0).set()));
        assertEquals("-ka", found.get(0).set().getFirst().form());
        assertEquals(List.of("stem", "none", "other"), ids(found.get(1).set()));
    }

    private static List<Integer> numbers(List<Optional<Integer>> numbers) {
        return numbers.stream().map(n -> n.orElse(0)).toList();
    }

    private static EntryMember member(Integer number) {
        return new EntryMember(new LiftEntry(), Optional.empty(), Optional.ofNullable(number), "ba", FormSource.LEXICAL_UNIT);
    }

    private static List<EntryMember> set(Integer... numbers) {
        return java.util.Arrays.stream(numbers).map(HomographCheckTest::member).toList();
    }

    @Test
    void theStrategies() {
        RenumberingStrategy minimal = RenumberingStrategy.MINIMAL_CHANGE;
        RenumberingStrategy order = RenumberingStrategy.PRESERVE_ORDER;
        assertEquals(List.of(1, 3, 2), numbers(minimal.numbers(set(1, 3, 4))));
        assertEquals(List.of(1, 2, 3), numbers(order.numbers(set(1, 3, 4))));
        // Right numbers are kept by both.
        assertEquals(List.of(2, 1, 3), numbers(minimal.numbers(set(2, 1, 3))));
        assertEquals(List.of(2, 1, 3), numbers(order.numbers(set(2, 1, 3))));
        // A repeated number stays with its first holder; the free numbers go in document order.
        assertEquals(List.of(2, 1, 3), numbers(minimal.numbers(set(2, 2, null))));
        assertEquals(List.of(1, 2, 3), numbers(order.numbers(set(2, 2, null))));
        assertEquals(List.of(3, 1, 2), numbers(order.numbers(set(null, 0, 7))));
        assertEquals(List.of(0), numbers(minimal.numbers(set(1))));
        assertEquals(List.of(0), numbers(order.numbers(set(4))));
    }

    @Test
    void issuesCarryTheSuggestedNumbers() throws IOException {
        LiftDictionary d = dictionary(entry("a", "1", "ba") + entry("b", "3", "ba") + entry("c", "4", "ba") + entry("u", "2", "bu"));
        HomographNumberingIssue out = issues(d.findHomographNumberingIssues()).getFirst();
        assertEquals(List.of(1, 3, 2), numbers(out.suggestedNumbers()));
        assertEquals(Optional.of(2), out.suggestedNumber(out.set().get(2)));
        HomographNumberingIssue unique = issues(d.findHomographNumberingIssues()).get(1);
        assertEquals(Optional.empty(), unique.suggestedNumber(unique.set().getFirst()));
        HomographOptions order = HomographOptions.DEFAULT.withRenumbering(RenumberingStrategy.PRESERVE_ORDER);
        assertEquals(List.of(1, 2, 3), numbers(issues(d.findHomographNumberingIssues(order)).getFirst().suggestedNumbers()));
    }

    @Test
    void renumberingLeavesNothingToReportAndCanBeUndone() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", "1", "ba") + entry("b", null, "ba") + entry("c", "1", "ba")
            + entry("u", "2", "bu") + entry("ok1", "2", "bo") + entry("ok2", "1", "bo")
            + entry("w", null, "<lexical-unit><form lang=\"v\"><text> </text></form></lexical-unit>", ""));
        List<HomographRenumbering> suggested = HomographCheck.suggestNumbers(d, HomographOptions.DEFAULT);
        assertEquals(List.of("b [v \"ba\"]: - -> 2", "c [v \"ba\"]: 1 -> 3", "u [v \"bu\"]: 2 -> -"),
            suggested.stream().map(HomographRenumbering::toString).toList());
        // Suggesting changes nothing.
        assertEquals(Optional.empty(), suggested.getFirst().entry().getOrder());

        List<Integer> before = d.getLiftDictionaryRegistry().getEntries().stream().map(e -> e.getOrder().orElse(0)).toList();
        List<HomographRenumbering> done;
        List<ModelChange> changes;
        try (ChangeRecorder recorder = d.recordChanges()) {
            done = d.renumberHomographs(HomographOptions.DEFAULT);
            changes = recorder.changes();
            // Not committed: closing reverts.
        }
        assertEquals(suggested.stream().map(HomographRenumbering::toString).toList(),
            done.stream().map(HomographRenumbering::toString).toList());
        assertEquals(3, changes.size());
        assertEquals(before, d.getLiftDictionaryRegistry().getEntries().stream().map(e -> e.getOrder().orElse(0)).toList());

        d.renumberHomographs(HomographOptions.DEFAULT);
        // The entry without a form keeps its (lack of) number, and is still reported.
        List<HomographFinding> left = d.findHomographNumberingIssues();
        assertEquals(List.of("HOMOGRAPH_FORM_MISSING"), left.stream().map(Finding::code).toList());
        assertEquals(List.of(), d.renumberHomographs(HomographOptions.DEFAULT));
    }

    @Test
    void theHeadwordOrder() throws IOException {
        LiftDictionary d = dictionary(
            entry("b2", "2", "ba") + entry("e", null, "éa") + entry("z", null, "za")
            + entry("b1", "1", "ba") + entry("b0", null, "ba") + entry("f", null, "fa")
            + entry("none", null, "<lexical-unit><form lang=\"v\"><text></text></form></lexical-unit>", ""));
        List<LiftEntry> sorted = new ArrayList<>(d.getLiftDictionaryRegistry().getEntries());
        // "v" is no language Java knows: the root collation, where é sorts with e.
        sorted.sort(HomographCheck.headwordOrder(d, HomographOptions.DEFAULT));
        assertEquals(List.of("b0", "b1", "b2", "e", "f", "z", "none"), sorted.stream().map(e -> e.getId().orElseThrow()).toList());
        // In code points, é comes after z.
        Collator codePoints = new Collator() {
            @Override public int compare(String a, String b) { return a.compareTo(b); }
            @Override public java.text.CollationKey getCollationKey(String s) { throw new UnsupportedOperationException(); }
            @Override public int hashCode() { return 0; }
        };
        sorted.sort(HomographCheck.headwordOrder(d, HomographOptions.DEFAULT, codePoints));
        assertEquals(List.of("b0", "b1", "b2", "f", "z", "e", "none"), sorted.stream().map(e -> e.getId().orElseThrow()).toList());
    }

    @Test
    void theCheckChangesNothing() throws IOException {
        LiftDictionary d = dictionary(entry("a", "1", "ba") + entry("b", "1", "ba") + entry("c", "4", "bo"));
        List<ModelChange> changes = new ArrayList<>();
        d.addChangeListener(changes::add);
        assertFalse(d.findHomographNumberingIssues().isEmpty());
        assertEquals(List.of(), changes);
    }

    @Test
    void theCorpus() {
        LiftDictionary d = Utils.loadDictionaryForTest("lift/DictionaryLift20261022.lift");
        // One object language: no need to give it. FLEx numbers the homographs of the
        // headword, with or without the morph-type symbols: nothing to report.
        assertEquals(List.of("oc-FR-fonipa"), List.copyOf(d.getObjectLanguageManager().getLanguages()));
        assertEquals(List.of(), d.findHomographNumberingIssues());
        assertEquals(List.of(), d.findHomographNumberingIssues(
            HomographOptions.DEFAULT.withMorphTypeMarking(MorphTypeMarking.SYMBOLS)));
        // From the lexical units, which FLEx does not number, some are.
        List<HomographFinding> lexical = d.findHomographNumberingIssues(HomographOptions.DEFAULT.withFormSource(FormSource.LEXICAL_UNIT));
        assertEquals(List.of("HOMOGRAPH_NUMBER_MISSING oc-FR-fonipa:gɔrl", "HOMOGRAPH_NUMBER_OUT_OF_RANGE oc-FR-fonipa:se",
                "HOMOGRAPH_NUMBER_MISSING oc-FR-fonipa:brymas", "HOMOGRAPH_NUMBER_ON_UNIQUE_FORM oc-FR-fonipa:ɛt"),
            lexical.stream().map(f -> f.code() + " " + f.subject()).toList());
    }
}
