package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CreditRequestValidatorTest {

    private static final String TAX_ID = "1234567890";
    private static final BigDecimal AMOUNT = new BigDecimal("50000.00");

    @Test
    void acceptsValidRequest() {
        assertDoesNotThrow(() -> CreditRequestValidator.validate(new CreditRequest(TAX_ID, AMOUNT, 24)));
    }

    @Test
    void rejectsNullRequest() {
        assertThrows(IllegalArgumentException.class, () -> CreditRequestValidator.validate(null));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"123456789", "12345678901", "12345abcde", " 1234567890", "１２３４５６７８９０"})
    void rejectsInvalidTaxId(String taxId) {
        assertThrows(IllegalArgumentException.class,
                () -> CreditRequestValidator.validate(new CreditRequest(taxId, AMOUNT, 12)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1000.00", "1000", "1000000.00", "999999.99"})
    void acceptsAmountInsideRange(String amount) {
        assertDoesNotThrow(
                () -> CreditRequestValidator.validate(new CreditRequest(TAX_ID, new BigDecimal(amount), 12)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"999.99", "1000000.01", "0", "-5000"})
    void rejectsAmountOutsideRange(String amount) {
        assertThrows(IllegalArgumentException.class,
                () -> CreditRequestValidator.validate(new CreditRequest(TAX_ID, new BigDecimal(amount), 12)));
    }

    @Test
    void rejectsNullAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> CreditRequestValidator.validate(new CreditRequest(TAX_ID, null, 12)));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 60, 120})
    void acceptsTermInsideRange(int term) {
        assertDoesNotThrow(() -> CreditRequestValidator.validate(new CreditRequest(TAX_ID, AMOUNT, term)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 121, 1000})
    void rejectsTermOutsideRange(int term) {
        assertThrows(IllegalArgumentException.class,
                () -> CreditRequestValidator.validate(new CreditRequest(TAX_ID, AMOUNT, term)));
    }
}
