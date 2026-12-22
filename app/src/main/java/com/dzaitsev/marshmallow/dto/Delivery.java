package com.dzaitsev.marshmallow.dto;

import androidx.annotation.NonNull;

import com.dzaitsev.marshmallow.utils.GsonExt;
import com.dzaitsev.marshmallow.utils.StringUtils;
import com.dzaitsev.marshmallow.utils.authorization.AuthorizationHelper;
import com.google.gson.Gson;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.AbstractMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Delivery implements Serializable, Cloneable {

    private Integer id;

    private Long version;
    private LocalDateTime createDate;
    private User executor;

    private User createUser;
    private LocalDate deliveryDate;
    private LocalTime start;
    private LocalTime end;
    private String comment;
    private List<Order> orders = new ArrayList<>();

    private DeliveryStatus deliveryStatus;

    public Delivery withShippedOrder(Integer orderId) {
        Delivery update = clone();
        Order target = update.getOrders().stream()
                .filter(o -> Objects.equals(o.getId(), orderId) && o.getOrderStatus() == OrderStatus.IN_DELIVERY)
                .findFirst().orElseThrow(IllegalArgumentException::new);
        target.setOrderStatus(OrderStatus.SHIPPED);
        // The server derives the route status from all shipped orders.
        return update;
    }

    public boolean isMy() {
        return createUser == null || AuthorizationHelper.getInstance().getUserData()
                .map(User::getId)
                .filter(f -> f.equals(createUser.getId()))
                .isPresent();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Delivery delivery = (Delivery) o;
        return Objects.equals(deliveryDate, delivery.deliveryDate)
                && Objects.equals(executor, delivery.executor)
                && Objects.equals(start, delivery.start) && Objects.equals(end, delivery.end)
                && Objects.equals(StringUtils.normalize(comment), StringUtils.normalize(delivery.comment))
                && Objects.equals(deliveryStatus, delivery.deliveryStatus)
                && ordersById().equals(delivery.ordersById());
    }

    @Override
    public int hashCode() {
        return Objects.hash(deliveryDate, start, end, executor, StringUtils.normalize(comment),
                deliveryStatus, ordersById());
    }

    private Set<Map.Entry<Integer, Order>> ordersById() {
        Set<Map.Entry<Integer, Order>> ordersById = new HashSet<>();
        for (Order order : getOrders()) {
            ordersById.add(new AbstractMap.SimpleImmutableEntry<>(order.getId(), order));
        }
        return ordersById;
    }

    @NonNull
    @Override
    public Delivery clone() {
        Gson gson = GsonExt.getGson();
        return gson.fromJson(gson.toJson(this), Delivery.class);
    }
}
