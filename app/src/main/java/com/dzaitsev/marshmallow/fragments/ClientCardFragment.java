package com.dzaitsev.marshmallow.fragments;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.components.AlertDialogComponent;
import com.dzaitsev.marshmallow.databinding.FragmentClientCardBinding;
import com.dzaitsev.marshmallow.dto.Client;
import com.dzaitsev.marshmallow.dto.LinkChannel;
import com.dzaitsev.marshmallow.service.NetworkService;
import com.dzaitsev.marshmallow.service.api.ClientsApi;
import com.dzaitsev.marshmallow.utils.ContactPhone;
import com.dzaitsev.marshmallow.utils.GsonHelper;
import com.dzaitsev.marshmallow.utils.StringUtils;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public class ClientCardFragment extends Fragment implements IdentityFragment {
    public static final String IDENTITY = "clientCardFragment";

    private FragmentClientCardBinding binding;
    private Client incomingClient;
    private Client client;


    private final ActivityResultLauncher<Intent> pickContact = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (binding == null || result.getResultCode() != Activity.RESULT_OK) return;
                Intent data = result.getData();
                Uri uri = data == null ? null : data.getData();
                if (uri == null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
                    contactError(R.string.contact_unavailable);
                    return;
                }
                var view = binding;
                var context = requireContext().getApplicationContext();
                String draftName = view.clientCardName.getText().toString();
                String draftNumber = view.clientCardPhone.getRawText();
                view.pickContact.setEnabled(false);
                CompletableFuture.supplyAsync(() -> readContact(context.getContentResolver(), uri))
                        .whenCompleteAsync((contact, error) -> {
                            if (binding != view) return;
                            view.pickContact.setEnabled(true);
                            if (error != null || contact == null) {
                                contactError(R.string.contact_unavailable);
                            } else if (contact.phone == null) {
                                contactError(R.string.contact_wrong_phone);
                            } else if (draftName.equals(view.clientCardName.getText().toString())
                                    && Objects.equals(draftNumber, view.clientCardPhone.getRawText())) {
                                applyContact(contact);
                            }
                        }, context.getMainExecutor());
            });

    private record Contact(String name, String phone) {}

    private static Contact readContact(ContentResolver resolver, Uri uri) {
        // Only query the phone row granted by the system picker.
        try (Cursor cursor = resolver.query(uri, new String[]{Phone.DISPLAY_NAME, Phone.NUMBER},
                null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) return null;
            String name = cursor.getString(cursor.getColumnIndexOrThrow(Phone.DISPLAY_NAME));
            String phone = ContactPhone.normalize(cursor.getString(cursor.getColumnIndexOrThrow(Phone.NUMBER)));
            name = name == null ? "" : name.trim();
            if (name.length() > 200 || Objects.equals(ContactPhone.normalize(name), phone)) name = "";
            return new Contact(name, phone);
        }
    }

    private void contactError(int text) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_LONG).show();
    }

    private void applyContact(Contact contact) {
        var view = binding;
        String draft = view.clientCardName.getText().toString();
        String phone = view.clientCardPhone.getRawText();
        String name = contact.name.isEmpty() ? draft : contact.name;
        Runnable fill = () -> {
            if (binding != view) return;
            view.clientCardName.setText(name);
            view.clientCardPhone.setText(contact.phone);
            view.clientCardName.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.field_background));
            view.clientCardPhone.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.field_background));
            if (name.trim().isEmpty()) {
                view.clientCardName.requestFocus();
                contactError(R.string.contact_name_required);
            }
        };
        if ((!draft.trim().isEmpty() && !draft.equals(name)) || (!StringUtils.isEmpty(phone) && !phone.equals(contact.phone))) {
            new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.contact_replace)
                    .setMessage(getString(R.string.contact_preview, name, contact.phone))
                    .setNegativeButton(R.string.cancel_label, null)
                    .setPositiveButton(R.string.contact_replace_action, (dialog, which) -> fill.run())
                    .show();
        } else {
            fill.run();
        }
    }

    private final Navigation.OnBackListener backListener = fragment -> {
        if (ClientCardFragment.IDENTITY.equals(fragment.identity())) {
            if (ClientCardFragment.this.hasChanges()) {
                AlertDialogComponent.showDialog(requireContext(), "Запись изменена.", "Сохранить?",
                        new AlertDialogComponent.Action() {
                            @Override
                            public void doIn() {
                                ClientCardFragment.this.save();
                            }

                            @Override
                            public ActionType getAction() {
                                return ActionType.POSITIVE;
                            }
                        }, new AlertDialogComponent.Action() {
                            @Override
                            public void doIn() {
                                Navigation.getNavigation().back();
                            }

                            @Override
                            public ActionType getAction() {
                                return ActionType.NEGATIVE;
                            }
                        });
            } else {
                Navigation.getNavigation().back();
            }
        }
        return false;
    };

    private boolean hasChanges() {
        fillClient();
        if (StringUtils.isEmpty(client.getName())
                && StringUtils.isEmpty(client.getComment())
                && StringUtils.isEmpty(client.getDefaultDeliveryAddress())
                && StringUtils.isEmpty(client.getPhone())
                && client.getLinkChannels().isEmpty() && incomingClient.getId() == null) {
            return false;
        }
        return !client.equals(incomingClient);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        client = GsonHelper.deserialize(requireArguments().getString("client"), Client.class);
        Objects.requireNonNull(client).getLinkChannels().sort(Enum::compareTo);
        incomingClient = Objects.requireNonNull(client).clone();
        binding = FragmentClientCardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    private final View.OnKeyListener keyListener = (v, keyCode, event) -> {
        v.setBackgroundColor(ContextCompat.getColor(v.getContext(), R.color.field_background));
        return false;
    };

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        requireActivity().setTitle("Карточка клиента");
        Navigation.getNavigation().addOnBackListener(backListener);
        if (client.getId() != null) {
            MenuHost menuHost = requireActivity();
            menuHost.addMenuProvider(new MenuProvider() {
                @Override
                public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                    if (incomingClient.isActive()) {
                        menu.add(R.string.archive_action).setOnMenuItemClickListener(item -> {
                            setClientActive(false);
                            return true;
                        });
                    }
                    MenuItem deleteClient = menu.add("Удалить");
                    if (!incomingClient.isActive()) {
                        deleteClient.setTitle(R.string.restore_action);
                    }
                    deleteClient.setOnMenuItemClickListener(item -> {
                        handleDeleteClient();
                        return true;
                    });
                }

                @Override
                public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                    return false; // Мы обработали клик внутри onCreateMenu, поэтому false
                }
            }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
        }
        if (client.getId() == null) {
            binding.pickContact.setVisibility(View.VISIBLE);
            binding.pickContact.setOnClickListener(v -> {
                try {
                    pickContact.launch(new Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE));
                } catch (ActivityNotFoundException | SecurityException unavailable) {
                    contactError(R.string.contact_unavailable);
                }
            });
        }

        binding.clientCardName.setText(client.getName());
        binding.clientCardName.setOnKeyListener(keyListener);

        binding.clientCardPhone.setText(client.getPhone());
        binding.clientCardPhone.setOnKeyListener(keyListener);

        binding.clientCardDelivery.setText(client.getDefaultDeliveryAddress());
        binding.clientCardComment.setText(client.getComment());


        binding.clientCardSave.setOnClickListener(v -> save());
        binding.linkChannelSelector.setChecked(client.getLinkChannels());
        binding.linkChannelSelector.setOnCheckedChangeListener((linkChannelSelector, channels)
                -> linkChannelSelector.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.transparent)));
    }

    private void handleDeleteClient() {
        AlertDialog.Builder builder = new AlertDialog.Builder(ClientCardFragment.this.getActivity());
        builder.setTitle((incomingClient.isActive() ? "Удаление" : "Восстановление") + " клиента?");
        new NetworkExecutorHelper<>(requireActivity(),
                NetworkService.getInstance().getClientsApi().checkClientOnOrdersAvailability(client.getId()))
                .invoke(booleanResponse -> {
                    if (!booleanResponse.isSuccessful()) {
                        return;
                    }
                    String text = "";
                    if (incomingClient.isActive() && booleanResponse.body() != null && Boolean.FALSE.equals(booleanResponse.body().getData())) {
                        text = "\nЗапись будет удалена безвозвратно";
                    }
                    builder.setMessage("Вы уверены?" + text);
                    builder.setPositiveButton("Да", (dialog, id) -> {
                        ClientsApi clientsApi = NetworkService.getInstance().getClientsApi();
                        if (incomingClient.isActive()) {
                            new NetworkExecutorHelper<>(requireActivity(), clientsApi.deleteClient(client.getId()))
                                    .invoke(response -> Navigation.getNavigation().back());
                        } else {
                            setClientActive(true);
                        }

                    });
                    builder.setNegativeButton("Нет", (dialog, id) -> dialog.cancel());
                    builder.create().show();
                });
    }

    private void setClientActive(boolean active) {
        Client updated = incomingClient.clone();
        updated.setActive(active);
        new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance().getClientsApi().saveClient(updated))
                .invoke(response -> Navigation.getNavigation().back());
    }

    private void save() {
        boolean fail = false;
        if (binding.clientCardName.getText().toString().trim().isEmpty()) {
            binding.clientCardName.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.field_error));
            fail = true;
        }
        if (StringUtils.isEmpty(binding.clientCardPhone.getRawText())
                || binding.clientCardPhone.getRawText().length() != 10) {
            binding.clientCardPhone.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.field_error));
            fail = true;
        }
        if (fail) {
            return;
        }
        fillClient();
        new NetworkExecutorHelper<>(requireActivity(),
                NetworkService.getInstance().getClientsApi().saveClient(client)).invoke(response -> {
            incomingClient = client;
            if (response.isSuccessful()) {
                Navigation.getNavigation().back();
            }
        });
    }

    private void fillClient() {
        client.setId(incomingClient.getId());
        client.setActive(incomingClient.getId() == null || incomingClient.isActive());
        client.setName(binding.clientCardName.getText().toString().trim());
        client.setComment(binding.clientCardComment.getText().toString());
        client.setLinkChannels(getLinkChannels());
        client.setDefaultDeliveryAddress(binding.clientCardDelivery.getText().toString());
        client.setPhone(binding.clientCardPhone.getRawText());
    }

    private List<LinkChannel> getLinkChannels() {
        return binding.linkChannelSelector.getSelectedChannels();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        Navigation.getNavigation().removeOnBackListener(backListener);
    }

    @Override
    public String getUniqueName() {
        return IDENTITY;
    }
}
