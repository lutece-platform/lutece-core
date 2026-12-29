package fr.paris.lutece.portal.util.mvc.binding;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.inject.Disposes;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;

/**
 * This class manages the lifecycle of BindingResultImpl. Especially it observes the
 * disposal of the current instance so it can warn the user about unconsumed errors.
 *
 */
@RequestScoped
public class BindingResultManager {

    private static final Logger _logger = MVCUtils.getLogger( );
    private static final RepeatedErrorLog UNCONSUMED_ERRORS = new RepeatedErrorLog( _logger );

    @Inject
    private HttpServletRequest request;

    @Produces
    @RequestScoped
    public BindingResultImpl createBindingResult() {
    	_logger.trace("Creating a new BindingResult for the request: " + request.getRequestURI());
        return new BindingResultImpl();
    }

    public void destroyBindingResult(@Disposes BindingResultImpl bindingResult) {

        if (bindingResult.hasUnconsumedErrors()) {

            // the repeated ones are counted by method: a visitor can cause them at will
            Object failed = request.getAttribute( ServletParameterBinder.ATTRIBUTE_FAILED_BINDING );
            String strMethod = failed == null ? "validation of the parameters" : failed.toString( );
            _logger.debug( "The request [{}] produced binding or validation errors but BindingResult was not consumed.", request.getRequestURI( ) );
            // counted by method: the list of the parameters that follows its name depends on the visitor
            UNCONSUMED_ERRORS.warnWithoutException( failed == null ? strMethod : strMethod.split( "[^A-Za-z0-9_.$#]", 2 ) [0], "A request produced binding or validation errors but BindingResult was not consumed (" + strMethod
                    + "): the method has run with default values. This usually means that you forgot to check BindingResult for errors." );

        }


    }

}
