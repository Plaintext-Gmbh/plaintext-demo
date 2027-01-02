package ch.plaintext.demo.oauthmock;

import ch.plaintext.boot.plugins.jsf.oberflaeche.Oberflaeche;
import ch.plaintext.i18n.web.I18nEL;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Karte 3460: visitors only ever see the mock's sign-in page, so the instance's legal links must work from there. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = OAuthMockLinksBrowserTest.Beans.class, properties = {
        "plaintext.oberflaeche.links[0].text=Datenschutz", "plaintext.oberflaeche.links[0].url=/datenschutz",
        "plaintext.oberflaeche.links[1].text=Impressum", "plaintext.oberflaeche.links[1].url=/impressum"})
class OAuthMockLinksBrowserTest {

    private static final Map<String, String> ENGLISH = Map.of("Datenschutz", "Privacy", "Impressum", "Legal notice");

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @EnableConfigurationProperties
    @Import({OAuthMockPropertiesConfig.class, OAuthMockConfig.class, OAuthMockLoginController.class, Oberflaeche.class})
    static class Beans {
        @Bean
        PasswordEncoder passwordEncoder() {
            return PasswordEncoderFactories.createDelegatingPasswordEncoder();
        }

        @Bean
        TomcatServletWebServerFactory tomcat() {
            return new TomcatServletWebServerFactory(0);
        }

        @Bean
        DispatcherServlet dispatcherServlet() {
            return new DispatcherServlet();
        }

        @Bean
        I18nEL i18n() {
            I18nEL i18n = mock(I18nEL.class);
            when(i18n.t(anyString())).thenAnswer(a -> ENGLISH.getOrDefault(a.<String>getArgument(0), a.getArgument(0)));
            return i18n;
        }
    }

    @LocalServerPort
    int port;

    @Test
    void linksStehenInDerSpracheDerSeiteUnterDemFormularUndLassenSichAnklicken() {
        try (Playwright playwright = Playwright.create(); Browser browser = playwright.chromium().launch()) {
            Page page = browser.newPage();
            // nginx serves the two pages on the instance, not the application
            page.route("**/{datenschutz,impressum}", r -> r.fulfill(
                    new com.microsoft.playwright.Route.FulfillOptions().setContentType("text/html").setBody("<h1>ok</h1>")));
            for (var link : Map.of("Privacy", "/datenschutz", "Legal notice", "/impressum").entrySet()) {
                page.navigate("http://localhost:" + port + OAuthMockConfig.LOGIN);
                assertThat(page.locator("form ~ nav a")).hasText(new String[]{"Privacy", "Legal notice"});
                page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(link.getKey())).click();
                assertThat(page).hasURL("http://localhost:" + port + link.getValue());
                assertThat(page.locator("h1")).hasText("ok");
            }
        }
    }
}
