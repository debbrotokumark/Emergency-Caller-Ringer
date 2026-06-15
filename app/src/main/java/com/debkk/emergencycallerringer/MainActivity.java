package com.debkk.emergencycallerringer;
import android.Manifest;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";

    public static final String ACTION_STATUS_UPDATE  = "com.debkk.emergencycallerringer.STATUS_UPDATE";
    public static final String EXTRA_STATUS_MESSAGE  = "status_message";
    private static final int REQUEST_PERMISSIONS     = 100;

    // ── permissions ────────────────────────────────
    private static final String[] REQUIRED_PERMISSIONS;
    static {
        List<String> p = new ArrayList<>();
        p.add(Manifest.permission.READ_PHONE_STATE);
        p.add(Manifest.permission.READ_CALL_LOG);
        p.add(Manifest.permission.MODIFY_AUDIO_SETTINGS);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            p.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        REQUIRED_PERMISSIONS = p.toArray(new String[0]);
    }

    // ── views ──────────────────────────────────────
    private Switch       enableSwitch;
    private EditText     etNewNumber;
    private Button       btnAddNumber;
    private RecyclerView rvNumbers;
    private TextView     tvPhonePermStatus;
    private TextView     tvAudioPermStatus;
    private TextView     tvDndStatus;
    private TextView     tvAndroidWarning;
    private TextView     tvStatus;
    private Button       btnGrantDnd;
    private Button       btnDisableBatteryOpt;
    private TextView     tvNumberCount;

    // ── helpers ────────────────────────────────────
    private PrefsHelper      prefsHelper;
    private AudioHelper      audioHelper;
    private NumberRepository repo;
    private NumberAdapter    adapter;

    // ── broadcast receiver ─────────────────────────
    private final BroadcastReceiver statusUpdateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (ACTION_STATUS_UPDATE.equals(intent.getAction())) {
                String msg = intent.getStringExtra(EXTRA_STATUS_MESSAGE);
                if (msg != null) updateStatusText(msg);
            }
        }
    };

    // ══════════════════════════════════════════════
    // Lifecycle
    // ══════════════════════════════════════════════

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefsHelper = new PrefsHelper(this);
        audioHelper = new AudioHelper(this);
        repo        = new NumberRepository(this);

        initViews();
        setupSwitch();
        setupAddButton();
        setupRecyclerView();
        setupActionButtons();
        checkAndRequestPermissions();
        updateUI();
        startMonitorService();
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(ACTION_STATUS_UPDATE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(statusUpdateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(statusUpdateReceiver, filter);
        }
        refreshNumberList();
        updatePermissionStatus();
        updateStatusText(prefsHelper.getLastStatus());
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(statusUpdateReceiver); } catch (IllegalArgumentException ignored) {}
    }

    // ══════════════════════════════════════════════
    // Init
    // ══════════════════════════════════════════════

    private void initViews() {
        enableSwitch         = findViewById(R.id.switchEnable);
        etNewNumber          = findViewById(R.id.etNewNumber);
        btnAddNumber         = findViewById(R.id.btnAddNumber);
        rvNumbers            = findViewById(R.id.rvNumbers);
        tvPhonePermStatus    = findViewById(R.id.tvPhonePermStatus);
        tvAudioPermStatus    = findViewById(R.id.tvAudioPermStatus);
        tvDndStatus          = findViewById(R.id.tvDndStatus);
        tvAndroidWarning     = findViewById(R.id.tvAndroidWarning);
        tvStatus             = findViewById(R.id.tvStatus);
        btnGrantDnd          = findViewById(R.id.btnGrantDnd);
        btnDisableBatteryOpt = findViewById(R.id.btnDisableBatteryOpt);
        tvNumberCount        = findViewById(R.id.tvNumberCount);
    }

    private void setupSwitch() {
        enableSwitch.setChecked(prefsHelper.isEnabled());
        enableSwitch.setOnCheckedChangeListener((btn, isChecked) -> {
            prefsHelper.setEnabled(isChecked);
            if (isChecked) {
                updateStatusText("Waiting for calls...");
                startMonitorService();
                Toast.makeText(this, "Emergency monitoring ENABLED", Toast.LENGTH_SHORT).show();
            } else {
                stopService(new Intent(this, CallMonitorService.class));
                updateStatusText("Monitoring disabled");
                Toast.makeText(this, "Emergency monitoring DISABLED", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupAddButton() {
        // Validate input live
        etNewNumber.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                String normalized = PhoneNumberUtils.normalize(s.toString());
                btnAddNumber.setEnabled(normalized.length() >= 7);
            }
        });
        btnAddNumber.setEnabled(false);

        btnAddNumber.setOnClickListener(v -> {
            String input = etNewNumber.getText().toString().trim();
            if (input.isEmpty()) return;
            handleAddNumber(input);
        });
    }

    private void setupRecyclerView() {
        adapter = new NumberAdapter(new ArrayList<>(), this::onEditNumber, this::onDeleteNumber);
        rvNumbers.setLayoutManager(new LinearLayoutManager(this));
        rvNumbers.setAdapter(adapter);
        rvNumbers.setNestedScrollingEnabled(false);
    }

    private void setupActionButtons() {
        btnGrantDnd.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            } else {
                Toast.makeText(this, "Not needed on this Android version", Toast.LENGTH_SHORT).show();
            }
        });

        btnDisableBatteryOpt.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } else {
                Toast.makeText(this, "Not needed on this Android version", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ══════════════════════════════════════════════
    // Number CRUD callbacks
    // ══════════════════════════════════════════════

    private void handleAddNumber(String input) {
        NumberRepository.AddResult result = repo.add(input);
        switch (result) {
            case SUCCESS:
                etNewNumber.setText("");
                refreshNumberList();
                Toast.makeText(this, "Number added: " + input, Toast.LENGTH_SHORT).show();
                break;
            case DUPLICATE:
                Toast.makeText(this, "This number is already in the list", Toast.LENGTH_SHORT).show();
                break;
            case TOO_SHORT:
                Toast.makeText(this, "Number too short (minimum 7 digits)", Toast.LENGTH_SHORT).show();
                break;
            case EMPTY:
                Toast.makeText(this, "Please enter a number", Toast.LENGTH_SHORT).show();
                break;
        }
    }

    private void onEditNumber(String oldNumber) {
        EditText editText = new EditText(this);
        editText.setText(oldNumber);
        editText.setSelection(oldNumber.length());
        editText.setHint("+88XXXXXXXXXXX");

        new AlertDialog.Builder(this)
                .setTitle("Edit Number")
                .setMessage("Update the monitored number:")
                .setView(editText)
                .setPositiveButton("Save", (dialog, which) -> {
                    String newNumber = editText.getText().toString().trim();
                    if (newNumber.isEmpty()) {
                        Toast.makeText(this, "Number cannot be empty", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    NumberRepository.UpdateResult result = repo.update(oldNumber, newNumber);
                    switch (result) {
                        case SUCCESS:
                            refreshNumberList();
                            Toast.makeText(this, "Number updated", Toast.LENGTH_SHORT).show();
                            break;
                        case DUPLICATE:
                            Toast.makeText(this, "This number already exists in the list",
                                    Toast.LENGTH_SHORT).show();
                            break;
                        case TOO_SHORT:
                            Toast.makeText(this, "Number too short", Toast.LENGTH_SHORT).show();
                            break;
                        case NOT_FOUND:
                            Toast.makeText(this, "Original number not found", Toast.LENGTH_SHORT).show();
                            break;
                        case EMPTY:
                            Toast.makeText(this, "Please enter a number", Toast.LENGTH_SHORT).show();
                            break;
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void onDeleteNumber(String number) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Number")
                .setMessage("Remove " + number + " from monitored numbers?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    boolean removed = repo.delete(number);
                    if (removed) {
                        refreshNumberList();
                        Toast.makeText(this, "Number removed", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Could not find number to remove", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ══════════════════════════════════════════════
    // UI updates
    // ══════════════════════════════════════════════

    private void refreshNumberList() {
        List<String> numbers = repo.getAll();
        adapter.setNumbers(numbers);
        int count = numbers.size();
        tvNumberCount.setText(count + " monitored number" + (count == 1 ? "" : "s"));
    }

    private void updateUI() {
        updatePermissionStatus();
        updateStatusText(prefsHelper.getLastStatus());
        updateAndroidWarning();
        refreshNumberList();
    }

    private void updatePermissionStatus() {
        boolean phone = hasPermission(Manifest.permission.READ_PHONE_STATE);
        boolean audio = hasPermission(Manifest.permission.MODIFY_AUDIO_SETTINGS);
        boolean dnd   = audioHelper.hasNotificationPolicyAccess();

        tvPhonePermStatus.setText("Phone State: " + (phone ? "Granted" : "Denied"));
        tvPhonePermStatus.setTextColor(getResources().getColor(
                phone ? android.R.color.holo_green_dark : android.R.color.holo_red_dark));

        tvAudioPermStatus.setText("Audio Settings: " + (audio ? "Granted" : "Denied"));
        tvAudioPermStatus.setTextColor(getResources().getColor(
                audio ? android.R.color.holo_green_dark : android.R.color.holo_red_dark));

        tvDndStatus.setText("DND Override: " + (dnd ? "Granted" : "Not Granted"));
        tvDndStatus.setTextColor(getResources().getColor(
                dnd ? android.R.color.holo_green_dark : android.R.color.holo_orange_dark));
    }

    private void updateStatusText(final String status) {
        runOnUiThread(() -> tvStatus.setText(status));
    }

    private void updateAndroidWarning() {
        int sdk = Build.VERSION.SDK_INT;
        String w;
        if (sdk >= Build.VERSION_CODES.P) {
            w = "Android " + Build.VERSION.RELEASE + ": incoming numbers restricted for "
                    + "third-party apps. App may need to be default Phone app to read caller numbers.";
        } else if (sdk >= Build.VERSION_CODES.O) {
            w = "ℹAndroid 8 — Foreground service active. Call detection should work.";
        } else {
            w = "Android " + Build.VERSION.RELEASE + " — Full call detection supported.";
        }
        tvAndroidWarning.setText(w);
    }

    // ══════════════════════════════════════════════
    // Permissions
    // ══════════════════════════════════════════════

    private void checkAndRequestPermissions() {
        List<String> missing = new ArrayList<>();
        for (String perm : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                missing.add(perm);
            }
        }
        if (!missing.isEmpty()) {
            boolean showRationale = false;
            for (String perm : missing) {
                if (ActivityCompat.shouldShowRequestPermissionRationale(this, perm)) {
                    showRationale = true; break;
                }
            }
            if (showRationale) {
                new AlertDialog.Builder(this)
                        .setTitle("Permissions Required")
                        .setMessage("Phone State and Audio permissions are needed to detect calls "
                                + "and adjust volume.")
                        .setPositiveButton("Grant", (d, w) ->
                                ActivityCompat.requestPermissions(this,
                                        missing.toArray(new String[0]), REQUEST_PERMISSIONS))
                        .setNegativeButton("Cancel", null)
                        .show();
            } else {
                ActivityCompat.requestPermissions(this,
                        missing.toArray(new String[0]), REQUEST_PERMISSIONS);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS) {
            updatePermissionStatus();
            for (int i = 0; i < permissions.length; i++) {
                if (Manifest.permission.READ_PHONE_STATE.equals(permissions[i])
                        && grantResults[i] != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this,
                            "Phone State permission denied — call detection will not work",
                            Toast.LENGTH_LONG).show();
                }
            }
        }
    }

    private boolean hasPermission(String perm) {
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED;
    }

    // ══════════════════════════════════════════════
    // Service
    // ══════════════════════════════════════════════

    private void startMonitorService() {
        if (!prefsHelper.isEnabled()) return;
        Intent si = new Intent(this, CallMonitorService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(si);
        } else {
            startService(si);
        }
        Log.d(TAG, "CallMonitorService start requested");
    }

    // ══════════════════════════════════════════════
    // RecyclerView Adapter (inner class)
    // ══════════════════════════════════════════════

    private static class NumberAdapter extends RecyclerView.Adapter<NumberAdapter.VH> {

        interface OnEdit   { void onEdit(String number); }
        interface OnDelete { void onDelete(String number); }

        private List<String> numbers;
        private final OnEdit   editCallback;
        private final OnDelete deleteCallback;

        NumberAdapter(List<String> numbers, OnEdit e, OnDelete d) {
            this.numbers        = numbers;
            this.editCallback   = e;
            this.deleteCallback = d;
        }

        void setNumbers(List<String> list) {
            this.numbers = list;
            notifyDataSetChanged();
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_number, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String number = numbers.get(position);
            holder.tvNumber.setText(number);
            holder.tvIndex.setText(String.valueOf(position + 1));
            holder.btnEdit.setOnClickListener(v -> editCallback.onEdit(number));
            holder.btnDelete.setOnClickListener(v -> deleteCallback.onDelete(number));
        }

        @Override public int getItemCount() { return numbers.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView    tvIndex, tvNumber;
            ImageButton btnEdit, btnDelete;
            VH(View v) {
                super(v);
                tvIndex   = v.findViewById(R.id.tvIndex);
                tvNumber  = v.findViewById(R.id.tvNumber);
                btnEdit   = v.findViewById(R.id.btnEdit);
                btnDelete = v.findViewById(R.id.btnDelete);
            }
        }
    }
}
