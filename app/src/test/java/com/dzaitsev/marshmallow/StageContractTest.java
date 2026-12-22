package com.dzaitsev.marshmallow;

import com.dzaitsev.marshmallow.dto.Delivery;
import com.dzaitsev.marshmallow.dto.Order;
import com.dzaitsev.marshmallow.dto.OrderStatus;
import com.dzaitsev.marshmallow.dto.authorization.response.JwtSignUpResponse;
import com.dzaitsev.marshmallow.dto.response.ResultResponse;
import com.dzaitsev.marshmallow.service.api.OrdersApi;
import com.dzaitsev.marshmallow.utils.GsonExt;
import com.dzaitsev.marshmallow.utils.MoneyUtils;

import org.junit.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import static org.junit.Assert.*;

public class StageContractTest {
    @Test public void courierReportsOnlyOneOrderWithoutUpdatingPaymentOrDraft() {
        Delivery delivery = new Delivery();
        delivery.setVersion(5L);
        Order one = Order.builder().id(1).orderStatus(OrderStatus.IN_DELIVERY).paySum(12.5).build();
        Order two = Order.builder().id(2).orderStatus(OrderStatus.IN_DELIVERY).build();
        delivery.setOrders(List.of(one, two));
        Delivery updated = delivery.withShippedOrder(1);
        assertEquals(Long.valueOf(5), updated.getVersion());
        assertEquals(OrderStatus.IN_DELIVERY, one.getOrderStatus());
        assertEquals(OrderStatus.SHIPPED, updated.getOrders().get(0).getOrderStatus());
        assertEquals(12.5, updated.getOrders().get(0).getPaySum(), 0.0);
        assertEquals(OrderStatus.IN_DELIVERY, updated.getOrders().get(1).getOrderStatus());
        assertThrows(IllegalArgumentException.class, () -> updated.withShippedOrder(1));
    }

    private OrdersApi api(int lastStatus) {
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            var url = chain.request().url();
            boolean first = "0".equals(url.queryParameter("page"));
            int id = first ? 12 : 3;
            String json = "{\"success\":true,\"data\":[{\"id\":" + id + "}]}";
            return new okhttp3.Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(first ? 200 : lastStatus).message("Test")
                    .header("X-Has-Next", Boolean.toString(first))
                    .body(ResponseBody.create(MediaType.get("application/json"), json)).build();
        }).build();
        return new Retrofit.Builder().baseUrl("https://test.invalid/").client(client)
                .addConverterFactory(GsonConverterFactory.create(GsonExt.getGson()))
                .build().create(OrdersApi.class);
    }

    @Test public void searchIncludesAllPagesAndCloningStartsAtZero() throws Exception {
        var call = api(200).getOrders(null, null, null);
        assertEquals("100", call.request().url().queryParameter("size"));
        var result = new CompletableFuture<List<Order>>();
        call.enqueue(new Callback<>() {
            @Override public void onResponse(Call<ResultResponse<List<Order>>> request,
                                             Response<ResultResponse<List<Order>>> response) {
                result.complete(response.body().getData());
            }
            @Override public void onFailure(Call<ResultResponse<List<Order>>> request, Throwable error) {
                result.completeExceptionally(error);
            }
        });
        var orders = result.get(5, TimeUnit.SECONDS);
        assertEquals(2, orders.size());
        assertEquals(Integer.valueOf(3), orders.get(1).getId());
        assertEquals("0", call.clone().request().url().queryParameter("page"));
    }

    @Test public void failureOnNextPageDoesNotShowPartialList() throws Exception {
        var response = api(503).getOrdersForDelivery().execute();
        assertEquals(503, response.code());
        assertNull(response.body());
    }

    @Test public void displaysSpringErrorsAndLegacyMessages() {
        var gson = GsonExt.getGson();
        var error = gson.fromJson("{\"message\":\"Код неверный\",\"errorCode\":\"AUTH001\"}", ResultResponse.class);
        assertEquals("AUTH001", error.getErrorCode());
        assertEquals("Код неверный", error.getErrorMessage());
        assertEquals("Ошибка", gson.fromJson("{\"errorMessage\":\"Ошибка\"}", ResultResponse.class).getErrorMessage());
    }

    @Test public void cooldownIsIndependentOfExpiry() {
        var response = GsonExt.getGson().fromJson(
                "{\"verificationCodeTtl\":900,\"resendCooldownSeconds\":45}", JwtSignUpResponse.class);
        assertEquals(45, response.getResendCooldownSeconds());
        assertEquals(900, response.getVerificationCodeTtl());
    }

    @Test public void readsIsoTimesAndFractionalSeconds() {
        var delivery = GsonExt.getGson().fromJson(
                "{\"start\":\"09:45:00\",\"createDate\":\"2026-02-01T10:20:30.123456\"}", Delivery.class);
        assertEquals(LocalTime.of(9, 45), delivery.getStart());
        assertEquals(123456000, delivery.getCreateDate().getNano());
    }

    @Test public void preservesKopecksOnCatalogRoundTrip() {
        assertEquals(520.50, MoneyUtils.stringToDouble(MoneyUtils.moneyToString(520.50)), 0);
        assertEquals(520.50, MoneyUtils.stringToDouble("520,50 ₽"), 0);
        assertNull(MoneyUtils.stringToDouble("1.234"));
    }

    @Test public void addingPaymentsDoesNotExceedBackendScale() {
        assertEquals(0.30, MoneyUtils.addPayment(0.1, 0.2), 0);
    }
}
