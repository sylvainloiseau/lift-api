package fr.cnrs.lacito.liftapi;

/// A dictionary cannot be saved: the file cannot be written, or the dictionary cannot be serialized.
public class WrittingLiftDocumentException extends Exception {

    /// A saving failure.
    ///
    /// @param string the message
    public WrittingLiftDocumentException(String string) {
        super(string);
    }

    /// A saving failure, caused by another exception.
    ///
    /// @param e the cause
    public WrittingLiftDocumentException(Exception e) {
        super(e);
    }
}
