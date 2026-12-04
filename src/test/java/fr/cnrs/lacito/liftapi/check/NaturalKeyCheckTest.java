package fr.cnrs.lacito.liftapi.check;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.cnrs.lacito.liftapi.LiftDictionary;
import fr.cnrs.lacito.liftapi.LoadDiagnostic;
import fr.cnrs.lacito.liftapi.Utils;
import fr.cnrs.lacito.liftapi.change.ModelChange;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link NaturalKeyCheck}: entries and senses sharing a natural key. */
class NaturalKeyCheckTest {

    @TempDir
    Path dir;

    private int files;

    /** A dictionary of these entries (LIFT 0.13). */
    private LiftDictionary dictionary(String entries) throws IOException {
        Path f = dir.resolve("d" + (files++) + ".lift");
        Files.writeString(f, "<lift version=\"0.13\" producer=\"test\">\n" + entries + "\n</lift>\n");
        return Utils.loadDictionaryForTest(f.toFile());
    }

    /** An entry: id, homograph number (null for none), lexical unit in "v", then senses. */
    private static String entry(String id, String order, String form, String... senses) {
        return "<entry id=\"" + id + "\"" + (order == null ? "" : " order=\"" + order + "\"") + ">"
            + "<lexical-unit><form lang=\"v\"><text>" + form + "</text></form></lexical-unit>"
            + String.join("", senses) + "</entry>";
    }

    /** A sense: id, part of speech (null for none), French gloss, then subsenses. */
    private static String sense(String id, String pos, String glossFr, String... subsenses) {
        return senseElement("sense", id, pos, glossFr, subsenses);
    }

    private static String subsense(String id, String pos, String glossFr, String... subsenses) {
        return senseElement("subsense", id, pos, glossFr, subsenses);
    }

    private static String senseElement(String element, String id, String pos, String glossFr, String... subsenses) {
        return "<" + element + " id=\"" + id + "\">"
            + (pos == null ? "" : "<grammatical-info value=\"" + pos + "\"/>")
            + (glossFr == null ? "" : "<gloss lang=\"fr\"><text>" + glossFr + "</text></gloss>")
            + String.join("", subsenses) + "</" + element + ">";
    }

    private static NaturalKeyOptions only(NaturalKey key) {
        return NaturalKeyOptions.DEFAULT.withKeys(key);
    }

    private static SenseKeyDuplicate single(List<NaturalKeyDuplicate> found) {
        assertEquals(1, found.size(), found.toString());
        return (SenseKeyDuplicate) found.getFirst();
    }

    @Test
    void homophonesWithTheSameGlossShareTheKey() throws IOException {
        LiftDictionary d = dictionary(
            entry("a1", "1", "ba", sense("s1", "N", "chien"))
            + entry("a2", "2", "ba", sense("s2", "V", "chien"))
            + entry("b", null, "bo", sense("s3", "N", "chien")));
        SenseKeyDuplicate dup = single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS)));
        assertEquals("v", dup.objectLanguage());
        assertEquals("ba", dup.form());
        assertEquals("fr", dup.metaLanguage());
        assertEquals("chien", dup.gloss());
        assertNull(dup.partOfSpeech());
        assertEquals(List.of("a1", "a2"), dup.members().stream().map(m -> m.entry().entryId().orElseThrow()).toList());
        assertEquals(List.of("s1", "s2"), dup.members().stream().map(m -> m.senseId().orElseThrow()).toList());
        assertEquals(1, dup.members().getFirst().entry().homographNumber().orElseThrow());
        assertFalse(dup.isWithinEntry());
        assertFalse(dup.samePartOfSpeech());
        assertEquals(2, dup.entries().size());
        assertEquals(Severity.WARNING, dup.severity());
        assertEquals("DUPLICATE_FORM_GLOSS", dup.code());
        assertEquals("v:ba|fr:chien", dup.subject());
        assertTrue(dup.message().contains("parts of speech differ (N, V)"), dup.message());
        // The part of speech tells them apart.
        assertTrue(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_POS_GLOSS)).isEmpty());
    }

    @Test
    void twoSensesOfOneEntryAndASubsenseShareTheKey() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", null, "ba",
                sense("s1", "N", "chien"),
                sense("s2", "N", "chat", subsense("s2a", null, "chien"))));
        SenseKeyDuplicate dup = single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS)));
        assertTrue(dup.isWithinEntry());
        assertEquals(List.of("s1", "s2a"), dup.members().stream().map(m -> m.senseId().orElseThrow()).toList());
        // The subsense takes its parent's part of speech.
        assertTrue(dup.samePartOfSpeech());
        assertEquals("N", dup.members().get(1).partOfSpeechId().orElseThrow());
        SenseKeyDuplicate withPos = single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_POS_GLOSS)));
        assertEquals("N", withPos.partOfSpeech().getId());
        assertEquals("DUPLICATE_FORM_POS_GLOSS", withPos.code());
        assertEquals("v:ba|fr:chien|pos:N", withPos.subject());
        assertTrue(withPos.message().contains("of the entry a:"), withPos.message());
    }

    @Test
    void sensesWithoutPartOfSpeechShareTheNoPartOfSpeechValue() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", null, "ba", sense("s1", null, "chien"), sense("s2", null, "chien"), sense("s3", "N", "chien")));
        SenseKeyDuplicate dup = single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_POS_GLOSS)));
        assertNull(dup.partOfSpeech());
        assertEquals(2, dup.members().size());
        assertTrue(dup.message().contains("no part of speech"), dup.message());
    }

    @Test
    void threeSensesGiveOneFindingWithThreeMembers() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", "1", "ba", sense("s1", null, "chien"))
            + entry("b", "2", "ba", sense("s2", null, "chien"))
            + entry("c", "3", "ba", sense("s3", null, "chien")));
        assertEquals(3, single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS))).members().size());
    }

    @Test
    void oneFindingPerPairOfLanguages() throws IOException {
        LiftDictionary d = dictionary(
            "<entry id=\"a\"><lexical-unit><form lang=\"v\"><text>ba</text></form><form lang=\"w\"><text>pa</text></form></lexical-unit>"
            + "<sense id=\"s1\"><gloss lang=\"fr\"><text>chien</text></gloss><gloss lang=\"en\"><text>dog</text></gloss></sense>"
            + "<sense id=\"s2\"><gloss lang=\"fr\"><text>chien</text></gloss><gloss lang=\"en\"><text>dog</text></gloss></sense></entry>");
        List<NaturalKeyDuplicate> all = d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS));
        assertEquals(Set.of("v:ba|en:dog", "w:pa|en:dog", "v:ba|fr:chien", "w:pa|fr:chien"),
            Set.copyOf(all.stream().map(Finding::subject).toList()));
        assertEquals(4, all.size());
        NaturalKeyOptions filtered = only(NaturalKey.FORM_GLOSS).withObjectLanguages(Set.of("w")).withMetaLanguages(Set.of("fr"));
        assertEquals("w:pa|fr:chien", single(d.findNaturalKeyDuplicates(filtered)).subject());
    }

    @Test
    void aLanguageTheDictionaryDoesNotHaveIsRefused() throws IOException {
        LiftDictionary d = dictionary(entry("a", null, "ba", sense("s1", null, "chien")));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> d.findNaturalKeyDuplicates(NaturalKeyOptions.DEFAULT.withMetaLanguages(Set.of("fx"))));
        assertTrue(e.getMessage().contains("fx"), e.getMessage());
        // A meta language is not an object language.
        assertThrows(IllegalArgumentException.class,
            () -> d.findNaturalKeyDuplicates(NaturalKeyOptions.DEFAULT.withObjectLanguages(Set.of("fr"))));
    }

    @Test
    void blankGlossesAndDeletedEntriesAreSkipped() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", null, "ba", sense("s1", null, " "), sense("s2", null, " "), sense("s3", null, null), sense("s4", null, null))
            + "<entry id=\"x\" dateDeleted=\"2020-01-01T00:00:00Z\"><lexical-unit><form lang=\"v\"><text>ba</text></form></lexical-unit>"
            + sense("s5", null, "chien") + "</entry>"
            + entry("b", null, "bo", sense("s6", null, "chien")));
        assertTrue(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS)).isEmpty());
        // The deleted entry is no homograph of "ba" either.
        assertTrue(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_HOMOGRAPH_NUMBER)).isEmpty());
    }

    @Test
    void textsAreNormalized() throws IOException {
        String decomposed = "be" + (char) 0x0301;
        String composed = "b" + (char) 0x00e9;
        LiftDictionary d = dictionary(
            entry("a", "1", decomposed, sense("s1", null, "le  chien "))
            + entry("b", "2", composed, sense("s2", null, "le chien"))
            + entry("c", "3", composed, sense("s3", null, "Le chien")));
        SenseKeyDuplicate dup = single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS)));
        assertEquals(composed, dup.form());
        assertEquals(decomposed, dup.members().getFirst().entry().form());
        assertEquals("le chien", dup.gloss());
        assertEquals(2, dup.members().size());
        assertEquals("le  chien ", dup.members().getFirst().gloss());
        assertEquals(3, single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS)
            .withNormalization(TextNormalization.IGNORE_CASE))).members().size());
        assertTrue(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS)
            .withNormalization(TextNormalization.EXACT)).isEmpty());
    }

    @Test
    void markupIsIgnored() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", "1", "ba", "<sense id=\"s1\"><gloss lang=\"fr\"><text>le <span lang=\"fr\">chien</span></text></gloss></sense>")
            + entry("b", "2", "ba", sense("s2", null, "le chien")));
        assertEquals("le chien", single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS))).gloss());
    }

    @Test
    void homographsMustHaveDistinctNumbers() throws IOException {
        LiftDictionary d = dictionary(
            entry("same1", "1", "ba") + entry("same2", "1", "ba")
            + entry("none1", null, "bo") + entry("none2", null, "bo")
            + entry("mixed1", "1", "bi") + entry("mixed2", null, "bi")
            + entry("ok1", "1", "bu") + entry("ok2", "2", "bu")
            + entry("alone", null, "be")
            + entry("three1", "1", "by") + entry("three2", "2", "by") + entry("three3", "1", "by"));
        List<NaturalKeyDuplicate> found = d.findNaturalKeyDuplicates(only(NaturalKey.FORM_HOMOGRAPH_NUMBER).withMetaLanguages(Set.of()));
        assertEquals(List.of("v:ba", "v:bo", "v:bi", "v:by"), found.stream().map(Finding::subject).toList());
        EntryKeyDuplicate same = (EntryKeyDuplicate) found.get(0);
        assertEquals(Set.of(1), same.repeatedNumbers());
        assertTrue(same.unnumbered().isEmpty());
        EntryKeyDuplicate none = (EntryKeyDuplicate) found.get(1);
        assertEquals(2, none.unnumbered().size());
        assertTrue(none.message().contains("2 without numbers"), none.message());
        EntryKeyDuplicate mixed = (EntryKeyDuplicate) found.get(2);
        assertEquals(List.of("mixed2"), mixed.unnumbered().stream().map(m -> m.entryId().orElseThrow()).toList());
        assertTrue(mixed.repeatedNumbers().isEmpty());
        EntryKeyDuplicate three = (EntryKeyDuplicate) found.get(3);
        // The whole set, so that every number used shows.
        assertEquals(3, three.members().size());
        assertEquals(Set.of(1), three.repeatedNumbers());
        assertEquals(NaturalKey.FORM_HOMOGRAPH_NUMBER, three.key());
        assertEquals("DUPLICATE_FORM_HOMOGRAPH_NUMBER", three.code());
        assertTrue(three.message().contains("number 1 repeated"), three.message());
    }

    @Test
    void theFormSourceChoosesTheForm() throws IOException {
        LiftDictionary d = dictionary(
            "<entry id=\"a\"><lexical-unit><form lang=\"v\"><text>ba</text></form></lexical-unit>"
            + "<citation><form lang=\"v\"><text>bal</text></form></citation>" + sense("s1", null, "chien") + "</entry>"
            + entry("b", null, "bal", sense("s2", null, "chien"))
            + entry("c", null, "ba", sense("s3", null, "chien")));
        NaturalKeyOptions gloss = only(NaturalKey.FORM_GLOSS).withFormSource(FormSource.LEXICAL_UNIT);
        assertEquals("ba", single(d.findNaturalKeyDuplicates(gloss)).form());
        // Only entry a has a citation form.
        assertTrue(d.findNaturalKeyDuplicates(gloss.withFormSource(FormSource.CITATION)).isEmpty());
        SenseKeyDuplicate cited = single(d.findNaturalKeyDuplicates(gloss.withFormSource(FormSource.CITATION_OR_LEXICAL_UNIT)));
        assertEquals("bal", cited.form());
        assertEquals(List.of(FormSource.CITATION, FormSource.LEXICAL_UNIT),
            cited.members().stream().map(m -> m.entry().formTakenFrom()).toList());
    }

    @Test
    void severalKeysInOneCallComeInTheOrderOfTheKeys() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", null, "ba", sense("s1", "N", "chien"))
            + entry("b", null, "ba", sense("s2", "N", "chien")));
        List<NaturalKeyDuplicate> found = d.findNaturalKeyDuplicates(
            NaturalKeyOptions.DEFAULT.withKeys(NaturalKey.FORM_HOMOGRAPH_NUMBER, NaturalKey.FORM_POS_GLOSS, NaturalKey.FORM_GLOSS));
        assertEquals(List.of(NaturalKey.FORM_GLOSS, NaturalKey.FORM_POS_GLOSS, NaturalKey.FORM_HOMOGRAPH_NUMBER),
            found.stream().map(NaturalKeyDuplicate::key).toList());
        // The default: (form, gloss) and (form, homograph number).
        assertEquals(List.of(NaturalKey.FORM_GLOSS, NaturalKey.FORM_HOMOGRAPH_NUMBER),
            d.findNaturalKeyDuplicates().stream().map(NaturalKeyDuplicate::key).toList());
    }

    @Test
    void entriesWithoutIdsAreNamedAnyway() throws IOException {
        LiftDictionary d = dictionary(
            "<entry><lexical-unit><form lang=\"v\"><text>ba</text></form></lexical-unit>" + sense("s1", null, "chien") + "</entry>"
            + "<entry><lexical-unit><form lang=\"v\"><text>ba</text></form></lexical-unit>" + sense("s2", null, "chien") + "</entry>");
        SenseKeyDuplicate dup = single(d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS)));
        assertEquals(2, dup.entries().size());
        assertFalse(dup.message().isBlank());
    }

    @Test
    void theCheckChangesNothing() throws IOException {
        LiftDictionary d = dictionary(
            entry("a", "1", "ba", sense("s1", "N", "chien", subsense("s1a", null, "chien")))
            + entry("b", "1", "ba", sense("s2", "N", "chien")));
        List<ModelChange> changes = new ArrayList<>();
        d.addChangeListener(changes::add);
        d.findNaturalKeyDuplicates(NaturalKeyOptions.DEFAULT.withKeys(Set.of(NaturalKey.values()))
            .withFormSource(FormSource.CITATION_OR_LEXICAL_UNIT));
        d.check();
        assertEquals(List.of(), changes);
    }

    @Test
    void checkListsTheLoadDiagnosticsThenTheDuplicates() throws IOException {
        LiftDictionary d = dictionary(
            "<entry id=\"a\"><custom/><lexical-unit><form lang=\"v\"><text>ba</text></form></lexical-unit></entry>"
            + entry("b", null, "ba"));
        List<Finding> all = d.check();
        assertEquals(2, all.size(), all.toString());
        LoadDiagnostic first = (LoadDiagnostic) all.get(0);
        assertEquals("UNKNOWN_ELEMENT", first.code());
        assertEquals(first.kind().name(), first.code());
        assertTrue(first.losesDataOnSave());
        assertEquals(Severity.WARNING, first.severity());
        Finding second = all.get(1);
        assertTrue(second instanceof EntryKeyDuplicate);
        assertFalse(second.losesDataOnSave());
    }

    @Test
    void theCorpus() {
        LiftDictionary d = Utils.loadDictionaryForTest("lift/DictionaryLift20261022.lift");
        List<NaturalKeyDuplicate> gloss = d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS));
        assertEquals(13, gloss.size());
        assertEquals(4, gloss.stream().filter(x -> ((SenseKeyDuplicate) x).isWithinEntry()).count());
        assertEquals(6, gloss.stream().filter(x -> ((SenseKeyDuplicate) x).samePartOfSpeech()).count());
        assertEquals(6, d.findNaturalKeyDuplicates(only(NaturalKey.FORM_POS_GLOSS)).size());
        SenseKeyDuplicate mort = gloss.stream().map(SenseKeyDuplicate.class::cast)
            .filter(x -> x.form().equals("mɔr")).findFirst().orElseThrow();
        assertEquals("mort", mort.gloss());
        assertEquals(List.of(2, 3), mort.members().stream().map(m -> m.entry().homographNumber().orElseThrow()).toList());
        List<NaturalKeyDuplicate> homographs = d.findNaturalKeyDuplicates(only(NaturalKey.FORM_HOMOGRAPH_NUMBER)
            .withFormSource(FormSource.LEXICAL_UNIT));
        assertEquals(List.of("oc-FR-fonipa:gɔrl", "oc-FR-fonipa:brymas"), homographs.stream().map(Finding::subject).toList());
        assertEquals(13, d.findNaturalKeyDuplicates(only(NaturalKey.FORM_GLOSS)
            .withFormSource(FormSource.CITATION_OR_LEXICAL_UNIT)).size());
    }
}
