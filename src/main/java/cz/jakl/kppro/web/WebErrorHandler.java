package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.DomainException;
import cz.jakl.kppro.domain.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.ModelAndView;

/**
 * Převod doménových chyb na odpověď (README 3.1). Operace s formulářem chyby zachytávají samy
 * a vrací hlášku přes redirect; sem dopadnou ostatní (např. neexistující id v URL).
 */
@ControllerAdvice
public class WebErrorHandler {

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView notFound(NotFoundException e) {
        return page(e.getMessage());
    }

    @ExceptionHandler(DomainException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView domain(DomainException e) {
        return page(e.getMessage());
    }

    private static ModelAndView page(String message) {
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("message", message);
        return mav;
    }
}
