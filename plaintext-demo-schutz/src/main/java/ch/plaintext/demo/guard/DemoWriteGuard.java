package ch.plaintext.demo.guard;

import org.hibernate.event.spi.AbstractCollectionEvent;
import org.hibernate.event.spi.PreCollectionRecreateEvent;
import org.hibernate.event.spi.PreCollectionRecreateEventListener;
import org.hibernate.event.spi.PreCollectionRemoveEvent;
import org.hibernate.event.spi.PreCollectionRemoveEventListener;
import org.hibernate.event.spi.PreCollectionUpdateEvent;
import org.hibernate.event.spi.PreCollectionUpdateEventListener;
import org.hibernate.event.spi.PreDeleteEvent;
import org.hibernate.event.spi.PreDeleteEventListener;
import org.hibernate.event.spi.PreInsertEvent;
import org.hibernate.event.spi.PreInsertEventListener;
import org.hibernate.event.spi.PreUpdateEvent;
import org.hibernate.event.spi.PreUpdateEventListener;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Objects;
import java.util.Set;

/**
 * The public demo is signed in as root by anyone. This keeps what would lock others out or reach
 * beyond the demo read-only — for writes inside an HTTP request only; startup, the demo-data loader
 * and crons are not affected. Entities are matched by simple class name, so the guard needs no
 * compile-time dependency on the modules it protects.
 */
public class DemoWriteGuard implements PreInsertEventListener, PreUpdateEventListener, PreDeleteEventListener,
        PreCollectionUpdateEventListener, PreCollectionRemoveEventListener, PreCollectionRecreateEventListener {

    /** No writes at all from the web. */
    static final Set<String> READ_ONLY = Set.of(
            "OidcConfig", "OidcModuleConfiguration", "I18nConfig", "Setting", "SetupConfig", "BrandingLogo",
            "MailTemplate", "MailTemplateModuleConfiguration", "CronConfigEntity", "ModuleConfig",
            "ModulesModuleConfiguration", "SettingsModuleConfiguration", "Rollenzuteilung", "ApiToken",
            "ApiTokenModuleConfiguration", "FreigabeLink", "FreigabeLinkModuleConfiguration",
            "RegistrationToken", "MagicLinkToken", "PasswordResetToken",
            "Page");   // Karte 3056: free links page of plaintext-z-links, a visitor could send the next one anywhere
    /** root creates missing translations as X_ placeholders while rendering; editing them is blocked. */
    static final Set<String> NO_CHANGE = Set.of("I18nTranslation");
    static final Set<String> DEMO_ACCOUNTS = Set.of("root", "admin", "user", "extra");
    /** What may change on a demo account: the OIDC link made at its first IdP login, and the start page. */
    static final Set<String> DEMO_ACCOUNT_MAY_CHANGE = Set.of("oidcSubject", "startpage");

    static volatile boolean enabled = true;
    /** Karte 3056: false for a demo that visitors cannot start themselves (demo.selbst-startbar), it drops the hint to do so. */
    static volatile boolean selfHostable = true;
    /** Karte 3163: true for a demo with an account per fictitious person (demo.alle-konten), it protects every account. */
    static volatile boolean allAccounts = false;

    @Override
    public boolean onPreInsert(PreInsertEvent event) {
        if (!isUiToken(event.getEntity())) {
            check(event.getEntity(), "create", READ_ONLY);
        }
        return false;
    }

    @Override
    public boolean onPreUpdate(PreUpdateEvent event) {
        Object entity = event.getEntity();
        check(entity, "change", READ_ONLY, NO_CHANGE);
        if (isDemoAccount(entity, event.getOldState(), event.getPersister().getPropertyNames())) {
            String[] names = event.getPersister().getPropertyNames();
            for (int i = 0; i < names.length; i++) {
                if (!DEMO_ACCOUNT_MAY_CHANGE.contains(names[i])
                        && !Objects.equals(event.getOldState()[i], event.getState()[i])) {
                    refuse("change '" + names[i] + "' of the demo account");
                }
            }
        }
        return false;
    }

    @Override
    public boolean onPreDelete(PreDeleteEvent event) {
        check(event.getEntity(), "delete", READ_ONLY, NO_CHANGE);
        if (isDemoAccount(event.getEntity(), event.getDeletedState(), event.getPersister().getPropertyNames())) {
            refuse("delete a demo account");
        }
        return false;
    }

    @Override
    public void onPreUpdateCollection(PreCollectionUpdateEvent event) {
        collection(event);
    }

    @Override
    public void onPreRemoveCollection(PreCollectionRemoveEvent event) {
        collection(event);
    }

    @Override
    public void onPreRecreateCollection(PreCollectionRecreateEvent event) {
        collection(event);
    }

    /** The roles of a demo account are an element collection. */
    private void collection(AbstractCollectionEvent event) {
        Object owner = event.getAffectedOwnerOrNull();
        if (owner != null && active()) {
            check(owner, "change", READ_ONLY);
            if ("MyUserEntity".equals(owner.getClass().getSimpleName()) && isProtected(username(owner))) {
                refuse("change the roles of a demo account");
            }
        }
    }

    @SafeVarargs
    private static void check(Object entity, String what, Set<String>... sets) {
        if (entity == null || !active()) {
            return;
        }
        String type = entity.getClass().getSimpleName();
        for (Set<String> set : sets) {
            if (set.contains(type)) {
                refuse(what + " " + type);
            }
        }
    }

    private static boolean isDemoAccount(Object entity, Object[] state, String[] names) {
        if (entity == null || !active() || !"MyUserEntity".equals(entity.getClass().getSimpleName())) {
            return false;
        }
        for (int i = 0; i < names.length; i++) {
            if ("username".equals(names[i]) && state != null && isProtected(String.valueOf(state[i]))) {
                return true;
            }
        }
        return isProtected(username(entity));
    }

    /**
     * Karte 3095: schuetu's tournament apps get a token of their own when opened. root accepts a {@code ui:} token only on the
     * paths listed for it, never on /mcp or the REST API; the page where a visitor could name a token is blocked.
     */
    private static boolean isUiToken(Object entity) {
        return entity != null && "ApiToken".equals(entity.getClass().getSimpleName()) && text(entity, "getTokenName").startsWith("ui:");
    }

    private static boolean isProtected(String username) {
        return allAccounts || DEMO_ACCOUNTS.contains(username);
    }

    private static String username(Object user) {
        return text(user, "getUsername");
    }

    private static String text(Object entity, String getter) {
        try {
            return String.valueOf(entity.getClass().getMethod(getter).invoke(entity));
        } catch (ReflectiveOperationException e) {
            return "";
        }
    }

    static boolean active() {
        return enabled && RequestContextHolder.getRequestAttributes() != null;
    }

    private static void refuse(String what) {
        throw new DemoReadOnlyException(what);
    }

    /** Thrown when the demo refuses a write. The page shows {@link #KEY} and {@link #HINT} translated, plus the detail. */
    public static class DemoReadOnlyException extends RuntimeException {
        public static final String KEY = "In der öffentlichen Demo nicht möglich";
        public static final String HINT = "Die Demo wird jede Nacht zurückgesetzt. Lokal gestartet lässt sich alles ausprobieren.";
        public static final String HINT_RESET = "Die Demo wird jede Nacht zurückgesetzt.";
        private final String detail;

        public DemoReadOnlyException(String detail) {
            super(KEY + ": " + detail);
            this.detail = detail;
        }

        public String getDetail() {
            return detail;
        }
    }
}
