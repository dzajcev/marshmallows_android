package com.dzaitsev.marshmallow.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.dto.Client;
import com.dzaitsev.marshmallow.utils.AvatarUtils;

public class ClientRecyclerViewAdapter extends AbstractRecyclerViewAdapter<Client, AbstractRecyclerViewHolder<Client>> {

    private static class RecycleViewHolder extends AbstractRecyclerViewHolder<Client> {
        private final TextView name;
        private final TextView avatarText;
        private final TextView subtitle;

        public RecycleViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.clientName);
            avatarText = itemView.findViewById(R.id.avatarText);
            subtitle = itemView.findViewById(R.id.clientSubtitle);
        }

        @Override
        public void bind(Client item) {
            super.bind(item);
            String clientName = item.getName();

            name.setText(clientName);
            avatarText.setText(AvatarUtils.getInitials(clientName));
            String phone = item.getPhone();
            if (phone != null && phone.matches("[0-9]{10}")) {
                phone = phone.replaceFirst("([0-9]{3})([0-9]{3})([0-9]{2})([0-9]{2})", "+7 $1 $2-$3-$4");
            }
            String address = item.getDefaultDeliveryAddress();
            String description = java.util.stream.Stream.of(phone, address)
                    .filter(value -> value != null && !value.trim().isEmpty())
                    .collect(java.util.stream.Collectors.joining(" · "));
            subtitle.setText(description);
            subtitle.setVisibility(description.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    @NonNull
    @Override
    public RecycleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View inflate = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.client_list_item, parent, false);
        return new RecycleViewHolder(inflate);
    }

}
