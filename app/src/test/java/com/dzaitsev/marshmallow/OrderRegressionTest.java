package com.dzaitsev.marshmallow;

import com.dzaitsev.marshmallow.dto.Delivery;
import com.dzaitsev.marshmallow.dto.Order;
import com.dzaitsev.marshmallow.dto.OrderLine;
import com.dzaitsev.marshmallow.utils.MoneyUtils;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

public class OrderRegressionTest {
    @Test
    public void parsesFractionalRublesAndRejectsInvalidInput() {
        assertEquals(12.50, MoneyUtils.stringToDouble("12,50 ₽"), 0d);
        assertEquals(12.50, MoneyUtils.stringToDouble("12.50"), 0d);
        assertNull(MoneyUtils.stringToDouble("12,5x"));
        assertNull(MoneyUtils.stringToDouble("."));
    }

    @Test
    public void fullyPaidFractionalBalanceIsZero() {
        assertEquals(0d, MoneyUtils.remaining(0.1d + 0.2d, 0.1d, 0.2d), 0d);
        assertEquals(0.01d, MoneyUtils.remaining(20.31, 20d, 0.30), 0d);
    }

    @Test
    public void comparesOrderLinesWithoutServerIds() {
        OrderLine first = new OrderLine();
        first.setNum(1);
        first.setCount(2);
        OrderLine second = new OrderLine();
        second.setNum(2);
        second.setCount(3);

        Order order = Order.builder().orderLines(List.of(first, second)).build();
        Order sameOrder = Order.builder().orderLines(List.of(second, first)).build();

        assertEquals(order, sameOrder);
        assertEquals(order.hashCode(), sameOrder.hashCode());
    }

    @Test
    public void deliveriesDistinguishOrdersWithIdenticalContents() {
        Delivery first = new Delivery();
        first.getOrders().add(Order.builder().id(1).build());
        Delivery second = new Delivery();
        second.getOrders().add(Order.builder().id(2).build());

        assertNotEquals(first, second);
    }
}
