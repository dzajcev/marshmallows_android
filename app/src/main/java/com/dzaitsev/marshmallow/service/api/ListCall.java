package com.dzaitsev.marshmallow.service.api;

import com.dzaitsev.marshmallow.dto.response.ResultResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntFunction;

import okhttp3.Request;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Local search and selectors need the complete result of the current server filter. */
final class ListCall<E> implements Call<ResultResponse<List<E>>> {
    private final IntFunction<Call<ResultResponse<List<E>>>> factory;
    private final AtomicBoolean started = new AtomicBoolean();
    private final List<E> items = new ArrayList<>();
    private volatile Call<ResultResponse<List<E>>> current;
    private volatile boolean cancelled;
    private int page;

    ListCall(IntFunction<Call<ResultResponse<List<E>>>> factory) {
        this.factory = factory;
        current = factory.apply(0);
    }

    private void begin() {
        if (!started.compareAndSet(false, true)) throw new IllegalStateException("Already executed");
    }

    private boolean advance(Response<ResultResponse<List<E>>> response) throws IOException {
        if (cancelled) throw new IOException("Cancelled");
        if (!response.isSuccessful()) return false;
        ResultResponse<List<E>> body = response.body();
        if (body == null || body.getData() == null) throw new IOException("Missing list");
        items.addAll(body.getData());
        if (!Boolean.parseBoolean(response.headers().get("X-Has-Next"))) {
            body.setData(items);
            return false;
        }
        if (body.getData().isEmpty()) throw new IOException("Empty intermediate page");
        current = factory.apply(++page);
        if (cancelled) current.cancel();
        return true;
    }

    @Override public Response<ResultResponse<List<E>>> execute() throws IOException {
        begin();
        Response<ResultResponse<List<E>>> response;
        do {
            response = current.execute();
        } while (advance(response));
        return response;
    }

    @Override public void enqueue(Callback<ResultResponse<List<E>>> callback) {
        begin();
        current.enqueue(new Callback<>() {
            @Override public void onResponse(Call<ResultResponse<List<E>>> call, Response<ResultResponse<List<E>>> response) {
                try {
                    if (advance(response)) current.enqueue(this);
                    else callback.onResponse(ListCall.this, response);
                } catch (IOException e) {
                    callback.onFailure(ListCall.this, e);
                }
            }

            @Override public void onFailure(Call<ResultResponse<List<E>>> call, Throwable error) {
                callback.onFailure(ListCall.this, error);
            }
        });
    }

    @Override public boolean isExecuted() { return started.get(); }
    @Override public boolean isCanceled() { return cancelled; }
    @Override public void cancel() { cancelled = true; current.cancel(); }
    @Override public ListCall<E> clone() { return new ListCall<>(factory); }
    @Override public Request request() { return current.request(); }
    @Override public Timeout timeout() { return current.timeout(); }
}
