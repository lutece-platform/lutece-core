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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;

import org.junit.jupiter.api.Test;

import jakarta.servlet.ServletOutputStream;

import fr.paris.lutece.test.mocks.MockHttpServletResponse;

/**
 * Tests that the body written after a redirect or after a closed output stream is discarded.
 */
public class RedirectResponseWrapperTest
{
    /**
     * Before a redirect, the body reaches the response.
     *
     * @throws IOException
     *             if an I/O error occurs
     */
    @Test
    public void testBodyWrittenWithoutRedirect( ) throws IOException
    {
        MockHttpServletResponse response = new MockHttpServletResponse( );
        RedirectResponseWrapper wrapper = new RedirectResponseWrapper( response );

        PrintWriter writer = wrapper.getWriter( );
        writer.write( "content" );
        writer.flush( );

        assertFalse( wrapper.isRedirected( ) );
        assertEquals( "content", response.getContentAsString( ) );
    }

    /**
     * After a redirect, the content, header and footer of the JSP are discarded.
     *
     * @throws IOException
     *             if an I/O error occurs
     */
    @Test
    public void testBodyDiscardedAfterRedirect( ) throws IOException
    {
        MockHttpServletResponse response = new MockHttpServletResponse( );
        RedirectResponseWrapper wrapper = new RedirectResponseWrapper( response );

        wrapper.sendRedirect( "jsp/admin/AdminMenu.jsp" );
        PrintWriter writer = wrapper.getWriter( );
        writer.write( "\n\n<html>header</html>" );
        writer.flush( );
        wrapper.getOutputStream( ).write( "footer".getBytes( ) );
        wrapper.flushBuffer( );

        assertTrue( wrapper.isRedirected( ) );
        assertEquals( "", response.getContentAsString( ) );
    }

    /**
     * After a file has been sent and the output stream closed, the header and footer of the JSP are discarded and the writer is not refused.
     *
     * @throws IOException
     *             if an I/O error occurs
     */
    @Test
    public void testPageDiscardedAfterOutputStreamClosed( ) throws IOException
    {
        StrictResponse response = new StrictResponse( );
        RedirectResponseWrapper wrapper = new RedirectResponseWrapper( response );

        OutputStream os = wrapper.getOutputStream( );
        os.write( "file".getBytes( ) );
        os.close( );
        PrintWriter writer = wrapper.getWriter( );
        writer.write( "<html>header</html>" );
        writer.flush( );

        assertFalse( wrapper.isRedirected( ) );
        assertEquals( "file", response.getContentAsString( ) );
    }

    /**
     * While the output stream is still open, asking for the writer is refused as the servlet API requires.
     *
     * @throws IOException
     *             if an I/O error occurs
     */
    @Test
    public void testWriterRefusedWhileOutputStreamOpen( ) throws IOException
    {
        RedirectResponseWrapper wrapper = new RedirectResponseWrapper( new StrictResponse( ) );

        wrapper.getOutputStream( ).write( "file".getBytes( ) );

        assertThrows( IllegalStateException.class, wrapper::getWriter );
    }

    /**
     * Response that refuses the writer once the output stream has been obtained, as a servlet container does
     */
    private static final class StrictResponse extends MockHttpServletResponse
    {
        private boolean _bOutputStreamObtained;

        @Override
        public ServletOutputStream getOutputStream( ) throws IOException
        {
            _bOutputStreamObtained = true;
            return super.getOutputStream( );
        }

        @Override
        public PrintWriter getWriter( ) throws UnsupportedEncodingException
        {
            if ( _bOutputStreamObtained )
            {
                throw new IllegalStateException( "OutputStream already obtained" );
            }
            return super.getWriter( );
        }
    }
}
