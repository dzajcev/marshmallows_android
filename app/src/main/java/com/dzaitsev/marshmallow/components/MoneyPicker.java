package com.dzaitsev.marshmallow.components;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

import androidx.core.content.ContextCompat;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.utils.MoneyUtils;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class MoneyPicker extends View {
    private final AlertDialog.Builder builder;
    private final EditText money;

    private Number minValue;
    private Number maxValue;

    private DialogInterface.OnShowListener onShowListener;
    private View.OnClickListener positiveButton;

    private AlertDialog alertDialog;


    public MoneyPicker(Context context) {
        super(context);
        this.builder = new AlertDialog.Builder(context);
        this.money = new EditText(context);
        this.money.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        this.money.setGravity(Gravity.CENTER);
        this.money.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        this.money.setBackgroundColor(ContextCompat.getColor(context, R.color.field_background));

        builder.setNegativeButton("Отмена", (dialog, which) -> {
//do nothing
        });
        builder.setPositiveButton("Принять", null);
        builder.setView(money);
    }

    public static Builder builder(Context context) {
        return new MoneyPicker(context).new Builder();
    }

    public void show() {
        alertDialog = builder.create();
        alertDialog.setOnShowListener(onShowListener);
        alertDialog.show();
        Button button = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
        button.setOnClickListener(positiveButton);
        money.requestFocus();
    }

    public class Builder {

        public Builder setTitle(String title) {
            MoneyPicker.this.builder.setTitle(title);
            return this;
        }

        public Builder setMessage(String message) {
            MoneyPicker.this.builder.setMessage(message);
            return this;
        }

        public Builder setMinValue(Number minValue) {
            MoneyPicker.this.minValue = minValue;
            return this;
        }

        public Builder setMaxValue(Number maxValue) {
            MoneyPicker.this.maxValue = maxValue;
            return this;
        }
        public Builder setInitialValue(Double value) {
            MoneyPicker.this.money.setText(MoneyUtils.moneyToString(value));
            return this;
        }

        public Builder positiveButton(Consumer<Double> supplier) {
            positiveButton = view -> {
                Double value = MoneyUtils.stringToDouble(money.getText().toString());
                if (value == null) {
                    money.setError("Укажите сумму");
                    return;
                }
                if (minValue != null && value < minValue.doubleValue()) {
                    money.setError("Минимальная сумма: " + MoneyUtils.moneyWithCurrencyToString(minValue.doubleValue()));
                    return;
                }
                if (maxValue != null && value > maxValue.doubleValue()) {
                    money.setError("Максимальная сумма: " + MoneyUtils.moneyWithCurrencyToString(maxValue.doubleValue()));
                    return;
                }
                supplier.accept(value);
                MoneyPicker.this.alertDialog.dismiss();
            };

            return this;
        }

        public Builder dialogShowListener(BiConsumer<DialogInterface, EditText> consumer) {
            onShowListener = dialogInterface -> consumer.accept(dialogInterface, money);
            return this;
        }

        public MoneyPicker build() {
            return MoneyPicker.this;
        }
    }
}
