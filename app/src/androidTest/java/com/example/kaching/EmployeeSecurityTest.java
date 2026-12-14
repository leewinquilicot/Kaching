package com.example.kaching;

import static com.example.kaching.TestSupport.call;
import static com.example.kaching.TestSupport.ok;
import static com.example.kaching.TestSupport.refused;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.kaching.TestSupport.Res;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import java.util.List;

/**
 * Proves the DATABASE protects Admin-only things, even if someone bypasses the app.
 * The test Admin creates ONE temporary Employee for the whole class, then every test runs as that Employee.
 */
@RunWith(AndroidJUnit4.class)
public class EmployeeSecurityTest {

    private static KaChingRepository repo;
    private static TestSupport.Account employee;

    /** Runs ONCE: the Admin makes one temporary Employee, then we log in as that Employee. */
    @BeforeClass
    public static void createEmployeeOnce() {
        repo = TestSupport.repo();
        TestSupport.loginAdmin();
        employee = TestSupport.createAccount("employee");
        Res<Models.Profile> r = call(cb -> repo.login(employee.email, employee.password, cb));
        Models.Profile p = ok(r);
        assertEquals("This test account must be an Employee, not an Admin", "employee", p.role);
        assertTrue("The new Employee should be active", p.isActive);
    }

    /** Runs ONCE at the end: switch the temporary Employee off and log out. */
    @AfterClass
    public static void switchEmployeeOff() {
        if (repo == null || employee == null) return;
        repo.logout();
        TestSupport.loginAdmin();
        TestSupport.deactivate(employee.id);
    }

    @Test
    public void employee_cannotAddProducts() {
        final String barcode = "ZZT" + System.nanoTime();
        Res<Long> r = call(cb -> repo.saveProduct(null, barcode, TestSupport.PREFIX + "hack", null, 1, 1, 1, 1, cb));
        refused(r, "an Employee adding a product");
    }

    @Test
    public void employee_canSeeProducts_butNeverTheCostPrice() {
        Res<List<Models.Product>> r = call(cb -> repo.listProducts(null, null, cb));
        List<Models.Product> list = ok(r);
        assertFalse("Employees must be able to see products to sell them", list.isEmpty());
        for (Models.Product p : list) {
            assertNull("Cost price leaked to an Employee for " + p.name, p.cost());
        }
    }

    @Test
    public void employee_cannotOpenTheAdminReport() {
        Res<Models.AdminReport> r = call(cb -> repo.adminReport("day", cb));
        refused(r, "an Employee reading the admin report");
    }

    @Test
    public void employee_canOnlySeeTheirOwnAccount() {
        Res<List<Models.Profile>> r = call(cb -> repo.listUsers(cb));
        assertEquals("An Employee must not see other accounts", 1, ok(r).size());
    }

    @Test
    public void employee_cannotVoidATransaction() {
        Res<Void> r = call(cb -> repo.voidTransaction("KC-DOES-NOT-EXIST", cb));
        refused(r, "an Employee voiding a transaction");
    }

    @Test
    public void employee_cannotAddCategories() {
        Res<Models.Category> r = call(cb -> repo.addCategory(TestSupport.PREFIX + "hack", cb));
        refused(r, "an Employee adding a category");
    }

    @Test
    public void employee_cannotChangeTheDiscountRate() {
        Res<Boolean> r = call(cb -> repo.updateDiscountRate(0.99, cb));
        assertTrue("An Employee must not be able to change the discount rate", !r.ok || !r.value);
        Res<Models.StoreSettings> s = call(cb -> repo.getSettings(cb));
        assertTrue("The discount rate must be unchanged", ok(s).scPwdRate < 0.99);
    }
}
