package nl.pitstop.webapp.controllers;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The home and about pages, and the shared error page.
 *
 * <p>Routes: the home page is served on {@code /}, {@code /home} and {@code /home/index}. Spring matches paths
 * case-sensitively, so the routes are lowercase, and the links in the pages are generated in lowercase.
 */
@Controller
public class HomeController {

    private final String version;

    public HomeController(@Value("${pitstop.version}") String version) {
        this.version = version;
    }

    @GetMapping({"/", "/home", "/home/index"})
    public String index(Model model) {
        model.addAttribute("version", version);
        return "home/index";
    }

    @GetMapping("/home/about")
    public String about(Model model) {
        model.addAttribute("version", version);
        return "home/about";
    }

    @GetMapping("/home/error")
    public String error() {
        return "error";
    }
}
