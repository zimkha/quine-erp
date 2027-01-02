package com.zim.supplier.domain;

import com.zim.shared.domain.InvalidValueException;
import com.zim.supplier.domain.valueobject.Address;
import com.zim.supplier.domain.valueobject.City;
import com.zim.supplier.domain.valueobject.Country;
import com.zim.supplier.domain.valueobject.PaymentTerm;
import com.zim.supplier.domain.valueobject.SupplierCode;
import com.zim.supplier.domain.valueobject.SupplierName;
import com.zim.supplier.domain.valueobject.SupplierNote;
import com.zim.shared.value.EmailAddress;
import com.zim.shared.value.PhoneNumber;
import com.zim.supplier.domain.valueobject.TaxIdentifier;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SupplierValueObjectsTest {

  @Test
  void shouldNormalizeAPhoneHoweverItIsWritten() {
    for (String written : new String[] {"+221 77 123-45.67",
        "00221 (77) 123 45 67", "+221771234567", "\u00a0+221\u202f771234567 "}) {
      assertThat(PhoneNumber.ofNullable(written).value())
          .isEqualTo("+221771234567");
    }
    assertThat(PhoneNumber.ofNullable("  ")).isNull();
    assertThat(PhoneNumber.ofNullable("+12345678").value()).hasSize(9);
    assertThat(PhoneNumber.ofNullable("+123456789012345").value()).hasSize(16);
  }

  @Test
  void shouldRefuseAPhoneWithoutItsCountryCodeOrNotANumber() {
    for (String written : new String[] {"77 123 45 67", "+33 (0)6 12 34 56 78",
        "+33(0)612345678", "+1234567", "+1234567890123456", "+0221771234567",
        "+22177123456a", "+221771234567/78", "+221\u0667\u0667123456", "++22177123456",
        "+221\t771234567"}) {
      refused(() -> PhoneNumber.ofNullable(written), "INVALID_PHONE");
    }
  }

  @Test
  void shouldReadASearchedTextAsANumberOnlyWhenItLooksLikeOne() {
    assertThat(PhoneNumber.searchDigits("77 123 45 67")).contains("771234567");
    assertThat(PhoneNumber.searchDigits("00221 77 123")).contains("+22177123");
    assertThat(PhoneNumber.searchDigits("06 12 34 56 78")).contains("612345678");
    assertThat(PhoneNumber.searchDigits("(77) 12")).contains("7712");
    for (String query : new String[] {"", "0", "00", "+", "diop", "FOU-1", "7%"}) {
      assertThat(PhoneNumber.searchDigits(query)).as(query).isEmpty();
    }
  }

  @Test
  void shouldKeepACodeUpperCasedAndReserveTheGeneratedPrefix() {
    assertThat(SupplierCode.entered("  gros-12 ").value()).isEqualTo("GROS-12");
    assertThat(SupplierCode.entered(" ")).isNull();
    assertThat(SupplierCode.entered(null)).isNull();
    refused(() -> SupplierCode.entered("fou-1"), "RESERVED_SUPPLIER_CODE");
    for (String code : new String[] {"-A", "A B", "\u0131A", "A".repeat(31)}) {
      refused(() -> SupplierCode.entered(code), "INVALID_SUPPLIER_CODE");
    }
  }

  @Test
  void shouldGenerateCodesWithAsciiDigitsInAnyLocale() {
    Locale before = Locale.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));
      assertThat(SupplierCode.generated(1).value()).isEqualTo("FOU-000001");
      assertThat(SupplierCode.generated(1_000_000).value())
          .isEqualTo("FOU-1000000");
    } finally {
      Locale.setDefault(before);
    }
  }

  @Test
  void shouldTrimTextAndTreatBlankAsAbsent() {
    assertThat(new SupplierName("\u00a0Awa Diop ").value()).isEqualTo("Awa Diop");
    assertThat(City.ofNullable("\u00a0 ")).isNull();
    assertThat(Address.ofNullable(null)).isNull();
    assertThat(SupplierNote.ofNullable("a\nb\tc").value()).isEqualTo("a\nb\tc");
    refused(() -> new SupplierName("\u00a0"), "INVALID_SUPPLIER_NAME");
    refused(() -> new SupplierName("a\u0000"), "INVALID_SUPPLIER_NAME");
    refused(() -> new SupplierName("a\nb"), "INVALID_SUPPLIER_NAME");
    refused(() -> new SupplierName("a\u2028b"), "INVALID_SUPPLIER_NAME");
    refused(() -> new SupplierName("a\uD800"), "INVALID_SUPPLIER_NAME");
    refused(() -> City.ofNullable("c".repeat(101)), "INVALID_CITY");
    refused(() -> Address.ofNullable("a\rb"), "INVALID_ADDRESS");
    refused(() -> TaxIdentifier.ofNullable("a\u0007"), "INVALID_TAX_IDENTIFIER");
    refused(() -> SupplierNote.ofNullable("a\u0000"), "INVALID_SUPPLIER_NOTE");
  }

  @Test
  void shouldLowerCaseAnAsciiEmail() {
    assertThat(EmailAddress.ofNullable(" Awa@Example.COM ").value())
        .isEqualTo("awa@example.com");
    refused(() -> EmailAddress.ofNullable("awa@local"), "INVALID_EMAIL");
    refused(() -> EmailAddress.ofNullable("\u212a@example.com"), "INVALID_EMAIL");
  }

  @Test
  void shouldAcceptAWholePaymentTermFromZeroToAYearOnly() {
    assertThat(PaymentTerm.ofNullable(null)).isNull();
    for (String days : new String[] {"0", "30", "365", "30.0", "3E1"}) {
      assertThat(PaymentTerm.ofNullable(new BigDecimal(days)).days())
          .isEqualTo(new BigDecimal(days).intValueExact());
    }
    for (String days : new String[] {"-1", "366", "30.5", "0.1",
        "1E1000000000", "1E-1000000000", "99999999999999999999"}) {
      refused(() -> PaymentTerm.ofNullable(new BigDecimal(days)),
          "INVALID_PAYMENT_TERM");
    }
    refused(() -> new PaymentTerm(366), "INVALID_PAYMENT_TERM");
    refused(() -> Country.ofNullable("c".repeat(101)), "INVALID_COUNTRY");
    assertThat(Country.ofNullable(" ")).isNull();
  }

  private static void refused(Runnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOf(InvalidValueException.class)
        .extracting("code").isEqualTo(code);
  }
}
