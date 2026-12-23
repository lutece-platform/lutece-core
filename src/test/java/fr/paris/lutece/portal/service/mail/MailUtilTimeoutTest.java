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

import java.util.Properties;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;

/**
 * The SMTP connection gets a connection timeout and a read timeout by default, so that an unresponsive mail server does not block the
 * mail daemon for ever; a timeout already defined for the JVM is kept
 */
public class MailUtilTimeoutTest extends LuteceTestCase
{
    private static final String MAIL_CONNECTION_TIMEOUT = "mail.smtp.connectiontimeout";
    private static final String MAIL_TIMEOUT = "mail.smtp.timeout";
    private static final String MAILS_CONNECTION_TIMEOUT = "mail.smtps.connectiontimeout";
    private static final String MAILS_TIMEOUT = "mail.smtps.timeout";
    private static final String LUTECE_CONNECTION_TIMEOUT = "mail.server.connectiontimeout";
    private static final String LUTECE_TIMEOUT = "mail.server.timeout";

    @AfterEach
    public void clear( )
    {
        System.clearProperty( LUTECE_CONNECTION_TIMEOUT );
        System.clearProperty( LUTECE_TIMEOUT );
    }

    @Test
    public void testDefaultTimeouts( )
    {
        Properties props = new Properties( );
        MailUtil.applyTimeoutProperties( props );
        assertEquals( "10000", props.get( MAIL_CONNECTION_TIMEOUT ) );
        assertEquals( "30000", props.get( MAIL_TIMEOUT ) );
        assertEquals( "10000", props.get( MAILS_CONNECTION_TIMEOUT ), "SMTP over SSL" );
        assertEquals( "30000", props.get( MAILS_TIMEOUT ), "SMTP over SSL" );
    }

    @Test
    public void testTimeoutsFromTheLuteceProperties( )
    {
        System.setProperty( LUTECE_CONNECTION_TIMEOUT, "2000" );
        System.setProperty( LUTECE_TIMEOUT, "5000" );
        Properties props = new Properties( );
        MailUtil.applyTimeoutProperties( props );
        assertEquals( "2000", props.get( MAIL_CONNECTION_TIMEOUT ) );
        assertEquals( "5000", props.get( MAIL_TIMEOUT ) );
        assertEquals( "2000", props.get( MAILS_CONNECTION_TIMEOUT ) );
        assertEquals( "5000", props.get( MAILS_TIMEOUT ) );
    }

    @Test
    public void testTimeoutsOfTheJvmAreKept( )
    {
        System.setProperty( LUTECE_TIMEOUT, "5000" );
        Properties props = new Properties( );
        props.put( MAIL_CONNECTION_TIMEOUT, "3000" );
        props.put( MAIL_TIMEOUT, "7000" );
        props.put( MAILS_TIMEOUT, "8000" );
        MailUtil.applyTimeoutProperties( props );
        assertEquals( "3000", props.get( MAIL_CONNECTION_TIMEOUT ) );
        assertEquals( "7000", props.get( MAIL_TIMEOUT ) );
        assertEquals( "8000", props.get( MAILS_TIMEOUT ), "each protocol keeps its own JVM value" );
        assertEquals( "10000", props.get( MAILS_CONNECTION_TIMEOUT ), "absent for smtps: set from the Lutece property" );
    }

    @Test
    public void testZeroLeavesTheJavaMailDefault( )
    {
        System.setProperty( LUTECE_CONNECTION_TIMEOUT, "0" );
        System.setProperty( LUTECE_TIMEOUT, "0" );
        Properties props = new Properties( );
        MailUtil.applyTimeoutProperties( props );
        assertNull( props.get( MAIL_CONNECTION_TIMEOUT ) );
        assertNull( props.get( MAIL_TIMEOUT ) );
        assertNull( props.get( MAILS_CONNECTION_TIMEOUT ) );
        assertNull( props.get( MAILS_TIMEOUT ) );
    }
}
