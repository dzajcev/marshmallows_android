package com.dzaitsev.marshmallow.utils;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import java.util.function.Consumer;

public class EditTextUtil {

    public static void afterChange(EditText field, Consumer<String> listener) {
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence value, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence value, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable value) {
                listener.accept(value.toString());
            }
        });
    }

    public static void setText(EditText editText, String text) {
        editText.post(() -> editText.setText(text));

    }
}
