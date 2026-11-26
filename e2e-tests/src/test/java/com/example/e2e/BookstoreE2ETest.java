
package com.example.e2e;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.RequestOptions;
import org.junit.jupiter.api.*;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookstoreE2ETest {

    private static final String ORDER_URL =
            "http://localhost:8081";

    private static final String CATALOG_URL =
            "http://localhost:8080";

    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private Page page;
    private APIRequestContext api;

    private long isbn1;
    private long isbn2;

    private String title1;
    private String title2;
    private String searchTerm;

    private boolean book1Created;
    private boolean book2Created;

    @BeforeEach
    void setUp() {

        // Unique search keyword for this test execution
        searchTerm = "e2e" +
                UUID.randomUUID().toString()
                        .replace("-", "")
                        .substring(0, 8);

        // Unique ISBN values for test books
        isbn1 = ThreadLocalRandom.current().nextLong(
                9000000000000L, 9999999999998L);
        isbn2 = isbn1 + 1;

        title1 = "Playwright Test Book Alpha " + searchTerm;
        title2 = "Playwright Test Book Beta " + searchTerm;

        // Initialize Playwright
        playwright = Playwright.create();

        // Create an API client for test data setup
        api = playwright.request().newContext(
                new APIRequest.NewContextOptions()
                        .setBaseURL(CATALOG_URL)
        );

        // Create two books in the Catalog database
        createTestBook(isbn1, title1);
        book1Created = true;

        createTestBook(isbn2, title2);
        book2Created = true;

        // Start a real browser
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions()
                        .setHeadless(true)
        );

        // Fresh session for each test
        context = browser.newContext();
        page = context.newPage();
    }

    private void createTestBook(long isbn, String title) {

        APIResponse response = api.post(
                "/books",
                RequestOptions.create().setData(
                        Map.of(
                                "isbn", isbn,
                                "title", title,
                                "author", "E2E Test Author",
                                "description", "Playwright test book"
                        )
                )
        );

        assertTrue(response.ok(),
                "Failed to create test book: " + response.status());
    }

    @Test
    void userCanSearchBooksAndAddOneToCart() {

        // 1. Open the Order application
        page.navigate(ORDER_URL + "/");

        // Root URL should redirect to /catalog
        assertThat(page).hasURL(ORDER_URL + "/catalog");

        // 2. Enter a search term
        page.getByPlaceholder("Search for books")
                .fill(searchTerm);

        // 3. Click Search
        page.getByRole(AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName("Search"))
                .click();

        // 4. Verify expected search results
        Locator resultRows = page.locator("table tbody tr");

        assertThat(resultRows).hasCount(2);

        Locator firstBookRow = resultRows.filter(
                new Locator.FilterOptions().setHasText(title1));

        Locator secondBookRow = resultRows.filter(
                new Locator.FilterOptions().setHasText(title2));

        assertThat(firstBookRow).hasCount(1);
        assertThat(secondBookRow).hasCount(1);

        assertThat(firstBookRow)
                .containsText(String.valueOf(isbn1));

        assertThat(secondBookRow)
                .containsText(String.valueOf(isbn2));

        // 5. Add the first book to the shopping cart
        firstBookRow.getByRole(AriaRole.BUTTON,
                        new Locator.GetByRoleOptions()
                                .setName("Add to Cart"))
                .click();

        // 6. Verify navigation to the cart
        assertThat(page).hasURL(Pattern.compile(
                "^" + ORDER_URL + "/cart(?:;jsessionid=[^/?#;]+)?$"));

        // Verify selected book is in the cart
        Locator cartRow = page.locator("table tbody tr")
                .filter(new Locator.FilterOptions()
                        .setHasText(title1));

        assertThat(cartRow).hasCount(1);
        assertThat(cartRow)
                .containsText(String.valueOf(isbn1));

        // Verify quantity is one
        assertThat(cartRow.locator("td:nth-child(4)"))
                .hasText("1");

        // Verify only one distinct book was added
        assertThat(page.locator("table tbody tr"))
                .hasCount(1);
    }

    @AfterEach
    void tearDown() {

        try {
            // Remove only the books created for this test
            if (api != null) {
                if (book1Created) {
                    api.delete("/books/" + isbn1);
                }
                if (book2Created) {
                    api.delete("/books/" + isbn2);
                }
            }
        } finally {
            if (context != null) context.close();
            if (browser != null) browser.close();
            if (api != null) api.dispose();
            if (playwright != null) playwright.close();
        }
    }
}
