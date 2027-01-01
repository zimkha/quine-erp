package com.zim.catalog.infrastructure.file;

import com.zim.catalog.application.exception.InvalidImportFileException;
import com.zim.catalog.application.port.ProductFile;
import com.zim.catalog.application.port.ProductFileReader;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Strict RFC 4180 CSV in UTF-8, separated by {@code ;} or {@code ,}. No other
 * encoding is guessed: a wrong guess would silently damage accents.
 */
public class CsvProductFileReader implements ProductFileReader {

  private static final int MAX_COLUMNS = 50;
  private static final Set<String> KNOWN =
      Set.of("sku", "name", "description", "unit");

  @Override
  public ProductFile read(byte[] content) {
    Parser parser = new Parser(decode(content));
    Header header = header(parser);

    List<ProductFile.Row> rows = new ArrayList<>();
    int number = 1;
    while (parser.hasNext()) {
      number++;
      Line line = parser.next(header.width() + 1);
      if (line.blank()) {
        continue;
      }
      if (rows.size() == MAX_ROWS) {
        throw InvalidImportFileException.tooManyRows(MAX_ROWS);
      }
      rows.add(header.row(number, line));
    }
    if (rows.isEmpty()) {
      throw InvalidImportFileException.noRows();
    }
    return new ProductFile(List.copyOf(rows));
  }

  private static String decode(byte[] content) {
    // A .xlsx or .ods workbook is a ZIP archive.
    if (content.length >= 4 && content[0] == 'P' && content[1] == 'K'
        && content[2] == 3 && content[3] == 4) {
      throw InvalidImportFileException.unreadable("save it as CSV UTF-8");
    }
    String text;
    try {
      text = StandardCharsets.UTF_8.newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(ByteBuffer.wrap(content))
          .toString();
    } catch (CharacterCodingException exception) {
      throw InvalidImportFileException.unreadable("it is not UTF-8");
    }
    if (text.indexOf('\u0000') >= 0 || text.indexOf('\uFFFD') >= 0) {
      throw InvalidImportFileException.unreadable("it is not UTF-8 text");
    }
    return text.startsWith("\uFEFF") ? text.substring(1) : text;
  }

  private static Header header(Parser parser) {
    if (!parser.hasNext()) {
      throw InvalidImportFileException.invalidHeader();
    }
    Line line = parser.next(MAX_COLUMNS + 1);
    if (line.blank() || line.count() > MAX_COLUMNS) {
      throw InvalidImportFileException.invalidHeader();
    }
    List<String> names = new ArrayList<>(line.cells().stream()
        .map(name -> name.toLowerCase(Locale.ROOT))
        .toList());
    // Spreadsheets often export empty trailing columns.
    while (names.getLast().isEmpty()) {
      names.removeLast();
    }
    Set<String> seen = new HashSet<>();
    for (String name : names) {
      if (!KNOWN.contains(name) || !seen.add(name)) {
        throw InvalidImportFileException.invalidHeader();
      }
    }
    if (!seen.containsAll(List.of("sku", "name", "unit"))) {
      throw InvalidImportFileException.invalidHeader();
    }
    return new Header(names, line.count());
  }

  /** @param width all the header's cells, the empty trailing ones included */
  private record Header(List<String> names, int width) {

    ProductFile.Row row(int number, Line line) {
      boolean wellFormed = line.count() == width
          && line.cells().subList(names.size(), width).stream()
              .allMatch(String::isEmpty);
      return new ProductFile.Row(number, wellFormed,
          cell(line, wellFormed, "sku"), cell(line, wellFormed, "name"),
          cell(line, wellFormed, "description"),
          cell(line, wellFormed, "unit"));
    }

    private String cell(Line line, boolean wellFormed, String column) {
      int index = names.indexOf(column);
      return wellFormed && index >= 0 ? line.cells().get(index) : "";
    }
  }

  /** One CSV record: its first cells, and how many it really has. */
  private record Line(List<String> cells, int count, boolean blank) {}

  private static final class Parser {

    private final String text;
    private final char separator;
    private int position;
    private int line = 1;

    Parser(String text) {
      this.text = text;
      int end = 0;
      while (end < text.length() && !isEndOfLine(text.charAt(end))) {
        end++;
      }
      this.separator = text.substring(0, end).indexOf(';') >= 0 ? ';' : ',';
    }

    boolean hasNext() {
      return position < text.length();
    }

    Line next(int keep) {
      List<String> cells = new ArrayList<>();
      int count = 0;
      boolean blank = true;
      while (true) {
        String cell = trim(field());
        blank &= cell.isEmpty();
        if (count++ < keep) {
          cells.add(cell);
        }
        if (position < text.length() && text.charAt(position) == separator) {
          position++;
          continue;
        }
        endOfLine();
        return new Line(cells, count, blank);
      }
    }

    private String field() {
      if (position < text.length() && text.charAt(position) == '"') {
        return quotedField();
      }
      int start = position;
      while (position < text.length() && text.charAt(position) != separator
          && !isEndOfLine(text.charAt(position))) {
        if (text.charAt(position) == '"') {
          throw unreadable("unexpected quote");
        }
        position++;
      }
      return text.substring(start, position);
    }

    private String quotedField() {
      StringBuilder value = new StringBuilder();
      int opening = line;
      position++;
      while (position < text.length()) {
        char character = text.charAt(position++);
        if (character != '"') {
          value.append(character);
          // Physical lines, for the error messages only.
          if (character == '\n' || character == '\r'
              && (position >= text.length() || text.charAt(position) != '\n')) {
            line++;
          }
        } else if (position < text.length() && text.charAt(position) == '"') {
          value.append('"');
          position++;
        } else {
          if (position < text.length() && text.charAt(position) != separator
              && !isEndOfLine(text.charAt(position))) {
            throw unreadable("text after a closing quote");
          }
          return value.toString();
        }
      }
      // Where it was opened: the end of the file would not help.
      throw InvalidImportFileException.unreadable(
          "a quote is not closed, line " + opening);
    }

    private void endOfLine() {
      if (position >= text.length()) {
        return;
      }
      if (text.charAt(position++) == '\r' && position < text.length()
          && text.charAt(position) == '\n') {
        position++;
      }
      line++;
    }

    private InvalidImportFileException unreadable(String detail) {
      return InvalidImportFileException.unreadable(detail + ", line " + line);
    }

    private static boolean isEndOfLine(char character) {
      return character == '\r' || character == '\n';
    }

    /** {@code strip()} plus the non-breaking spaces spreadsheets leave. */
    private static String trim(String value) {
      int start = 0;
      int end = value.length();
      while (start < end && isSpace(value.charAt(start))) {
        start++;
      }
      while (end > start && isSpace(value.charAt(end - 1))) {
        end--;
      }
      return value.substring(start, end);
    }

    private static boolean isSpace(char character) {
      return Character.isWhitespace(character) || character == '\u00A0'
          || character == '\u2007' || character == '\u202F';
    }
  }
}
