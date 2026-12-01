package com.example.kaching;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Add / edit product (Admin only).
 * Save checks that the required boxes are filled in.
 * LATER: Save inserts/updates the "products" table in Supabase,
 * and the cost price goes to the "product_costs" table.
 */
public class AddProductActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_product);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        EditText inputName = findViewById(R.id.inputName);
        EditText inputBarcode = findViewById(R.id.inputBarcode);
        EditText inputPrice = findViewById(R.id.inputPrice);
        EditText inputStock = findViewById(R.id.inputStock);
        EditText inputReorder = findViewById(R.id.inputReorder);
        Spinner spinnerCategory = findViewById(R.id.spinnerCategory);

        // Fill the Category dropdown
        String[] categories = {"Drinks", "Snacks", "Hot Foods", "Frozen", "Household", "Personal Care"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCategory.setAdapter(adapter);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // EVENT: photo box / scan button (added later)
        findViewById(R.id.btnAddPhoto).setOnClickListener(v ->
                Toast.makeText(this, "Photo upload (additional feature)", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btnScanBarcode).setOnClickListener(v ->
                Toast.makeText(this, "Barcode scanner (ZXing) will be added here", Toast.LENGTH_SHORT).show());

        // EVENT: trash icon -> ask first, then delete
        findViewById(R.id.btnDelete).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Delete product?")
                        .setMessage("This removes " + inputName.getText() + " from the store.")
                        .setPositiveButton("Delete", (dialog, which) -> {
                            Toast.makeText(this, "Product deleted", Toast.LENGTH_SHORT).show();
                            finish();
                        })
                        .setNegativeButton("Cancel", null)
                        .show());

        // EVENT: Save product
        findViewById(R.id.btnSave).setOnClickListener(v -> {
            // Check each required box. setError shows a red message on the box.
            if (inputName.getText().toString().trim().isEmpty()) {
                inputName.setError("Product name is required");
                return;
            }
            if (inputBarcode.getText().toString().trim().isEmpty()) {
                inputBarcode.setError("Barcode is required");
                return;
            }
            if (inputPrice.getText().toString().trim().isEmpty()) {
                inputPrice.setError("Selling price is required");
                return;
            }
            if (inputStock.getText().toString().trim().isEmpty()) {
                inputStock.setError("Enter 0 if there is no stock yet");
                return;
            }
            if (inputReorder.getText().toString().trim().isEmpty()) {
                inputReorder.setError("Reorder level is required");
                return;
            }

            // TODO Supabase: save the product here
            String category = spinnerCategory.getSelectedItem().toString();
            Toast.makeText(this, "Saved " + inputName.getText() + " in " + category, Toast.LENGTH_SHORT).show();
            finish();
        });
    }
}
