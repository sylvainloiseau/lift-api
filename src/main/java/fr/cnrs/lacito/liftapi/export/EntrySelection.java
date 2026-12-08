package fr.cnrs.lacito.liftapi.export;

/** Which entries go into a LaTeX export. */
public sealed interface EntrySelection {

    /**
     * Every entry.
     *
     * @return the selection of every entry
     */
    static EntrySelection all() {
        return All.INSTANCE;
    }

    /**
     * About {@code n} entries spread over the letters, for a preview: the first entry of
     * each letter, then the second of each, and so on, plus the entries they refer to, so
     * that their references resolve.
     *
     * @param n the number of entries wanted, at least 1
     * @return the selection of a sample
     * @throws IllegalArgumentException if {@code n} is less than 1
     */
    static EntrySelection sample(int n) {
        if (n < 1) throw new IllegalArgumentException("A sample needs at least one entry: " + n);
        return new Sample(n);
    }

    /** Every entry. */
    enum All implements EntrySelection {
        /** The only instance. */
        INSTANCE
    }

    /**
     * A sample of about {@code size} entries; see {@link EntrySelection#sample(int)}.
     *
     * @param size the number of entries wanted
     */
    record Sample(int size) implements EntrySelection {}
}
