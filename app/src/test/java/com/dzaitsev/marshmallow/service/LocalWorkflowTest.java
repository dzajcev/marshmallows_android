package com.dzaitsev.marshmallow.service;

import com.dzaitsev.marshmallow.dto.*;
import com.dzaitsev.marshmallow.dto.authorization.request.*;
import com.dzaitsev.marshmallow.dto.request.*;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.MediaType;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.time.*;
import retrofit2.Call;


/** Opt-in test for the disposable, loopback-only backend described in QA.md. */
public class LocalWorkflowTest {

    private final NetworkService n = new NetworkService("http://127.0.0.1:28080/");

    private final String domain = UUID.randomUUID()+"@example.invalid";

    <T> T check(Call<T> call, int expected) throws Exception {
        assertEquals("127.0.0.1", call.request().url().host());
        var r = call.execute();

        if (r.errorBody() != null) r.errorBody().close();
        assertEquals(call.request().url().encodedPath(), expected, r.code());
        return r.body();
    }

    String account(String email, UserRole role) throws Exception {
        var auth = n.getAuthorizationApi();
        SignUpRequest request=new SignUpRequest(email, "AndroidSample01");
        request.setFirstName("Test");
        request.setLastName("Account");
        request.setRole(role);
        var resp = check(auth.signUp(request), 200);
        n.refreshToken(resp.getToken());
        check(auth.sendCode(), 400);
        check(auth.verify(new VerificationCodeRequest("invalid")), 401);
        var p=new ProcessBuilder(
                "docker", "exec", "marshandroid-db-1", "psql", "-U", "postgres", "-Atc",
                "select code from verification_codes c join users u on u.id=c.user_id where email='"+email+"'").start();
        assertTrue(p.waitFor(10, java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(0, p.exitValue());
        String code = new String(p.getInputStream().readAllBytes()).trim();
        assertEquals(6, code.length());
        var token = check(auth.verify(new VerificationCodeRequest(code)), 200).getToken();
        n.refreshToken(token);
        assertEquals(role, check(n.getUsersApi().getMyInfo(), 200).getData().getRole());
        return token;
    }

    @Test
    public void twoRoles() throws Exception {
        org.junit.Assume.assumeTrue("1".equals(System.getenv("MARSH_LOCAL_WORKFLOW")));
        var maker=account("maker"+domain, UserRole.DEVELOPER);
        var courier=account("delivery"+domain, UserRole.DELIVERYMAN);
        var users = n.getUsersApi();
        var executor = check(users.getMyInfo(), 200).getData();
        n.refreshToken(maker);
        var inv = n.getInviteRequestsApi();
        check(inv.addInviteRequest(new AddInviteRequest(executor.getEmail())), 204);
        var invite = check(inv.getInviteRequests(InviteRequestDirection.OUTGOING, false), 200).getData().get(0);
        check(inv.deleteInviteRequest(invite.getId()), 204);
        check(inv.addInviteRequest(new AddInviteRequest(executor.getEmail())), 204);
        invite = check(inv.getInviteRequests(InviteRequestDirection.OUTGOING, false), 200).getData().get(0);
        n.refreshToken(courier);
        assertEquals(invite.getId(), check(inv.getInviteRequests(InviteRequestDirection.INCOMING, false), 200).getData().get(0).getId());
        check(inv.acceptInviteRequest(new AcceptInviteRequest(invite.getId())), 204);
        n.refreshToken(maker);
        assertTrue(check(inv.getDeliverymen(), 200).getData().contains(executor));

        var clients = n.getClientsApi();
        var c=new Client();
        c.setName("Анна");
        c.setPhone("9123456789");
        c.setLinkChannels(List.of(LinkChannel.PHONE, LinkChannel.SMS));
        check(clients.saveClient(c), 201);
        c = check(clients.getClients(true), 200).getData().get(0);
        c.setComment("чай");
        check(clients.saveClient(c), 200);
        check(clients.saveClient(c), 409);

        var files = n.getFilesApi();
        byte[] bytes = Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");
        var image=check(files.saveAttachment(MultipartBody.Part.createFormData("file", "image.png", RequestBody.create(MediaType.get("image/png"), bytes))), 200).getData();
        assertTrue(image.getUrl().startsWith("http://127.0.0.1:28333/"));
        try (var stream = new java.net.URL(image.getUrl()).openStream()) {
                assertArrayEquals(bytes, stream.readAllBytes());
        }
        var tmp=check(files.saveAttachment(MultipartBody.Part.createFormData("file", "image.png", RequestBody.create(MediaType.get("image/png"), bytes))), 200).getData();
        check(files.delete(tmp.getId()), 200);

        var goods=n.getGoodsApi();
        var g=new Good();
        g.setName("Яблоко");
        g.setPrice(150.25);
        image.setPrimary(true);
        g.setImages(List.of(image));
        g = check(goods.saveGood(g), 201).getData();
        g.setPrice(220.55);
        g = check(goods.saveGood(g), 200).getData();
        assertEquals(2, g.getPrices().size());
        check(files.delete(image.getId()), 409);

        var line = new OrderLine();
        line.setGood(g);
        line.setNum(1);
        line.setPrice(220.55);
        line.setCount(2);
        var orders = n.getOrdersApi();
        var o=Order.builder().deadline(LocalDate.now()).orderLines(List.of(line))
                .client(c).phone(c.getPhone()).needDelivery(true)
                .deliveryAddress("Тестовая, 1").orderStatus(OrderStatus.IN_LINE).build();
        check(orders.saveOrder(o), 201);
        o = check(orders.getOrders(null, null, List.of(OrderStatus.IN_LINE)), 200).getData().get(0);
        o.setOrderStatus(OrderStatus.IN_PROGRESS);
        o.setPrePaymentSum(50.0);
        check(orders.saveOrder(o), 200);
        check(orders.deleteOrder(o.getId()), 400);
        o = check(orders.getOrder(o.getId()), 200).getData();
        o.getOrderLines().get(0).setDone(true);
        o.setOrderStatus(OrderStatus.DONE);
        check(orders.saveOrder(o), 200);
        check(orders.setClientIsNotificated(o.getId()), 200);
        assertTrue(check(orders.clientIsNotificated(o.getId()), 200).getData());
        o = check(orders.getOrdersForDelivery(), 200).getData().get(0);

        var routes = n.getDeliveryApi();
        var d = new Delivery();
        d.setOrders(List.of(o));
        d.setExecutor(executor);
        d.setStart(LocalTime.of(9, 0));
        d.setEnd(LocalTime.of(11, 30));
        d.setDeliveryDate(LocalDate.now());
        check(routes.saveDelivery(d), 201);
        d = check(routes.getDeliveryByOrderId(o.getId()), 200).getData();
        check(routes.deleteDeliveryOrder(d.getId(), o.getId()), 200);
        check(routes.deleteDelivery(d.getId()), 200);
        d.setId(null);
        d.setVersion(null);
        check(routes.saveDelivery(d), 201);
        d = check(routes.getDeliveryByOrderId(o.getId()), 200).getData();
        n.refreshToken(courier);
        var assigned = check(routes.getDeliveries(null, null, null), 200).getData().get(0);
        assertEquals(d.getId(), assigned.getId());
        assigned.setDeliveryStatus(DeliveryStatus.IN_PROGRESS);
        check(routes.saveDelivery(assigned), 200);
        assigned = check(routes.getDelivery(d.getId()), 200).getData();
        check(routes.saveDelivery(assigned.withShippedOrder(o.getId())), 200);
        n.refreshToken(maker);
        assertEquals(DeliveryStatus.DONE, check(routes.getDelivery(d.getId()), 200).getData().getDeliveryStatus());
        assertEquals(OrderStatus.SHIPPED, check(orders.getOrder(o.getId()), 200).getData().getOrderStatus());
        o = check(orders.getOrder(o.getId()), 200).getData();
        o.setPaySum(391.10);
        check(orders.saveOrder(o), 200);
        assertEquals(391.10, check(orders.getOrder(o.getId()), 200).getData().getPaySum(), 0.0);

        var pickup = Order.builder().deadline(LocalDate.now()).orderLines(List.of(line))
                .client(c).phone(c.getPhone()).needDelivery(false)
                .orderStatus(OrderStatus.IN_PROGRESS).build();
        check(orders.saveOrder(pickup), 201);
        check(orders.deleteOrder(check(orders.getOrders(null, null, List.of(OrderStatus.IN_PROGRESS)), 200).getData().get(0).getId()), 200);
        line.setDone(true);
        pickup.setOrderStatus(OrderStatus.DONE);
        check(orders.saveOrder(pickup), 201);
        pickup = check(orders.getOrders(null, null, List.of(OrderStatus.DONE)), 200).getData().get(0);
        pickup.setPaySum(441.10);
        pickup.setOrderStatus(OrderStatus.ISSUED);
        check(orders.saveOrder(pickup), 200);
        assertEquals(OrderStatus.ISSUED, check(orders.getOrder(pickup.getId()), 200).getData().getOrderStatus());
        check(clients.deleteClient(c.getId()), 200);
        assertFalse(check(clients.getClients(false), 200).getData().get(0).isActive());
        check(goods.deleteGood(g.getId()), 200);
        assertFalse(check(goods.getGoods(false), 200).getData().get(0).isActive());

        for (int i = 0; i < 101; i++) {
                var row=new Client();
                row.setName("Строка "+i);
                row.setPhone("9110000"+(100+i));
                row.setLinkChannels(List.of());
                check(clients.saveClient(row), 201);
        }
        assertEquals(101, check(clients.getClients(true), 200).getData().stream().map(Client::getId).distinct().count());

        check(users.saveMyInfo(new SaveMyInfoRequest("Алла", "Лис")), 204);
        assertEquals("Алла", check(users.getMyInfo(), 200).getData().getFirstName());
        check(users.changePassword(new ChangePasswordRequest("NewTest789")), 204);
        check(users.getMyInfo(), 401);
        check(n.getAuthorizationApi().signIn(new SignInRequest("maker"+domain, "NewTest789")), 200);
    }
}
