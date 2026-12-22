package com.dzaitsev.marshmallow.utils;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

public class MoneyUtils {
    private final static NumberFormat MONEY_WITH_CURRENCY_FORMATTER = new DecimalFormat("#0.00₽");
    private final static NumberFormat MONEY_FORMATTER = new DecimalFormat("#0.00");



    public static String moneyWithCurrencyToString(Double money) {
        return Optional.ofNullable(money)
                .map(m -> {
                    if (money - money.intValue() == 0) {
                        return String.format("%s₽", money.intValue());
                    } else {
                        return MONEY_WITH_CURRENCY_FORMATTER.format(money);
                    }
                }).orElse("");
    }

    public static String moneyToString(Double money) {
        return Optional.ofNullable(money)
                .map(m -> {
                    if (money - money.intValue() == 0) {
                        return String.format("%s", money.intValue());
                    } else {
                        return MONEY_FORMATTER.format(money);
                    }
                }).orElse("");
    }

    public static Double stringToDouble(String money) {
        if (money == null) return null;
        String normalized = money.trim().replaceFirst("₽$", "").trim().replace(',', '.');
        if (!normalized.matches("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")) return null;
        if (new BigDecimal(normalized).scale() > 2) return null;
        double value = Double.parseDouble(normalized);
        return Double.isFinite(value) ? value : null;
    }

    public static double addPayment(Double current, double amount) {
        return BigDecimal.valueOf(current == null ? 0d : current)
                .add(BigDecimal.valueOf(amount)).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    public static double remaining(double total, Double prepayment, Double paid) {
        return BigDecimal.valueOf(total)
                .subtract(BigDecimal.valueOf(prepayment == null ? 0d : prepayment))
                .subtract(BigDecimal.valueOf(paid == null ? 0d : paid))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
