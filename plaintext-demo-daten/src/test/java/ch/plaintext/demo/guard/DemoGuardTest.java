package ch.plaintext.demo.guard;

import org.hibernate.event.spi.PreDeleteEvent;
import org.hibernate.event.spi.PreInsertEvent;
import org.hibernate.event.spi.PreUpdateEvent;
import org.hibernate.persister.entity.EntityPersister;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DemoGuardTest {

    // Stand-ins: the guard matches entities by simple class name.
    static class OidcConfig { }
    static class I18nTranslation { }
    static class MyUserEntity {
        final String username;
        MyUserEntity(String username) { this.username = username; }
        public String getUsername() { return username; }
    }

    static class ApiToken {
        final String name;
        ApiToken(String name) { this.name = name; }
        public String getTokenName() { return name; }
    }

    private final DemoWriteGuard guard = new DemoWriteGuard();

    @BeforeEach
    void inRequest() {
        DemoWriteGuard.enabled = true;
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void readOnlyEntityCannotBeCreatedOrChangedFromTheWeb() {
        assertThrows(DemoWriteGuard.DemoReadOnlyException.class, () -> guard.onPreInsert(insert(new OidcConfig())));
        assertThrows(DemoWriteGuard.DemoReadOnlyException.class,
                () -> guard.onPreUpdate(update(new OidcConfig(), new String[]{"issuerUrl"}, new Object[]{"a"}, new Object[]{"b"})));
    }

    @Test
    void onlyAppTokensCanBeCreatedFromTheWeb() {
        assertDoesNotThrow(() -> guard.onPreInsert(insert(new ApiToken("ui:eintragen"))));
        for (String name : new String[]{"mcp", "x ui:", null}) {
            assertThrows(DemoWriteGuard.DemoReadOnlyException.class, () -> guard.onPreInsert(insert(new ApiToken(name))));
        }
    }

    @Test
    void outsideARequestEverythingIsAllowed() {
        RequestContextHolder.resetRequestAttributes();
        assertDoesNotThrow(() -> guard.onPreInsert(insert(new OidcConfig())));
    }

    @Test
    void guardOffAllowsEverything() {
        DemoWriteGuard.enabled = false;
        assertDoesNotThrow(() -> guard.onPreInsert(insert(new OidcConfig())));
    }

    @Test
    void translationPlaceholdersMayBeCreatedButNotEdited() {
        assertDoesNotThrow(() -> guard.onPreInsert(insert(new I18nTranslation())));
        assertThrows(DemoWriteGuard.DemoReadOnlyException.class,
                () -> guard.onPreUpdate(update(new I18nTranslation(), new String[]{"text"}, new Object[]{"X_a"}, new Object[]{"b"})));
    }

    @Test
    void demoAccountKeepsPasswordButMayGetItsOidcLink() {
        String[] names = {"username", "password", "oidcSubject"};
        assertThrows(DemoWriteGuard.DemoReadOnlyException.class, () -> guard.onPreUpdate(update(new MyUserEntity("root"), names,
                new Object[]{"root", "h1", null}, new Object[]{"root", "h2", null})));
        assertDoesNotThrow(() -> guard.onPreUpdate(update(new MyUserEntity("root"), names,
                new Object[]{"root", "h1", null}, new Object[]{"root", "h1", "sub-1"})));
        assertDoesNotThrow(() -> guard.onPreUpdate(update(new MyUserEntity("someone"), names,
                new Object[]{"someone", "h1", null}, new Object[]{"someone", "h2", null})), "own users may change");
    }

    @Test
    void demoAccountCannotBeDeleted() {
        PreDeleteEvent delete = mock(PreDeleteEvent.class);
        EntityPersister persister = mock(EntityPersister.class);
        when(delete.getEntity()).thenReturn(new MyUserEntity("extra"));
        when(delete.getPersister()).thenReturn(persister);
        when(persister.getPropertyNames()).thenReturn(new String[]{"username"});
        when(delete.getDeletedState()).thenReturn(new Object[]{"extra"});
        assertThrows(DemoWriteGuard.DemoReadOnlyException.class, () -> guard.onPreDelete(delete));
    }

    @Test
    void blockedPagesAnswerWithANotice() throws Exception {
        assertTrue(DemoBlockedViewsFilter.isBlocked("/root-api-token.html"));
        assertTrue(DemoBlockedViewsFilter.isBlocked("/sessions.xhtml"));
        assertTrue(DemoBlockedViewsFilter.isBlocked("/session%73.html"), "encoded spelling of a blocked page");
        assertTrue(DemoBlockedViewsFilter.isBlocked("/files-links.html"), "creates upload links");
        assertTrue(DemoBlockedViewsFilter.isBlocked("/nosec/files/upload/token/a.txt"));
        assertTrue(DemoBlockedViewsFilter.isBlocked("/nosec/files/%75pload/token/a.txt"));
        assertTrue(DemoBlockedViewsFilter.isBlocked("/mcp"));
        assertTrue(DemoBlockedViewsFilter.isBlocked("/%6Dcp"));
        assertTrue(DemoBlockedViewsFilter.isBlocked("/mandatemenu.html"));
        assertTrue(DemoBlockedViewsFilter.isBlocked("/loeschung.html"));
        for (String path : new String[]{"/debug/menu-scan", "/mcp/", "/api/i18n/import", "/includes/entityverwaltung.xhtml", "/faces/includes/entityverwaltung.xhtml",
                "/module.html", "/drawioEinstellungen.html"}) {
            assertTrue(DemoBlockedViewsFilter.isBlocked(path), path);
        }
        for (String page : DemoBlockedViewsFilter.BLOCKED) {
            for (String address : new String[]{"/%s", "/%s.html", "/%s.xhtml", "/%s.htm", "/%s.jsf", "/%s.faces", "/faces/%s.xhtml",
                    "/%s.HTML", "/%s.html;x=1", "/faces;x/%s.xhtml", "//%s.html", "/%s.html/", "/%s%%2Ehtml"}) {
                assertTrue(DemoBlockedViewsFilter.isBlocked(address.formatted(page)), address.formatted(page));
            }
            assertTrue(DemoBlockedViewsFilter.isBlocked("/" + page.toUpperCase(java.util.Locale.ROOT) + ".html"), page);
        }
        for (String open : new String[]{"/", "/index.html", "/files.jsf", "/faces/files.xhtml", "/files.html;x=1", "/debugging.html",
                "/home.html", "/drawio.html", "/drawio-editor.html", "/files/fenster.html", "/files/api/dateien", "/notizen.html", "/notizen/fenster.html",
                "/demo-table.html", "/styleguide.html", "/notifications.html", "/myuser.xhtml", "/modulrollen-anleitung.html",
                "/menuesteuerung-anleitung.html", "/access-denied.html", "/login.html", "/login-totp.html", "/watch/frame.html", "/watch-ui/aktion.html"}) {
            assertFalse(DemoBlockedViewsFilter.isBlocked(open), open);
        }
        assertFalse(DemoBlockedViewsFilter.isBlocked("/files.html"));
        assertFalse(DemoBlockedViewsFilter.isBlocked("/demo-table.html"));
        assertFalse(DemoBlockedViewsFilter.isBlocked(null));

        MockHttpServletResponse blocked = new MockHttpServletResponse();
        MockFilterChain chainBlocked = new MockFilterChain();
        new DemoBlockedViewsFilter(x -> "EN:" + x, () -> "de").doFilter(new MockHttpServletRequest("GET", "/sessions.html"), blocked, chainBlocked);
        assertEquals(403, blocked.getStatus());
        assertTrue(blocked.getContentAsString().contains("EN:" + org.springframework.web.util.HtmlUtils.htmlEscape(DemoBlockedViewsFilter.TITLE)));
        assertTrue(blocked.getContentAsString().contains("https://plaintext.ch/demo/"), "German visitors get the German page");
        assertNull(chainBlocked.getRequest(), "the page itself is not rendered");

        MockFilterChain chainOpen = new MockFilterChain();
        new DemoBlockedViewsFilter(x -> x, () -> "en").doFilter(new MockHttpServletRequest("GET", "/demo-table.html"), new MockHttpServletResponse(), chainOpen);
        assertNotNull(chainOpen.getRequest());
    }

    /** Karte 3439: plaintext-modul-skripte stores by JDBC, only this filter keeps its page closed, also without demo.erlaubte-seiten. */
    @Test
    void scriptsAreOffWithoutAListOfAllowedPages() throws Exception {
        assertTrue(DemoBlockedViewsFilter.allowed.isEmpty(), "no list set");
        for (String method : new String[]{"GET", "POST"}) {
            for (String off : new String[]{"/skripte.html", "/skripte.html;x=1", "/Skripte.html", "/%73kripte.html", "//skripte.html/", "/skripte.xhtml",
                    "/skripte/herunterladen", "/skripte/herunterladen;x=1", "/skripte/%68erunterladen", "//skripte//baseline/", "/skripte/baseline"}) {
                assertEquals(403, status(method, off), method + " " + off);
            }
            for (String open : new String[]{"/skripte/datei/files/stil.css", "/skripte/datei/files/dateien.browser.js", "/files.html"}) {
                assertEquals(200, status(method, open), method + " " + open);
            }
        }
    }

    /** 200 only if the request went on to the page. */
    private static int status(String method, String uri) throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        new DemoBlockedViewsFilter(x -> x, () -> "de").doFilter(new MockHttpServletRequest(method, uri), res, chain);
        assertEquals(res.getStatus() == 200, chain.getRequest() != null, method + " " + uri);
        return res.getStatus();
    }

    /** Karte 3056: demo.erlaubte-seiten turns the list around. */
    @Test
    void withAListOfAllowedPagesEveryOtherPageIsOff() {
        DemoBlockedViewsFilter.allowed = java.util.Set.of("index", "login", "sessions");
        try {
            for (String open : new String[]{"/", "/index.html", "/login.html", "/nosec/version", "/logout", "/api/preferences/save",
                    "/jakarta.faces.resource/theme.css.xhtml", "/jakarta.faces.resource/jquery/jquery.js.html"}) {
                assertFalse(DemoBlockedViewsFilter.isBlocked(open), open);
            }
            for (String off : new String[]{"/brandnew.html", "/brandnew.jsf", "/faces/brandnew.xhtml", "/faces/brandnew", "/brandnew.xhtml;x=1", "/a/brandnew.htm",
                    "/sessions.html"}) {
                assertTrue(DemoBlockedViewsFilter.isBlocked(off), off);
            }
        } finally {
            DemoBlockedViewsFilter.allowed = java.util.Set.of();
        }
    }

    /** Karte 3056: a demo that nobody can start themselves must not tell visitors to do so. */
    @Test
    void withoutSelfHostingTheNoticeHasNoHintToStartItLocally() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        DemoWriteGuard.selfHostable = false;
        try {
            new DemoBlockedViewsFilter(x -> x, () -> "de").doFilter(new MockHttpServletRequest("GET", "/sessions.html"), res, new MockFilterChain());
        } finally {
            DemoWriteGuard.selfHostable = true;
        }
        assertEquals(403, res.getStatus());
        assertFalse(res.getContentAsString().contains("plaintext-demo"), res.getContentAsString());
    }

    /** Karte 3163: a demo with one account per fictitious person protects all of them. */
    @Test
    void allAccountsCanBeProtected() {
        PreUpdateEvent change = update(new MyUserEntity("andrea"), new String[]{"username", "password"}, new Object[]{"andrea", "a"}, new Object[]{"andrea", "b"});
        PreUpdateEvent startpage = update(new MyUserEntity("andrea"), new String[]{"username", "startpage"}, new Object[]{"andrea", "a"}, new Object[]{"andrea", "b"});
        assertDoesNotThrow(() -> guard.onPreUpdate(change));
        DemoWriteGuard.allAccounts = true;
        try {
            assertThrows(DemoWriteGuard.DemoReadOnlyException.class, () -> guard.onPreUpdate(change));
            assertDoesNotThrow(() -> guard.onPreUpdate(startpage));
        } finally {
            DemoWriteGuard.allAccounts = false;
        }
    }

    @Test
    void refusalIsFoundInTheCauseChain() {
        Exception wrapped = new RuntimeException("commit failed", new IllegalStateException(
                new DemoWriteGuard.DemoReadOnlyException("x")));
        assertEquals("x", DemoExceptionHandlerFactory.refusal(wrapped).getDetail());
        assertNull(DemoExceptionHandlerFactory.refusal(new RuntimeException("other")));
    }

    private static PreInsertEvent insert(Object entity) {
        PreInsertEvent event = mock(PreInsertEvent.class);
        when(event.getEntity()).thenReturn(entity);
        return event;
    }

    private static PreUpdateEvent update(Object entity, String[] names, Object[] old, Object[] now) {
        PreUpdateEvent event = mock(PreUpdateEvent.class);
        EntityPersister persister = mock(EntityPersister.class);
        when(event.getEntity()).thenReturn(entity);
        when(event.getPersister()).thenReturn(persister);
        when(persister.getPropertyNames()).thenReturn(names);
        when(event.getOldState()).thenReturn(old);
        when(event.getState()).thenReturn(now);
        return event;
    }
}
