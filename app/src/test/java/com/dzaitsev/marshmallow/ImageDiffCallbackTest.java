package com.dzaitsev.marshmallow;

import com.dzaitsev.marshmallow.adapters.ImageDiffCallback;
import com.dzaitsev.marshmallow.dto.Attachment;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ImageDiffCallbackTest {
    @Test
    public void updatesImageWhenItsThumbnailChanges() {
        ImageDiffCallback diff = new ImageDiffCallback();
        Attachment oldImage = Attachment.builder().id(1).thumbnailUrl("old").build();
        Attachment newImage = Attachment.builder().id(1).thumbnailUrl("new").build();

        assertTrue(diff.areItemsTheSame(oldImage, newImage));
        assertFalse(diff.areContentsTheSame(oldImage, newImage));
    }
}
