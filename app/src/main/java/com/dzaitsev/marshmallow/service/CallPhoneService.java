package com.dzaitsev.marshmallow.service;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;


public class CallPhoneService {
    private static CallPhoneService callPhoneService;

    private CallPhoneService() {
    }

    public static CallPhoneService getInstance() {
        if (callPhoneService == null) {
            callPhoneService = new CallPhoneService();
        }
        return callPhoneService;
    }


    public void call(Context context, String number) {
        try {
            context.startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(context, "Нет приложения для звонков", Toast.LENGTH_SHORT).show();
        }
    }
}
