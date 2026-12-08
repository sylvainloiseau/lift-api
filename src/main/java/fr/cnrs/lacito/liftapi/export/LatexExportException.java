package fr.cnrs.lacito.liftapi.export;

/** The LaTeX export, its settings, or the compilation to PDF failed. The message is for the user. */
public final class LatexExportException extends Exception {

    /**
     * An export failure.
     *
     * @param message the message, for the user
     */
    public LatexExportException(String message) {
        super(message);
    }

    /**
     * An export failure, with its cause.
     *
     * @param message the message, for the user
     * @param cause the cause
     */
    public LatexExportException(String message, Throwable cause) {
        super(message, cause);
    }
}
