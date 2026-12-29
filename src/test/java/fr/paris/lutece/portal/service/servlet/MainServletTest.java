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
package fr.paris.lutece.portal.service.servlet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Failure of the servlet of a plugin
 */
public class MainServletTest
{
    /** Response already sent, or not */
    private static class CommittedResponse extends MockHttpServletResponse
    {
        private final boolean _bCommitted;

        CommittedResponse( boolean bCommitted )
        {
            _bCommitted = bCommitted;
        }

        @Override
        public boolean isCommitted( )
        {
            return _bCommitted;
        }
    }

    @Test
    public void testAFailureIsNotHidden( )
    {
        for ( Exception failure : new Exception [ ] { new ServletException( "junit" ), new IllegalStateException( "junit" ) } )
        {
            assertSame( failure, assertThrows( Exception.class,
                    ( ) -> MainServlet.execute( servlet( failure ), new MockHttpServletRequest( ), new CommittedResponse( false ) ) ) );
        }
    }

    @Test
    public void testAnIOExceptionIsWrapped( )
    {
        IOException failure = new IOException( "junit" );
        ServletException thrown = assertThrows( ServletException.class,
                ( ) -> MainServlet.execute( servlet( failure ), new MockHttpServletRequest( ), new CommittedResponse( false ) ) );
        assertSame( failure, thrown.getCause( ) );
    }

    @Test
    public void testAFailureAfterTheBeginningOfTheAnswer( ) throws ServletException, IOException
    {
        assertFalse( MainServlet.execute( servlet( new IOException( "junit" ) ), new MockHttpServletRequest( ), new CommittedResponse( true ) ) );
        assertFalse( MainServlet.execute( servlet( new IllegalStateException( "junit" ) ), new MockHttpServletRequest( ), new CommittedResponse( true ) ) );
    }

    @Test
    public void testNoFailure( ) throws ServletException, IOException
    {
        assertTrue( MainServlet.execute( servlet( null ), new MockHttpServletRequest( ), new CommittedResponse( false ) ) );
    }

    private static LuteceServlet servlet( Exception failure )
    {
        HttpServlet servlet = new HttpServlet( )
        {
            @Override
            protected void service( HttpServletRequest request, HttpServletResponse response ) throws ServletException, IOException
            {
                if ( failure instanceof ServletException )
                {
                    throw (ServletException) failure;
                }
                if ( failure instanceof IOException )
                {
                    throw (IOException) failure;
                }
                if ( failure instanceof RuntimeException )
                {
                    throw (RuntimeException) failure;
                }
            }
        };
        return new LuteceServlet( "junit", servlet, "/junit", null, Map.of( ) );
    }
}
