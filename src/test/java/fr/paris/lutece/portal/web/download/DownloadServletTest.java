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
package fr.paris.lutece.portal.web.download;

import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.file.ExpiredLinkException;
import fr.paris.lutece.portal.service.file.FileServiceException;
import java.lang.reflect.Method;
import java.util.List;
import org.apache.logging.log4j.Level;
import fr.paris.lutece.portal.service.init.LogCapture;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.message.SiteMessage;
import fr.paris.lutece.portal.service.message.SiteMessageService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;

/**
 * Tests of the download servlets
 */
public class DownloadServletTest extends LuteceTestCase
{
    /**
     * An unknown provider gets the message of an unknown provider instead of a technical error
     */
    @Test
    public void testUnknownProvider( ) throws Exception
    {
        for ( AbstractDownloadServlet servlet : new AbstractDownloadServlet [ ] {
                new DownloadServletFo( ), new DownloadServletBo( )
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setParameter( "provider", "nope" );
            request.setParameter( "data", "x" );

            servlet.doGet( request, new MockHttpServletResponse( ) );

            SiteMessage message = SiteMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( "Unknown provider", message.getText( Locale.ENGLISH ) );
        }
    }

    /**
     * A failure of the store is written as an error, a file refused or unknown at debug, and never with the message of the exception
     */
    @Test
    public void testFailuresOfTheStore( ) throws Exception
    {
        Method logFailure = AbstractDownloadServlet.class.getDeclaredMethod( "logFailure", String.class, FileServiceException.class );
        logFailure.setAccessible( true );

        try ( LogCapture capture = new LogCapture( AbstractDownloadServlet.class.getName( ) ) )
        {
            logFailure.invoke( null, "junitStore", new FileServiceException( "secret", 404, new IllegalStateException( "secret" ) ) );
            assertEquals( 0, capture.countWarnOrMore( ) );

            logFailure.invoke( null, "junitStore", new FileServiceException( "secret", 503, new IllegalStateException( "secret" ) ) );
            logFailure.invoke( null, "junitStoreWithoutCode", new FileServiceException( "secret" ) );
            // the place in the code, without the number of the line
            String strPlace = ", at " + DownloadServletTest.class.getName( ) + ".testFailuresOfTheStore";
            assertEquals( List.of(
                    "The file store provider junitStore could not give a file: response code 503, " + FileServiceException.class.getName( )
                            + ", caused by java.lang.IllegalStateException" + strPlace,
                    "The file store provider junitStoreWithoutCode could not give a file: " + FileServiceException.class.getName( ) + strPlace ),
                    capture.messages( Level.ERROR ).stream( ).map( strLine -> strLine.replaceAll( ":\\d+$", "" ) ).toList( ) );
        }
    }

    /**
     * The visitor never sees the message of an exception: the message declared by the provider if it exists, a fixed one otherwise
     */
    @Test
    public void testMessagesShownToTheVisitor( ) throws Exception
    {
        assertEquals( "This link has expired.", shown( new ExpiredLinkException( "canary" ) ) );
        assertEquals( "Access denied", shown( new AccessDeniedException( "canary" ) ) );
        assertEquals( "Unknown file", shown( new FileServiceException( "canary", 404, null ) ) );
        assertEquals( "The file cannot be downloaded at the moment. Please try again later.", shown( new FileServiceException( "canary" ) ) );
        assertEquals( "The file cannot be downloaded at the moment. Please try again later.", shown( new FileServiceException( "canary", 503, null ) ) );
        assertEquals( "Unknown provider", shown( withKey( 503, "portal.file.download.provider.unknown" ) ) );
        assertEquals( "Unknown file", shown( withKey( 404, "portal.file.junit.missing" ) ) );
    }

    private static FileServiceException withKey( int nCode, String strKey )
    {
        return new FileServiceException( "canary", nCode, null )
        {
            private static final long serialVersionUID = 1L;

            @Override
            public String getI18nMessageKey( )
            {
                return strKey;
            }
        };
    }

    private static String shown( Exception e ) throws Exception
    {
        Method getMessageKey = AbstractDownloadServlet.class.getDeclaredMethod( "getMessageKey", Exception.class );
        getMessageKey.setAccessible( true );
        return I18nService.getLocalizedString( (String) getMessageKey.invoke( null, e ), Locale.ENGLISH );
    }
}
