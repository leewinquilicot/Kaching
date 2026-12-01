package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Product list (Admin).
 *  - Search box: a TextWatcher hides rows that don't match while typing
 *  - Category chips: show only one category
 *  - Tap a row or the orange + button: opens Add/Edit product
 */
public class ProductsActivity extends AppCompatActivity {

    private LinearLayout productList;
    private String searchText = "";
    private String category = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_products);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        productList = findViewById(R.id.productList);

        // EVENT: tapping any product row opens the edit screen
        for (int i = 0; i < productList.getChildCount(); i++) {
            productList.getChildAt(i).setOnClickListener(v ->
                    startActivity(new Intent(this, AddProductActivity.class)));
        }

        // EVENT: orange + button
        findViewById(R.id.fabAddProduct).setOnClickListener(v ->
                startActivity(new Intent(this, AddProductActivity.class)));

        // EVENT: grid icon (Category Management screen comes next)
        findViewById(R.id.btnCategories).setOnClickListener(v ->
                Toast.makeText(this, "Category management screen (next step)", Toast.LENGTH_SHORT).show());

        // EVENT: typing in the search box
        EditText inputSearch = findViewById(R.id.inputSearch);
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

        // EVENT: category chips (cat0 = All, cat1 = Drinks, ...)
        TextView[] chips = {
                findViewById(R.id.cat0), findViewById(R.id.cat1), findViewById(R.id.cat2),
                findViewById(R.id.cat3), findViewById(R.id.cat4), findViewById(R.id.cat5),
                findViewById(R.id.cat6)
        };
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> {
                UiHelper.selectChip(chips, index);
                category = chips[index].getText().toString();
                filterRows();
            });
        }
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
