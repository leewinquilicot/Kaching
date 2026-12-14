package com.example.kaching;

import static com.example.kaching.TestConfig.*;
import static com.example.kaching.TestUtil.*;
import static org.junit.Assert.*;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everything an EMPLOYEE may do - and, just as important, may NOT do.
 *
 * Setup:    logs in as Admin, creates a "ZZ Test" product (5 in stock), then logs in as Employee.
 * Teardown: logs in as Admin, voids the test sales, deletes the test product.
 */
@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class EmployeeBackendTest {

    private static KaChingRepository repo;
    private static long productId;
    private static String barcode;
    private static final List<String> salesToVoid = new ArrayList<>();

    @BeforeClass
    public static void setUpClass() {
        repo = TestUtil.repo();
        repo.session().clear();

        login(repo, ADMIN_EMAIL, ADMIN_PASSWORD);
        barcode = "ZZE" + System.currentTimeMillis();
        productId = ok(await((ApiCallback<Long> cb) ->
                repo.saveProduct(null, barcode, "ZZ Test Employee Item", null, 50.00, 30.00, 5, 2, cb)));

        login(repo, EMPLOYEE_EMAIL, EMPLOYEE_PASSWORD);
    }

    @AfterClass
    public static void tearDownClass() {
        try {
            login(repo, ADMIN_EMAIL, ADMIN_PASSWORD);
            for (final String no : salesToVoid) {
                await((ApiCallback<Void> cb) -> repo.voidTransaction(no, cb));
            }
            await((ApiCallback<Boolean> cb) -> repo.deleteProduct(productId, cb));
        } catch (Throwable ignored) { }
    }

    private static Models.Product fetch() {
        Models.Product p = ok(await((ApiCallback<Models.Product> cb) -> repo.findByBarcode(barcode, cb)));
        assertNotNull("employee should be able to read the test product", p);
        return p;
    }

    // ------------------------------------------------------------ identity
    @Test
    public void e01_sessionIsEmployee() {
        assertTrue(repo.session().isLoggedIn());
        assertFalse(repo.session().isAdmin());
        assertEquals("employee", repo.session().getRole());
    }

    // --------------------------------------------------------- hidden data
    @Test
    public void e02_costPriceIsHidden() {
        List<Models.Product> list = ok(await((ApiCallback<List<Models.Product>> cb) -> repo.listProducts(null, null, cb)));
        assertFalse("need at least one product (run the sample data script)", list.isEmpty());
        for (Models.Product p : list) {
            assertNull("employee must never see cost for " + p.name, p.cost());
        }
    }

    @Test
    public void e03_onlyOwnProfileIsVisible() {
        List<Models.Profile> users = ok(await((ApiCallback<List<Models.Profile>> cb) -> repo.listUsers(cb)));
        assertEquals(1, users.size());
        assertEquals(repo.session().getUserId(), users.get(0).id);
    }

    @Test
    public void e04_historyShowsOnlyOwnSales() {
        LocalDate today = Fmt.today();
        List<Models.Transaction> list = ok(await((ApiCallback<List<Models.Transaction>> cb) ->
                repo.listTransactions(today.minusDays(60), today.plusDays(1), null, cb)));
        String me = repo.session().getUserId();
        for (Models.Transaction t : list) {
            assertEquals("found someone else's sale: " + t.transactionNo, me, t.employeeId);
        }
    }

    // ------------------------------------------------------ blocked actions
    @Test
    public void e05_cannotSaveProduct() {
        TestUtil.Result<Long> r = await((ApiCallback<Long> cb) ->
                repo.saveProduct(null, barcode + "X", "hack", null, 1.0, 1.0, 1, 1, cb));
        assertEquals("Only an Admin can change products.", r.error);
    }

    @Test
    public void e06_cannotDeleteProduct() {
        Boolean deleted = ok(await((ApiCallback<Boolean> cb) -> repo.deleteProduct(productId, cb)));
        assertFalse("employee delete must affect 0 rows", deleted);
        assertNotNull("product must still exist", fetch());
    }

    @Test
    public void e07_cannotVoidTransaction() {
        TestUtil.Result<Void> r = await((ApiCallback<Void> cb) -> repo.voidTransaction("KC-00000000-0000", cb));
        assertEquals("Only an Admin can void a transaction.", r.error);
    }

    @Test
    public void e08_cannotAddCategory() {
        TestUtil.Result<Models.Category> r = await((ApiCallback<Models.Category> cb) ->
                repo.addCategory("ZZ Hack Category " + System.currentTimeMillis(), cb));
        assertEquals("You are not allowed to do that.", r.error);
    }

    @Test
    public void e09_cannotChangeUsers() {
        final String myId = repo.session().getUserId();
        TestUtil.Result<Models.Profile> r = await((ApiCallback<Models.Profile> cb) -> repo.setUserRole(myId, "admin", cb));
        assertEquals("You are not allowed to do that.", r.error);
        assertFalse("must still be an employee", repo.session().isAdmin());
    }

    @Test
    public void e10_cannotChangeDiscountRate() {
        Models.StoreSettings before = ok(await((ApiCallback<Models.StoreSettings> cb) -> repo.getSettings(cb)));
        Boolean changed = ok(await((ApiCallback<Boolean> cb) -> repo.updateDiscountRate(0.55, cb)));
        assertFalse("employee update must affect 0 rows", changed);
        Models.StoreSettings after = ok(await((ApiCallback<Models.StoreSettings> cb) -> repo.getSettings(cb)));
        assertEquals(before.scPwdRate, after.scPwdRate, 0.0001);
    }

    // ---------------------------------------------------- allowed: selling
    @Test
    public void e11_employeeCanSell_andSeesItInOwnHistory() {
        Models.Product p = fetch();
        final int s0 = p.stockQty;
        assertTrue("test product should have stock", s0 >= 2);

        final List<Models.CartItem> cart = Collections.singletonList(new Models.CartItem(p, 2));   // 2 x 50 = 100
        final Models.Transaction tx = ok(await((ApiCallback<Models.Transaction> cb) ->
                repo.createSale(cart, "Cash", 200, null, cb)));
        salesToVoid.add(tx.transactionNo);

        assertEquals(100.0, tx.total, 0.001);
        assertEquals(100.0, tx.changeAmount, 0.001);
        assertEquals("Completed", tx.status);
        assertEquals(repo.session().getUserId(), tx.employeeId);
        assertEquals(s0 - 2, fetch().stockQty);

        LocalDate today = Fmt.today();
        List<Models.Transaction> hist = ok(await((ApiCallback<List<Models.Transaction>> cb) ->
                repo.listTransactions(today, today.plusDays(1), tx.transactionNo, cb)));
        assertEquals(1, hist.size());

        Models.SalesReport mine = ok(await((ApiCallback<Models.SalesReport> cb) -> repo.salesReport("day", cb)));
        assertTrue(mine.txnCount >= 1);
        assertTrue(mine.totalSales >= tx.total - 0.001);
    }

    @Test
    public void e12_cannotSellMoreThanStock() {
        Models.Product p = fetch();
        final List<Models.CartItem> cart = Collections.singletonList(new Models.CartItem(p, p.stockQty + 50));
        TestUtil.Result<Models.Transaction> r = await((ApiCallback<Models.Transaction> cb) ->
                repo.createSale(cart, "Cash", 1000000, null, cb));
        assertNotNull(r.error);
        assertTrue(r.error, r.error.contains("Not enough stock"));
    }

    // -------------------------------------------------- allowed: stock work
    @Test
    public void e13_employeeCanRecordStockIn_andItIsLoggedUnderTheirName() {
        final int s = fetch().stockQty;
        int after = ok(await((ApiCallback<Integer> cb) -> repo.stockIn(productId, 4, "DR-EMP-001", cb)));
        assertEquals(s + 4, after);

        List<Models.InventoryLog> logs = ok(await((ApiCallback<List<Models.InventoryLog>> cb) -> repo.listInventoryLogs(100, cb)));
        boolean found = false;
        for (Models.InventoryLog l : logs) {
            if (l.productId != null && l.productId == productId && "Stock-in".equals(l.reason)
                    && repo.session().getFullName().equals(l.userName)) {
                found = true;
            }
        }
        assertTrue("stock-in should be logged with the employee's name", found);
    }

    @Test
    public void e14_employeeCanSeeLowStockList() {
        List<Models.LowStockItem> low = ok(await((ApiCallback<List<Models.LowStockItem>> cb) -> repo.listLowStock(cb)));
        assertNotNull(low);
        for (Models.LowStockItem i : low) {
            assertTrue(i.name + " is listed but is above its reorder level", i.stockQty <= i.reorderLevel);
        }
    }
}