package fr.cnrs.lacito.liftapi.model;

/// A piece of the text of a {@link Form}.
public sealed class TextComponent permits TextString, TextSpan {

    /** An empty text component. */
    public TextComponent() {
    }
 
}
