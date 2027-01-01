package com.zim.customer.domain;

import com.zim.customer.domain.exception.InvalidValueException;
import com.zim.customer.domain.model.CustomerType;
import com.zim.customer.domain.valueobject.Address;
import com.zim.customer.domain.valueobject.City;
import com.zim.customer.domain.valueobject.CustomerCode;
import com.zim.customer.domain.valueobject.CustomerName;
import com.zim.customer.domain.valueobject.CustomerNote;
import com.zim.customer.domain.valueobject.EmailAddress;
import com.zim.customer.domain.valueobject.PhoneNumber;
import com.zim.customer.domain.valueobject.TaxIdentifier;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerValueObjectsTest {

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
    for (String query : new String[] {"", "0", "00", "+", "diop", "CLI-1", "7%"}) {
      assertThat(PhoneNumber.searchDigits(query)).as(query).isEmpty();
    }
  }

  @Test
  void shouldKeepACodeUpperCasedAndReserveTheGeneratedPrefix() {
    assertThat(CustomerCode.entered("  gros-12 ").value()).isEqualTo("GROS-12");
    assertThat(CustomerCode.entered(" ")).isNull();
    assertThat(CustomerCode.entered(null)).isNull();
    refused(() -> CustomerCode.entered("cli-1"), "RESERVED_CUSTOMER_CODE");
    for (String code : new String[] {"-A", "A B", "\u0131A", "A".repeat(31)}) {
      refused(() -> CustomerCode.entered(code), "INVALID_CUSTOMER_CODE");
    }
  }

  @Test
  void shouldGenerateCodesWithAsciiDigitsInAnyLocale() {
    Locale before = Locale.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"));
      assertThat(CustomerCode.generated(1).value()).isEqualTo("CLI-000001");
      assertThat(CustomerCode.generated(1_000_000).value())
          .isEqualTo("CLI-1000000");
    } finally {
      Locale.setDefault(before);
    }
  }

  @Test
  void shouldTrimTextAndTreatBlankAsAbsent() {
    assertThat(new CustomerName("\u00a0Awa Diop ").value()).isEqualTo("Awa Diop");
    assertThat(City.ofNullable("\u00a0 ")).isNull();
    assertThat(Address.ofNullable(null)).isNull();
    assertThat(CustomerNote.ofNullable("a\nb\tc").value()).isEqualTo("a\nb\tc");
    refused(() -> new CustomerName("\u00a0"), "INVALID_CUSTOMER_NAME");
    refused(() -> new CustomerName("a\u0000"), "INVALID_CUSTOMER_NAME");
    refused(() -> new CustomerName("a\nb"), "INVALID_CUSTOMER_NAME");
    refused(() -> new CustomerName("a\u2028b"), "INVALID_CUSTOMER_NAME");
    refused(() -> new CustomerName("a\uD800"), "INVALID_CUSTOMER_NAME");
    refused(() -> City.ofNullable("c".repeat(101)), "INVALID_CITY");
    refused(() -> Address.ofNullable("a\rb"), "INVALID_ADDRESS");
    refused(() -> TaxIdentifier.ofNullable("a\u0007"), "INVALID_TAX_IDENTIFIER");
    refused(() -> CustomerNote.ofNullable("a\u0000"), "INVALID_CUSTOMER_NOTE");
  }

  @Test
  void shouldLowerCaseAnAsciiEmailAndParseTheType() {
    assertThat(EmailAddress.ofNullable(" Awa@Example.COM ").value())
        .isEqualTo("awa@example.com");
    refused(() -> EmailAddress.ofNullable("awa@local"), "INVALID_EMAIL");
    refused(() -> EmailAddress.ofNullable("\u212a@example.com"), "INVALID_EMAIL");
    assertThat(CustomerType.parse(null)).isEqualTo(CustomerType.INDIVIDUAL);
    refused(() -> CustomerType.parse(""), "INVALID_CUSTOMER_TYPE");
    refused(() -> CustomerType.parse("company"), "INVALID_CUSTOMER_TYPE");
  }

  private static void refused(Runnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOf(InvalidValueException.class)
        .extracting("code").isEqualTo(code);
  }
}
