package com.dzaitsev.marshmallow.service;


import com.dzaitsev.marshmallow.service.api.AuthorizationApi;
import com.dzaitsev.marshmallow.service.api.ClientsApi;
import com.dzaitsev.marshmallow.service.api.DeliveryApi;
import com.dzaitsev.marshmallow.service.api.FilesApi;
import com.dzaitsev.marshmallow.service.api.GoodsApi;
import com.dzaitsev.marshmallow.service.api.InviteRequestsApi;
import com.dzaitsev.marshmallow.service.api.OrdersApi;
import com.dzaitsev.marshmallow.service.api.UsersApi;
import com.dzaitsev.marshmallow.utils.GsonExt;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class NetworkService {
    private static final String BASE_URL = "https://89.110.75.34/";


    private static NetworkService mInstance;
    private final Retrofit mRetrofit;

    private volatile String token;

    public static NetworkService getInstance() {
        if (mInstance == null) {
            mInstance = new NetworkService(BASE_URL);
        }
        return mInstance;
    }

    public void refreshToken(String token) {
        this.token = token;
    }

    NetworkService(String baseUrl) {
        OkHttpClient okHttpClient = new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    Request.Builder newRequestBuilder = chain.request().newBuilder();
                    String currentToken = token;
                    if (currentToken != null && !chain.request().url().encodedPath().matches("/auth/(signin|signup)")) {
                        newRequestBuilder.addHeader("Authorization", "Bearer " + currentToken);
                    }
                    Request request = newRequestBuilder.build();
                    return chain.proceed(request);
                })
                .connectTimeout(1, TimeUnit.MINUTES)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();

        mRetrofit = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create(GsonExt.getGson()))
                .client(okHttpClient)
                .build();
    }

    public GoodsApi getGoodsApi() {
        return mRetrofit.create(GoodsApi.class);
    }

    public FilesApi getFilesApi() {
        return mRetrofit.create(FilesApi.class);
    }

    public ClientsApi getClientsApi() {
        return mRetrofit.create(ClientsApi.class);
    }

    public OrdersApi getOrdersApi() {
        return mRetrofit.create(OrdersApi.class);
    }

    public DeliveryApi getDeliveryApi() {
        return mRetrofit.create(DeliveryApi.class);
    }

    public UsersApi getUsersApi() {
        return mRetrofit.create(UsersApi.class);
    }

    public InviteRequestsApi getInviteRequestsApi() {
        return mRetrofit.create(InviteRequestsApi.class);
    }

    public AuthorizationApi getAuthorizationApi() {
        return mRetrofit.create(AuthorizationApi.class);
    }
}
