package fr.cnrs.lacito.liftapi;

/**
 * A file cannot be loaded as a dictionary: it cannot be read, is not well-formed XML, is
 * not a LIFT document ({@link NotALiftDocumentException}), declares a version this library
 * does not read, or holds something the model refuses (a duplicate id...). The message
 * gives the line when the parser knows it.
 */
public sealed class LiftDocumentLoadingException extends Exception permits NotALiftDocumentException {

    /**
     * A loading failure.
     *
     * @param string the message
     */
    public LiftDocumentLoadingException(String string) {
        super(string);
    }

    /**
     * A loading failure, with its cause.
     *
     * @param message the message
     * @param cause the cause
     */
    public LiftDocumentLoadingException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * A loading failure, caused by another exception.
     *
     * @param cause the cause
     */
    public LiftDocumentLoadingException(Throwable cause) {
        super(cause);
    }

}
