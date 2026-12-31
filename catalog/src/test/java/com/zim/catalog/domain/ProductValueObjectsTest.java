package com.zim.catalog.domain;

import com.zim.catalog.domain.exception.InvalidValueException;
import com.zim.catalog.domain.valueobject.ProductDescription;
import com.zim.catalog.domain.valueobject.ProductName;
import com.zim.catalog.domain.valueobject.Sku;
import com.zim.catalog.domain.valueobject.UnitOfMeasure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductValueObjectsTest {

  @Test
  void shouldStripAndUpperCaseTheSku() {
    assertThat(new Sku("  ciment-50kg ").value()).isEqualTo("CIMENT-50KG");
  }

  @Test
  void shouldUpperCaseTheSkuWhateverTheServerLocale() {
    Locale previous = Locale.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("tr"));
      assertThat(new Sku("vis-i").value()).isEqualTo("VIS-I");
    } finally {
      Locale.setDefault(previous);
    }
  }

  @Test
  void shouldAcceptOneToEightyCharacters() {
    assertThat(new Sku("a").value()).isEqualTo("A");
    assertThat(new Sku("A".repeat(80)).value()).hasSize(80);
    assertInvalid(() -> new Sku("A".repeat(81)), "INVALID_SKU");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "-A", "A B", "stra\u00dfe", "v\u0131s", "\ufb01l", "A\u00e9"})
  void shouldRefuseAMalformedSku(String value) {
    assertInvalid(() -> new Sku(value), "INVALID_SKU");
  }

  @Test
  void shouldCheckTheName() {
    assertThat(new ProductName("  Ciment 50 kg ").value()).isEqualTo("Ciment 50 kg");
    assertInvalid(() -> new ProductName(" "), "INVALID_PRODUCT_NAME");
    assertInvalid(() -> new ProductName("A".repeat(201)), "INVALID_PRODUCT_NAME");
    assertInvalid(() -> new ProductName("A\u0000B"), "INVALID_PRODUCT_NAME");
  }

  @Test
  void shouldTreatABlankDescriptionAsNone() {
    assertThat(ProductDescription.ofNullable(null)).isNull();
    assertThat(ProductDescription.ofNullable("  ")).isNull();
    assertThat(ProductDescription.ofNullable("a\nb").value()).isEqualTo("a\nb");
    assertInvalid(() -> ProductDescription.ofNullable("a\u0000b"),
        "INVALID_PRODUCT_DESCRIPTION");
    assertInvalid(() -> ProductDescription.ofNullable("a".repeat(2001)),
        "INVALID_PRODUCT_DESCRIPTION");
  }

  @Test
  void shouldRefuseHalfOfASurrogatePair() {
    assertInvalid(() -> new ProductName("a\ud800b"), "INVALID_PRODUCT_NAME");
    assertInvalid(() -> ProductDescription.ofNullable("a\udc00"),
        "INVALID_PRODUCT_DESCRIPTION");
    assertThat(new ProductName("a\ud83d\ude00").value()).isEqualTo("a\ud83d\ude00");
  }

  @Test
  void shouldOnlyAcceptTheListedUnits() {
    assertThat(UnitOfMeasure.parse("BAG")).isEqualTo(UnitOfMeasure.BAG);
    assertInvalid(() -> UnitOfMeasure.parse("bag"), "INVALID_UNIT");
    assertInvalid(() -> UnitOfMeasure.parse("TONNE"), "INVALID_UNIT");
  }

  private static void assertInvalid(Runnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOf(InvalidValueException.class)
        .extracting("code")
        .isEqualTo(code);
  }
}
