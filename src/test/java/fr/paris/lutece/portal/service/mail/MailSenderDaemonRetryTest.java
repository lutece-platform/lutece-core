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

import java.util.concurrent.atomic.AtomicInteger;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.mail.MessagingException;

/**
 * When the SMTP server cannot be reached, the queued mails are tried again after the wait time on error, instead of waiting for the next
 * mail or the next run of the daemon
 */
public class MailSenderDaemonRetryTest extends LuteceTestCase
{
    // the tests run with a mock queue that is always empty: the daemon is given a queue in memory
    private final IMailQueue _queue = new MemoryQueue( );

    @BeforeEach
    public void emptyQueue( )
    {
        while ( _queue.consume( ) != null )
        {
            // one test class instance may run every test: start each one with an empty queue
        }
    }

    @Test
    public void testConnectionErrorSchedulesARetry( )
    {
        queueOneMail( );
        RecordingDaemon daemon = new RecordingDaemon( _queue, new MessagingException( "Exception reading response" ) );
        daemon.run( );
        assertEquals( 1, daemon._nRetries.get( ), "SMTP server not reached: retry scheduled" );
        assertEquals( 1, _queue.size( ), "the mail stays in the queue" );
    }

    @Test
    public void testOtherErrorSchedulesNoRetry( )
    {
        queueOneMail( );
        RecordingDaemon daemon = new RecordingDaemon( _queue, new IllegalStateException( "not a connection error" ) );
        daemon.run( );
        assertEquals( 0, daemon._nRetries.get( ), "no retry loop on an error that is not a connection error" );
    }

    @Test
    public void testNoRetryWhenSent( )
    {
        queueOneMail( );
        RecordingDaemon daemon = new RecordingDaemon( _queue, null );
        daemon.run( );
        assertEquals( 0, daemon._nRetries.get( ) );
        assertEquals( 1, daemon._nSent.get( ) );
    }

    @Test
    public void testNothingToSend( )
    {
        RecordingDaemon daemon = new RecordingDaemon( _queue, new MessagingException( "unused" ) );
        daemon.run( );
        assertEquals( 0, daemon._nSent.get( ), "empty queue: no connection" );
        assertEquals( 0, daemon._nRetries.get( ) );
    }

    @Test
    public void testServerDownIsNotWrittenAtEachRetry( )
    {
        queueOneMail( );
        RecordingDaemon daemon = new RecordingDaemon( _queue, new MessagingException( "junit server down" ) );

        try ( LogCapture log = new LogCapture( MailSenderDaemon.class.getName( ) ) )
        {
            for ( int i = 0; i < 30; i++ )
            {
                daemon.run( );
            }

            // the counter is shared with the other tests of the class: one or two lines among 30, never one per attempt
            long nWritten = log.messages( Level.ERROR ).stream( ).filter( s -> s.contains( "junit server down" ) ).count( );
            assertTrue( nWritten >= 1 && nWritten <= 2, "lines written: " + nWritten );
        }

        assertEquals( 30, daemon._nRetries.get( ), "every attempt schedules a retry" );
    }

    private void queueOneMail( )
    {
        MailItem item = new MailItem( );
        item.setSubject( "retry" );
        _queue.send( item );
        assertEquals( 1, _queue.size( ), "one mail queued" );
    }

    /**
     * Daemon whose connection fails with the given exception, recording the retries
     */
    private static final class RecordingDaemon extends MailSenderDaemon
    {
        private final IMailQueue _queueOfTest;
        private final Exception _exception;
        private final AtomicInteger _nRetries = new AtomicInteger( );
        private final AtomicInteger _nSent = new AtomicInteger( );

        RecordingDaemon( IMailQueue queue, Exception exception )
        {
            _queueOfTest = queue;
            _exception = exception;
        }

        @Override
        protected IMailQueue getQueue( )
        {
            return _queueOfTest;
        }

        @Override
        protected void sendQueue( String strHost, int nStmpPort, String strUsername, String strPassword, IMailQueue queue, Logger logger,
                StringBuilder sbLogs ) throws MessagingException
        {
            _nSent.incrementAndGet( );
            if ( _exception instanceof MessagingException )
            {
                throw (MessagingException) _exception;
            }
            if ( _exception != null )
            {
                throw (RuntimeException) _exception;
            }
            queue.consume( );
        }

        @Override
        protected void scheduleRetry( )
        {
            _nRetries.incrementAndGet( );
        }
    }
}
