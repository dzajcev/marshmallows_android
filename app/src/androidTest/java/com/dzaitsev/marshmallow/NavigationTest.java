package com.dzaitsev.marshmallow;

import android.os.Parcel;
import android.view.ContextThemeWrapper;
import com.dzaitsev.marshmallow.components.CheckBoxTriStates;
import android.widget.FrameLayout;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.recyclerview.widget.RecyclerView;
import com.dzaitsev.marshmallow.adapters.*;
import com.dzaitsev.marshmallow.fragments.*;
import com.dzaitsev.marshmallow.utils.navigation.FragmentFactory;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class NavigationTest {
    @Test public void invitationFilterSurvivesParcelRoundTrip() {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.runOnMainSync(() -> {
            var context = new ContextThemeWrapper(instrumentation.getTargetContext(), R.style.Theme_Marshmallow);
            for (int value = -1; value <= 1; value++) {
                var filter = new CheckBoxTriStates(context);
                filter.setState(value);
                Parcel parcel = Parcel.obtain();
                try {
                    parcel.writeParcelable(filter.onSaveInstanceState(), 0);
                    parcel.setDataPosition(0);
                    var restored = new CheckBoxTriStates(context);
                    restored.onRestoreInstanceState(parcel.readParcelable(CheckBoxTriStates.class.getClassLoader()));
                    assertEquals(value, restored.getState());
                    assertEquals(0, parcel.dataAvail());
                } finally {
                    parcel.recycle();
                }
            }
        });
    }

    @Test public void listRowsMatchTheTypesExpectedByAdapters() {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.runOnMainSync(() -> {
            var context = new ContextThemeWrapper(instrumentation.getTargetContext(), R.style.Theme_Marshmallow);
            var parent = new FrameLayout(context);
            RecyclerView.Adapter<?>[] adapters = {
                    new ClientRecyclerViewAdapter(),
                    new DeliveryExecutorSelectorRecyclerViewAdapter(false),
                    new DeliveryOrderRecyclerViewAdapter(),
                    new DeliveryRecyclerViewAdapter(),
                    new GoodRecyclerViewAdapter(),
                    new ImagesRecyclerViewAdapter(context, null),
                    new InviteRequestsRecyclerViewAdapter(),
                    new OrderLineSimpleRecyclerViewAdapter(),
                    new OrderLinesRecyclerViewAdapter(),
                    new OrderRecyclerViewAdapter(),
                    new OrderSelectorRecyclerViewAdapter(),
                    new PriceHistoryRecyclerViewAdapter(),
            };
            for (var adapter : adapters) {
                adapter.createViewHolder(parent, 0);
            }
        });
    }

    @Test public void allScreensCanBeCreatedByTheirNavigationId() {
        assertEquals(ClientCardFragment.class, FragmentFactory.create(ClientCardFragment.IDENTITY).getClass());
        assertEquals(ClientsFragment.class, FragmentFactory.create(ClientsFragment.IDENTITY).getClass());
        assertEquals(ConfirmRegistrationFragment.class, FragmentFactory.create(ConfirmRegistrationFragment.IDENTITY).getClass());
        assertEquals(DeliveriesFragment.class, FragmentFactory.create(DeliveriesFragment.IDENTITY).getClass());
        assertEquals(DeliveryCardFragment.class, FragmentFactory.create(DeliveryCardFragment.IDENTITY).getClass());
        assertEquals(DeliveryExecutorFragment.class, FragmentFactory.create(DeliveryExecutorFragment.IDENTITY).getClass());
        assertEquals(DeliveryFilterFragment.class, FragmentFactory.create(DeliveryFilterFragment.IDENTITY).getClass());
        assertEquals(DeliverySelectorFragment.class, FragmentFactory.create(DeliverySelectorFragment.IDENTITY).getClass());
        assertEquals(GoodCardFragment.class, FragmentFactory.create(GoodCardFragment.IDENTITY).getClass());
        assertEquals(GoodsFragment.class, FragmentFactory.create(GoodsFragment.IDENTITY).getClass());
        assertEquals(InviteRequestsFragment.class, FragmentFactory.create(InviteRequestsFragment.IDENTITY).getClass());
        assertEquals(LoginFragment.class, FragmentFactory.create(LoginFragment.IDENTITY).getClass());
        assertEquals(OrderFilterFragment.class, FragmentFactory.create(OrderFilterFragment.IDENTITY).getClass());
        assertEquals(OrderFragment.class, FragmentFactory.create(OrderFragment.IDENTITY).getClass());
        assertEquals(OrderInfoFragment.class, FragmentFactory.create(OrderInfoFragment.IDENTITY).getClass());
        assertEquals(OrderLinesFragment.class, FragmentFactory.create(OrderLinesFragment.IDENTITY).getClass());
        assertEquals(OrderSelectorFragment.class, FragmentFactory.create(OrderSelectorFragment.IDENTITY).getClass());
        assertEquals(OrdersFragment.class, FragmentFactory.create(OrdersFragment.IDENTITY).getClass());
        assertEquals(RegistrationFragment.class, FragmentFactory.create(RegistrationFragment.IDENTITY).getClass());
        assertEquals(UserCardFragment.class, FragmentFactory.create(UserCardFragment.IDENTITY).getClass());
    }
}
