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
import java.nio.charset.StandardCharsets;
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
 * Answers 503 (Service Unavailable) while the Lutece services are not started: during the startup, and after a failed startup. Every dynamic
 * resource (portal pages, back office, REST, servlets, error pages) gets the short 503 answer of the filter, with Retry-After and Cache-Control
 * no-store: the rest of the chain is never called, so nothing reads the database or uses the template engine, and the cause of a failure is
 * never shown (it is in the log). The static resources (styles, scripts, images, fonts) are served. Once the services are started, the filter
 * does nothing. It must be the first filter of the chain for the REQUEST, FORWARD and ERROR dispatches (web.xml): an include only happens in a
 * request the filter let through.
 */
public class StartupStateFilter implements Filter
{
    /** The delay (seconds) given in the Retry-After header */
    static final String RETRY_AFTER_SECONDS = "10";
    static final String HEADER_RETRY_AFTER = "Retry-After";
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
        return Decision.UNAVAILABLE;
    }

    /**
     * Answers 503 with a short fixed text, Retry-After and Cache-Control no-store. On an error dispatch, what the failed request may have written
     * is discarded.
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
        if ( !response.isCommitted( ) )
        {
            response.resetBuffer( );
        }
        response.setStatus( HttpServletResponse.SC_SERVICE_UNAVAILABLE );
        response.setHeader( "Cache-Control", "no-store" );
        response.setHeader( HEADER_RETRY_AFTER, RETRY_AFTER_SECONDS );
        response.setContentType( "text/plain;charset=UTF-8" );
        String strMessage = ( state == StartupState.STARTING ) ? MESSAGE_STARTING : MESSAGE_FAILED;
        try
        {
            response.getWriter( ).print( strMessage );
        }
        catch( IllegalStateException e )
        {
            // the output stream is already used (error dispatch)
            response.getOutputStream( ).write( strMessage.getBytes( StandardCharsets.UTF_8 ) );
        }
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
