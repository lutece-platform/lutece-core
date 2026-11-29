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
package fr.paris.lutece.portal.service.upload;

import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;

/**
 * The temporary files of a front office upload are deleted at the end of the session, or at once without session
 */
public class SessionTemporaryFilesTest extends LuteceTestCase
{
    private static MultipartHttpServletRequest multipart( MockHttpServletRequest request, File file )
    {
        Map<String, List<MultipartItem>> files = new HashMap<>( );
        files.put( "file", List.of( new TemporaryFileMultipartItem( file, "a.txt", "text/plain", "file" ) ) );
        return new MultipartHttpServletRequest( request, files, new HashMap<>( ) );
    }

    @Test
    public void testDeletedAtOnceWithoutSession( ) throws Exception
    {
        File file = File.createTempFile( "tfmh_junit", null );
        SessionTemporaryFiles.afterRequest( multipart( new MockHttpServletRequest( ), file ) );
        assertFalse( file.exists( ), "no session: deleted at the end of the request" );
    }

    @Test
    public void testKeptUntilTheEndOfTheSession( ) throws Exception
    {
        File file = File.createTempFile( "tfmh_junit", null );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            HttpSession session = request.getSession( true );
            SessionTemporaryFiles.afterRequest( multipart( request, file ) );
            assertTrue( file.exists( ), "kept for the next requests of the session (a form may keep it)" );
            SessionTemporaryFiles files = SessionTemporaryFiles.get( session );
            assertNotNull( files );
            assertEquals( 1, files.size( ) );

            // a second upload in the same session is added
            File second = File.createTempFile( "tfmh_junit", null );
            SessionTemporaryFiles.afterRequest( multipart( request, second ) );
            assertEquals( 2, SessionTemporaryFiles.get( session ).size( ) );
            assertTrue( file.exists( ) && second.exists( ) );

            // end of the session
            session.invalidate( );
            files.valueUnbound( new HttpSessionBindingEvent( session, "lutece.upload.sessionTemporaryFiles", files ) );
            assertFalse( file.exists( ), "deleted at the end of the session" );
            assertFalse( second.exists( ) );
        }
        finally
        {
            Files.deleteIfExists( file.toPath( ) );
        }
    }

    @Test
    public void testNotMultipartIgnored( )
    {
        SessionTemporaryFiles.afterRequest( new MockHttpServletRequest( ) );
    }
}
