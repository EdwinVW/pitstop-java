package nl.pitstop.uitest.pagemodel.pages;

import com.microsoft.playwright.ElementHandle;
import com.microsoft.playwright.Page;
import nl.pitstop.uitest.pagemodel.PitstopApp;

/**
 * Base class for all the pages.
 *
 * <p>The page objects use Playwright's selector-based {@code Page} methods ({@code click}, {@code fill},
 * {@code querySelector}) instead of locators: {@code click} on a selector that
 * matches several elements clicks the first one, where a locator would fail on the ambiguity.
 */
public class PitstopPage {

    private final String title;
    private final PitstopApp pitstop;

    /**
     * Initialize a new PitstopPage instance.
     *
     * @param title   the title on the page. This is the text shown as standard title on the page (not the
     *                browser window-title!).
     * @param pitstop the WebApp instance used for the test.
     */
    public PitstopPage(String title, PitstopApp pitstop) {
        this.title = title;
        this.pitstop = pitstop;
    }

    public String getTitle() {
        return title;
    }

    public PitstopApp getPitstop() {
        return pitstop;
    }

    public Page getPage() {
        return pitstop.getPage();
    }

    /** Indication whether the page with the title of the page is shown. */
    public boolean isActive() {
        ElementHandle header = getPage().querySelector("#PageTitle");
        if (header == null) {
            return false;
        }
        String text = header.textContent();
        return title.equals(text);
    }

    /** Gets the current page with the title of the page being shown. */
    public ActivePageTitle getActivePageTitle() {
        ElementHandle header = getPage().querySelector("#PageTitle");
        String pageTitle = header != null ? header.textContent() : "";
        return new ActivePageTitle(this, pageTitle);
    }

    /** A page together with its title. */
    public record ActivePageTitle(PitstopPage page, String pageTitle) {
    }
}
