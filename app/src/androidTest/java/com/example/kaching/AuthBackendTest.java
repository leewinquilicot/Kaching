package com.example.kaching;

import static com.example.kaching.TestConfig.*;
import static com.example.kaching.TestUtil.*;
import static org.junit.Assert.*;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

import java.util.List;

/** Login / logout / session tests (talks to the real Supabase project). */
@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class AuthBackendTest {

    private KaChingRepository repo;

    @Before
    public void setUp() {
        repo = TestUtil.repo();
        repo.session().clear();
    }

    @Test
    public void a01_adminLogin_succeeds() {
        Models.Profile p = login(repo, ADMIN_EMAIL, ADMIN_PASSWORD);
        assertEquals("admin", p.role);
        assertTrue(p.isActive);
        assertTrue(repo.session().isLoggedIn());
        assertTrue(repo.session().isAdmin());
    }

    @Test
    public void a02_employeeLogin_succeeds_andIsNotAdmin() {
        Models.Profile p = login(repo, EMPLOYEE_EMAIL, EMPLOYEE_PASSWORD);
        assertEquals("employee", p.role);
        assertTrue(p.isActive);
        assertTrue(repo.session().isLoggedIn());
        assertFalse(repo.session().isAdmin());
    }

    @Test
    public void a03_wrongPassword_isRejected_withFriendlyMessage() {
        TestUtil.Result<Models.Profile> r =
                await((ApiCallback<Models.Profile> cb) -> repo.login(ADMIN_EMAIL, "definitely-the-wrong-password", cb));
        assertEquals("Wrong email or password. Please try again.", r.error);
        assertFalse(repo.session().isLoggedIn());
    }

    @Test
    public void a04_unknownEmail_isRejected() {
        TestUtil.Result<Models.Profile> r =
                await((ApiCallback<Models.Profile> cb) -> repo.login("nobody-xyz-123@example.com", "whatever123", cb));
        assertEquals("Wrong email or password. Please try again.", r.error);
        assertFalse(repo.session().isLoggedIn());
    }

    @Test
    public void a05_emptyFields_areRejected() {
        TestUtil.Result<Models.Profile> r =
                await((ApiCallback<Models.Profile> cb) -> repo.login("", "", cb));
        assertNotNull("empty login must fail", r.error);
        assertFalse(repo.session().isLoggedIn());
    }

    @Test
    public void a06_refreshProfile_returnsSameUser() {
        Models.Profile loggedIn = login(repo, ADMIN_EMAIL, ADMIN_PASSWORD);
        Models.Profile again = ok(await((ApiCallback<Models.Profile> cb) -> repo.refreshProfile(cb)));
        assertEquals(loggedIn.id, again.id);
        assertEquals("admin", again.role);
    }

    @Test
    public void a07_logout_clearsSession_andBlocksData() {
        login(repo, ADMIN_EMAIL, ADMIN_PASSWORD);
        repo.logout();
        assertFalse(repo.session().isLoggedIn());
        assertNull(repo.session().getAccessToken());

        TestUtil.Result<List<Models.Product>> r =
                await((ApiCallback<List<Models.Product>> cb) -> repo.listProducts(null, null, cb));
        assertNotNull("data must not load after logout", r.error);
    }

    @Test
    public void a08_badAccessToken_isRefreshedAutomatically() {
        login(repo, ADMIN_EMAIL, ADMIN_PASSWORD);
        String refresh = repo.session().getRefreshToken();
        assertNotNull(refresh);

        // simulate an expired/invalid access token
        repo.session().saveTokens("invalid.access.token", refresh);

        List<Models.Product> list = ok(await((ApiCallback<List<Models.Product>> cb) -> repo.listProducts(null, null, cb)));
        assertNotNull(list);
        assertNotEquals("invalid.access.token", repo.session().getAccessToken());
    }

    @Test
    public void a09_loggedOutBeforeLogin_refreshProfileSaysLoginAgain() {
        TestUtil.Result<Models.Profile> r =
                await((ApiCallback<Models.Profile> cb) -> repo.refreshProfile(cb));
        assertNotNull(r.error);
        assertEquals(401, r.status);
    }
}