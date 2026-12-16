package cz.jakl.kppro.service;

import java.util.Locale;

/** Převod hledaného textu na vzor pro {@code LIKE … ESCAPE '\'} (bez ohledu na velikost písmen). */
final class SearchText {

    private SearchText() {
    }

    /** null = bez omezení. Znaky %, _ a \ od uživatele se hledají doslova, ne jako zástupné. */
    static String pattern(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String literal = text.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + literal + "%";
    }
}
