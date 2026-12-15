package com.example.kaching;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.android.material.button.MaterialButton;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class AddProductActivity extends AppCompatActivity {

    private boolean isEditMode = false;

    private EditText inputBarcode;
    private View btnAddPhoto;
    private View layoutPhotoPlaceholder;
    private ImageView imgProductPhoto;

    private File pendingPhotoFile;
    private byte[] pendingPhotoBytes;

    private ActivityResultLauncher<Uri> cameraLauncher;
    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private ActivityResultLauncher<ScanOptions> barcodeLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_product);
        UiHelper.fitSystemBars(this);
        UiHelper.setOfflineBannerVisible(this, false, R.id.btnSave);

        TextView txtTitle = findViewById(R.id.txtTitle);
        EditText inputName = findViewById(R.id.inputName);
        inputBarcode = findViewById(R.id.inputBarcode);
        EditText inputPrice = findViewById(R.id.inputPrice);
        EditText inputCost = findViewById(R.id.inputCost);
        EditText inputStock = findViewById(R.id.inputStock);
        EditText inputReorder = findViewById(R.id.inputReorder);
        Spinner spinnerCategory = findViewById(R.id.spinnerCategory);
        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnDelete = findViewById(R.id.btnDelete);
        MaterialButton btnSave = findViewById(R.id.btnSave);
        MaterialButton btnDeleteProduct = findViewById(R.id.btnDeleteProduct);
        btnAddPhoto = findViewById(R.id.btnAddPhoto);
        layoutPhotoPlaceholder = findViewById(R.id.layoutPhotoPlaceholder);
        imgProductPhoto = findViewById(R.id.imgProductPhoto);
        View btnScanBarcode = findViewById(R.id.btnScanBarcode);

        final KaChingRepository repo = KaChingRepository.get(this);
        final List<Models.Category> categoryList = new ArrayList<>();
        final List<String> categoryNames = new ArrayList<>();
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, categoryNames);
        spinnerCategory.setAdapter(adapter);

        final long productId = getIntent().getLongExtra("productId", -1);
        final String wantedCategory = getIntent().getStringExtra("category");

        repo.listCategories(new ApiCallback<>() {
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
                    int idx = 0;
                    for (String catName : categoryNames) {
                        if (catName.equalsIgnoreCase(wantedCategory)) {
                            spinnerCategory.setSelection(idx);
                            break;
                        }
                        idx++;
                    }
                }
            }

            @Override
            public void onError(String message, int status) {
                Toast.makeText(AddProductActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });

        btnBack.setOnClickListener(v -> finish());

        isEditMode = getIntent().getBooleanExtra("isEditMode", false);
        if (isEditMode) {
            txtTitle.setText(R.string.edit_product);
            if (btnSave != null) btnSave.setText(R.string.update_product);
            if (btnDelete != null) btnDelete.setVisibility(View.VISIBLE);
            if (btnDeleteProduct != null) btnDeleteProduct.setVisibility(View.VISIBLE);
            String name = getIntent().getStringExtra("name");
            String barcode = getIntent().getStringExtra("barcode");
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

            if (productId > 0) {
                repo.getProduct(productId, new ApiCallback<>() {
                    @Override
                    public void onSuccess(Models.Product p) {
                        if (p != null && p.imageUrl != null && !p.imageUrl.trim().isEmpty()
                                && imgProductPhoto != null) {
                            imgProductPhoto.setVisibility(View.VISIBLE);
                            if (layoutPhotoPlaceholder != null) {
                                layoutPhotoPlaceholder.setVisibility(View.GONE);
                            }
                            ImageLoader.load(imgProductPhoto, p.imageUrl);
                        }
                    }

                    @Override
                    public void onError(String message, int status) { }
                });
            }
        } else {
            txtTitle.setText(R.string.add_product);
            if (btnSave != null) btnSave.setText(R.string.save_product);
            if (btnDelete != null) btnDelete.setVisibility(View.GONE);
            if (btnDeleteProduct != null) btnDeleteProduct.setVisibility(View.GONE);
            inputName.setText("");
            inputBarcode.setText("");
            inputPrice.setText("");
            inputCost.setText("");
            inputStock.setText("");
            inputReorder.setText("");
        }

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (success && pendingPhotoFile != null && pendingPhotoFile.exists()) {
                        try {
                            pendingPhotoBytes = readBytes(pendingPhotoFile);
                        } catch (IOException e) {
                            Toast.makeText(this, "Could not read the photo.", Toast.LENGTH_LONG).show();
                            return;
                        }
                        Bitmap preview = decodeSampledBitmap(pendingPhotoFile.getAbsolutePath());
                        if (preview != null && imgProductPhoto != null) {
                            imgProductPhoto.setImageBitmap(preview);
                            imgProductPhoto.setVisibility(View.VISIBLE);
                            if (layoutPhotoPlaceholder != null) {
                                layoutPhotoPlaceholder.setVisibility(View.GONE);
                            }
                        }
                        Toast.makeText(this,
                                "Photo ready. It will upload when you save.",
                                Toast.LENGTH_SHORT).show();
                    }
                });

        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        launchCamera();
                    } else {
                        Toast.makeText(this,
                                "Camera permission is needed to take a product photo.",
                                Toast.LENGTH_LONG).show();
                    }
                });

        barcodeLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() != null) {
                inputBarcode.setText(result.getContents().trim());
            }
        });

        if (btnAddPhoto != null) {
            btnAddPhoto.setOnClickListener(v -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                        == PackageManager.PERMISSION_GRANTED) {
                    launchCamera();
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
                }
            });
        }

        if (btnScanBarcode != null) {
            btnScanBarcode.setOnClickListener(v -> {
                ScanOptions options = new ScanOptions();
                options.setPrompt("Scan product barcode");
                options.setBeepEnabled(true);
                options.setOrientationLocked(false);
                barcodeLauncher.launch(options);
            });
        }

        View.OnClickListener deleteListener = v -> {
            String productName = inputName.getText().toString().trim();
            if (productName.isEmpty()) productName = "this product";
            new AlertDialog.Builder(this)
                    .setTitle("Delete product?")
                    .setMessage("This removes " + productName + " from the store.")
                    .setPositiveButton("Delete", (dialog, which) -> {
                        if (productId < 0) {
                            Toast.makeText(this, "This product is not saved yet.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        repo.deleteProduct(productId, new ApiCallback<>() {
                            @Override
                            public void onSuccess(Boolean ok) {
                                Toast.makeText(AddProductActivity.this,
                                        "Product deleted", Toast.LENGTH_SHORT).show();
                                finish();
                            }

                            @Override
                            public void onError(String message, int status) {
                                Toast.makeText(AddProductActivity.this,
                                        message, Toast.LENGTH_LONG).show();
                            }
                        });
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        };
        if (btnDelete != null) btnDelete.setOnClickListener(deleteListener);
        if (btnDeleteProduct != null) btnDeleteProduct.setOnClickListener(deleteListener);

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
                Long categoryId = (pos >= 0 && pos < categoryList.size())
                        ? categoryList.get(pos).id : null;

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
                    Toast.makeText(this,
                            "Please check the price, cost, stock and reorder numbers.",
                            Toast.LENGTH_SHORT).show();
                    return;
                }

                if (price <= 0) {
                    inputPrice.setError("Selling price must be greater than 0");
                    inputPrice.requestFocus();
                    return;
                }
                if (cost < 0) {
                    inputCost.setError("Cost cannot be negative");
                    inputCost.requestFocus();
                    return;
                }
                if (stock < 0) {
                    inputStock.setError("Stock cannot be negative");
                    inputStock.requestFocus();
                    return;
                }
                if (reorder < 0) {
                    inputReorder.setError("Reorder level cannot be negative");
                    inputReorder.requestFocus();
                    return;
                }

                if (isEditMode && productId < 0) {
                    Toast.makeText(this,
                            "Open this screen from the live product list to edit a product.",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                btnSave.setEnabled(false);
                repo.saveProduct(isEditMode ? productId : null,
                        barcode, name, categoryId, price, cost, stock, reorder,
                        new ApiCallback<>() {
                            @Override
                            public void onSuccess(Long id) {
                                if (pendingPhotoBytes != null && id != null) {
                                    repo.uploadProductImage(id, pendingPhotoBytes,
                                            new ApiCallback<>() {
                                                @Override
                                                public void onSuccess(String url) {
                                                    Toast.makeText(AddProductActivity.this,
                                                            (isEditMode ? "Updated " : "Saved ")
                                                                    + name,
                                                            Toast.LENGTH_SHORT).show();
                                                    finish();
                                                }

                                                @Override
                                                public void onError(String message, int status) {
                                                    Toast.makeText(AddProductActivity.this,
                                                            "Product saved, but photo upload failed: "
                                                                    + message,
                                                            Toast.LENGTH_LONG).show();
                                                    finish();
                                                }
                                            });
                                } else {
                                    Toast.makeText(AddProductActivity.this,
                                            (isEditMode ? "Updated " : "Saved ") + name,
                                            Toast.LENGTH_SHORT).show();
                                    finish();
                                }
                            }

                            @Override
                            public void onError(String message, int status) {
                                btnSave.setEnabled(true);
                                Toast.makeText(AddProductActivity.this,
                                        message, Toast.LENGTH_LONG).show();
                            }
                        });
            });
        }
    }

    private void launchCamera() {
        try {
            File base = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            if (base == null) base = getFilesDir();
            File dir = new File(base, "products");
            if (!dir.exists() && !dir.mkdirs()) {
                Toast.makeText(this, "Could not create photo folder.", Toast.LENGTH_LONG).show();
                return;
            }

            pendingPhotoFile = File.createTempFile("product_", ".jpg", dir);
            Uri photoUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", pendingPhotoFile);
            cameraLauncher.launch(photoUri);
        } catch (IOException e) {
            Toast.makeText(this, "Could not create a photo file.", Toast.LENGTH_LONG).show();
        }
    }

    private static Bitmap decodeSampledBitmap(String path) {
        final int reqWidth = 800;
        final int reqHeight = 400;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, opts);
        int inSampleSize = 1;
        while ((opts.outHeight / inSampleSize) > reqHeight
                || (opts.outWidth / inSampleSize) > reqWidth) {
            inSampleSize *= 2;
        }
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = inSampleSize;
        return BitmapFactory.decodeFile(path, opts);
    }

    private static byte[] readBytes(File file) throws IOException {
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}