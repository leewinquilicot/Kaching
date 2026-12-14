package com.example.kaching;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.pressImeActionButton;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static com.example.kaching.TestSupport.PREFIX;
import static com.example.kaching.TestSupport.call;
import static com.example.kaching.TestSupport.eventually;
import static com.example.kaching.TestSupport.ok;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.kaching.TestSupport.Res;

import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Taps through the Employee screens on the phone as a real Employee and checks them against the database.
 * The test Admin creates ONE temporary Employee and ONE "ZZ TEST" product for the whole class.
 * Everything is removed again at the end (the test sale is voided so it does not count in the reports).
 */
@RunWith(AndroidJUnit4.class)
public class EmployeeUiTest {

    private static final long LOAD = 20000;   // how long we wait for the internet, in ms
    private static final double PRICE = 77.00;

    private static KaChingRepository repo;
    private static TestSupport.Account employee;
    private static long productId;
    private static String productName;
    private static String barcode;
    private static String soldTxnNo;

    /** Runs ONCE: the Admin makes the Employee and a product, then we log in as that Employee. */
    @BeforeClass
    public static void setUpClass() {
        repo = TestSupport.repo();
        TestSupport.loginAdmin();
        employee = TestSupport.createAccount("employee");

        String stamp = String.valueOf(System.currentTimeMillis() % 1000000);
        productName = PREFIX + "Employee " + stamp;
        barcode = "ZZE" + stamp;
        Res<Long> made = call(cb -> repo.saveProduct(null, barcode, productName, null, PRICE, 40.00, 9, 1, cb));
        productId = ok(made);

        Res<Models.Profile> login = call(cb -> repo.login(employee.email, employee.password, cb));
        assertEquals("employee", ok(login).role);
    }

    /** Runs ONCE at the end: the Admin removes everything the tests made. */
    @AfterClass
    public static void cleanUp() {
        if (repo == null || employee == null) return;
        repo.logout();
        TestSupport.loginAdmin();
        if (soldTxnNo != null) {
            Res<Void> voided = call(cb -> repo.voidTransaction(soldTxnNo, cb));
        }
        Res<Boolean> deleted = call(cb -> repo.deleteProduct(productId, cb));
        TestSupport.deactivate(employee.id);
    }

    @Before
    public void setUp() {
        // the screens decide what to show from Session (the login itself was done in setUpClass)
        Session.login(TestSupport.ctx(), employee.email, employee.name, false);
    }

    // ============================================================= EMPLOYEE HOME

    @Test
    public void home_showsMySalesFromTheDatabase() {
        Res<Models.SalesReport> r = call(cb -> repo.salesReport("day", cb));
        final Models.SalesReport report = ok(r);

        try (ActivityScenario<EmployeeHomeActivity> s = ActivityScenario.launch(EmployeeHomeActivity.class)) {
            onView(withId(R.id.txtTitle)).check(matches(withText(startsWith("Hi, "))));
            onView(withId(R.id.txtSubtitle)).check(matches(withText(startsWith("Employee"))));
            eventually(LOAD, () -> onView(withId(R.id.txtMySales)).check(matches(withText(Fmt.peso(report.totalSales)))));
            eventually(LOAD, () -> onView(withId(R.id.txtMyCount)).check(matches(withText(String.valueOf(report.txnCount)))));
        }
    }

    @Test
    public void home_lowStockBadgeMatchesTheDatabase() {
        Res<List<Models.LowStockItem>> r = call(cb -> repo.listLowStock(cb));
        final int low = ok(r).size();

        try (ActivityScenario<EmployeeHomeActivity> s = ActivityScenario.launch(EmployeeHomeActivity.class)) {
            if (low == 0) {
                eventually(LOAD, () -> onView(withId(R.id.badgeLow)).check(matches(not(isDisplayed()))));
            } else {
                eventually(LOAD, () -> onView(withId(R.id.badgeLow)).check(matches(withText(String.valueOf(low)))));
            }
        }
    }

    @Test
    public void priceCheck_findsAProductFromTheDatabase() {
        try (ActivityScenario<EmployeeHomeActivity> s = ActivityScenario.launch(EmployeeHomeActivity.class)) {
            onView(withId(R.id.tilePriceCheck)).perform(scrollTo(), click());
            eventually(LOAD, () -> onView(withId(R.id.inputPriceSearch)).check(matches(isDisplayed())));
            onView(withId(R.id.inputPriceSearch)).perform(replaceText(productName));
            eventually(LOAD, () -> onView(withText(productName)).check(matches(isDisplayed())));
            onView(withText(Session.peso(PRICE))).check(matches(isDisplayed()));
        }
    }

    // ================================================================== PROFILE

    @Test
    public void profile_showsTheEmployee() {
        try (ActivityScenario<ProfileActivity> s = ActivityScenario.launch(ProfileActivity.class)) {
            onView(withId(R.id.txtRole)).check(matches(withText("Employee")));
            onView(withId(R.id.txtName)).check(matches(withText(employee.name)));
        }
    }

    // =================================================================== SELLING

    @Test
    public void employee_canSellAProduct_andItAppearsInMySales() {
        Res<Models.SalesReport> before = call(cb -> repo.salesReport("day", cb));
        final int countBefore = ok(before).txnCount;
        final double totalBefore = ok(before).totalSales;

        try (ActivityScenario<CheckoutActivity> s = ActivityScenario.launch(CheckoutActivity.class)) {
            eventually(LOAD, () -> onView(withId(R.id.txtSubtitle)).check(matches(withText(startsWith("KC-")))));

            // type the barcode, press the keyboard's search key -> the product goes into the cart
            onView(withId(R.id.inputSearch)).perform(replaceText(barcode), pressImeActionButton());
            eventually(LOAD, () -> onView(withText(productName)).check(matches(isDisplayed())));
            onView(withId(R.id.btnCharge)).perform(click());

            // pay the exact amount in cash
            eventually(LOAD, () -> onView(withId(R.id.btnExact)).perform(scrollTo(), click()));
            onView(withId(R.id.btnConfirm)).perform(click());
            eventually(LOAD, () -> onView(withId(R.id.txtTxnNo)).check(matches(withText(startsWith("TXN KC-")))));
        }

        // the sale is saved in the database under THIS employee
        java.time.LocalDate today = Fmt.today();
        Res<List<Models.Transaction>> txns = call(cb -> repo.listTransactions(today, today.plusDays(1), null, cb));
        Models.Transaction mine = null;
        for (Models.Transaction t : ok(txns)) {
            for (Models.SaleItem i : t.items) {
                if (productName.equals(i.productName)) mine = t;
            }
        }
        assertNotNull("The sale was not saved in the database", mine);
        soldTxnNo = mine.transactionNo;          // the Admin voids it at the end of the class
        assertEquals(PRICE, mine.total, 0.01);
        assertEquals("Completed", mine.status);
        assertEquals("The sale must carry the employee's name", employee.name, mine.cashierName);

        // "My sales today" went up by exactly this sale
        Res<Models.SalesReport> after = call(cb -> repo.salesReport("day", cb));
        assertEquals(countBefore + 1, ok(after).txnCount);
        assertEquals(totalBefore + PRICE, ok(after).totalSales, 0.01);

        // and one piece left the stock (the Employee can read the product, but never its cost)
        Res<Models.Product> p = call(cb -> repo.findByBarcode(barcode, cb));
        assertEquals(8, ok(p).stockQty);
    }
}
