package com.dzaitsev.marshmallow.service;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

public class SendWhatsappService {


    private static SendWhatsappService sendWhatsappService;


    private SendWhatsappService() {
    }

    public static SendWhatsappService getInstance() {
        if (sendWhatsappService == null) {
            sendWhatsappService = new SendWhatsappService();
        }
        return sendWhatsappService;
    }


    public void send(Context context, String number, String text) {
        Uri uri = Uri.parse("https://api.whatsapp.com/send").buildUpon()
                .appendQueryParameter("phone", number)
                .appendQueryParameter("text", text).build();
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp"));
        } catch (android.content.ActivityNotFoundException e) {
            android.widget.Toast.makeText(context, "WhatsApp не установлен", android.widget.Toast.LENGTH_SHORT).show();
        }
    }
}
