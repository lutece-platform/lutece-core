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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.filter.StartupStateFilter.Decision;
import fr.paris.lutece.portal.service.init.StartupState;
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
    public void testFailedPortalShowsTheFailurePage( )
    {
        assertEquals( Decision.FAILURE_PAGE, StartupStateFilter.decide( StartupState.FAILED, "/jsp/site/Portal.jsp" ) );
        assertEquals( Decision.FAILURE_PAGE, StartupStateFilter.decide( StartupState.FAILED, "/" ) );
        assertEquals( Decision.FAILURE_PAGE, StartupStateFilter.decide( StartupState.FAILED, "/index.jsp" ) );
        assertEquals( Decision.FAILURE_PAGE, StartupStateFilter.decide( StartupState.FAILED, "" ) );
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
        }
        // during the startup, the portal cannot show the failure page yet
        assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( StartupState.STARTING, "/jsp/site/Portal.jsp" ) );
        assertEquals( Decision.UNAVAILABLE, StartupStateFilter.decide( StartupState.STARTING, "/" ) );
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
        assertNull( response.getHeader( StartupStateFilter.HEADER_RETRY_AFTER ) );
        // generic answer: no cause
        assertTrue( response.getContentAsString( ).startsWith( "Service unavailable" ) );
    }
}
