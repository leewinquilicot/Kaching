package com.example.kaching;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/**
 * Add / edit product (Admin only).
 * In Edit mode: pre-fills fields, updates title/buttons, and provides delete with confirmation.
 */
public class AddProductActivity extends AppCompatActivity {

    private boolean isEditMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_product);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        // Setup offline warning banner helper state (online by default)
        UiHelper.setOfflineBannerVisible(this, false, R.id.btnSave);

        TextView txtTitle = findViewById(R.id.txtTitle);
        EditText inputName = findViewById(R.id.inputName);
        EditText inputBarcode = findViewById(R.id.inputBarcode);
        EditText inputPrice = findViewById(R.id.inputPrice);
        EditText inputCost = findViewById(R.id.inputCost);
        EditText inputStock = findViewById(R.id.inputStock);
        EditText inputReorder = findViewById(R.id.inputReorder);
        Spinner spinnerCategory = findViewById(R.id.spinnerCategory);
        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnDelete = findViewById(R.id.btnDelete);
        MaterialButton btnSave = findViewById(R.id.btnSave);
        MaterialButton btnDeleteProduct = findViewById(R.id.btnDeleteProduct);

        // Fill the Category dropdown
        String[] categories = {"Drinks", "Snacks", "Hot Foods", "Frozen", "Household", "Personal Care"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCategory.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());

        // Check if editing existing product or adding new one
        isEditMode = getIntent().getBooleanExtra("isEditMode", false);

        if (isEditMode) {
            txtTitle.setText("Edit Product");
            if (btnSave != null) btnSave.setText("Update Product");

            if (btnDelete != null) btnDelete.setVisibility(View.VISIBLE);
            if (btnDeleteProduct != null) btnDeleteProduct.setVisibility(View.VISIBLE);

            String name = getIntent().getStringExtra("name");
            String barcode = getIntent().getStringExtra("barcode");
            String cat = getIntent().getStringExtra("category");
            String price = getIntent().getStringExtra("price");
            String cost = getIntent().getStringExtra("cost");
            String stock = getIntent().getStringExtra("stock");
            String reorder = getIntent().getStringExtra("reorder");

            if (name != null) inputName.setText(name);
            if (barcode != null) inputBarcode.setText(barcode);
            if (price != null) inputPrice.setText(price);
            if (cost != null) inputCost.setText(cost);
            if (stock != null) inputStock.setText(stock);
            if (reorder != null) inputReorder.setText(reorder);

            if (cat != null) {
                for (int i = 0; i < categories.length; i++) {
                    if (categories[i].equalsIgnoreCase(cat)) {
                        spinnerCategory.setSelection(i);
                        break;
                    }
                }
            }
        } else {
            txtTitle.setText("Add product");
            if (btnSave != null) btnSave.setText("Save product");

            if (btnDelete != null) btnDelete.setVisibility(View.GONE);
            if (btnDeleteProduct != null) btnDeleteProduct.setVisibility(View.GONE);

            inputName.setText("");
            inputBarcode.setText("");
            inputPrice.setText("");
            inputCost.setText("");
            inputStock.setText("");
            inputReorder.setText("");
        }

        // EVENT: photo box / scan button (added later)
        View btnAddPhoto = findViewById(R.id.btnAddPhoto);
        if (btnAddPhoto != null) {
            btnAddPhoto.setOnClickListener(v ->
                    Toast.makeText(this, "Photo upload (additional feature)", Toast.LENGTH_SHORT).show());
        }
        View btnScanBarcode = findViewById(R.id.btnScanBarcode);
        if (btnScanBarcode != null) {
            btnScanBarcode.setOnClickListener(v ->
                    Toast.makeText(this, "Barcode scanner (ZXing) will be added here", Toast.LENGTH_SHORT).show());
        }

        // Delete action with confirmation dialog
        View.OnClickListener deleteListener = v -> {
            String productName = inputName.getText().toString().trim();
            if (productName.isEmpty()) productName = "this product";

            new AlertDialog.Builder(this)
                    .setTitle("Delete product?")
                    .setMessage("This removes " + productName + " from the store.")
                    .setPositiveButton("Delete", (dialog, which) -> {
                        Toast.makeText(this, "Product deleted", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        };

        if (btnDelete != null) btnDelete.setOnClickListener(deleteListener);
        if (btnDeleteProduct != null) btnDeleteProduct.setOnClickListener(deleteListener);

        // EVENT: Save / Update product
        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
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

                String category = spinnerCategory.getSelectedItem().toString();
                String actionMsg = isEditMode ? "Updated " + inputName.getText() : "Saved " + inputName.getText() + " in " + category;
                Toast.makeText(this, actionMsg, Toast.LENGTH_SHORT).show();
                finish();
            });
        }
    }
}
