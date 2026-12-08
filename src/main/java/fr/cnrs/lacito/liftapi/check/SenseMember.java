package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.model.Feature;
import fr.cnrs.lacito.liftapi.model.LiftSense;
import java.util.Objects;
import java.util.Optional;

/// A sense in a [SenseKeyDuplicate], with what the check read of it.
///
/// @param entry its entry
/// @param sense the sense (or subsense), live: it may have changed since the check
/// @param senseId its LIFT id
/// @param gloss the gloss of the key, as written (plain text, before normalization)
/// @param partOfSpeech its part of speech, or the nearest one above it for a subsense
///        without one; `null` if none
public record SenseMember(
    EntryMember entry,
    LiftSense sense,
    Optional<String> senseId,
    String gloss,
    Feature partOfSpeech
) {

    /// Checks that no component but the part of speech is `null`.
    public SenseMember {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(sense, "sense");
        Objects.requireNonNull(senseId, "senseId");
        Objects.requireNonNull(gloss, "gloss");
    }

    /// The id of [#partOfSpeech()], if any.
    ///
    /// @return the id of the part of speech
    public Optional<String> partOfSpeechId() {
        return Optional.ofNullable(partOfSpeech).map(Feature::getId);
    }

    /// The sense's id, or its guid, or `(sense without id)`: how messages name it.
    ///
    /// @return the label of the sense
    public String label() {
        return senseId.or(sense::getGuid).orElse("(sense without id)");
    }
}
