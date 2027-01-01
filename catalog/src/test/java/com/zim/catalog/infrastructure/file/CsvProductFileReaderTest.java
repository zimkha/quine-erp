package com.zim.catalog.infrastructure.file;

import com.zim.catalog.application.exception.InvalidImportFileException;
import com.zim.catalog.application.port.ProductFile;
import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvProductFileReaderTest {

  private final CsvProductFileReader reader = new CsvProductFileReader();

  @Test
  void shouldReadABomSemicolonsAndQuotedValues() {
    List<ProductFile.Row> rows = read("\uFEFFsku;name;description;unit\r\n"
        + "FER-12;Fer à béton;\"Barre ; \"\"HA\"\"\nsur deux lignes\";PIECE\r\n");

    assertThat(rows).singleElement().isEqualTo(new ProductFile.Row(2, true,
        "FER-12", "Fer à béton", "Barre ; \"HA\"\nsur deux lignes", "PIECE"));
  }

  @Test
  void shouldReadCommasAnyColumnOrderAndEveryLineEnding() {
    for (String end : new String[] {"\n", "\r", "\r\n"}) {
      assertThat(read("Unit,NAME,Sku" + end + "BAG,Ciment,c1" + end
          + "KG,Sable,c2"))
          .extracting(ProductFile.Row::sku, ProductFile.Row::description)
          .containsExactly(
              org.assertj.core.groups.Tuple.tuple("c1", ""),
              org.assertj.core.groups.Tuple.tuple("c2", ""));
    }
  }

  @Test
  void shouldNumberSpreadsheetRowsAndLeaveOutBlankOnes() {
    assertThat(read("sku;name;description;unit\n"
        + "a;n;\"l1\nl2\nl3\";BAG\n\n;;;\nb;n;;BAG\n\n"))
        .extracting(ProductFile.Row::number)
        .containsExactly(2, 5);
  }

  @Test
  void shouldTrimNonBreakingSpacesAtTheEndsOnly() {
    assertThat(read("sku;name;unit\n\u00a0a\u202f b\u2007;\u00a0n ; BAG \n"))
        .singleElement()
        .isEqualTo(new ProductFile.Row(2, true, "a\u202f b", "n", "", "BAG"));
  }

  @Test
  void shouldTolerateEmptyTrailingColumnsButNotValuesInThem() {
    List<ProductFile.Row> rows =
        read("sku;name;unit;;\na;n;BAG;;\nb;n;BAG;;x\n");

    assertThat(rows).extracting(ProductFile.Row::wellFormed)
        .containsExactly(true, false);
  }

  @Test
  void shouldFlagARowWhoseCellCountDiffers() {
    assertThat(read("sku;name;unit\na;n\nb;n;BAG;x\n"))
        .extracting(ProductFile.Row::wellFormed)
        .containsExactly(false, false);
  }

  @Test
  void shouldRefuseWhatIsNotUtf8Text() {
    String csv = "sku;name;unit\na;béton;BAG\n";
    for (byte[] content : new byte[][] {
        csv.getBytes(Charset.forName("windows-1252")),
        csv.getBytes(StandardCharsets.UTF_16),
        {'P', 'K', 3, 4, 1},
        "sku;name;unit\na;\u0000;BAG".getBytes(StandardCharsets.UTF_8),
        "sku;name;unit\na;\uFFFD;BAG".getBytes(StandardCharsets.UTF_8)}) {
      refused(content, "IMPORT_FILE_UNREADABLE");
    }
  }

  @Test
  void shouldRefuseWrongQuotesWithoutQuotingTheContent() {
    for (String row : new String[] {
        "a;\"secret;BAG", "a;se\"cret;BAG", "a;\"secret\"x;BAG"}) {
      assertThatThrownBy(() -> read("sku;name;unit\n" + row))
          .isInstanceOf(InvalidImportFileException.class)
          .hasMessageContaining("line 2")
          .hasMessageNotContaining("secret");
    }
  }

  @Test
  void shouldPointAtTheLineWhereAnUnclosedQuoteOpens() {
    for (String end : new String[] {"\n", "\r", "\r\n"}) {
      assertThatThrownBy(() -> read(String.join(end,
          "sku;name;unit", "a;n;BAG", "b;\"n;BAG", "c;n;BAG", "d;n;BAG")))
          .hasMessageEndingWith("line 3");
    }
  }

  @Test
  void shouldRefuseAWrongHeader() {
    for (String header : new String[] {
        "", "sku;name", "sku;name;unit;price", "sku;name;unit;SKU",
        "sku;;name;unit", "sku\tname\tunit",
        "sku;name;unit" + ";".repeat(48)}) {
      refused(bytes(header + "\na;n;BAG"), "IMPORT_INVALID_HEADER");
    }
    refused(bytes(""), "IMPORT_INVALID_HEADER");
  }

  @Test
  void shouldLowerCaseTheHeaderWhateverTheLocale() {
    Locale previous = Locale.getDefault();
    Locale.setDefault(Locale.forLanguageTag("tr"));
    try {
      assertThat(read("SKU;NAME;UNIT;DESCRIPTION\na;n;BAG;d"))
          .singleElement()
          .extracting(ProductFile.Row::description).isEqualTo("d");
    } finally {
      Locale.setDefault(previous);
    }
  }

  @Test
  void shouldRefuseAFileWithoutDataOrWithTooManyRows() {
    refused(bytes("sku;name;unit\n;;\n\n"), "IMPORT_NO_ROWS");
    String header = "sku;name;unit\n";
    assertThat(read(header + "a;n;BAG\n".repeat(5000) + ";;\n")).hasSize(5000);
    refused(bytes(header + "a;n;BAG\n".repeat(5001)), "IMPORT_TOO_MANY_ROWS");
  }

  private List<ProductFile.Row> read(String text) {
    return reader.read(bytes(text)).rows();
  }

  private void refused(byte[] content, String code) {
    assertThatThrownBy(() -> reader.read(content))
        .isInstanceOf(InvalidImportFileException.class)
        .extracting("code").isEqualTo(code);
  }

  private static byte[] bytes(String text) {
    return text.getBytes(StandardCharsets.UTF_8);
  }
}
