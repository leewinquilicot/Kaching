package com.example.kaching;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.pressImeActionButton;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasChildCount;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.example.kaching.TestSupport.PREFIX;
import static com.example.kaching.TestSupport.call;
import static com.example.kaching.TestSupport.eventually;
import static com.example.kaching.TestSupport.ok;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.kaching.TestSupport.Res;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Taps through the real Admin screens on the phone/emulator and checks that what is on screen
 * matches what is in the database. Needs the test Admin login (see local.properties).
 */
@RunWith(AndroidJUnit4.class)
public class AdminUiTest {

    private static final long LOAD = 20000;   // how long we wait for the internet, in ms

    // The design-time sample numbers that used to be hard-coded in the layouts
    private static final String SAMPLE_SALES_HOME = "\u20b148,215.75";

    private Context ctx;
    private KaChingRepository repo;
    private final List<String> barcodesToClean = new ArrayList<>();
    private final List<String> emailsToDeactivate = new ArrayList<>();

    @Before
    public void setUp() {
        ctx = TestSupport.ctx();
        repo = TestSupport.repo();
        Models.Profile p = TestSupport.loginAdmin();             // real login through the backend
        Session.login(ctx, p.email, p.fullName, true);           // so the screens treat us as Admin
    }

    @After
    public void tearDown() {
        if (repo == null) return;
        for (String email : emailsToDeactivate) {
            Models.Profile p = userByEmail(email);
            if (p != null) TestSupport.deactivate(p.id);
        }
        for (final String barcode : barcodesToClean) {
            Res<Models.Product> r = call(cb -> repo.findByBarcode(barcode, cb));
            if (r.ok && r.value != null) {
                final long id = r.value.id;
                Res<Boolean> d = call(cb -> repo.deleteProduct(id, cb));
            }
        }
    }

    // ============================================================ LOGIN SCREEN

    private void logoutEverywhere() {
        repo.logout();
        Session.logout(ctx);
    }

    @Test
    public void loginScreen_wrongPassword_staysOnLoginAndShowsError() {
        logoutEverywhere();
        try (ActivityScenario<LoginActivity> s = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.inputEmail)).perform(replaceText(TestSupport.arg("adminEmail")));
            onView(withId(R.id.inputPassword)).perform(replaceText("wrong-password-123"), closeSoftKeyboard());
            onView(withId(R.id.btnLogin)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.boxError)).check(matches(isDisplayed())));
            onView(withId(R.id.btnLogin)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void loginScreen_unknownEmail_isRejected() {
        logoutEverywhere();
        try (ActivityScenario<LoginActivity> s = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.inputEmail)).perform(replaceText("nobody" + System.nanoTime() + "@example.com"));
            onView(withId(R.id.inputPassword)).perform(replaceText("whatever123"), closeSoftKeyboard());
            onView(withId(R.id.btnLogin)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.boxError)).check(matches(isDisplayed())));
        }
    }

    @Test
    public void loginScreen_adminLogin_opensTheAdminHome() {
        logoutEverywhere();
        try (ActivityScenario<LoginActivity> s = ActivityScenario.launch(LoginActivity.class)) {
            onView(withId(R.id.inputEmail)).perform(replaceText(TestSupport.arg("adminEmail")));
            onView(withId(R.id.inputPassword)).perform(replaceText(TestSupport.arg("adminPassword")), closeSoftKeyboard());
            onView(withId(R.id.btnLogin)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.txtTitle)).check(matches(withText("Store overview"))));
        }
    }

    // ============================================================== ADMIN HOME

    @Test
    public void adminHome_showsTheNumbersFromTheDatabase() {
        Res<Models.AdminReport> r = call(cb -> repo.adminReport("day", cb));
        final Models.AdminReport report = ok(r);

        try (ActivityScenario<AdminHomeActivity> s = ActivityScenario.launch(AdminHomeActivity.class)) {
            onView(withId(R.id.txtTitle)).check(matches(withText("Store overview")));
            onView(withId(R.id.txtSubtitle)).check(matches(withText(startsWith("Admin"))));
            eventually(LOAD, () -> onView(withId(R.id.txtSalesToday))
                    .check(matches(withText(Fmt.peso(report.totalSales)))));
            eventually(LOAD, () -> onView(withId(R.id.txtTxnCount))
                    .check(matches(withText(String.valueOf(report.txnCount)))));
            onView(withId(R.id.txtSalesToday)).check(matches(not(withText(SAMPLE_SALES_HOME))));
        }
    }

    @Test
    public void adminHome_bottomMenu_opensTheOtherAdminScreens() {
        try (ActivityScenario<AdminHomeActivity> s = ActivityScenario.launch(AdminHomeActivity.class)) {
            onView(withId(R.id.nav2)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.txtTitle)).check(matches(withText("Products"))));
            onView(withId(R.id.nav4)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.txtTitle)).check(matches(withText("Sales reports"))));
            onView(withId(R.id.nav5)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.txtTitle)).check(matches(withText("User accounts"))));
        }
    }

    // ================================================================= PRODUCTS

    @Test
    public void products_listMatchesTheDatabase_andSearchFilters() {
        Res<List<Models.Product>> pr = call(cb -> repo.listProducts(null, null, cb));
        Res<List<Models.Category>> cr = call(cb -> repo.listCategories(cb));
        final List<Models.Product> products = ok(pr);
        final int categories = ok(cr).size();
        if (products.isEmpty()) return;   // nothing to compare (run 04_seed.sql)

        try (ActivityScenario<ProductsActivity> s = ActivityScenario.launch(ProductsActivity.class)) {
            eventually(LOAD, () -> onView(withId(R.id.productList)).check(matches(hasChildCount(products.size()))));
            eventually(LOAD, () -> onView(withId(R.id.txtSubtitle)).check(matches(
                    withText(products.size() + " items \u00b7 " + categories + " categories"))));

            // type the first product's name -> only the matching rows stay
            final String term = products.get(0).name;
            int expected = 0;
            for (Models.Product p : products) {
                String hay = (p.name + " " + p.barcode + " " + p.categoryName()).toLowerCase(Locale.ROOT);
                if (hay.contains(term.toLowerCase(Locale.ROOT))) expected++;
            }
            final int expectedRows = expected;
            onView(withId(R.id.inputSearch)).perform(replaceText(term));
            eventually(LOAD, () -> onView(withId(R.id.productList)).check(matches(hasChildCount(expectedRows))));
        }
    }

    @Test
    public void addingAProduct_onTheScreen_isStoredInTheDatabase_andCanBeEdited() {
        final String stamp = String.valueOf(System.currentTimeMillis() % 1000000);
        final String name = PREFIX + "UI " + stamp;
        final String barcode = "ZZU" + stamp;
        barcodesToClean.add(barcode);

        try (ActivityScenario<ProductsActivity> s = ActivityScenario.launch(ProductsActivity.class)) {
            // ---- fill in the Add product form
            onView(withId(R.id.fabAddProduct)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.inputName)).check(matches(isDisplayed())));
            onView(withId(R.id.inputName)).perform(scrollTo(), replaceText(name));
            onView(withId(R.id.inputBarcode)).perform(scrollTo(), replaceText(barcode));
            onView(withId(R.id.inputPrice)).perform(scrollTo(), replaceText("19.50"));
            onView(withId(R.id.inputCost)).perform(scrollTo(), replaceText("11.25"));
            onView(withId(R.id.inputStock)).perform(scrollTo(), replaceText("30"));
            onView(withId(R.id.inputReorder)).perform(scrollTo(), replaceText("6"), closeSoftKeyboard());
            onView(withId(R.id.btnSave)).perform(click());

            // ---- back on the Products list
            eventually(LOAD, () -> onView(withId(R.id.txtTitle)).check(matches(withText("Products"))));

            // ---- the database really has it
            Res<Models.Product> r = call(cb -> repo.findByBarcode(barcode, cb));
            Models.Product saved = ok(r);
            assertNotNull("The product was not saved to the database", saved);
            assertEquals(name, saved.name);
            assertEquals(19.50, saved.price, 0.001);
            assertEquals(30, saved.stockQty);
            assertEquals(6, saved.reorderLevel);
            assertEquals(11.25, saved.cost(), 0.001);

            // ---- and the list shows it (search for it, because the list is long)
            onView(withId(R.id.inputSearch)).perform(replaceText(name));
            eventually(LOAD, () -> onView(withText(name)).check(matches(isDisplayed())));

            // ---- open it: the edit form is filled with the saved values
            onView(withText(name)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.inputName)).check(matches(withText(name))));
            onView(withId(R.id.inputPrice)).perform(scrollTo()).check(matches(withText("19.50")));
            onView(withId(R.id.inputStock)).perform(scrollTo()).check(matches(withText("30")));

            // ---- change the stock to 45 and save
            onView(withId(R.id.inputStock)).perform(replaceText("45"), closeSoftKeyboard());
            onView(withId(R.id.btnSave)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.txtTitle)).check(matches(withText("Products"))));

            Res<Models.Product> again = call(cb -> repo.findByBarcode(barcode, cb));
            assertEquals("The edit must be saved", 45, ok(again).stockQty);
        }
    }

    // ================================================================ INVENTORY

    @Test
    public void inventory_lowStockTabMatchesTheDatabase_andHistoryTabOpens() {
        Res<List<Models.LowStockItem>> r = call(cb -> repo.listLowStock(cb));
        final int low = ok(r).size();

        try (ActivityScenario<InventoryActivity> s = ActivityScenario.launch(InventoryActivity.class)) {
            // one row per low item (or a single "all stocked" message when there are none)
            final int rows = low == 0 ? 1 : low;
            eventually(LOAD, () -> onView(withId(R.id.lowStockList)).check(matches(hasChildCount(rows))));
            eventually(LOAD, () -> onView(withId(R.id.txtSubtitle)).check(matches(
                    withText(containsString(low + (low == 1 ? " item is" : " items are"))))));

            onView(withId(R.id.tab1)).perform(click());
            onView(withId(R.id.historyCard)).check(matches(isDisplayed()));
            onView(withId(R.id.tab0)).perform(click());
            onView(withId(R.id.lowStockList)).check(matches(isDisplayed()));
        }
    }

    // ================================================================== REPORTS

    @Test
    public void reports_dayWeekMonth_showTheDatabaseTotals() {
        final String[] periods = {"day", "week", "month"};
        final int[] tabs = {R.id.tab0, R.id.tab1, R.id.tab2};

        try (ActivityScenario<ReportsActivity> s = ActivityScenario.launch(ReportsActivity.class)) {
            for (int i = 0; i < periods.length; i++) {
                final String period = periods[i];
                Res<Models.AdminReport> r = call(cb -> repo.adminReport(period, cb));
                final Models.AdminReport report = ok(r);

                onView(withId(tabs[i])).perform(click());
                eventually(LOAD, () -> onView(withId(R.id.txtTotalSales))
                        .check(matches(withText(Fmt.peso(report.totalSales)))));
                eventually(LOAD, () -> onView(withId(R.id.txtAvg))
                        .check(matches(withText("Avg " + Fmt.peso(report.avgSale)))));
            }
            // the Month tab shows the current month and year
            String month = Fmt.today().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US));
            onView(withId(R.id.txtSubtitle)).check(matches(withText(month)));
        }
    }

    // =================================================================== USERS

    @Test
    public void users_listMatchesTheDatabase() {
        Res<List<Models.Profile>> r = call(cb -> repo.listUsers(cb));
        final List<Models.Profile> users = ok(r);
        int off = 0;
        for (Models.Profile p : users) if (!p.isActive) off++;
        final int deactivated = off;

        try (ActivityScenario<UsersActivity> s = ActivityScenario.launch(UsersActivity.class)) {
            eventually(LOAD, () -> onView(withId(R.id.txtSubtitle)).check(matches(
                    withText(users.size() + " accounts \u00b7 " + deactivated + " deactivated"))));
            onView(withId(R.id.layoutUsersList)).check(matches(hasChildCount(users.size())));
        }
    }


    private Models.Profile userByEmail(String email) {
        Res<List<Models.Profile>> users = call(cb -> repo.listUsers(cb));
        if (!users.ok) return null;
        for (Models.Profile p : users.value) {
            if (p.email != null && p.email.equalsIgnoreCase(email)) return p;
        }
        return null;
    }

    @Test
    public void users_addAccountDialog_rejectsEmptyFields() {
        try (ActivityScenario<UsersActivity> s = ActivityScenario.launch(UsersActivity.class)) {
            onView(withId(R.id.btnAddUser)).perform(click());
            eventually(LOAD, () -> onView(withHint("Full name")).check(matches(isDisplayed())));
            onView(withText("Create account")).perform(click());
            // nothing was typed, so the dialog must still be open
            onView(withHint("Full name")).check(matches(isDisplayed()));
        }
    }

    @Test
    public void users_addAccountButton_createsALoginInTheDatabase() {
        final String stamp = String.valueOf(System.currentTimeMillis());
        final String email = "zz.test.ui." + stamp + "@example.com";
        final String name = PREFIX + "UI person " + stamp.substring(stamp.length() - 5);
        emailsToDeactivate.add(email);

        try (ActivityScenario<UsersActivity> s = ActivityScenario.launch(UsersActivity.class)) {
            onView(withId(R.id.btnAddUser)).perform(click());
            eventually(LOAD, () -> onView(withHint("Full name")).check(matches(isDisplayed())));
            onView(withHint("Full name")).perform(replaceText(name));
            onView(withHint("Email")).perform(replaceText(email));
            onView(withHint("Password (at least 6 characters)")).perform(replaceText("Ui-Test-" + stamp), closeSoftKeyboard());
            onView(withText("Create account")).perform(click());

            // the database now has the account: active Employee with the typed name
            eventually(LOAD, () -> assertNotNull("The account was not created", userByEmail(email)));
            Models.Profile created = userByEmail(email);
            assertEquals(name, created.fullName);
            assertEquals("employee", created.role);
            assertEquals(true, created.isActive);

            // and the Users screen counts it
            Res<List<Models.Profile>> all = call(cb -> repo.listUsers(cb));
            int off = 0;
            for (Models.Profile p : ok(all)) if (!p.isActive) off++;
            final int total = ok(all).size();
            final int deactivated = off;
            eventually(LOAD, () -> onView(withId(R.id.txtSubtitle)).check(matches(
                    withText(total + " accounts \u00b7 " + deactivated + " deactivated"))));
        }
    }


    // ================================================================= CHECKOUT

    @Test
    public void checkout_fullSale_isSavedToTheDatabase_andShownOnTheReceipt() {
        final String stamp = String.valueOf(System.currentTimeMillis() % 1000000);
        final String name = PREFIX + "Checkout " + stamp;
        final String barcode = "ZZC" + stamp;
        barcodesToClean.add(barcode);

        Res<Long> made = call(cb -> repo.saveProduct(null, barcode, name, null, 100.00, 60.00, 5, 1, cb));
        ok(made);

        Models.Transaction mine = null;
        try (ActivityScenario<CheckoutActivity> s = ActivityScenario.launch(CheckoutActivity.class)) {
            // the receipt number in the green bar comes from the database
            eventually(LOAD, () -> onView(withId(R.id.txtSubtitle)).check(matches(withText(startsWith("KC-")))));

            // type the barcode and press the keyboard's search key -> the product goes into the cart
            onView(withId(R.id.inputSearch)).perform(replaceText(barcode), pressImeActionButton());
            eventually(LOAD, () -> onView(withText(name)).check(matches(isDisplayed())));
            eventually(LOAD, () -> onView(withId(R.id.txtTotal)).check(matches(withText(Session.peso(100.00)))));

            // one more piece -> 2 x 100.00 = 200.00
            onView(withId(R.id.btnPlus)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.txtTotal)).check(matches(withText(Session.peso(200.00)))));
            onView(withId(R.id.btnCharge)).perform(click());

            // Payment: pay the exact amount in cash
            eventually(LOAD, () -> onView(withId(R.id.btnExact)).perform(scrollTo(), click()));
            onView(withId(R.id.btnConfirm)).perform(click());

            // Receipt: shows the number the DATABASE gave
            eventually(LOAD, () -> onView(withId(R.id.txtTxnNo)).check(matches(withText(startsWith("TXN KC-")))));

            // the database really has the sale, and the stock went down by 2
            java.time.LocalDate today = Fmt.today();
            Res<List<Models.Transaction>> txns = call(cb -> repo.listTransactions(today, today.plusDays(1), null, cb));
            for (Models.Transaction t : ok(txns)) {
                for (Models.SaleItem i : t.items) {
                    if (name.equals(i.productName)) mine = t;
                }
            }
            assertNotNull("The sale was not saved in the database", mine);
            assertEquals(200.00, mine.total, 0.01);
            assertEquals("Completed", mine.status);
            Res<Models.Product> after = call(cb -> repo.findByBarcode(barcode, cb));
            assertEquals("The sale must take 2 pieces out of the stock", 3, ok(after).stockQty);
        } finally {
            // void the test sale so it does not count in today's reports
            if (mine != null) {
                final String no = mine.transactionNo;
                Res<Void> voided = call(cb -> repo.voidTransaction(no, cb));
            }
        }
    }

    @Test
    public void checkout_unknownBarcode_addsNothing() {
        try (ActivityScenario<CheckoutActivity> s = ActivityScenario.launch(CheckoutActivity.class)) {
            onView(withId(R.id.inputSearch)).perform(replaceText("0000-no-such-barcode"), pressImeActionButton());
            // the cart stays empty and the Charge button stays off
            onView(withId(R.id.txtCartCount)).check(matches(withText("CART \u00b7 0 ITEMS")));
        }
    }

    // ================================================================== PROFILE

    @Test
    public void profile_showsTheAdmin_loadsStoreSettings_andLogsOut() {
        Res<Models.StoreSettings> st = call(cb -> repo.getSettings(cb));
        final Models.StoreSettings settings = ok(st);

        try (ActivityScenario<ProfileActivity> s = ActivityScenario.launch(ProfileActivity.class)) {
            onView(withId(R.id.txtRole)).check(matches(withText("Admin")));
            onView(withId(R.id.txtName)).check(matches(withText(Session.fullName)));

            eventually(LOAD, () -> onView(withId(R.id.txtDiscountRate)).perform(scrollTo())
                    .check(matches(withText(Math.round(settings.scPwdRate * 100) + "%"))));
            eventually(LOAD, () -> onView(withId(R.id.txtBranch)).check(matches(not(withText("[BRANCH NAME]")))));

            onView(withId(R.id.rowLogout)).perform(scrollTo(), click());
            eventually(LOAD, () -> onView(withId(R.id.btnLogin)).check(matches(isDisplayed())));
        }
    }

    // ============================================================ SALES HISTORY

    @Test
    public void salesHistory_opensForTheAdmin_andDateChipsDoNotCrash() {
        try (ActivityScenario<SalesHistoryActivity> s = ActivityScenario.launch(SalesHistoryActivity.class)) {
            onView(withId(R.id.txtTitle)).check(matches(withText("All transactions")));
            onView(withId(R.id.chip1)).perform(click());   // Yesterday
            onView(withId(R.id.chip2)).perform(click());   // This week
            onView(withId(R.id.chip0)).perform(click());   // Today
            onView(withId(R.id.txtTitle)).check(matches(withText("All transactions")));
        }
    }
}
