package com.zim.identity.infrastructure.persistence.adapteur;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Folds a searched text the way the SQL function {@code catalog.search_key}
 * does (catalog V2), which identity cannot call from its own schema. Keep both
 * alike. Only the searched text needs it: e-mails are lowercase ASCII.
 */
final class SearchKey {

  private static final Pattern MARKS = Pattern.compile("[\\u0300-\\u036f]");

  private SearchKey() {
  }

  static String of(String text) {
    return MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD))
        .replaceAll("")
        .toLowerCase(Locale.ROOT)
        .replace("\u0153", "oe")
        .replace("\u00e6", "ae")
        .replace("\u00df", "ss")
        .replace('\u00f8', 'o')
        .replace('\u0111', 'd')
        .replace('\u0142', 'l')
        .replace('\u00a0', ' ')
        .replace('\u202f', ' ')
        .replace('\u2007', ' ');
  }
}
