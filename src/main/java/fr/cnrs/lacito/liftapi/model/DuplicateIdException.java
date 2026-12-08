package fr.cnrs.lacito.liftapi.model;

/**
 * Encountered when two components have the same lift Id.
 */
public final class DuplicateIdException extends IllegalStateException {
    /**
     * A LIFT id is already used in the dictionary.
     *
     * @param msg the message
     */
    public DuplicateIdException(String msg) {
        super(msg);
    }
}
