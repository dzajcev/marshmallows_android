package com.dzaitsev.marshmallow.service.api;

import com.dzaitsev.marshmallow.dto.Client;
import com.dzaitsev.marshmallow.dto.response.ResultResponse;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ClientsApi {
    @GET("clients")
    Call<ResultResponse<List<Client>>> getClientsPage(@Query("is-active") Boolean isActive, @Query("page") int page, @Query("size") int size);

    default Call<ResultResponse<List<Client>>> getClients(Boolean isActive) {
        return new ListCall<>(page -> getClientsPage(isActive, page, 100));
    }

    @POST("clients")
    Call<ResultResponse<Void>> createClient(@Body Client client);

    @PUT("clients/{id}")
    Call<ResultResponse<Void>> updateClient(@Path("id") Integer id, @Body Client client);

    default Call<ResultResponse<Void>> saveClient(Client client) {
        return client.getId() == null ? createClient(client) : updateClient(client.getId(), client);
    }

    @DELETE("clients/{id}")
    Call<ResultResponse<Void>> deleteClient(@Path("id") Integer clientId);

    @GET("clients/client-with-orders/{id}")
    Call<ResultResponse<Boolean>> checkClientOnOrdersAvailability(@Path("id") Integer clientId);

}
