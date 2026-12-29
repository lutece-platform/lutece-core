/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.portal.web.util;

import fr.paris.lutece.portal.util.mvc.utils.ResponseNotWrittenException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.http.SecurityUtil;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Finds and logs the error of the application shown by an error page.
 * <p>
 * The exception a JSP error page receives is not always the one of the application: Open Liberty gives the error report of the server
 * (WebAppErrorReport), a ServletException whose stack trace is the one of its root cause, or null when there is none (an error sent with
 * sendError). A throwable whose stack trace is null makes the layout of log4j fail, and the log event is lost with its message.
 * </p>
 */
public final class ErrorPageUtil
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final int MAX_DEPTH = 20;

    /**
     * Private constructor
     */
    private ErrorPageUtil( )
    {
    }

    /**
     * Returns the exception of the application behind an error page: the exception unwrapped by the container (attribute
     * jakarta.servlet.error.exception), else the exception of the page unwrapped from its ServletException.
     *
     * @param request
     *            the request of the error page
     * @param pageException
     *            the exception of the JSP error page, may be null
     * @return the exception of the application, or null when the error has none (an error sent with sendError)
     */
    public static Throwable getApplicationException( HttpServletRequest request, Throwable pageException )
    {
        Object error = ( request != null ) ? request.getAttribute( RequestDispatcher.ERROR_EXCEPTION ) : null;
        Throwable throwable = ( error instanceof Throwable ) ? (Throwable) error : pageException;
        int nDepth = 0;

        while ( throwable instanceof ServletException && nDepth++ < MAX_DEPTH )
        {
            Throwable rootCause = ( (ServletException) throwable ).getRootCause( );

            if ( rootCause == null || rootCause == throwable )
            {
                break;
            }

            throwable = rootCause;
        }

        if ( throwable instanceof ServletException && ( (ServletException) throwable ).getRootCause( ) == null && throwable.getStackTrace( ) == null )
        {
            // the error report of the server for an error without exception
            return null;
        }

        return throwable;
    }

    /**
     * Logs the error of an error page once, in lutece.application, without ever passing to the logger a throwable that it cannot format.
     *
     * @param request
     *            the request of the error page
     * @param pageException
     *            the exception of the JSP error page, may be null
     * @return the exception of the application that was logged, or null when the error has none
     */
    public static Throwable logError( HttpServletRequest request, Throwable pageException )
    {
        Throwable exception = getApplicationException( request, pageException );

        if ( exception == null )
        {
            Object status = ( request != null ) ? request.getAttribute( RequestDispatcher.ERROR_STATUS_CODE ) : null;
            Object message = ( request != null ) ? request.getAttribute( RequestDispatcher.ERROR_MESSAGE ) : null;

            if ( message == null && pageException != null )
            {
                message = pageException.getMessage( );
            }

            LOGGER.error( "Error 500 : No exception provided, status {}, message {}, uri {}", status,
                    SecurityUtil.logForgingProtect( String.valueOf( message ) ), getRequestUri( request ) );
        }
        else if ( exception instanceof ResponseNotWrittenException )
        {
            LOGGER.debug( "The answer of the uri {} could not be written", getRequestUri( request ) );
        }
        else if ( exception instanceof AppException )
        {
            // AppException logs itself with its stack trace in its constructor: this line gives the address
            LOGGER.error( "Error 500 : {}, uri {} (see the critical AppException above)", describe( exception ), getRequestUri( request ) );
        }
        else if ( !hasStackTraces( exception ) )
        {
            LOGGER.error( "Error 500 : {}, uri {} (stack trace not available)", describe( exception ), getRequestUri( request ) );
        }
        else
        {
            LOGGER.error( "Error 500", exception );
        }

        return exception;
    }

    /**
     * Tells whether a throwable, its causes and its suppressed throwables all have a stack trace
     *
     * @param throwable
     *            the throwable
     * @return true if the logger can format it
     */
    public static boolean hasStackTraces( Throwable throwable )
    {
        return hasStackTraces( throwable, Collections.newSetFromMap( new IdentityHashMap<>( ) ) );
    }

    private static boolean hasStackTraces( Throwable throwable, Set<Throwable> visited )
    {
        if ( throwable == null || !visited.add( throwable ) || visited.size( ) > MAX_DEPTH )
        {
            return true;
        }

        if ( throwable.getStackTrace( ) == null )
        {
            return false;
        }

        for ( Throwable suppressed : throwable.getSuppressed( ) )
        {
            if ( !hasStackTraces( suppressed, visited ) )
            {
                return false;
            }
        }

        return hasStackTraces( throwable.getCause( ), visited );
    }

    /**
     * Describes a throwable and its causes by their classes and messages
     */
    private static String describe( Throwable throwable )
    {
        StringBuilder sb = new StringBuilder( );
        Set<Throwable> visited = Collections.newSetFromMap( new IdentityHashMap<>( ) );
        Throwable current = throwable;

        while ( current != null && visited.add( current ) && visited.size( ) <= MAX_DEPTH )
        {
            if ( sb.length( ) > 0 )
            {
                sb.append( " ; caused by " );
            }

            sb.append( current.getClass( ).getName( ) ).append( ": " ).append( current.getMessage( ) );
            current = current.getCause( );
        }

        return SecurityUtil.logForgingProtect( sb.toString( ) );
    }

    private static String getRequestUri( HttpServletRequest request )
    {
        Object uri = ( request != null ) ? request.getAttribute( RequestDispatcher.ERROR_REQUEST_URI ) : null;

        return SecurityUtil.logForgingProtect( String.valueOf( uri ) );
    }
}
