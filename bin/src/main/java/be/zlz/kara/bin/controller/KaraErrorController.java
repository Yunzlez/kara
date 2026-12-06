package be.zlz.kara.bin.controller;

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class KaraErrorController implements ErrorController {

    private static final Logger logger = LoggerFactory.getLogger(KaraErrorController.class);

    // Not restricted to GET: the container forwards errors with the method of the failed request (e.g. a PUT that threw)
    @RequestMapping("/error")
    public String errorPage(HttpServletRequest request, HttpServletResponse response, Model model){
        Object statusAttribute = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        Object pathAttribute = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        Object exceptionAttribute = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
        Exception ex = exceptionAttribute instanceof Exception ? (Exception) exceptionAttribute : null;

        int status;
        if (statusAttribute == null) {
            // /error requested directly, not as the result of an error: there is nothing here
            status = HttpStatus.NOT_FOUND.value();
            response.setStatus(status);
        } else {
            status = Integer.parseInt(statusAttribute.toString());
        }
        String path = pathAttribute == null ? request.getRequestURI() : pathAttribute.toString();

        model.addAttribute("notfound", status == HttpStatus.NOT_FOUND.value());
        model.addAttribute("path", path);
        if (ex != null) {
            model.addAttribute("message", ex.getMessage());
            model.addAttribute("stacktrace", ExceptionUtils.getStackTrace(ex));
            logger.error("Exception caught", ex);
        }

        return "kara-error";
    }

    public String getErrorPath() {
        return "/error";
    }
}
