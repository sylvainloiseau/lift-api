package fr.cnrs.lacito.liftapi.check;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/// How the texts of a natural key (forms, glosses) or of a homograph key are compared.
public enum TextNormalization {
    /// As written: only the same characters are the same text.
    EXACT,
    /// Unicode NFC, without leading and trailing white space, and each run of white space
    /// inside as one space: `e` + combining acute is `é`, `"a  b "` is `"a b"`. Case is
    /// kept, since it can matter in an orthography. The default.
    WHITESPACE_NFC,
    /// As [#WHITESPACE_NFC], and case-insensitive ([Locale#ROOT]).
    IGNORE_CASE;

    private static final Pattern WHITE_SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    /// The text as compared; empty for a text with nothing but white space, whatever the
    /// normalization (such a text is not a key).
    ///
    /// @param text the text to normalize
    /// @return the normalized text
    public String apply(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        if (this == EXACT) {
            return text;
        }
        String s = WHITE_SPACE.matcher(Normalizer.normalize(text, Normalizer.Form.NFC).strip()).replaceAll(" ");
        if (this == IGNORE_CASE) {
            s = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFC);
        }
        return s;
    }
}
