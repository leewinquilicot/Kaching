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

import java.util.ArrayList;
import java.util.List;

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

        // Fill the Category dropdown with the REAL categories from Supabase
        final KaChingRepository repo = KaChingRepository.get(this);
        final List<Models.Category> categoryList = new ArrayList<>();
        final List<String> categoryNames = new ArrayList<>();
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, categoryNames);
        spinnerCategory.setAdapter(adapter);

        // Which product are we editing? (-1 = adding a new one)
        final long productId = getIntent().getLongExtra("productId", -1);
        final String wantedCategory = getIntent().getStringExtra("category");

        repo.listCategories(new ApiCallback<List<Models.Category>>() {
            @Override
            public void onSuccess(List<Models.Category> list) {
                categoryList.clear();
                categoryNames.clear();
                if (list != null) {
                    for (Models.Category c : list) {
                        categoryList.add(c);
                        categoryNames.add(c.name);
                    }
                }
                adapter.notifyDataSetChanged();
                if (wantedCategory != null) {
                    for (int i = 0; i < categoryNames.size(); i++) {
                        if (categoryNames.get(i).equalsIgnoreCase(wantedCategory)) {
                            spinnerCategory.setSelection(i);
                            break;
                        }
                    }
                }
            }

            @Override
            public void onError(String message, int status) {
                Toast.makeText(AddProductActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });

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
                        if (productId < 0) {
                            Toast.makeText(this, "This product is not saved yet.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        repo.deleteProduct(productId, new ApiCallback<Boolean>() {
                            @Override
                            public void onSuccess(Boolean ok) {
                                Toast.makeText(AddProductActivity.this, "Product deleted", Toast.LENGTH_SHORT).show();
                                finish();
                            }

                            @Override
                            public void onError(String message, int status) {
                                Toast.makeText(AddProductActivity.this, message, Toast.LENGTH_LONG).show();
                            }
                        });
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

                int pos = spinnerCategory.getSelectedItemPosition();
                Long categoryId = (pos >= 0 && pos < categoryList.size()) ? categoryList.get(pos).id : null;

                final String name = inputName.getText().toString().trim();
                final String barcode = inputBarcode.getText().toString().trim();
                final double price;
                final double cost;
                final int stock;
                final int reorder;
                try {
                    price = Double.parseDouble(inputPrice.getText().toString().trim());
                    String c = inputCost.getText().toString().trim();
                    cost = c.isEmpty() ? 0 : Double.parseDouble(c);
                    stock = Integer.parseInt(inputStock.getText().toString().trim());
                    reorder = Integer.parseInt(inputReorder.getText().toString().trim());
                } catch (NumberFormatException e) {
                    Toast.makeText(this, "Please check the price, cost, stock and reorder numbers.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (isEditMode && productId < 0) {
                    Toast.makeText(this, "Open this screen from the live product list to edit a product.", Toast.LENGTH_LONG).show();
                    return;
                }

                // Save to Supabase (insert when productId is null, update otherwise)
                btnSave.setEnabled(false);
                repo.saveProduct(isEditMode ? Long.valueOf(productId) : null, barcode, name, categoryId,
                        price, cost, stock, reorder, new ApiCallback<Long>() {
                            @Override
                            public void onSuccess(Long id) {
                                Toast.makeText(AddProductActivity.this,
                                        (isEditMode ? "Updated " : "Saved ") + name, Toast.LENGTH_SHORT).show();
                                finish();
                            }

                            @Override
                            public void onError(String message, int status) {
                                btnSave.setEnabled(true);
                                Toast.makeText(AddProductActivity.this, message, Toast.LENGTH_LONG).show();
                            }
                        });
            });
        }
    }
}
