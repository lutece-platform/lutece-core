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
package fr.paris.lutece.portal.service.mail;

import java.lang.reflect.Method;
import java.util.Properties;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import jakarta.mail.Authenticator;
import jakarta.mail.PasswordAuthentication;

/**
 * The mail session is built on a private copy of the mail.* system properties: the properties of the JVM are not changed, and each call takes
 * its own settings and credentials into account. The session itself needs a Jakarta Mail implementation, given by the server: the test checks
 * what it is built from.
 */
public class MailUtilSessionTest extends LuteceTestCase
{
    private static final String HOST = "smtp.test.invalid";
    private static final String MAIL_SMTP_HOST = "mail.smtp.host";
    private static final String MAIL_SMTP_PORT = "mail.smtp.port";
    private static final String MAIL_SMTP_AUTH = "mail.smtp.auth";
    private static final String MAIL_SMTP_TIMEOUT = "mail.smtp.timeout";
    private static final String MAIL_SERVER_TIMEOUT = "mail.server.timeout";

    @AfterEach
    public void restore( )
    {
        System.clearProperty( MAIL_SMTP_TIMEOUT );
        System.clearProperty( MAIL_SERVER_TIMEOUT );
    }

    @Test
    public void testSystemPropertiesUnchanged( )
    {
        Properties systemBefore = (Properties) System.getProperties( ).clone( );
        Properties props = MailUtil.getMailProperties( HOST, 2525, true );

        assertEquals( HOST, props.get( MAIL_SMTP_HOST ) );
        assertEquals( 2525, props.get( MAIL_SMTP_PORT ) );
        assertEquals( "true", props.get( MAIL_SMTP_AUTH ) );
        assertEquals( systemBefore, System.getProperties( ), "the properties of the JVM are not changed" );
    }

    @Test
    public void testOnlyTheMailPropertiesOfTheJvmAreCopied( )
    {
        Properties props = MailUtil.getMailProperties( HOST, 25, false );
        for ( String strName : props.stringPropertyNames( ) )
        {
            assertTrue( strName.startsWith( "mail." ), "not a mail property: " + strName );
        }
        assertNull( props.get( "java.version" ) );
    }

    @Test
    public void testNoAuthenticationLeftOverFromAPreviousCall( )
    {
        MailUtil.getMailProperties( HOST, 25, true );
        assertNull( MailUtil.getMailProperties( HOST, 25, false ).get( MAIL_SMTP_AUTH ), "an emptied user name no longer asks for an authentication" );
    }

    @Test
    public void testTimeoutOfTheJvmKeptAndNotTakenFromAPreviousCall( ) throws Exception
    {
        System.setProperty( MAIL_SMTP_TIMEOUT, "7000" );
        assertEquals( "7000", MailUtil.getMailProperties( HOST, 25, false ).get( MAIL_SMTP_TIMEOUT ), "a -Dmail.smtp.timeout of the JVM wins" );
        assertEquals( "7000", System.getProperty( MAIL_SMTP_TIMEOUT ) );

        // the value set by Lutece in a call is not taken for a value of the JVM by the next one
        System.clearProperty( MAIL_SMTP_TIMEOUT );
        System.setProperty( MAIL_SERVER_TIMEOUT, "5000" );
        assertEquals( "5000", MailUtil.getMailProperties( HOST, 25, false ).get( MAIL_SMTP_TIMEOUT ) );
        System.setProperty( MAIL_SERVER_TIMEOUT, "6000" );
        assertEquals( "6000", MailUtil.getMailProperties( HOST, 25, false ).get( MAIL_SMTP_TIMEOUT ) );
    }

    @Test
    public void testEachCallHasItsOwnCredentials( ) throws Exception
    {
        assertEquals( "first", credentials( MailUtil.getAuthenticator( "first", "secret1" ) ).getUserName( ) );
        PasswordAuthentication second = credentials( MailUtil.getAuthenticator( "second", "secret2" ) );
        assertEquals( "second", second.getUserName( ) );
        assertEquals( "secret2", second.getPassword( ) );
        assertNull( MailUtil.getAuthenticator( "", "secret" ), "no authenticator without user name" );
    }

    private static PasswordAuthentication credentials( Authenticator authenticator ) throws Exception
    {
        Method method = authenticator.getClass( ).getDeclaredMethod( "getPasswordAuthentication" );
        method.setAccessible( true );
        return (PasswordAuthentication) method.invoke( authenticator );
    }
}
