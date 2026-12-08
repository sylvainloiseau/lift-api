package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.model.LiftEntry;
import java.util.Objects;
import java.util.Optional;

/// A homograph number to change: suggested by [HomographCheck#suggestNumbers], made by
/// [fr.cnrs.lacito.liftapi.LiftDictionary#renumberHomographs].
///
/// @param entry the entry, live
/// @param language the homograph language
/// @param form the form of its homograph set, as compared (normalized)
/// @param oldNumber its number before
/// @param newNumber its number after; empty for an entry whose form is unique
public record HomographRenumbering(
    LiftEntry entry,
    String language,
    String form,
    Optional<Integer> oldNumber,
    Optional<Integer> newNumber
) {

    /// Checks that no component is `null`.
    public HomographRenumbering {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(language, "language");
        Objects.requireNonNull(form, "form");
        Objects.requireNonNull(oldNumber, "oldNumber");
        Objects.requireNonNull(newNumber, "newNumber");
    }

    /// How messages name the entry: its id, or its guid, or `(entry without id)`.
    ///
    /// @return the label of the entry
    public String label() {
        return EntryMember.labelOf(entry);
    }

    /// `entry [language "form"]: old -> new`, `-` for no number.
    @Override
    public String toString() {
        return label() + " [" + language + " " + NaturalKeyDuplicate.quote(form) + "]: "
            + oldNumber.map(String::valueOf).orElse("-") + " -> " + newNumber.map(String::valueOf).orElse("-");
    }
}
