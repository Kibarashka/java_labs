package ua.kpi.comsys.vthreads;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class CreditRequestValidator {

    private static final Pattern TAX_ID = Pattern.compile("\\d{10}");
    private static final BigDecimal MIN_AMOUNT = new BigDecimal("1000.00");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000.00");
    private static final int MIN_TERM = 1;
    private static final int MAX_TERM = 120;

    private CreditRequestValidator() {
    }

    public static void validate(CreditRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request cannot be null");
        }
        if (request.taxId() == null || !TAX_ID.matcher(request.taxId()).matches()) {
            throw new IllegalArgumentException("taxId must consist of exactly 10 digits");
        }
        BigDecimal amount = request.requestedAmount();
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("requestedAmount must be in range [1000.00, 1000000.00]");
        }
        if (request.termMonths() < MIN_TERM || request.termMonths() > MAX_TERM) {
            throw new IllegalArgumentException("termMonths must be in range [1, 120]");
        }
    }
}
