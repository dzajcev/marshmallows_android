package com.dzaitsev.marshmallow.service.api;

import com.dzaitsev.marshmallow.dto.Good;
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

public interface GoodsApi {
    @GET("goods")
    Call<ResultResponse<List<Good>>> getGoodsPage(@Query("is-active") Boolean bool, @Query("page") int page, @Query("size") int size);

    default Call<ResultResponse<List<Good>>> getGoods(Boolean bool) {
        return new ListCall<>(page -> getGoodsPage(bool, page, 100));
    }

    @GET("goods/{id}")
    Call<ResultResponse<Good>> getGood(@Path("id") Integer goodId);

    @POST("goods")
    Call<ResultResponse<Good>> createGood(@Body Good good);

    @PUT("goods/{id}")
    Call<ResultResponse<Good>> updateGood(@Path("id") Integer id, @Body Good good);

    default Call<ResultResponse<Good>> saveGood(Good good) {
        return good.getId() == null ? createGood(good) : updateGood(good.getId(), good);
    }

    @DELETE("goods/{id}")
    Call<ResultResponse<Void>> deleteGood(@Path("id") Integer goodId);

    @GET("goods/good-with-orders-lines/{id}")
    Call<ResultResponse<Boolean>> checkGoodOnOrdersAvailability(@Path("id") Integer goodId);
}
