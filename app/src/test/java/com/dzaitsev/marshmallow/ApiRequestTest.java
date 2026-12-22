package com.dzaitsev.marshmallow;

import com.dzaitsev.marshmallow.dto.Client;
import com.dzaitsev.marshmallow.dto.Delivery;
import com.dzaitsev.marshmallow.dto.Good;
import com.dzaitsev.marshmallow.dto.Order;
import com.dzaitsev.marshmallow.service.NetworkService;

import org.junit.Test;

import retrofit2.Call;

import static org.junit.Assert.assertEquals;

public class ApiRequestTest {
    @Test
    public void createsAndUpdatesUseThePublicApiRoutes() {
        NetworkService network = NetworkService.getInstance();

        assertRoute(network.getOrdersApi().saveOrder(Order.builder().build()), "POST", "/orders");
        assertRoute(network.getOrdersApi().saveOrder(Order.builder().id(1).build()), "PUT", "/orders/1");

        Delivery delivery = new Delivery();
        assertRoute(network.getDeliveryApi().saveDelivery(delivery), "POST", "/delivery");
        delivery.setId(2);
        assertRoute(network.getDeliveryApi().saveDelivery(delivery), "PUT", "/delivery/2");

        Client client = new Client();
        assertRoute(network.getClientsApi().saveClient(client), "POST", "/clients");
        client.setId(3);
        assertRoute(network.getClientsApi().saveClient(client), "PUT", "/clients/3");

        Good good = new Good();
        assertRoute(network.getGoodsApi().saveGood(good), "POST", "/goods");
        good.setId(4);
        assertRoute(network.getGoodsApi().saveGood(good), "PUT", "/goods/4");
    }

    private void assertRoute(Call<?> call, String method, String path) {
        assertEquals(method, call.request().method());
        assertEquals("https://89.110.75.34" + path, call.request().url().toString());
    }
}
