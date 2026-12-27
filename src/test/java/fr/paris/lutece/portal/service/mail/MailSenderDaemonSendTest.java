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
package fr.paris.lutece.portal.service.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.mail.FileAttachment;
import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.URLName;

/**
 * The mail daemon with a server that accepts the connection
 */
public class MailSenderDaemonSendTest extends LuteceTestCase
{
    private final MemoryQueue _queue = new MemoryQueue( );
    private final List<String> _listSentTo = new ArrayList<>( );
    private int _nRetries;
    // number of mails accepted before the connection is lost, -1 if it never is
    private int _nAccepted = -1;

    private void reset( )
    {
        while ( _queue.consume( ) != null )
        {
            // one test class instance may run every test
        }

        _listSentTo.clear( );
        _nRetries = 0;
        _nAccepted = -1;
    }

    @Test
    public void testConnectionLostAtEachRunIsNotWrittenEachTime( )
    {
        reset( );
        queue( "one@example.org", false );
        TestDaemon daemon = new TestDaemon( );
        daemon.run( ); // the counter is shared by the tests of the class: ended by this mail
        assertEquals( 1, _listSentTo.size( ) );
        queue( "one@example.org", false );
        _nAccepted = 0;

        try ( LogCapture log = new LogCapture( MailSenderDaemon.class.getName( ) ); LogCapture logDaemon = new LogCapture( "lutece.daemon.mailSender" ) )
        {
            for ( int i = 0; i < 10; i++ )
            {
                daemon.run( );
            }

            List<String> listErrors = log.messages( Level.ERROR ).stream( ).filter( s -> s.contains( "junit connection lost" ) ).toList( );
            assertEquals( 2, listErrors.size( ), "the 1st and the 10th" );
            assertTrue( listErrors.get( 1 ).endsWith( "(10 times in a row on this instance)" ), listErrors.get( 1 ) );
            assertTrue( listErrors.stream( ).noneMatch( s -> s.contains( "example.org" ) ), "no address" );
            assertEquals( 0, logDaemon.messages( Level.INFO ).size( ), "the server accepts the connection only: not reached again" );
            assertEquals( 10, _nRetries );
            assertEquals( 1, _queue.size( ), "the mail stays in the queue" );

            _nAccepted = -1;
            daemon.run( );
            assertEquals( List.of( "The SMTP server is reached again after 10 failed attempt(s) in a row on this instance" ), logDaemon.messages( Level.INFO ) );
        }

        assertEquals( 0, _queue.size( ) );
    }

    @Test
    public void testNextRecipientsAreKeptWhenTheConnectionIsLost( )
    {
        reset( );
        queue( "one@example.org;two@example.org;three@example.org", true );
        _nAccepted = 1;
        TestDaemon daemon = new TestDaemon( );
        daemon.run( );
        assertEquals( List.of( "one@example.org" ), _listSentTo );

        MailItem back = _queue.consume( );
        assertEquals( "two@example.org;three@example.org", back.getRecipientsTo( ), "not the recipient already served" );
        assertEquals( "reply@example.org", back.getReplyTo( ) );
        assertEquals( "junit.txt", back.getFilesAttachement( ).get( 0 ).getFileName( ) );
        assertEquals( "junit calendar", back.getCalendarMessage( ) );
        assertTrue( back.isUniqueRecipientTo( ) );
        _queue.send( back );

        _nAccepted = -1;
        daemon.run( );
        assertEquals( List.of( "one@example.org", "two@example.org", "three@example.org" ), _listSentTo );
    }

    @Test
    public void testNoMailIsLostAtTheEndOfABatch( )
    {
        reset( );

        // mail.daemon.count is 1000
        for ( int i = 0; i < 1002; i++ )
        {
            queue( "one@example.org", false );
        }

        TestDaemon daemon = new TestDaemon( );
        daemon.run( );
        assertEquals( 1000, _listSentTo.size( ) );
        assertEquals( 2, _queue.size( ) );
        daemon.run( );
        assertEquals( 1002, _listSentTo.size( ) );
    }

    private void queue( String strRecipients, boolean bUniqueRecipient )
    {
        MailItem mail = new MailItem( );
        mail.setRecipientsTo( strRecipients );
        mail.setUniqueRecipientTo( bUniqueRecipient );
        mail.setSenderName( "junit" );
        mail.setSenderEmail( "junit@example.org" );
        mail.setSubject( "junit" );
        mail.setMessage( "junit" );
        mail.setReplyTo( "reply@example.org" );
        mail.setFilesAttachement( List.of( new FileAttachment( "junit.txt", "junit".getBytes( ), "text/plain" ) ) );
        mail.setCalendarMessage( "junit calendar" );
        mail.setFormat( MailItem.FORMAT_TEXT );
        _queue.send( mail );
    }

    private final class TestDaemon extends MailSenderDaemon
    {
        @Override
        protected IMailQueue getQueue( )
        {
            return _queue;
        }

        @Override
        protected void scheduleRetry( )
        {
            _nRetries++;
        }

        @Override
        protected Transport getTransport( Session session )
        {
            return new Transport( session, new URLName( "smtp://junit" ) )
            {
                private int _nSent;

                @Override
                public void connect( String strHost, int nPort, String strUser, String strPassword )
                {
                    // accepted
                }

                @Override
                public void sendMessage( Message message, Address [ ] addresses ) throws MessagingException
                {
                    if ( _nAccepted >= 0 && _nSent >= _nAccepted )
                    {
                        throw new MessagingException( "junit connection lost for <one@example.org>" );
                    }

                    _nSent++;
                    _listSentTo.add( addresses [0].toString( ) );
                }
            };
        }
    }
}
