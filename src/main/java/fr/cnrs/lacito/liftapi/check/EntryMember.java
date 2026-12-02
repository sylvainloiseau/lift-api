package fr.cnrs.lacito.liftapi.check;

import fr.cnrs.lacito.liftapi.model.LiftEntry;
import java.util.Objects;
import java.util.Optional;

/// An entry in a [NaturalKeyDuplicate], with what the check read of it.
///
/// @param entry the entry, live: it may have changed since the check
/// @param entryId its LIFT id; a form has no id of its own, so this is the id of the form
/// @param homographNumber its homograph number (the `order` attribute), as written
/// @param form the form of the key, as written (before normalization)
/// @param formTakenFrom where the form comes from: [FormSource#LEXICAL_UNIT] or
///        [FormSource#CITATION]
public record EntryMember(
    LiftEntry entry,
    Optional<String> entryId,
    Optional<String> homographNumber,
    String form,
    FormSource formTakenFrom
) {

    public EntryMember {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(entryId, "entryId");
        Objects.requireNonNull(homographNumber, "homographNumber");
        Objects.requireNonNull(form, "form");
        Objects.requireNonNull(formTakenFrom, "formTakenFrom");
    }

    /// The entry's id, or its guid, or `(entry without id)`: how messages name it.
    public String label() {
        return entryId.or(entry::getGuid).orElse("(entry without id)");
    }
}
