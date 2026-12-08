package fr.cnrs.lacito.liftapi.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A chunk of linguistic content, which can have a language, a class and a href specification.
 * 
 * Correspond to {@code &lt;span>} element in LIFT vocabulary.
 */
public final class TextSpan extends TextComponent {

    String toString = null;
    
    /**
     * The {@code lang} attribute.
     */
    protected Optional<String> sLang = Optional.empty();
    /**
     * The {@code href} attribute.
     */
    protected Optional<String> sHref = Optional.empty();
    /**
     * The {@code class} attribute.
     */
    protected Optional<String> sClass = Optional.empty();
    /**
     * The child spans.
     */
    protected List<TextSpan> innerContent = new ArrayList<>();
    String terminalOrNull = null;

    /**
     * An empty span, to which spans or a string are added.
     */
    public TextSpan() {
    }

    /**
     * A terminal span holding a string.
     *
     * @param s the string
     */
    public TextSpan(String s) {
        this.setString(s);
    }

    /**
     * Sets the {@code lang} attribute.
     *
     * @param lang the language
     */
    public void setLang(String lang) {
        this.sLang = Optional.of(lang);
    }

    /**
     * The {@code lang} attribute.
     *
     * @return the language, if any
     */
    public Optional<String> getLang() {
        return sLang;
    }

    /**
     * Sets the {@code href} attribute.
     *
     * @param href the reference
     */
    public void setHref(String href) {
        this.sHref = Optional.of(href);
    }

    /**
     * The {@code href} attribute.
     *
     * @return the reference, if any
     */
    public Optional<String> getHref() {
        return sHref;
    }

    /**
     * Sets the {@code class} attribute.
     *
     * @param sClass the class
     */
    public void setsClass(String sClass) {
        this.sClass = Optional.of(sClass);
    }

    /**
     * The {@code class} attribute.
     *
     * @return the class, if any
     */
    public Optional<String> getSClass() {
        return sClass;
    }

    /**
     * Whether this span holds a string rather than spans.
     *
     * @return whether it is terminal
     */
    public boolean isTerminal() {
        return terminalOrNull != null;
    }

    /**
     * Returns the text content of this terminal node, or null if non-terminal.
     *
     * @return the text, or {@code null}
     */
    public String getTerminalText() {
        return terminalOrNull;
    }

    /**
     * Returns the child TextSpan nodes (empty for terminal nodes).
     *
     * @return the child spans
     */
    public List<TextSpan> getInnerContent() {
        return innerContent;
    }

    /**
     * Makes this span terminal, holding a string.
     *
     * @param s the string
     * @throws IllegalStateException if it has child spans
     */
    protected void setString(String s) {
        if (innerContent.size() != 0) throw new IllegalStateException("Cannot set a string to a TextSpan if if has an inner content");
        terminalOrNull = s;
    }

    /**
     * Adds a child span.
     *
     * @param ts the span
     * @throws IllegalStateException if this span is terminal
     */
    protected void addSpan(TextSpan ts) {
        if (isTerminal()) throw new IllegalStateException("Cannot contains TextSpan if it is a terminal string node.");
        innerContent.add(ts);
    }

    public String toString() {
        if (toString == null) {
            StringBuffer strb = new StringBuffer();
            toString(strb);
            toString = strb.toString();
        }
        return toString;
    }

    /**
     * Appends the text of this span, with its markup, to a buffer.
     *
     * @param strb the buffer
     */
    public void toString(StringBuffer strb) {
        if (isTerminal()) {
            strb.append(this.terminalOrNull);
        } else {
            strb.append("<span");
            if (sLang.isPresent()) {
                strb.append(" lang=\"").append(sLang.get()).append("\"");
            }
            if (sClass.isPresent()) {
                strb.append(" class=\"").append(sClass.get()).append("\"");
            }
            if (sHref.isPresent()) {
                strb.append(" href=\"").append(sHref.get()).append("\"");
            }
            strb.append(">");
            for (TextSpan ts : innerContent) {
                ts.toString(strb);
            }
            strb.append("</span>");
        }
    }

    /**
     * Returns only the textual content, stripping all {@code <span>} markup.
     *
     * @return the plain text
     */
    public String toPlainText() {
        StringBuffer strb = new StringBuffer();
        toPlainText(strb);
        return strb.toString();
    }

    /**
     * Appends the text of this span, without markup, to a buffer.
     *
     * @param strb the buffer
     */
    public void toPlainText(StringBuffer strb) {
        if (isTerminal()) {
            strb.append(this.terminalOrNull);
        } else {
            for (TextSpan ts : innerContent) {
                ts.toPlainText(strb);
            }
        }
    }

    /**
     * Adds this span and all the spans it holds, depth first, to a list.
     *
     * @param result the list
     */
    public void walkTextSpanTree(List<TextSpan> result) {
        result.add(this);
        if (!isTerminal()) {
            for (TextSpan ts : innerContent) {
                ts.walkTextSpanTree(result);
            }
        }
    }

}
