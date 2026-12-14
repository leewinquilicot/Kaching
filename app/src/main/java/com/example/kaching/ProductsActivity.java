package com.example.kaching;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Product list (Admin). Everything comes from Supabase:
 *  - products and categories are loaded when the screen opens (and every time you come back to it)
 *  - Search box + category chips filter the loaded list
 *  - Tap a row: Edit product. Orange + button: Add product.
 *  - Manage categories: add / rename / delete are saved to the database
 */
public class ProductsActivity extends AppCompatActivity {

    private KaChingRepository repo;
    private LinearLayout productList;
    private LinearLayout layoutChipsContainer;
    private TextView txtSubtitle;
    private String searchText = "";
    private long selectedCategoryId = -1;   // -1 = "All"

    private final List<Models.Category> categories = new ArrayList<>();
    private final List<Models.Product> allProducts = new ArrayList<>();
    private Runnable sheetRefresh;           // refreshes the Manage Categories sheet while it is open

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_products);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);
        repo = KaChingRepository.get(this);

        productList = findViewById(R.id.productList);
        layoutChipsContainer = findViewById(R.id.layoutChipsContainer);
        txtSubtitle = findViewById(R.id.txtSubtitle);
        productList.removeAllViews(); // remove the design-time sample rows

        // EVENT: orange + button -> Add Product mode
        findViewById(R.id.fabAddProduct).setOnClickListener(v -> {
            Intent intent = new Intent(this, AddProductActivity.class);
            intent.putExtra("isEditMode", false);
            startActivity(intent);
        });

        // EVENT: category header icon (visible only to Admins)
        View btnCategories = findViewById(R.id.btnCategories);
        if (btnCategories != null) {
            btnCategories.setVisibility(Session.isAdmin ? View.VISIBLE : View.GONE);
            btnCategories.setOnClickListener(v -> showManageCategoriesBottomSheet());
        }

        // EVENT: typing in the search box
        EditText inputSearch = findViewById(R.id.inputSearch);
        if (inputSearch != null) {
            inputSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    searchText = s.toString().toLowerCase(Locale.ROOT).trim();
                    renderProducts();
                }

                @Override
                public void afterTextChanged(Editable s) { }
            });
        }
    }

    /** Reload every time we come back (after Add / Edit product). */
    @Override
    protected void onResume() {
        super.onResume();
        loadAll();
    }

    // ===================================================================== LOAD

    private void loadAll() {
        repo.listCategories(new ApiCallback<List<Models.Category>>() {
            @Override
            public void onSuccess(List<Models.Category> list) {
                if (isFinishing()) return;
                categories.clear();
                if (list != null) categories.addAll(list);
                renderCategoryChips();
                if (sheetRefresh != null) sheetRefresh.run();
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(ProductsActivity.this, message, status);
            }
        });

        repo.listProducts(null, null, new ApiCallback<List<Models.Product>>() {
            @Override
            public void onSuccess(List<Models.Product> list) {
                if (isFinishing()) return;
                allProducts.clear();
                if (list != null) allProducts.addAll(list);
                renderProducts();
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(ProductsActivity.this, message, status);
            }
        });
    }

    // =================================================================== RENDER

    private void renderProducts() {
        if (productList == null) return;
        productList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        int shown = 0;

        for (Models.Product p : allProducts) {
            if (selectedCategoryId != -1
                    && (p.categoryId == null || p.categoryId.longValue() != selectedCategoryId)) continue;
            if (!searchText.isEmpty()) {
                String hay = (p.name + " " + p.barcode + " " + p.categoryName()).toLowerCase(Locale.ROOT);
                if (!hay.contains(searchText)) continue;
            }
            shown++;

            View row = inflater.inflate(R.layout.item_product_row, productList, false);
            TextView letter = row.findViewById(R.id.txtLetter);
            TextView stock = row.findViewById(R.id.txtStock);
            ((TextView) row.findViewById(R.id.txtName)).setText(p.name);
            ((TextView) row.findViewById(R.id.txtSub)).setText(p.categoryName() + " · " + p.barcode);
            ((TextView) row.findViewById(R.id.txtPrice)).setText(Fmt.peso(p.price));
            letter.setText(p.letter());
            stock.setText(p.stockQty + " in stock");
            if (p.isLow()) {
                stock.setTextColor(ContextCompat.getColor(this, R.color.red));
                letter.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.red_tint));
                letter.setTextColor(ContextCompat.getColor(this, R.color.red));
            }
            row.setOnClickListener(v -> openEdit(p));
            productList.addView(row);
        }

        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText(allProducts.isEmpty() ? "No products yet. Tap + to add one." : "No products match.");
            empty.setTextColor(ContextCompat.getColor(this, R.color.muted));
            empty.setPadding(dpToPx(16), dpToPx(20), dpToPx(16), dpToPx(20));
            productList.addView(empty);
        }
        updateSubtitle();
    }

    private void updateSubtitle() {
        if (txtSubtitle != null) {
            txtSubtitle.setText(allProducts.size() + " items · " + categories.size() + " categories");
        }
    }

    private void openEdit(Models.Product p) {
        Intent intent = new Intent(this, AddProductActivity.class);
        intent.putExtra("isEditMode", true);
        intent.putExtra("productId", p.id);
        intent.putExtra("name", p.name);
        intent.putExtra("barcode", p.barcode);
        intent.putExtra("category", p.categoryName());
        intent.putExtra("price", String.format(Locale.US, "%.2f", p.price));
        Double cost = p.cost();
        intent.putExtra("cost", String.format(Locale.US, "%.2f", cost == null ? 0.0 : cost));
        intent.putExtra("stock", String.valueOf(p.stockQty));
        intent.putExtra("reorder", String.valueOf(p.reorderLevel));
        startActivity(intent);
    }

    // ============================================================ CATEGORY CHIPS

    private void renderCategoryChips() {
        if (layoutChipsContainer == null) return;
        layoutChipsContainer.removeAllViews();

        // if the chosen category was deleted, go back to "All"
        boolean found = selectedCategoryId == -1;
        for (Models.Category c : categories) if (c.id == selectedCategoryId) found = true;
        if (!found) selectedCategoryId = -1;

        List<TextView> chipViews = new ArrayList<>();
        TextView chipAll = createChipTextView("All", selectedCategoryId == -1);
        chipViews.add(chipAll);
        layoutChipsContainer.addView(chipAll);

        for (Models.Category c : categories) {
            TextView chip = createChipTextView(c.name, c.id == selectedCategoryId);
            chipViews.add(chip);
            layoutChipsContainer.addView(chip);
        }

        TextView[] chipsArray = chipViews.toArray(new TextView[0]);
        for (int i = 0; i < chipsArray.length; i++) {
            final int index = i;
            chipsArray[i].setOnClickListener(v -> {
                UiHelper.selectChip(chipsArray, index);
                selectedCategoryId = index == 0 ? -1 : categories.get(index - 1).id;
                renderProducts();
            });
        }

        // "+ Manage" button next to the chips (Admin only)
        if (Session.isAdmin) {
            TextView btnManage = new TextView(this);
            btnManage.setText("+ Manage");
            btnManage.setTextSize(13);
            btnManage.setTypeface(btnManage.getTypeface(), Typeface.BOLD);
            btnManage.setGravity(Gravity.CENTER);
            btnManage.setPadding(dpToPx(12), 0, dpToPx(12), 0);
            btnManage.setBackgroundResource(R.drawable.bg_chip);
            btnManage.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.green_tint));
            btnManage.setTextColor(ContextCompat.getColor(this, R.color.green_dark));
            btnManage.setClickable(true);
            btnManage.setFocusable(true);
            btnManage.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dpToPx(38)));
            btnManage.setOnClickListener(v -> showManageCategoriesBottomSheet());
            layoutChipsContainer.addView(btnManage);
        }
        updateSubtitle();
    }

    private TextView createChipTextView(String text, boolean isSelected) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setTextSize(13);
        chip.setTypeface(chip.getTypeface(), Typeface.BOLD);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dpToPx(14), 0, dpToPx(14), 0);
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dpToPx(38)));
        if (isSelected) {
            chip.setBackgroundResource(R.drawable.bg_chip_on);
            chip.setTextColor(ContextCompat.getColor(this, R.color.white));
        } else {
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setTextColor(ContextCompat.getColor(this, R.color.ink));
        }
        return chip;
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    // ====================================================== MANAGE CATEGORIES

    private void showManageCategoriesBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_sheet_manage_categories, null);
        dialog.setContentView(sheetView);

        ImageButton btnCloseSheet = sheetView.findViewById(R.id.btnCloseSheet);
        EditText inputNewCategory = sheetView.findViewById(R.id.inputNewCategory);
        Button btnAddCategory = sheetView.findViewById(R.id.btnAddCategory);
        LinearLayout layoutCategoriesList = sheetView.findViewById(R.id.layoutCategoriesList);

        if (btnCloseSheet != null) btnCloseSheet.setOnClickListener(v -> dialog.dismiss());

        sheetRefresh = () -> populateCategories(layoutCategoriesList);
        dialog.setOnDismissListener(d -> sheetRefresh = null);
        populateCategories(layoutCategoriesList);

        if (btnAddCategory != null) {
            btnAddCategory.setOnClickListener(v -> {
                String newCat = inputNewCategory.getText().toString().trim();
                if (newCat.isEmpty()) {
                    inputNewCategory.setError("Enter category name");
                    return;
                }
                for (Models.Category existing : categories) {
                    if (existing.name.equalsIgnoreCase(newCat)) {
                        inputNewCategory.setError("Category already exists");
                        return;
                    }
                }
                repo.addCategory(newCat, new ApiCallback<Models.Category>() {
                    @Override
                    public void onSuccess(Models.Category c) {
                        Toast.makeText(ProductsActivity.this, "Category '" + newCat + "' added", Toast.LENGTH_SHORT).show();
                        inputNewCategory.setText("");
                        loadAll();
                    }

                    @Override
                    public void onError(String message, int status) {
                        ApiUi.fail(ProductsActivity.this, message, status);
                    }
                });
            });
        }
        dialog.show();
    }

    private void populateCategories(LinearLayout list) {
        if (list == null) return;
        list.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (Models.Category c : categories) {
            View row = inflater.inflate(R.layout.item_category_manage_row, list, false);
            TextView txtInitial = row.findViewById(R.id.txtCategoryInitial);
            TextView txtName = row.findViewById(R.id.txtCategoryName);
            ImageButton btnEdit = row.findViewById(R.id.btnEditCategory);
            ImageButton btnDelete = row.findViewById(R.id.btnDeleteCategory);

            txtInitial.setText(c.name.isEmpty() ? "C" : c.name.substring(0, 1).toUpperCase(Locale.ROOT));
            txtName.setText(c.name);
            btnEdit.setOnClickListener(v -> showRenameCategoryDialog(c));
            btnDelete.setOnClickListener(v -> showDeleteCategoryDialog(c));
            list.addView(row);
        }
    }

    private void showRenameCategoryDialog(Models.Category c) {
        EditText inputRename = new EditText(this);
        inputRename.setText(c.name);
        inputRename.setSelection(c.name.length());
        int padding = dpToPx(16);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padding, dpToPx(8), padding, dpToPx(8));
        container.addView(inputRename);

        new AlertDialog.Builder(this)
                .setTitle("Rename Category")
                .setMessage("Enter new name for " + c.name)
                .setView(container)
                .setPositiveButton("Save", (dialog, which) -> {
                    String newName = inputRename.getText().toString().trim();
                    if (newName.isEmpty()) {
                        Toast.makeText(this, "Category name cannot be empty", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    repo.renameCategory(c.id, newName, new ApiCallback<Boolean>() {
                        @Override
                        public void onSuccess(Boolean ok) {
                            Toast.makeText(ProductsActivity.this, "Renamed to '" + newName + "'", Toast.LENGTH_SHORT).show();
                            loadAll();
                        }

                        @Override
                        public void onError(String message, int status) {
                            ApiUi.fail(ProductsActivity.this, message, status);
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showDeleteCategoryDialog(Models.Category c) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Category?")
                .setMessage("Delete '" + c.name + "'? Its products are kept and become Uncategorized.")
                .setPositiveButton("Delete", (dialog, which) -> repo.deleteCategory(c.id, new ApiCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean ok) {
                        Toast.makeText(ProductsActivity.this, "Category '" + c.name + "' deleted", Toast.LENGTH_SHORT).show();
                        if (selectedCategoryId == c.id) selectedCategoryId = -1;
                        loadAll();
                    }

                    @Override
                    public void onError(String message, int status) {
                        ApiUi.fail(ProductsActivity.this, message, status);
                    }
                }))
                .setNegativeButton("Cancel", null)
                .show();
    }
}
