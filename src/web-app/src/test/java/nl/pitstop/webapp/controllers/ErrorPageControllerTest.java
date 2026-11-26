package nl.pitstop.webapp.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.RequestDispatcher;

/** MockMvc has no servlet error dispatch, so the error controller is called directly. */
class ErrorPageControllerTest {

    private final ErrorPageController controller = new ErrorPageController();

    @Test
    void error_UnhandledException_ShowsTheErrorViewWithStatus500() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 500);
        MockHttpServletResponse response = new MockHttpServletResponse();

        ModelAndView result = controller.error(request, response);

        assertThat(result.getViewName()).isEqualTo("error");
        assertThat(response.getStatus()).isEqualTo(500);
    }

    @Test
    void error_NotFound_KeepsTheStatusWithAnEmptyBody() {
        // An unknown URL gets an empty 404.
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 404);
        MockHttpServletResponse response = new MockHttpServletResponse();

        ModelAndView result = controller.error(request, response);

        assertThat(result).isNull();
        assertThat(response.getStatus()).isEqualTo(404);
    }

    @Test
    void error_WithoutStatus_IsTreatedAsAnInternalServerError() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ModelAndView result = controller.error(new MockHttpServletRequest(), response);

        assertThat(result.getViewName()).isEqualTo("error");
        assertThat(response.getStatus()).isEqualTo(500);
    }
}
