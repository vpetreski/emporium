package io.emporium.payments.api;

import io.emporium.shared.domain.InvalidValueException;
import java.time.YearMonth;

public record PaymentCard(String number, int expiryMonth, int expiryYear, String cvc, String holderName) {

    private static final int MAX_HOLDER_NAME_LENGTH = 100;

    public PaymentCard {
        String digits = number == null ? "" : number.replaceAll("[\\s-]", "");
        if (!digits.matches("\\d{12,19}") || !passesLuhnCheck(digits)) {
            throw new InvalidValueException("card number is not valid");
        }
        if (expiryMonth < 1 || expiryMonth > 12) {
            throw new InvalidValueException("expiry month must be between 1 and 12");
        }
        if (expiryYear < 2000 || expiryYear > 2100) {
            throw new InvalidValueException("expiry year is not valid");
        }
        if (cvc == null || !cvc.matches("\\d{3,4}")) {
            throw new InvalidValueException("security code must be 3 or 4 digits");
        }
        String holder = holderName == null ? "" : holderName.strip();
        if (holder.isEmpty() || holder.length() > MAX_HOLDER_NAME_LENGTH) {
            throw new InvalidValueException("cardholder name is required and must be at most 100 characters");
        }
        number = digits;
        holderName = holder;
    }

    public String brand() {
        if (number.startsWith("4")) {
            return "VISA";
        }
        if (number.matches("5[1-5].*|2(2[2-9]|[3-6]\\d|7[01]|720).*")) {
            return "MASTERCARD";
        }
        if (number.matches("3[47].*")) {
            return "AMEX";
        }
        return "CARD";
    }

    public String lastFour() {
        return number.substring(number.length() - 4);
    }

    public boolean isExpiredAt(YearMonth month) {
        return YearMonth.of(expiryYear, expiryMonth).isBefore(month);
    }

    @Override
    public String toString() {
        return "PaymentCard[" + brand() + " ending " + lastFour() + "]";
    }

    private static boolean passesLuhnCheck(String digits) {
        int sum = 0;
        boolean doubled = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int digit = digits.charAt(i) - '0';
            if (doubled) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubled = !doubled;
        }
        return sum % 10 == 0;
    }
}
