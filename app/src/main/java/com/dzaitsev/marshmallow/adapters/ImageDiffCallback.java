package com.dzaitsev.marshmallow.adapters;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;

import com.dzaitsev.marshmallow.dto.Attachment;

import java.util.Objects;

public class ImageDiffCallback extends DiffUtil.ItemCallback<Attachment> {

    @Override
    public boolean areItemsTheSame(@NonNull Attachment oldItem, @NonNull Attachment newItem) {
        return oldItem == newItem || oldItem.getId() != null && oldItem.getId().equals(newItem.getId());
    }

    @Override
    public boolean areContentsTheSame(@NonNull Attachment oldItem, @NonNull Attachment newItem) {
        return oldItem.isPrimary() == newItem.isPrimary()
                && Objects.equals(oldItem.getThumbnailUrl(), newItem.getThumbnailUrl())
                && Objects.equals(oldItem.getUrl(), newItem.getUrl());
    }
}