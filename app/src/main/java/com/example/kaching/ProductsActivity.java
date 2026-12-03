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
import java.util.Arrays;
import java.util.List;

/**
 * Product list (Admin).
 *  - Search box: a TextWatcher hides rows that don't match while typing
 *  - Category chips: dynamically rendered from local state
 *  - Manage Categories: BottomSheet allowing Admins to view, add, rename, and delete categories
 *  - Tap a row: opens Add/Edit product in Edit Product mode
 *  - Tap orange + button: opens AddProductActivity in Add Product mode
 */
public class ProductsActivity extends AppCompatActivity {

    private LinearLayout productList;
    private LinearLayout layoutChipsContainer;
    private TextView txtSubtitle;
    private String searchText = "";
    private String category = "All";

    private final List<String> categoryList = new ArrayList<>(Arrays.asList(
            "Drinks", "Snacks", "Hot Foods", "Frozen", "Household", "Personal Care"
    ));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_products);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        productList = findViewById(R.id.productList);
        layoutChipsContainer = findViewById(R.id.layoutChipsContainer);
        txtSubtitle = findViewById(R.id.txtSubtitle);

        // EVENT: tapping any product row opens the edit screen
        setupProductClickListeners();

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
                    searchText = s.toString().toLowerCase();
                    filterRows();
                }

                @Override
                public void afterTextChanged(Editable s) { }
            });
        }

        // Render dynamic category chips
        renderCategoryChips();
    }

    private void updateSubtitleText() {
        if (txtSubtitle != null) {
            txtSubtitle.setText("148 items · " + categoryList.size() + " categories");
        }
    }

    private void renderCategoryChips() {
        if (layoutChipsContainer == null) return;
        layoutChipsContainer.removeAllViews();

        updateSubtitleText();

        List<TextView> chipViews = new ArrayList<>();

        // 1. "All" chip
        TextView chipAll = createChipTextView("All", true);
        chipViews.add(chipAll);
        layoutChipsContainer.addView(chipAll);

        // 2. Dynamic Category chips
        for (String catName : categoryList) {
            boolean isSelected = catName.equalsIgnoreCase(category);
            TextView chip = createChipTextView(catName, isSelected);
            chipViews.add(chip);
            layoutChipsContainer.addView(chip);
        }

        // Bind click listeners for category selection
        TextView[] chipsArray = chipViews.toArray(new TextView[0]);
        for (int i = 0; i < chipsArray.length; i++) {
            final int index = i;
            chipsArray[i].setOnClickListener(v -> {
                UiHelper.selectChip(chipsArray, index);
                category = chipsArray[index].getText().toString();
                filterRows();
            });
        }

        // 3. "Manage Categories" button next to filter chips (Only for Admins)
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

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dpToPx(38));
            btnManage.setLayoutParams(params);

            btnManage.setOnClickListener(v -> showManageCategoriesBottomSheet());
            layoutChipsContainer.addView(btnManage);
        }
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

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dpToPx(38));
        chip.setLayoutParams(params);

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
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    /**
     * Opens Material Bottom Sheet for managing categories (Add, Rename, Delete).
     */
    private void showManageCategoriesBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_sheet_manage_categories, null);
        dialog.setContentView(sheetView);

        ImageButton btnCloseSheet = sheetView.findViewById(R.id.btnCloseSheet);
        EditText inputNewCategory = sheetView.findViewById(R.id.inputNewCategory);
        Button btnAddCategory = sheetView.findViewById(R.id.btnAddCategory);
        LinearLayout layoutCategoriesList = sheetView.findViewById(R.id.layoutCategoriesList);

        if (btnCloseSheet != null) btnCloseSheet.setOnClickListener(v -> dialog.dismiss());

        Runnable populateCategoriesList = new Runnable() {
            @Override
            public void run() {
                if (layoutCategoriesList == null) return;
                layoutCategoriesList.removeAllViews();
                LayoutInflater inflater = getLayoutInflater();

                for (int i = 0; i < categoryList.size(); i++) {
                    final String catName = categoryList.get(i);
                    final int catIndex = i;

                    View row = inflater.inflate(R.layout.item_category_manage_row, layoutCategoriesList, false);
                    TextView txtInitial = row.findViewById(R.id.txtCategoryInitial);
                    TextView txtName = row.findViewById(R.id.txtCategoryName);
                    ImageButton btnEdit = row.findViewById(R.id.btnEditCategory);
                    ImageButton btnDelete = row.findViewById(R.id.btnDeleteCategory);

                    String initial = catName.isEmpty() ? "C" : catName.substring(0, 1).toUpperCase();
                    txtInitial.setText(initial);
                    txtName.setText(catName);

                    // Edit / Rename Category
                    btnEdit.setOnClickListener(v -> showRenameCategoryDialog(catIndex, catName, this));

                    // Delete Category
                    btnDelete.setOnClickListener(v -> showDeleteCategoryDialog(catIndex, catName, this));

                    layoutCategoriesList.addView(row);
                }
            }
        };

        populateCategoriesList.run();

        // Add Category handler
        if (btnAddCategory != null) {
            btnAddCategory.setOnClickListener(v -> {
                String newCat = inputNewCategory.getText().toString().trim();
                if (newCat.isEmpty()) {
                    inputNewCategory.setError("Enter category name");
                    return;
                }
                for (String existing : categoryList) {
                    if (existing.equalsIgnoreCase(newCat)) {
                        inputNewCategory.setError("Category already exists");
                        return;
                    }
                }

                categoryList.add(newCat);
                Toast.makeText(this, "Category '" + newCat + "' added", Toast.LENGTH_SHORT).show();
                inputNewCategory.setText("");

                populateCategoriesList.run();
                renderCategoryChips();
            });
        }

        dialog.show();
    }

    private void showRenameCategoryDialog(int index, String currentName, Runnable refreshListRunnable) {
        EditText inputRename = new EditText(this);
        inputRename.setText(currentName);
        inputRename.setSelection(currentName.length());
        int padding = dpToPx(16);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padding, dpToPx(8), padding, dpToPx(8));
        container.addView(inputRename);

        new AlertDialog.Builder(this)
                .setTitle("Rename Category")
                .setMessage("Enter new name for " + currentName)
                .setView(container)
                .setPositiveButton("Save", (dialog, which) -> {
                    String newName = inputRename.getText().toString().trim();
                    if (newName.isEmpty()) {
                        Toast.makeText(this, "Category name cannot be empty", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    categoryList.set(index, newName);
                    if (category.equalsIgnoreCase(currentName)) {
                        category = newName;
                    }
                    Toast.makeText(this, "Renamed to '" + newName + "'", Toast.LENGTH_SHORT).show();

                    refreshListRunnable.run();
                    renderCategoryChips();
                    filterRows();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showDeleteCategoryDialog(int index, String catName, Runnable refreshListRunnable) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Category?")
                .setMessage("Are you sure you want to delete category '" + catName + "'?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    if (index < categoryList.size()) {
                        categoryList.remove(index);
                    }
                    if (category.equalsIgnoreCase(catName)) {
                        category = "All";
                    }
                    Toast.makeText(this, "Category '" + catName + "' deleted", Toast.LENGTH_SHORT).show();

                    refreshListRunnable.run();
                    renderCategoryChips();
                    filterRows();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupProductClickListeners() {
        if (productList == null) return;

        // Mock product datasets corresponding to the XML product rows
        String[] names = {
                "Iced Coffee 350ml", "Bottled Water 500ml", "Siopao Asado",
                "Hotdog Sandwich", "Potato Chips 60g", "Ice Cream Cup", "Toothpaste 50g"
        };
        String[] barcodes = {
                "4801234500456", "4801234500789", "4801234500123",
                "4801234501014", "4801234502011", "4801234503018", "4801234504015"
        };
        String[] categories = {
                "Drinks", "Drinks", "Hot Foods",
                "Hot Foods", "Snacks", "Frozen", "Personal Care"
        };
        String[] prices = {"65.00", "25.00", "45.00", "59.00", "38.00", "35.00", "49.00"};
        String[] costs = {"48.50", "18.00", "32.00", "42.00", "27.50", "24.00", "35.00"};
        String[] stocks = {"42", "8", "4", "18", "55", "26", "31"};
        String[] reorders = {"12", "15", "10", "10", "20", "15", "10"};

        int count = productList.getChildCount();
        for (int i = 0; i < count; i++) {
            final int index = i;
            View row = productList.getChildAt(i);
            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, AddProductActivity.class);
                intent.putExtra("isEditMode", true);

                if (index < names.length) {
                    intent.putExtra("name", names[index]);
                    intent.putExtra("barcode", barcodes[index]);
                    intent.putExtra("category", categories[index]);
                    intent.putExtra("price", prices[index]);
                    intent.putExtra("cost", costs[index]);
                    intent.putExtra("stock", stocks[index]);
                    intent.putExtra("reorder", reorders[index]);
                } else {
                    // Fallback to reading text directly from the row
                    extractAndPutExtras(row, intent);
                }

                startActivity(intent);
            });
        }
    }

    private void extractAndPutExtras(View row, Intent intent) {
        try {
            if (row instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) row;
                if (group.getChildCount() >= 3) {
                    ViewGroup middle = (ViewGroup) group.getChildAt(1);
                    TextView txtName = (TextView) middle.getChildAt(0);
                    TextView txtSub = (TextView) middle.getChildAt(1);

                    ViewGroup right = (ViewGroup) group.getChildAt(2);
                    TextView txtPrice = (TextView) right.getChildAt(0);
                    TextView txtStock = (TextView) right.getChildAt(1);

                    String sub = txtSub.getText().toString();
                    String cat = sub.contains("·") ? sub.split("·")[0].trim() : "Drinks";
                    String code = sub.contains("·") ? sub.split("·")[1].trim() : "";

                    String price = txtPrice.getText().toString().replace("₱", "").trim();
                    String stock = txtStock.getText().toString().replaceAll("[^0-9]", "").trim();

                    intent.putExtra("name", txtName.getText().toString());
                    intent.putExtra("barcode", code);
                    intent.putExtra("category", cat);
                    intent.putExtra("price", price);
                    intent.putExtra("cost", "0.00");
                    intent.putExtra("stock", stock);
                    intent.putExtra("reorder", "10");
                }
            }
        } catch (Exception ignored) { }
    }

    /** Shows a row only if it matches BOTH the search text and the chosen category. */
    private void filterRows() {
        for (int i = 0; i < productList.getChildCount(); i++) {
            View row = productList.getChildAt(i);
            String rowText = getAllText(row).toLowerCase(); // name + category + barcode + price

            boolean matchesSearch = rowText.contains(searchText);
            boolean matchesCategory = category.equals("All") || rowText.contains(category.toLowerCase());

            row.setVisibility(matchesSearch && matchesCategory ? View.VISIBLE : View.GONE);
        }
    }

    /** Collects the text of every TextView inside a row. */
    private String getAllText(View view) {
        if (view instanceof TextView) {
            return ((TextView) view).getText().toString() + " ";
        }
        StringBuilder text = new StringBuilder();
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                text.append(getAllText(group.getChildAt(i))); // look inside the children too
            }
        }
        return text.toString();
    }
}
