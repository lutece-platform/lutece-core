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
package fr.paris.lutece.portal.service.filter;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

import fr.paris.lutece.portal.service.init.AppInit;
import fr.paris.lutece.portal.service.init.StartupState;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Answers 503 (Service Unavailable) while the Lutece services are not started: during the startup (with a Retry-After header), and after a
 * failed startup. The portal page then shows the generic startup failure page with the 503 status; the other dynamic resources (back
 * office, REST, servlets) get a short 503 answer. The static resources (styles, scripts, images, fonts) are served, the failure page uses
 * them. Once the services are started, the filter does nothing.
 */
public class StartupStateFilter implements Filter
{
    /** The delay (seconds) given in the Retry-After header during the startup */
    static final String RETRY_AFTER_SECONDS = "10";
    static final String HEADER_RETRY_AFTER = "Retry-After";
    private static final String PATH_PORTAL = "/jsp/site/Portal.jsp";
    private static final Set<String> ROOT_PATHS = Set.of( "", "/", "/index.jsp", "/index.html" );
    private static final Set<String> STATIC_EXTENSIONS = Set.of( "css", "js", "map", "png", "jpg", "jpeg", "gif", "svg", "ico", "webp", "woff",
            "woff2", "ttf", "eot", "otf" );
    private static final String MESSAGE_STARTING = "Service unavailable: the application is starting.";
    private static final String MESSAGE_FAILED = "Service unavailable.";

    /**
     * What the filter does with a request
     */
    enum Decision
    {
        /** the request goes on, unchanged */
        PASS,
        /** the request goes on to the portal, which shows the startup failure page, with the status 503 */
        FAILURE_PAGE,
        /** the filter answers 503 */
        UNAVAILABLE
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void doFilter( ServletRequest request, ServletResponse response, FilterChain chain ) throws IOException, ServletException
    {
        StartupState state = AppInit.getStartupState( );
        if ( state == StartupState.STARTED || !( request instanceof HttpServletRequest ) || !( response instanceof HttpServletResponse ) )
        {
            chain.doFilter( request, response );
            return;
        }
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        switch( decide( state, getPath( httpRequest ) ) )
        {
            case PASS:
                chain.doFilter( request, response );
                break;
            case FAILURE_PAGE:
                httpResponse.setStatus( HttpServletResponse.SC_SERVICE_UNAVAILABLE );
                httpResponse.setHeader( "Cache-Control", "no-store" );
                chain.doFilter( request, response );
                break;
            default:
                sendUnavailable( httpResponse, state );
                break;
        }
    }

    /**
     * Decides what to do with a request while the services are not started
     *
     * @param state
     *            the startup state
     * @param strPath
     *            the path of the request in the webapp (servlet path and path info)
     * @return the decision
     */
    static Decision decide( StartupState state, String strPath )
    {
        if ( state == StartupState.STARTED || isStaticResource( strPath ) )
        {
            return Decision.PASS;
        }
        if ( state == StartupState.FAILED && isPortal( strPath ) )
        {
            return Decision.FAILURE_PAGE;
        }
        return Decision.UNAVAILABLE;
    }

    /**
     * Answers 503 with a short text, and Retry-After during the startup
     *
     * @param response
     *            the response
     * @param state
     *            the startup state
     * @throws IOException
     *             if the answer could not be written
     */
    static void sendUnavailable( HttpServletResponse response, StartupState state ) throws IOException
    {
        response.setStatus( HttpServletResponse.SC_SERVICE_UNAVAILABLE );
        response.setHeader( "Cache-Control", "no-store" );
        if ( state == StartupState.STARTING )
        {
            response.setHeader( HEADER_RETRY_AFTER, RETRY_AFTER_SECONDS );
        }
        response.setContentType( "text/plain;charset=UTF-8" );
        response.getWriter( ).print( ( state == StartupState.STARTING ) ? MESSAGE_STARTING : MESSAGE_FAILED );
    }

    /**
     * @param request
     *            the request
     * @return the path of the request in the webapp
     */
    private static String getPath( HttpServletRequest request )
    {
        String strServletPath = request.getServletPath( );
        String strPathInfo = request.getPathInfo( );
        return ( ( strServletPath != null ) ? strServletPath : "" ) + ( ( strPathInfo != null ) ? strPathInfo : "" );
    }

    /**
     * @param strPath
     *            a path
     * @return true for the portal page or the root of the webapp (which forwards to the portal page)
     */
    private static boolean isPortal( String strPath )
    {
        return PATH_PORTAL.equals( strPath ) || ROOT_PATHS.contains( strPath );
    }

    /**
     * @param strPath
     *            a path
     * @return true for a static resource (by its extension)
     */
    private static boolean isStaticResource( String strPath )
    {
        int nSlash = strPath.lastIndexOf( '/' );
        int nDot = strPath.lastIndexOf( '.' );
        if ( nDot <= nSlash || nDot == strPath.length( ) - 1 )
        {
            return false;
        }
        return STATIC_EXTENSIONS.contains( strPath.substring( nDot + 1 ).toLowerCase( Locale.ROOT ) );
    }
}
