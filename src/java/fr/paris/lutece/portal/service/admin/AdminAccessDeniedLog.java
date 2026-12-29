/*
 * Copyright (c) 2002-2022, City of Paris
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
package fr.paris.lutece.portal.service.admin;

import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.business.user.AdminUser;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Writes in the log of lutece.security one line for a back office request refused (access denied): a refusal is not a server error. The
 * line gives the access code of the administrator, the requested path (without the query string, which may hold the token) and the kind of
 * refusal: an invalid security token and a missing right are not the same signal.
 */
public final class AdminAccessDeniedLog
{
    /** Message of the AccessDeniedException thrown by the back office beans on an invalid security token */
    public static final String MESSAGE_INVALID_TOKEN = "Invalid security token";
    static final String KIND_INVALID_TOKEN = "invalid security token";
    static final String KIND_ACCESS_DENIED = "access denied";

    private static final Logger LOGGER = LogManager.getLogger( );

    private AdminAccessDeniedLog( )
    {
    }

    /**
     * Logs a refused back office request in the form of {@link SecurityRefusalLog}; at debug, a second line gives the class and the place of the refusal. Its
     * message is not written, it may hold what identifies a person.
     *
     * @param request
     *            the request (forwarded to the error page)
     * @param refusal
     *            the refusal
     */
    public static void log( HttpServletRequest request, Throwable refusal )
    {
        AdminUser user = AdminAuthenticationService.getInstance( ).getRegisteredUser( request );
        boolean bToken = KIND_INVALID_TOKEN.equals( kind( refusal ) );
        SecurityRefusalLog.log( bToken ? SecurityRefusalLog.EVENT_TOKEN_REFUSED : SecurityRefusalLog.EVENT_ACCESS_DENIED,
                bToken ? SecurityRefusalLog.REASON_INVALID_TOKEN : SecurityRefusalLog.REASON_NOT_ALLOWED, ( user != null ) ? user.getAccessCode( ) : null, request,
                getRequestedPath( request ) );
        LOGGER.debug( "Back office {} request refused: {}", ( ) -> request.getMethod( ), ( ) -> ( refusal != null ) ? RepeatedErrorLog.describe( refusal ) : null );
    }

    /**
     * @param refusal
     *            the refusal
     * @return the kind of refusal: invalid security token or access denied
     */
    static String kind( Throwable refusal )
    {
        if ( ( refusal instanceof AdminTokenAccessDeniedException )
                || ( ( refusal != null ) && MESSAGE_INVALID_TOKEN.equals( refusal.getMessage( ) ) ) )
        {
            return KIND_INVALID_TOKEN;
        }

        return KIND_ACCESS_DENIED;
    }

    /**
     * @param request
     *            the request forwarded to the error page
     * @return the path first requested, without the query string
     */
    static String getRequestedPath( HttpServletRequest request )
    {
        for ( String strAttribute : new String [ ] {
                RequestDispatcher.ERROR_REQUEST_URI, RequestDispatcher.FORWARD_REQUEST_URI
        } )
        {
            Object path = request.getAttribute( strAttribute );

            if ( path != null )
            {
                return path.toString( );
            }
        }

        return request.getRequestURI( );
    }
}
