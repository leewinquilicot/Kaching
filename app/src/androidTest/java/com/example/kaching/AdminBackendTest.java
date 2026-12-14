package com.example.kaching;

import static com.example.kaching.TestConfig.*;
import static com.example.kaching.TestUtil.*;
import static org.junit.Assert.*;

import android.graphics.Bitmap;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everything an ADMIN does, against the real Supabase project.
 * It creates its own "ZZ Test" product so your real products are never touched,
 * and deletes that product again at the end.
 */
@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class AdminBackendTest {

    private static KaChingRepository repo;
    private static long productId;
    private static String barcode;
    private static final List<Long> extraProducts = new ArrayList<>();

    @BeforeClass
    public static void setUpClass() {
        repo = TestUtil.repo();
        repo.session().clear();
        login(repo, ADMIN_EMAIL, ADMIN_PASSWORD);

        barcode = "ZZT" + System.currentTimeMillis();
        productId = ok(await((ApiCallback<Long> cb) ->
                repo.saveProduct(null, barcode, "ZZ Test Soda", null, 112.00, 80.00, 10, 3, cb)));
    }

    @AfterClass
    public static void tearDownClass() {
        try {
            for (Long id : extraProducts) {
                final long pid = id;
                await((ApiCallback<Boolean> cb) -> repo.deleteProduct(pid, cb));
            }
            await((ApiCallback<Boolean> cb) -> repo.deleteProduct(productId, cb));
        } catch (Throwable ignored) { }
    }

    private static Models.Product fetch() {
        Models.Product p = ok(await((ApiCallback<Models.Product> cb) -> repo.findByBarcode(barcode, cb)));
        assertNotNull("the ZZ Test product should exist", p);
        return p;
    }

    // ------------------------------------------------------------ session
    @Test
    public void t01_sessionIsAdmin() {
        assertTrue(repo.session().isLoggedIn());
        assertTrue(repo.session().isAdmin());
    }

    // ------------------------------------------------------------ products
    @Test
    public void t02_listProducts_adminSeesCostPrice() {
        List<Models.Product> list = ok(await((ApiCallback<List<Models.Product>> cb) -> repo.listProducts(barcode, null, cb)));
        assertEquals(1, list.size());
        Models.Product p = list.get(0);
        assertEquals("ZZ Test Soda", p.name);
        assertEquals(112.0, p.price, 0.001);
        assertEquals(10, p.stockQty);
        assertNotNull("admin must see the cost price", p.cost());
        assertEquals(80.0, p.cost(), 0.001);
    }

    @Test
    public void t03_findByBarcode_foundAndNotFound() {
        assertEquals(productId, fetch().id);
        Models.Product none = ok(await((ApiCallback<Models.Product> cb) -> repo.findByBarcode("NOPE-000-XYZ", cb)));
        assertNull(none);
    }

    @Test
    public void t04_search_byName_findsProduct() {
        List<Models.Product> list = ok(await((ApiCallback<List<Models.Product>> cb) -> repo.listProducts("ZZ Test Soda", null, cb)));
        boolean found = false;
        for (Models.Product p : list) if (p.id == productId) found = true;
        assertTrue("search by name should find the test product", found);
    }

    @Test
    public void t05_addEditDeleteProduct() {
        final String b2 = barcode + "B";
        final long id2 = ok(await((ApiCallback<Long> cb) ->
                repo.saveProduct(null, b2, "ZZ Test Edit", null, 30.0, 20.0, 5, 1, cb)));
        extraProducts.add(id2);

        ok(await((ApiCallback<Long> cb) ->
                repo.saveProduct(id2, b2, "ZZ Test Edit v2", null, 99.5, 50.0, 7, 2, cb)));
        Models.Product p = ok(await((ApiCallback<Models.Product> cb) -> repo.findByBarcode(b2, cb)));
        assertNotNull(p);
        assertEquals("ZZ Test Edit v2", p.name);
        assertEquals(99.5, p.price, 0.001);
        assertEquals(7, p.stockQty);
        assertEquals(2, p.reorderLevel);
        assertEquals(50.0, p.cost(), 0.001);

        Boolean deleted = ok(await((ApiCallback<Boolean> cb) -> repo.deleteProduct(id2, cb)));
        assertTrue(deleted);
        extraProducts.remove(Long.valueOf(id2));
        Models.Product gone = ok(await((ApiCallback<Models.Product> cb) -> repo.findByBarcode(b2, cb)));
        assertNull(gone);
    }

    @Test
    public void t06_duplicateBarcode_andNegativePrice_areRejected() {
        TestUtil.Result<Long> dup = await((ApiCallback<Long> cb) ->
                repo.saveProduct(null, barcode, "dup", null, 1.0, 1.0, 1, 1, cb));
        assertEquals("That barcode is already used by another product.", dup.error);

        TestUtil.Result<Long> neg = await((ApiCallback<Long> cb) ->
                repo.saveProduct(null, barcode + "N", "neg", null, -5.0, 1.0, 1, 1, cb));
        assertNotNull("negative price must be rejected", neg.error);
        assertTrue(neg.error.toLowerCase().contains("check constraint"));
    }

    // ---------------------------------------------------------- categories
    @Test
    public void t07_categories_addDuplicateDelete() {
        final String name = "ZZ Test Cat " + System.currentTimeMillis();
        final Models.Category c = ok(await((ApiCallback<Models.Category> cb) -> repo.addCategory(name, cb)));
        assertNotNull(c);
        assertEquals(name, c.name);

        TestUtil.Result<Models.Category> dup = await((ApiCallback<Models.Category> cb) -> repo.addCategory(name.toUpperCase(), cb));
        assertEquals("That category already exists.", dup.error);

        List<Models.Category> all = ok(await((ApiCallback<List<Models.Category>> cb) -> repo.listCategories(cb)));
        boolean found = false;
        for (Models.Category x : all) if (x.id == c.id) found = true;
        assertTrue(found);

        Boolean deleted = ok(await((ApiCallback<Boolean> cb) -> repo.deleteCategory(c.id, cb)));
        assertTrue(deleted);
    }

    // -------------------------------------------------------------- totals
    @Test
    public void t08_computeTotals_math() {
        Models.Product p = new Models.Product();
        p.price = 112.0;
        List<Models.CartItem> cart = Collections.singletonList(new Models.CartItem(p, 2));   // 224.00

        Models.Totals normal = KaChingRepository.computeTotals(cart, false, 0.20);
        assertEquals(224.0, normal.total, 0.001);
        assertEquals(200.0, normal.vatable, 0.001);
        assertEquals(24.0, normal.vat, 0.001);
        assertEquals(0.0, normal.discount, 0.001);
        assertEquals(224.0, normal.due, 0.001);

        Models.Totals sc = KaChingRepository.computeTotals(cart, true, 0.20);
        assertEquals(200.0, sc.vatable, 0.001);
        assertEquals(0.0, sc.vat, 0.001);
        assertEquals(40.0, sc.discount, 0.001);
        assertEquals(160.0, sc.due, 0.001);
    }

    // ------------------------------------------------- full sale lifecycle
    @Test
    public void t09_saleLifecycle() {
        final Models.Product p = fetch();
        final int s0 = p.stockQty;
        final LocalDate today = Fmt.today();

        // receipt-number preview
        String preview = ok(await((ApiCallback<String> cb) -> repo.nextTransactionNo(cb)));
        assertTrue("preview: " + preview, preview.matches("KC-\\d{8}-\\d{4}"));

        // 1) cash sale of 2 pieces, matches the app's own math
        final List<Models.CartItem> cart2 = Collections.singletonList(new Models.CartItem(p, 2));
        Models.Totals t1 = KaChingRepository.computeTotals(cart2, false, 0.20);
        final Models.Transaction tx1 = ok(await((ApiCallback<Models.Transaction> cb) ->
                repo.createSale(cart2, "Cash", 300, null, cb)));
        assertEquals(t1.due, tx1.total, 0.001);
        assertEquals(t1.vatable, tx1.subtotal, 0.001);
        assertEquals(t1.vat, tx1.vatAmount, 0.001);
        assertEquals(300 - t1.due, tx1.changeAmount, 0.001);
        assertEquals("Completed", tx1.status);
        assertEquals(2, tx1.itemCount());
        assertTrue(tx1.transactionNo.matches("KC-\\d{8}-\\d{4}"));
        assertEquals("stock must drop by 2", s0 - 2, fetch().stockQty);

        // appears in history (with items) and can be re-opened as a receipt
        List<Models.Transaction> hist = ok(await((ApiCallback<List<Models.Transaction>> cb) ->
                repo.listTransactions(today, today.plusDays(1), tx1.transactionNo, cb)));
        assertEquals(1, hist.size());
        assertEquals(2, hist.get(0).itemCount());
        Models.Transaction reopened = ok(await((ApiCallback<Models.Transaction> cb) ->
                repo.getTransaction(tx1.transactionNo, cb)));
        assertNotNull(reopened);
        assertEquals(tx1.total, reopened.total, 0.001);

        // 2) not enough cash -> rejected, stock untouched
        TestUtil.Result<Models.Transaction> poor = await((ApiCallback<Models.Transaction> cb) ->
                repo.createSale(cart2, "Cash", 1, null, cb));
        assertEquals("Amount received is not enough.", poor.error);
        assertEquals(s0 - 2, fetch().stockQty);

        // 3) more than the stock -> rejected
        final List<Models.CartItem> tooMany = Collections.singletonList(new Models.CartItem(p, s0 + 100));
        TestUtil.Result<Models.Transaction> big = await((ApiCallback<Models.Transaction> cb) ->
                repo.createSale(tooMany, "Cash", 1000000, null, cb));
        assertNotNull(big.error);
        assertTrue(big.error, big.error.contains("Not enough stock"));
        assertEquals(s0 - 2, fetch().stockQty);

        // 4) Senior/PWD sale uses the rate stored in the database
        Models.StoreSettings st = ok(await((ApiCallback<Models.StoreSettings> cb) -> repo.getSettings(cb)));
        final List<Models.CartItem> cart1 = Collections.singletonList(new Models.CartItem(p, 1));
        Models.Totals tsc = KaChingRepository.computeTotals(cart1, true, st.scPwdRate);
        Models.Transaction sc = ok(await((ApiCallback<Models.Transaction> cb) ->
                repo.createSale(cart1, "Cash", 500, "SC-TEST-123", cb)));
        assertEquals("Discounted", sc.status);
        assertEquals(tsc.due, sc.total, 0.001);
        assertEquals(tsc.discount, sc.discountAmount, 0.001);
        assertEquals(0.0, sc.vatAmount, 0.001);

        // 5) e-wallet is recorded at the exact amount due
        Models.Transaction ew = ok(await((ApiCallback<Models.Transaction> cb) ->
                repo.createSale(cart1, "E-wallet", 0, null, cb)));
        assertEquals(ew.total, ew.amountPaid, 0.001);
        assertEquals(0.0, ew.changeAmount, 0.001);
        assertEquals(s0 - 4, fetch().stockQty);

        // 6) void the first sale -> stock back, status Voided, second void rejected
        ok(await((ApiCallback<Void> cb) -> repo.voidTransaction(tx1.transactionNo, cb)));
        assertEquals(s0 - 2, fetch().stockQty);
        Models.Transaction voided = ok(await((ApiCallback<Models.Transaction> cb) ->
                repo.getTransaction(tx1.transactionNo, cb)));
        assertTrue(voided.isVoided());
        TestUtil.Result<Void> again = await((ApiCallback<Void> cb) -> repo.voidTransaction(tx1.transactionNo, cb));
        assertEquals("This transaction is already voided.", again.error);
    }

    // ------------------------------------------------------- stock changes
    @Test
    public void t10_stockMovements() {
        final int s = fetch().stockQty;

        int afterIn = ok(await((ApiCallback<Integer> cb) -> repo.stockIn(productId, 5, "DR-TEST-001", cb)));
        assertEquals(s + 5, afterIn);

        int afterDamaged = ok(await((ApiCallback<Integer> cb) -> repo.adjustStock(productId, 2, "Damaged", "dropped", cb)));
        assertEquals(s + 3, afterDamaged);
        assertEquals(s + 3, fetch().stockQty);

        TestUtil.Result<Integer> wrongSign = await((ApiCallback<Integer> cb) ->
                repo.recordStockMovement(productId, 3, "Damaged", null, cb));
        assertEquals("Damaged must remove stock.", wrongSign.error);

        TestUtil.Result<Integer> zero = await((ApiCallback<Integer> cb) ->
                repo.recordStockMovement(productId, 0, "Stock-in", null, cb));
        assertEquals("Quantity cannot be zero.", zero.error);

        TestUtil.Result<Integer> tooMuch = await((ApiCallback<Integer> cb) ->
                repo.recordStockMovement(productId, -100000, "Count Correction", null, cb));
        assertNotNull(tooMuch.error);
        assertTrue(tooMuch.error, tooMuch.error.startsWith("Cannot deduct more than the current stock"));

        TestUtil.Result<Integer> badReason = await((ApiCallback<Integer> cb) ->
                repo.recordStockMovement(productId, 1, "Stolen", null, cb));
        assertEquals("Invalid reason.", badReason.error);

        List<Models.InventoryLog> logs = ok(await((ApiCallback<List<Models.InventoryLog>> cb) -> repo.listInventoryLogs(200, cb)));
        int mine = 0;
        for (Models.InventoryLog l : logs) if (l.productId != null && l.productId == productId) mine++;
        assertTrue("expected at least 2 log rows for the test product, got " + mine, mine >= 2);
    }

    @Test
    public void t11_lowStockList_followsReorderLevel() {
        Models.Product p = fetch();
        final int toReorder = p.reorderLevel - p.stockQty;
        if (toReorder != 0) {
            ok(await((ApiCallback<Integer> cb) ->
                    repo.recordStockMovement(productId, toReorder, "Count Correction", "test: go low", cb)));
        }
        List<Models.LowStockItem> low = ok(await((ApiCallback<List<Models.LowStockItem>> cb) -> repo.listLowStock(cb)));
        assertTrue("product at its reorder level must be in the low-stock list", containsId(low, productId));

        ok(await((ApiCallback<Integer> cb) ->
                repo.recordStockMovement(productId, 20, "Count Correction", "test: restock", cb)));
        low = ok(await((ApiCallback<List<Models.LowStockItem>> cb) -> repo.listLowStock(cb)));
        assertFalse("restocked product must leave the low-stock list", containsId(low, productId));
    }

    private static boolean containsId(List<Models.LowStockItem> list, long id) {
        for (Models.LowStockItem i : list) if (i.id == id) return true;
        return false;
    }

    // ------------------------------------------------------------- reports
    @Test
    public void t12_reports() {
        Models.SalesReport s = ok(await((ApiCallback<Models.SalesReport> cb) -> repo.salesReport("day", cb)));
        Models.AdminReport a = ok(await((ApiCallback<Models.AdminReport> cb) -> repo.adminReport("day", cb)));
        assertNotNull(s.label);
        assertNotNull(a.label);
        assertEquals(s.totalSales, a.totalSales, 0.001);
        assertEquals(s.txnCount, a.txnCount);
        assertTrue("today should include the 2 non-voided sales from t09 (got " + a.txnCount + ")", a.txnCount >= 2);
        assertNotNull(a.hourly);
        assertNotNull(a.daily);
        assertNotNull(a.byCategory);
        assertNotNull(a.byEmployee);
        assertNotNull(a.bestSellers);
        assertFalse("by-employee list should not be empty after sales", a.byEmployee.isEmpty());

        for (final String period : new String[]{"week", "month"}) {
            Models.AdminReport r = ok(await((ApiCallback<Models.AdminReport> cb) -> repo.adminReport(period, cb)));
            assertNotNull(period + " report label", r.label);
        }
    }

    // --------------------------------------------------------------- users
    @Test
    public void t13_users_listAndSelfProtection() {
        List<Models.Profile> users = ok(await((ApiCallback<List<Models.Profile>> cb) -> repo.listUsers(cb)));
        boolean adminFound = false, employeeFound = false;
        for (Models.Profile u : users) {
            if (ADMIN_EMAIL.equalsIgnoreCase(u.email)) adminFound = true;
            if (EMPLOYEE_EMAIL.equalsIgnoreCase(u.email)) employeeFound = true;
        }
        assertTrue("admin should be in the user list", adminFound);
        assertTrue("employee should be in the user list", employeeFound);

        final String myId = repo.session().getUserId();
        TestUtil.Result<Models.Profile> role = await((ApiCallback<Models.Profile> cb) -> repo.setUserRole(myId, "employee", cb));
        assertEquals("You cannot change your own role or status.", role.error);

        TestUtil.Result<Models.Profile> off = await((ApiCallback<Models.Profile> cb) -> repo.setUserActive(myId, false, cb));
        assertEquals("You cannot change your own role or status.", off.error);
    }

    // ------------------------------------------------------------ settings
    @Test
    public void t14_settings() {
        Models.StoreSettings st = ok(await((ApiCallback<Models.StoreSettings> cb) -> repo.getSettings(cb)));
        assertNotNull(st.storeName);
        assertTrue("rate should be between 0 and 1", st.scPwdRate > 0 && st.scPwdRate <= 1);

        // write the same value back (changes nothing, proves admin may write)
        Boolean saved = ok(await((ApiCallback<Boolean> cb) -> repo.updateDiscountRate(st.scPwdRate, cb)));
        assertTrue(saved);
    }

    // ---------------------------------------------------------- photo upload
    @Test
    public void t15_productPhotoUpload() {
        Bitmap bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.JPEG, 80, out);
        final byte[] bytes = out.toByteArray();

        String url = ok(await((ApiCallback<String> cb) -> repo.uploadProductImage(productId, bytes, cb)));
        assertTrue(url, url.contains("/storage/v1/object/public/product-images/p" + productId + ".jpg"));
        assertEquals(url, fetch().imageUrl);
    }
}