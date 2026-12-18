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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.filter.StartupStateFilter.Decision;
import fr.paris.lutece.portal.service.init.StartupState;
import fr.paris.lutece.portal.service.init.StartupStateTestUtils;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Tests of the 503 answers while the services are not started
 */
public class StartupStateFilterTest
{
    /** keeps the status and the headers (the mock does not) */
    private static class Response extends MockHttpServletResponse
    {
        private int _nStatus = HttpServletResponse.SC_OK;
        private final Map<String, String> _headers = new HashMap<>( );

        @Override
        public void setStatus( int sc )
        {
            _nStatus = sc;
        }

        @Override
        public int getStatus( )
        {
            return _nStatus;
        }

        @Override
        public void setHeader( String name, String value )
        {
            _headers.put( name, value );
        }

        @Override
        public String getHeader( String name )
        {
            return _headers.get( name );
        }
    }

    @Test
    public void testStartedPassesEverything( )
    {
        for ( String strPath : new String [ ] {
                "/jsp/site/Portal.jsp", "/jsp/admin/AdminMenu.jsp", "/rest/api/v1/x", "/servlet/plugins/x", "/css/page.css", "/"
        } )
        {
            assertEquals( Decision.PASS, StartupStateFilter.decide( StartupState.STARTED, strPath ) );
        }
    }

    @Test
    public void testStaticResourcesPass( )
    {
        for ( StartupState state : new StartupState [ ] {
                StartupState.STARTING, StartupState.FAILED
        } )
        {
            assertEquals( Decision.PASS, StartupStateFilter.decide( state, "/css/portal.css" ) );
            assertEquals( Decision.PASS, StartupStateFilter.decide( state, "/themes/default/js/main.JS" ) );
            assertEquals( Decision.PASS, StartupStateFilter.decide( state, "/images/logo.png" ) );
            assertEquals( Decision.PASS, StartupStateFilter.decide( state, "/favicon.ico" ) );
        }
    }

    @Test
    public void testOtherEntryPointsAreUnavailable( )
    {
        for ( StartupState state : new StartupState [ ] {
                StartupState.STARTING, StartupState.FAILED
        } )
        {
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/jsp/admin/AdminLogin.jsp" ) );
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/rest/healthcheck/api" ) );
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/servlet/plugins/lucene/search" ) );
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/image" ) );
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/jsp/site/upload" ) );
            // the portal pages too: rendering them reads the database (security headers, pages, templates)
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/jsp/site/Portal.jsp" ) );
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/" ) );
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "" ) );
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/index.jsp" ) );
            // the error pages (error dispatch)
            assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( state, "/jsp/site/Error500.jsp" ) );
        }
    }

    @Test
    public void testUnavailableWhileStarting( ) throws Exception
    {
        Response response = new Response( );
        StartupStateFilter.sendUnavailable( response, StartupState.STARTING );
        assertEquals( HttpServletResponse.SC_SERVICE_UNAVAILABLE, response.getStatus( ) );
        assertEquals( StartupStateFilter.RETRY_AFTER_SECONDS, response.getHeader( StartupStateFilter.HEADER_RETRY_AFTER ) );
    }

    @Test
    public void testUnavailableAfterFailure( ) throws Exception
    {
        Response response = new Response( );
        StartupStateFilter.sendUnavailable( response, StartupState.FAILED );
        assertEquals( HttpServletResponse.SC_SERVICE_UNAVAILABLE, response.getStatus( ) );
        assertEquals( StartupStateFilter.RETRY_AFTER_SECONDS, response.getHeader( StartupStateFilter.HEADER_RETRY_AFTER ) );
        assertEquals( "no-store", response.getHeader( "Cache-Control" ) );
        // generic answer: no cause
        assertEquals( "Service unavailable.", response.getContentAsString( ) );
    }

    @Test
    public void testFailedPortalNeverReachesTheChain( ) throws Exception
    {
        // LUT-36243 S2: the chain (PageSecurityHeaderFilter, the portal) reads the database: it must not be called
        for ( String strPath : new String [ ] {
                "/jsp/site/Portal.jsp", "/", "/jsp/site/Error500.jsp", "/jsp/admin/AdminLogin.jsp", "/rest/api"
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setServletPath( strPath );
            Response response = new Response( );
            AtomicBoolean chained = new AtomicBoolean( );
            StartupStateTestUtils.callInState( StartupState.FAILED, ( ) -> {
                new StartupStateFilter( ).doFilter( request, response, ( req, resp ) -> chained.set( true ) );
                return null;
            } );
            assertFalse( chained.get( ), strPath );
            assertEquals( HttpServletResponse.SC_SERVICE_UNAVAILABLE, response.getStatus( ), strPath );
            assertEquals( "no-store", response.getHeader( "Cache-Control" ), strPath );
            assertEquals( StartupStateFilter.RETRY_AFTER_SECONDS, response.getHeader( StartupStateFilter.HEADER_RETRY_AFTER ), strPath );
        }
    }

    @Test
    public void testStaticResourceReachesTheChainAfterFailure( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setServletPath( "/css/portal.css" );
        AtomicBoolean chained = new AtomicBoolean( );
        StartupStateTestUtils.callInState( StartupState.FAILED, ( ) -> {
            new StartupStateFilter( ).doFilter( request, new Response( ), ( req, resp ) -> chained.set( true ) );
            return null;
        } );
        assertTrue( chained.get( ) );
    }
}
