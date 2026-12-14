package com.example.kaching;

import static com.example.kaching.TestSupport.PREFIX;
import static com.example.kaching.TestSupport.call;
import static com.example.kaching.TestSupport.ok;
import static com.example.kaching.TestSupport.refused;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.kaching.TestSupport.Res;
import com.google.gson.JsonObject;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Backend tests for everything on the Admin side. They talk to your REAL Supabase project:
 * log in, add / edit / delete data, and check the database really changed.
 * Everything they create is named "ZZ TEST ..." and deleted again at the end of each test.
 */
@RunWith(AndroidJUnit4.class)
public class AdminBackendTest {

    private KaChingRepository repo;
    private Models.Profile me;
    private final List<Long> productIds = new ArrayList<>();
    private final List<Long> categoryIds = new ArrayList<>();
    private final Map<Long, String> productNames = new HashMap<>();
    private final List<String> accountIds = new ArrayList<>();

    @Before
    public void setUp() {
        repo = TestSupport.repo();
        me = TestSupport.loginAdmin();           // skips the whole class if no test login is set up
    }

    @After
    public void cleanUp() {
        if (repo == null || !TestSupport.hasAdminLogin()) return;
        // some tests log in as other people, so make sure we are the Admin again before cleaning up
        Res<Models.Profile> back = call(cb -> repo.login(TestSupport.arg("adminEmail"), TestSupport.arg("adminPassword"), cb));
        for (final String id : accountIds) {
            TestSupport.deactivate(id);
        }
        for (final Long id : productIds) {
            Res<Boolean> r = call(cb -> repo.deleteProduct(id, cb));
        }
        for (final Long id : categoryIds) {
            Res<Boolean> r = call(cb -> repo.deleteCategory(id, cb));
        }
    }

    // ---------------------------------------------------------------- helpers

    private long newProduct(String label, double price, double cost, int stock, int reorder) {
        final String barcode = "ZZT" + System.nanoTime();
        final String name = PREFIX + label + " " + (System.currentTimeMillis() % 100000);
        final double p = price, c = cost;
        final int s = stock, ro = reorder;
        Res<Long> r = call(cb -> repo.saveProduct(null, barcode, name, null, p, c, s, ro, cb));
        long id = ok(r);
        productIds.add(id);
        productNames.put(id, name);
        return id;
    }

    private Models.Product find(long id) {
        Res<List<Models.Product>> r = call(cb -> repo.listProducts(null, null, cb));
        for (Models.Product p : ok(r)) {
            if (p.id == id) return p;
        }
        return null;
    }

    private int stockOf(long id) {
        Models.Product p = find(id);
        assertNotNull("The product is missing from the product list", p);
        return p.stockQty;
    }

    // ------------------------------------------------------------------ login

    @Test
    public void login_asAdmin_returnsAdminRole() {
        assertTrue("This account should be an Admin (check profiles.role)", me.isAdmin());
        assertTrue("This account should be active", me.isActive);
    }

    @Test
    public void login_withWrongPassword_isRefused() {
        Res<Models.Profile> r = call(cb -> repo.login(TestSupport.arg("adminEmail"), "definitely-wrong-pw-123", cb));
        refused(r, "login with a wrong password");
    }

    @Test
    public void login_withUnknownEmail_isRefused() {
        Res<Models.Profile> r = call(cb -> repo.login("nobody-" + System.nanoTime() + "@example.com", "whatever123", cb));
        refused(r, "login with an email that is not in the database");
    }

    // ------------------------------------------------------------- categories

    @Test
    public void categories_canBeAdded_renamed_andDeleted() {
        final String name = PREFIX + "cat " + (System.currentTimeMillis() % 100000);
        Res<Models.Category> added = call(cb -> repo.addCategory(name, cb));
        final long id = ok(added).id;
        categoryIds.add(id);

        Res<List<Models.Category>> list = call(cb -> repo.listCategories(cb));
        assertTrue("The new category should be in the list", containsCategory(ok(list), name));

        final String renamed = name + " B";
        Res<Boolean> ren = call(cb -> repo.renameCategory(id, renamed, cb));
        assertTrue("Rename should report success", ok(ren));
        list = call(cb -> repo.listCategories(cb));
        assertTrue("The new name should be in the list", containsCategory(ok(list), renamed));
        assertFalse("The old name should be gone", containsCategory(ok(list), name));

        Res<Models.Category> dup = call(cb -> repo.addCategory(renamed, cb));
        refused(dup, "adding a category that already exists");

        Res<Boolean> del = call(cb -> repo.deleteCategory(id, cb));
        ok(del);
        list = call(cb -> repo.listCategories(cb));
        assertFalse("The deleted category should be gone", containsCategory(ok(list), renamed));
        categoryIds.remove(Long.valueOf(id));
    }

    private boolean containsCategory(List<Models.Category> list, String name) {
        for (Models.Category c : list) if (c.name.equalsIgnoreCase(name)) return true;
        return false;
    }

    // --------------------------------------------------------------- products

    @Test
    public void product_add_edit_delete_isReallyStoredInTheDatabase() {
        final long id = newProduct("lifecycle", 12.50, 7.25, 20, 5);
        final String name = productNames.get(id);

        Models.Product p = find(id);
        assertNotNull("A saved product must show up in the product list", p);
        assertEquals(name, p.name);
        assertEquals(12.50, p.price, 0.001);
        assertEquals(20, p.stockQty);
        assertEquals(5, p.reorderLevel);
        assertNotNull("An Admin must be able to see the cost price", p.cost());
        assertEquals(7.25, p.cost(), 0.001);

        // find it again by barcode (this is what the scanner uses)
        final String barcode = p.barcode;
        Res<Models.Product> byCode = call(cb -> repo.findByBarcode(barcode, cb));
        assertNotNull(ok(byCode));
        assertEquals(id, ok(byCode).id);

        // edit: new price, stock 20 -> 18
        Res<Long> edit = call(cb -> repo.saveProduct(id, barcode, name, null, 15.00, 9.00, 18, 5, cb));
        assertEquals(id, (long) ok(edit));
        p = find(id);
        assertEquals(15.00, p.price, 0.001);
        assertEquals(18, p.stockQty);
        assertEquals(9.00, p.cost(), 0.001);

        // changing the stock by hand must be written to the history as a Count Correction of -2
        Res<List<Models.InventoryLog>> logs = call(cb -> repo.listInventoryLogs(100, cb));
        assertTrue("The stock edit should appear in the inventory history",
                hasLog(ok(logs), name, -2, "Count Correction"));

        // delete
        Res<Boolean> del = call(cb -> repo.deleteProduct(id, cb));
        ok(del);
        assertNull("A deleted product must be gone", find(id));
        productIds.remove(Long.valueOf(id));
    }

    @Test
    public void product_withDuplicateBarcode_isRefused() {
        final long id = newProduct("dup", 10, 5, 1, 1);
        final String barcode = find(id).barcode;
        Res<Long> again = call(cb -> repo.saveProduct(null, barcode, PREFIX + "dup2", null, 10, 5, 1, 1, cb));
        refused(again, "a second product with the same barcode");
    }

    @Test
    public void product_withNegativePrice_isRefused() {
        final String barcode = "ZZT" + System.nanoTime();
        Res<Long> r = call(cb -> repo.saveProduct(null, barcode, PREFIX + "neg", null, -5, 1, 1, 1, cb));
        refused(r, "a negative price");
    }

    // -------------------------------------------------------------- inventory

    @Test
    public void stockIn_addsStock_andIsWrittenToHistory() {
        final long id = newProduct("stockin", 10, 5, 10, 2);
        final String name = productNames.get(id);

        Res<Integer> r = call(cb -> repo.stockIn(id, 5, "DR-TEST", cb));
        assertEquals(15, (int) ok(r));
        assertEquals(15, stockOf(id));

        Res<List<Models.InventoryLog>> logs = call(cb -> repo.listInventoryLogs(100, cb));
        assertTrue("The stock-in should appear in the history", hasLog(ok(logs), name, 5, "Stock-in"));
        for (Models.InventoryLog l : ok(logs)) {
            if (name.equals(l.productName) && "Stock-in".equals(l.reason)) {
                assertNotNull("The history must say who did it", l.userName);
                assertFalse(l.userName.trim().isEmpty());
            }
        }
    }

    @Test
    public void adjustments_removeStock_andNeverGoBelowZero() {
        final long id = newProduct("adjust", 10, 5, 3, 1);

        Res<Integer> damaged = call(cb -> repo.adjustStock(id, 2, "Damaged", "dropped", cb));
        assertEquals(1, (int) ok(damaged));

        Res<Integer> tooMany = call(cb -> repo.adjustStock(id, 5, "Expired", null, cb));
        refused(tooMany, "removing more stock than exists");
        assertEquals("A refused adjustment must not change the stock", 1, stockOf(id));

        Res<Integer> correction = call(cb -> repo.adjustStock(id, -1, "Count Correction", "recount", cb));
        assertEquals(0, (int) ok(correction));
        assertEquals(0, stockOf(id));
    }

    @Test
    public void lowStockList_followsTheReorderLevel() {
        final long id = newProduct("low", 10, 5, 1, 5);   // 1 in stock, reorder at 5 -> low

        assertTrue("A product at/below its reorder level must be in the low-stock list", inLowStock(id));
        Res<Integer> restock = call(cb -> repo.stockIn(id, 20, null, cb));
        ok(restock);
        assertFalse("After restocking it must leave the low-stock list", inLowStock(id));
    }

    private boolean inLowStock(long id) {
        Res<List<Models.LowStockItem>> r = call(cb -> repo.listLowStock(cb));
        for (Models.LowStockItem i : ok(r)) if (i.id == id) return true;
        return false;
    }

    private boolean hasLog(List<Models.InventoryLog> logs, String productName, int change, String reason) {
        for (Models.InventoryLog l : logs) {
            if (productName.equals(l.productName) && l.changeQty == change && reason.equals(l.reason)) return true;
        }
        return false;
    }

    // ------------------------------------------------- sales, discount, void

    @Test
    public void sale_calculatesVat_takesStock_andVoidGivesItBack() {
        final long id = newProduct("sale", 112.00, 60.00, 10, 2);
        final List<Models.CartItem> cart = new ArrayList<>();
        cart.add(new Models.CartItem(find(id), 2));

        Res<Models.Transaction> sale = call(cb -> repo.createSale(cart, "Cash", 300, null, cb));
        final Models.Transaction t = ok(sale);
        assertEquals("Completed", t.status);
        assertEquals(224.00, t.total, 0.01);
        assertEquals("VATable + VAT must add up to the total", t.total, t.subtotal + t.vatAmount, 0.02);
        assertEquals(76.00, t.changeAmount, 0.01);
        assertEquals(1, t.items.size());
        assertEquals(2, t.items.get(0).quantity);
        assertEquals(8, stockOf(id));

        Res<Void> voided = call(cb -> repo.voidTransaction(t.transactionNo, cb));
        ok(voided);
        assertEquals("Voiding must return the stock", 10, stockOf(id));

        Res<Void> again = call(cb -> repo.voidTransaction(t.transactionNo, cb));
        refused(again, "voiding the same transaction twice");
    }

    @Test
    public void sale_forSeniorPwd_removesVat_andAppliesDiscount() {
        final long id = newProduct("scpwd", 112.00, 60.00, 5, 1);
        Res<Models.StoreSettings> st = call(cb -> repo.getSettings(cb));
        double rate = ok(st).scPwdRate;

        final List<Models.CartItem> cart = new ArrayList<>();
        cart.add(new Models.CartItem(find(id), 1));
        Res<Models.Transaction> sale = call(cb -> repo.createSale(cart, "Cash", 200, "SC-TEST-123", cb));
        final Models.Transaction t = ok(sale);

        assertEquals("Discounted", t.status);
        assertEquals("VATable sales", 100.00, t.subtotal, 0.01);
        assertEquals("Senior/PWD pays no VAT", 0.00, t.vatAmount, 0.001);
        assertEquals("Discount", Models.round2(100.00 * rate), t.discountAmount, 0.01);
        assertEquals("Amount due", 100.00 - Models.round2(100.00 * rate), t.total, 0.01);

        Res<Void> voided = call(cb -> repo.voidTransaction(t.transactionNo, cb));
        ok(voided);
    }

    @Test
    public void sale_ofMoreThanTheStock_isRefused_andStockIsUntouched() {
        final long id = newProduct("oversell", 10, 5, 2, 1);
        final List<Models.CartItem> cart = new ArrayList<>();
        cart.add(new Models.CartItem(find(id), 5));
        Res<Models.Transaction> sale = call(cb -> repo.createSale(cart, "Cash", 1000, null, cb));
        refused(sale, "selling 5 when only 2 are in stock");
        assertEquals(2, stockOf(id));
    }

    @Test
    public void salesHistory_loadsForToday_andThisWeek() {
        java.time.LocalDate today = Fmt.today();
        Res<List<Models.Transaction>> day = call(cb -> repo.listTransactions(today, today.plusDays(1), null, cb));
        assertNotNull(ok(day));

        java.time.LocalDate monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        Res<List<Models.Transaction>> week = call(cb -> repo.listTransactions(monday, monday.plusDays(7), null, cb));
        assertNotNull(ok(week));
        assertTrue("This week can never have fewer sales than today", ok(week).size() >= ok(day).size());
    }

    // ---------------------------------------------------------------- reports

    @Test
    public void adminReport_loadsForDayWeekAndMonth() {
        for (final String period : new String[]{"day", "week", "month"}) {
            Res<Models.AdminReport> r = call(cb -> repo.adminReport(period, cb));
            Models.AdminReport rep = ok(r);
            assertNotNull(period + ": no label", rep.label);
            assertTrue(period + ": negative sales", rep.totalSales >= 0);
            assertTrue(period + ": negative count", rep.txnCount >= 0);
            assertNotNull(period + ": hourly missing", rep.hourly);
            assertNotNull(period + ": daily missing", rep.daily);
            assertNotNull(period + ": categories missing", rep.byCategory);
            assertNotNull(period + ": employees missing", rep.byEmployee);
            assertNotNull(period + ": best sellers missing", rep.bestSellers);
            if (rep.txnCount > 0) {
                assertEquals(period + ": average must be total / count",
                        rep.totalSales / rep.txnCount, rep.avgSale, 0.02);
            }
        }
    }

    @Test
    public void adminReportAndSalesReport_agreeForToday() {
        Res<Models.AdminReport> a = call(cb -> repo.adminReport("day", cb));
        Res<Models.SalesReport> s = call(cb -> repo.salesReport("day", cb));
        assertEquals("An Admin's own report covers everyone, so both must match",
                ok(a).totalSales, ok(s).totalSales, 0.01);
        assertEquals(ok(a).txnCount, ok(s).txnCount);
    }

    // ------------------------------------------------------------------ users

    @Test
    public void users_listIncludesMe_andIAmNotAllowedToLockMyselfOut() {
        Res<List<Models.Profile>> users = call(cb -> repo.listUsers(cb));
        Models.Profile self = null;
        for (Models.Profile p : ok(users)) {
            if (p.email != null && p.email.equalsIgnoreCase(me.email)) self = p;
        }
        assertNotNull("The logged-in admin must be in the user list", self);

        final String myId = self.id;
        Res<Models.Profile> off = call(cb -> repo.setUserActive(myId, false, cb));
        refused(off, "deactivating my own account");
        Res<Models.Profile> demote = call(cb -> repo.setUserRole(myId, "employee", cb));
        refused(demote, "removing my own admin role");

        users = call(cb -> repo.listUsers(cb));
        for (Models.Profile p : ok(users)) {
            if (myId.equals(p.id)) {
                assertTrue("I must still be active", p.isActive);
                assertTrue("I must still be an admin", p.isAdmin());
            }
        }
    }

    // --------------------------------------------------------------- settings

    @Test
    public void discountRate_andStoreInfo_canBeSaved() {
        Res<Models.StoreSettings> before = call(cb -> repo.getSettings(cb));
        final Models.StoreSettings s = ok(before);
        assertTrue("Discount rate should be between 0 and 1", s.scPwdRate >= 0 && s.scPwdRate <= 1);

        Res<Boolean> rate = call(cb -> repo.updateDiscountRate(s.scPwdRate, cb));
        assertTrue("Saving the discount rate must report success", ok(rate));
        Res<Boolean> branch = call(cb -> repo.updateSetting("store_branch", s.storeBranch == null ? "" : s.storeBranch, cb));
        assertTrue("Saving the store branch must report success", ok(branch));

        Res<Models.StoreSettings> after = call(cb -> repo.getSettings(cb));
        assertEquals(s.scPwdRate, ok(after).scPwdRate, 0.0001);
    }

    // --------------------------------------------------------------- accounts

    private Models.Profile userByEmail(String email) {
        Res<List<Models.Profile>> users = call(cb -> repo.listUsers(cb));
        for (Models.Profile p : ok(users)) {
            if (p.email != null && p.email.equalsIgnoreCase(email)) return p;
        }
        return null;
    }

    @Test
    public void createAccount_makesAnEmployeeWhoCanLogIn_andDuplicatesAreRefused() {
        final TestSupport.Account a = TestSupport.createAccount("employee");
        accountIds.add(a.id);

        Models.Profile row = userByEmail(a.email);
        assertNotNull("The new account must be in the user list", row);
        assertEquals("employee", row.role);
        assertTrue("A new account made by an Admin must be active", row.isActive);
        assertEquals(a.name, row.fullName);

        Res<Boolean> dup = call(cb -> repo.createAccount("Dup", a.email, "Another-123", "employee", cb));
        refused(dup, "a second account with the same email");

        Res<Boolean> weak = call(cb -> repo.createAccount("Weak",
                "zz.test.weak." + System.nanoTime() + "@example.com", "123", "employee", cb));
        refused(weak, "a password shorter than 6 characters");

        Res<Models.Profile> login = call(cb -> repo.login(a.email, a.password, cb));
        assertEquals("employee", ok(login).role);
        TestSupport.loginAdmin();                       // back to the Admin
    }

    @Test
    public void createAccount_canMakeAnAdmin() {
        final TestSupport.Account a = TestSupport.createAccount("admin");
        accountIds.add(a.id);

        Res<Models.Profile> login = call(cb -> repo.login(a.email, a.password, cb));
        assertTrue("The new account must be an Admin", ok(login).isAdmin());
        TestSupport.loginAdmin();
    }

    @Test
    public void selfSignUp_staysInactive_andCannotLogIn() {
        final String email = "zz.test.self." + System.nanoTime() + "@example.com";
        Res<JsonObject> signUp = call(cb -> repo.signUp(PREFIX + "self", email, "Self-12345", cb));
        ok(signUp);   // fails here if "Allow new users to sign up" is switched off in Supabase

        Res<Models.Profile> login = call(cb -> repo.login(email, "Self-12345", cb));
        refused(login, "logging in with a self-registered account no Admin has approved");

        TestSupport.loginAdmin();
        Models.Profile row = userByEmail(email);
        assertNotNull("The self-registered account should appear in the user list", row);
        assertFalse("A self-registered account must stay inactive", row.isActive);
        accountIds.add(row.id);
    }
}
