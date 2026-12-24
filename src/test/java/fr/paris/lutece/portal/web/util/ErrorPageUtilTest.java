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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.util.ErrorLogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;

/**
 * Tests of ErrorPageUtil
 */
public class ErrorPageUtilTest extends LuteceTestCase
{
    /**
     * Like the error report of Open Liberty: a ServletException whose stack trace is the one of its root cause, or null without root cause
     */
    private static final class ServerErrorReport extends ServletException
    {
        private static final long serialVersionUID = 1L;

        ServerErrorReport( String strMessage )
        {
            super( strMessage );
        }

        ServerErrorReport( Throwable rootCause )
        {
            super( rootCause );
        }

        @Override
        public StackTraceElement [ ] getStackTrace( )
        {
            Throwable rootCause = getRootCause( );

            return ( rootCause != null ) ? rootCause.getStackTrace( ) : null;
        }
    }

    /**
     * An error sent without exception: one error with the status, the message and the uri, without throwable
     */
    @Test
    public void testReportWithoutException( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setAttribute( RequestDispatcher.ERROR_STATUS_CODE, 500 );
        request.setAttribute( RequestDispatcher.ERROR_MESSAGE, "junit-send-error" );
        request.setAttribute( RequestDispatcher.ERROR_REQUEST_URI, "/junit/uri" );

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            assertNull( ErrorPageUtil.logError( request, new ServerErrorReport( "junit-report" ) ) );

            assertEquals( 1, capture.getErrors( ).size( ), "one error logged: " + capture.getErrors( ) );
            assertTrue( capture.getErrors( ).get( 0 ).contains( "junit-send-error" ), capture.getErrors( ).get( 0 ) );
            assertTrue( capture.getErrors( ).get( 0 ).contains( "/junit/uri" ), capture.getErrors( ).get( 0 ) );
            assertNull( capture.getThrowns( ).get( 0 ) );
        }
    }

    /**
     * The report of the server wraps the exception of the application: this exception is logged, with its stack trace
     */
    @Test
    public void testReportWithRootCause( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        IllegalStateException exception = new IllegalStateException( "junit-root-cause" );

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            assertSame( exception, ErrorPageUtil.logError( request, new ServerErrorReport( new ServletException( exception ) ) ) );

            assertEquals( 1, capture.getErrors( ).size( ), "one error logged: " + capture.getErrors( ) );
            assertSame( exception, capture.getThrowns( ).get( 0 ) );
        }
    }

    /**
     * The exception unwrapped by the container comes first
     */
    @Test
    public void testExceptionOfTheContainer( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        IllegalArgumentException exception = new IllegalArgumentException( "junit-container" );
        request.setAttribute( RequestDispatcher.ERROR_EXCEPTION, exception );

        assertSame( exception, ErrorPageUtil.getApplicationException( request, new ServerErrorReport( "junit-report" ) ) );
    }

    /**
     * A cause without stack trace: the classes and messages are logged, the logger never gets the throwable
     */
    @Test
    public void testCauseWithoutStackTrace( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Exception cause = new IllegalStateException( "junit-null-trace" )
        {
            private static final long serialVersionUID = 1L;

            @Override
            public StackTraceElement [ ] getStackTrace( )
            {
                return null;
            }
        };
        RuntimeException exception = new RuntimeException( "junit-outer", cause );

        assertTrue( !ErrorPageUtil.hasStackTraces( exception ) );

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            assertSame( exception, ErrorPageUtil.logError( request, exception ) );

            assertEquals( 1, capture.getErrors( ).size( ), "one error logged: " + capture.getErrors( ) );
            assertTrue( capture.getErrors( ).get( 0 ).contains( "junit-outer" ), capture.getErrors( ).get( 0 ) );
            assertTrue( capture.getErrors( ).get( 0 ).contains( "junit-null-trace" ), capture.getErrors( ).get( 0 ) );
            assertNull( capture.getThrowns( ).get( 0 ) );
        }
    }

    /**
     * No exception at all
     */
    @Test
    public void testNoException( )
    {
        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            assertNull( ErrorPageUtil.logError( new MockHttpServletRequest( ), null ) );
            assertEquals( 1, capture.getErrors( ).size( ) );
            assertNull( capture.getThrowns( ).get( 0 ) );
        }
    }
}
