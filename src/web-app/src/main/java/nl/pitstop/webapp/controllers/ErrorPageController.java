package nl.pitstop.webapp.controllers;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The error handling of the WebApp: the shared Error view (status 500) for an unhandled exception, e.g. a
 * Details page that renders a {@code null} customer or job. Other error statuses (an unknown URL → 404) have
 * an empty body.
 *
 * <p>Why not Spring Boot's own {@code BasicErrorController}: it chooses between an HTML page and a JSON body by
 * the request's {@code Accept} header. A browser gets the page, but any other client ({@code curl}, a health
 * probe) gets JSON, and when the failing view had already set {@code text/html}, that JSON cannot be written
 * and the body stays empty. This controller always renders the HTML page. Declaring an
 * {@link ErrorController} bean makes Boot leave out its own.
 */
@Controller
public class ErrorPageController implements ErrorController {

    @RequestMapping("/error")
    public ModelAndView error(HttpServletRequest request, HttpServletResponse response) {
        int status = statusOf(request);
        response.setStatus(status);
        if (status >= 500) {
            return new ModelAndView("error");
        }
        // null = "request handled": the status without a body.
        return null;
    }

    private static int statusOf(HttpServletRequest request) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        return status instanceof Integer code ? code : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
    }
}
