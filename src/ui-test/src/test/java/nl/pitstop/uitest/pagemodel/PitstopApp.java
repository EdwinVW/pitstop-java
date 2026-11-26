package nl.pitstop.uitest.pagemodel;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import java.net.URI;
import java.nio.file.Path;
import java.util.function.Function;
import nl.pitstop.uitest.TestConstants;
import nl.pitstop.uitest.pagemodel.pages.HomePage;
import nl.pitstop.uitest.pagemodel.pages.PitstopPage;

/**
 * Represents the Pitstop web-application.
 *
 * <p>{@link AutoCloseable}, so a test can use try-with-resources. Playwright for Java is synchronous.
 */
public class PitstopApp implements AutoCloseable {

    private boolean closed = false;
    private final Playwright playwright;
    private final Browser browser;
    private final Page page;
    private final URI startUrl;
    private final MainMenu menu;

    /**
     * Initialize a new Pitstop instance.
     *
     * @param testrunId  the unique test-run id. Known issue (Q70): it is not used.
     * @param startUrl   the URL to start.
     * @param playwright the Playwright instance.
     * @param browser    the Browser instance.
     * @param page       the Page instance.
     */
    private PitstopApp(String testrunId, URI startUrl, Playwright playwright, Browser browser, Page page) {
        this.playwright = playwright;
        this.browser = browser;
        this.page = page;
        this.startUrl = startUrl;
        this.menu = new MainMenu(this);
    }

    public MainMenu getMenu() {
        return menu;
    }

    public Page getPage() {
        return page;
    }

    /**
     * Creates a new Pitstop instance.
     *
     * <p>The browser channel and headless mode come from {@link TestConstants} (default: headless Chromium).
     *
     * @param testrunId the unique test-run id.
     * @param startUrl  the URL to start.
     * @return a new PitstopApp instance.
     */
    public static PitstopApp create(String testrunId, URI startUrl) {
        Playwright playwright = Playwright.create();
        BrowserType.LaunchOptions launchOptions = new BrowserType.LaunchOptions().setHeadless(TestConstants.HEADLESS);
        if (!TestConstants.BROWSER_CHANNEL.isBlank()) {
            launchOptions.setChannel(TestConstants.BROWSER_CHANNEL);
        }
        Browser browser = playwright.chromium().launch(launchOptions);
        Page page = browser.newPage();
        page.setViewportSize(1920, 1080);
        return new PitstopApp(testrunId, startUrl, playwright, browser, page);
    }

    /**
     * Open the Pitstop application.
     *
     * @return an initialized {@link HomePage} instance.
     */
    public HomePage start() {
        page.navigate(startUrl.toString());
        return createPage(HomePage::new);
    }

    /** Stop the WebApp instance and close the browser. */
    public void stop() {
        close();
    }

    /**
     * Take a screenshot and save it in the specified file.
     *
     * @param outputFilename the name of the file to output.
     */
    public void takeScreenshot(String outputFilename) {
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of(outputFilename)));
    }

    /**
     * Create a new Pitstop page.
     *
     * <p>The caller passes the page's constructor ({@code createPage(HomePage::new)}), which needs no reflection
     * and is checked by the compiler.
     *
     * @param pageConstructor the constructor of the page to create.
     */
    public <T extends PitstopPage> T createPage(Function<PitstopApp, T> pageConstructor) {
        return pageConstructor.apply(this);
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }

        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }

        closed = true;
    }
}
