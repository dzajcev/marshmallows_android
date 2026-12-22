package com.dzaitsev.marshmallow.adapters;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Paint;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import com.bumptech.glide.Glide;
import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.dto.Attachment;
import com.dzaitsev.marshmallow.dto.Good;
import com.dzaitsev.marshmallow.dto.OrderLine;
import com.dzaitsev.marshmallow.utils.MoneyUtils;

import java.util.Optional;

import lombok.Setter;

@Setter
public class OrderLinesRecyclerViewAdapter extends AbstractRecyclerViewAdapter<OrderLine, OrderLinesRecyclerViewAdapter.RecyclerViewHolder> {
    private RemoveListener removeListener;

    private SelectGoodListener selectGoodListener;

    private ChangeSumListener changeSumListener;

    private DoneListener doneListener;


    public OrderLinesRecyclerViewAdapter() {
    }

    public interface RemoveListener {
        void onRemove(int position);
    }

    public interface SelectGoodListener {
        void onSelectGood(OrderLine orderLine);
    }

    public interface DoneListener {
        void onDone(OrderLine orderLine, RecyclerViewHolder view);
    }

    public interface ChangeSumListener {
        void onChange();
    }

    public class RecyclerViewHolder extends AbstractRecyclerViewHolder<OrderLine> {
        private final TextView titleGood;
        private final EditText price;
        private final TextView count;
        private final TextView total;
        private final CheckBox done;


        private final ImageButton minus;
        private final ImageButton plus;
        private final ImageView imageView;
        private final Context context;

        private boolean lock;
        private boolean bindingItem;

        @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
        public RecyclerViewHolder(View itemView) {
            super(itemView);
            context = itemView.getContext();
            titleGood = itemView.findViewById(R.id.titleGood);
            price = itemView.findViewById(R.id.price);
            total = itemView.findViewById(R.id.total);
            imageView = itemView.findViewById(R.id.imageGood);
            count = itemView.findViewById(R.id.count);
            TextView currency = itemView.findViewById(R.id.curr_txt);
            minus = itemView.findViewById(R.id.minus);
            plus = itemView.findViewById(R.id.plus);
            itemView.setOnClickListener(v -> {
                if (lock) {
                    return;
                }
                if (selectGoodListener != null) {
                    selectGoodListener.onSelectGood(getItem());
                }
            });
            View.OnClickListener editPriceClickListener = v -> {
                if (lock) {
                    return;
                }
                price.setFocusable(true);
                price.setFocusableInTouchMode(true);
                price.setCursorVisible(true);
                price.setClickable(true);

                price.post(() -> {
                    price.requestFocus();
                    price.setSelection(price.getText().length());
                    InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
                    imm.showSoftInput(price, InputMethodManager.SHOW_IMPLICIT);
                });
            };
            price.setOnClickListener(editPriceClickListener);
            currency.setOnClickListener(editPriceClickListener);
            done = itemView.findViewById(R.id.done);

            done.setOnCheckedChangeListener((b, checked) -> {
                itemView.setAlpha(checked ? 0.5f : 1f);
                titleGood.setPaintFlags(
                        checked
                                ? titleGood.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG
                                : titleGood.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG
                );
            });
            if (doneListener != null) {
                done.setVisibility(View.VISIBLE);
                done.setOnClickListener(v -> {
                    doneListener.onDone(getItem(), RecyclerViewHolder.this);
                    setLock(getItem().isDone());
                });
            } else {
                done.setVisibility(View.GONE);
            }
            bindEditors();
        }

        private void setLock(boolean lock) {
            this.lock = lock;

            if (lock) {
                // Заблокирован — выглядит как TextView
                price.setFocusable(false);
                price.setFocusableInTouchMode(false);
                price.setCursorVisible(false);
                price.setClickable(false);
                price.setBackground(null); // убираем бордер EditText
            } else {
                // Разблокирован — можно редактировать
                price.setFocusable(true);
                price.setFocusableInTouchMode(true);
                price.setCursorVisible(true);
                price.setClickable(true);
            }

            minus.setEnabled(!lock);
            plus.setEnabled(!lock);
        }

        public void bind(OrderLine orderLine) {
            super.bind(orderLine);
            bindingItem = true;
            price.setError(null);
            done.setChecked(orderLine.isDone());
            titleGood.setText(Optional.ofNullable(orderLine.getGood()).map(Good::getName).orElse(""));
            price.setText(MoneyUtils.moneyToString(orderLine.getPrice()));
            count.setText(Optional.ofNullable(orderLine.getCount()).map(String::valueOf).orElse(""));
            bindingItem = false;
            displayTotal(orderLine);
            done.setVisibility(doneListener != null && orderLine.getGood() != null ? View.VISIBLE : View.GONE);
            Glide.with(context).clear(imageView);
            imageView.setImageDrawable(null);
            if (orderLine.getGood() != null) {
                orderLine.getGood().getImages().stream()
                        .filter(Attachment::isPrimary)
                        .findAny()
                        .ifPresent(f -> Glide.with(context)
                                .load(f.getThumbnailUrl())
                                .centerCrop()
                                .error(R.drawable.error)
                                .into(imageView));
            }
        }

        private void bindEditors() {
            price.addTextChangedListener(new TextWatcher() {
                @Override
                public void afterTextChanged(Editable s) {
                    if (bindingItem || getItem() == null) return;
                    Double value = MoneyUtils.stringToDouble(s.toString());
                    if (value == null || value < 1d) {
                        price.setError("Укажите цену от 1 ₽");
                        return;
                    }
                    price.setError(null);
                    getItem().setPrice(value);
                    onLineChanged();
                }

                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }
            });
            plus.setOnClickListener(v -> {
                OrderLine orderLine = getItem();
                int c = Optional.ofNullable(orderLine.getCount()).orElse(0) + 1;
                count.setText(String.valueOf(c));
                orderLine.setCount(c);
                onLineChanged();
            });

            minus.setOnClickListener(v -> {
                OrderLine orderLine = getItem();
                int c = Optional.ofNullable(orderLine.getCount()).orElse(0) - 1;
                if (c > 0) {
                    count.setText(String.valueOf(c));
                    orderLine.setCount(c);
                    onLineChanged();
                } else {
                    new AlertDialog.Builder(context)
                            .setTitle("Удаление товара")
                            .setMessage("Вы хотите удалить эту запись?")
                            .setPositiveButton("Да", (dialog, which) -> {
                                dialog.dismiss();
                                if (removeListener != null) {
                                    int adapterPosition = getBindingAdapterPosition();
                                    if (adapterPosition != androidx.recyclerview.widget.RecyclerView.NO_POSITION
                                            && getItem() == orderLine) {
                                        removeItem(adapterPosition);
                                        removeListener.onRemove(adapterPosition);
                                    }
                                }
                            })
                            .setNegativeButton("Нет", (dialog, which) -> dialog.dismiss())
                            .show();
                }
            });
        }

        private void onLineChanged() {
            displayTotal(getItem());
            if (changeSumListener != null) changeSumListener.onChange();
        }

        private void displayTotal(OrderLine orderLine) {
            double total = Optional.ofNullable(orderLine.getPrice()).orElse(0d)
                    * Optional.ofNullable(orderLine.getCount()).orElse(0);
            this.total.setText("Итого: " + MoneyUtils.moneyWithCurrencyToString(total));
        }

    }

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    @NonNull
    @Override
    public RecyclerViewHolder onCreateViewHolder(ViewGroup parent,
                                                 int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_order_line, parent, false);
        return new RecyclerViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerViewHolder holder, int position) {
        super.onBindViewHolder(holder, position);
        OrderLine line = getShowItems().get(position);
        holder.setLock(line.isDone() || line.getGood() == null || doneListener == null);
    }

}
