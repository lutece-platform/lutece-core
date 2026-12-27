/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.portal.web.upload;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.List;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import fr.paris.lutece.util.http.SecurityUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponseWrapper;

/**
 * DosGuardFilter: large requests from one client within the minimum interval (default 10240 bytes, 2000 ms)
 */
public class DosGuardFilterTest extends LuteceTestCase
{
    private DosGuardFilter _filter;

    /**
     * A response that keeps the status sent as an error
     */
    private static final class ErrorResponse extends HttpServletResponseWrapper
    {
        private int _nError;

        ErrorResponse( )
        {
            super( new MockHttpServletResponse( ) );
        }

        @Override
        public void sendError( int nStatus ) throws IOException
        {
            _nError = nStatus;
        }

        @Override
        public void sendError( int nStatus, String strMessage ) throws IOException
        {
            _nError = nStatus;
        }
    }

    @BeforeEach
    protected void createFilter( ) throws ServletException
    {
        _filter = new DosGuardFilter( );
        _filter.init( null );
    }

    private static String randomIp( )
    {
        SecureRandom random = new SecureRandom( );
        return "10." + random.nextInt( 256 ) + "." + random.nextInt( 256 ) + "." + random.nextInt( 256 );
    }

    private static MockHttpServletRequest upload( String strRemoteAddr, boolean bChunked )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setRemoteAddr( strRemoteAddr );
        if ( bChunked )
        {
            request.addHeader( "Transfer-Encoding", "chunked" );
        }
        else
        {
            request.setContent( new byte [ 11000] );
        }
        return request;
    }

    private int pass( MockHttpServletRequest request ) throws IOException, ServletException
    {
        boolean [ ] chained = {
                false
        };
        ErrorResponse response = new ErrorResponse( );
        _filter.doFilter( request, response, ( req, resp ) -> chained [0] = true );
        return chained [0] ? 0 : response._nError;
    }

    /**
     * A second large request from the same client within the interval gets 429 (not an error 500)
     */
    @Test
    public void testSecondLargeRequestRefusedWith429( ) throws IOException, ServletException
    {
        String strIp = randomIp( );
        assertEquals( 0, pass( upload( strIp, false ) ), "first request" );
        assertEquals( 429, pass( upload( strIp, false ) ), "second request within the interval" );
        assertEquals( 0, pass( upload( randomIp( ), false ) ), "another client" );
    }

    /**
     * The refusals of a flood are written on the security logger, at most one line per minute
     */
    @Test
    public void testRefusalsDoNotFillTheLogs( ) throws IOException, ServletException
    {
        String strIp = randomIp( );

        try ( LogCapture log = new LogCapture( "lutece.security" ) )
        {
            for ( int i = 0; i < 5; i++ )
            {
                pass( upload( strIp, false ) );
            }

            assertEquals( List.of( "DOS Guard: 1 large request(s) refused since the last message, the last one from " + SecurityUtil.logForgingProtect( strIp ) ), log.messages( Level.WARN ) );
        }
    }

    /**
     * A request forwarded (root URL to Portal.jsp) passes the filter twice but is counted once
     */
    @Test
    public void testForwardedRequestCountedOnce( ) throws IOException, ServletException
    {
        MockHttpServletRequest request = upload( randomIp( ), false );
        assertEquals( 0, pass( request ), "request" );
        assertEquals( 0, pass( request ), "forward of the same request" );
    }

    /**
     * A request without length (chunked transfer) is counted as a large one
     */
    @Test
    public void testChunkedRequestsCounted( ) throws IOException, ServletException
    {
        String strIp = randomIp( );
        assertEquals( 0, pass( upload( strIp, true ) ), "first request" );
        assertEquals( 429, pass( upload( strIp, true ) ), "second chunked request within the interval" );
    }

    /**
     * Behind a declared proxy, the clients are told apart by their real address (X-Forwarded-For from the proxy)
     */
    @Test
    public void testClientsBehindATrustedProxyAreToldApart( ) throws IOException, ServletException
    {
        String strProxy = randomIp( );
        System.setProperty( "lutece.security.trustedProxies", strProxy );
        try
        {
            MockHttpServletRequest first = upload( strProxy, false );
            first.addHeader( "X-Forwarded-For", "192.0.2.10" );
            MockHttpServletRequest second = upload( strProxy, false );
            second.addHeader( "X-Forwarded-For", "192.0.2.11" );
            assertEquals( 0, pass( first ), "first client" );
            assertEquals( 0, pass( second ), "second client behind the same proxy" );
        }
        finally
        {
            System.clearProperty( "lutece.security.trustedProxies" );
        }
    }
}
