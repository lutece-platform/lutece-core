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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.daemon.AppDaemonService;
import fr.paris.lutece.portal.service.daemon.Daemon;
import fr.paris.lutece.portal.service.daemon.DaemonEntry;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.sql.TransactionManager;

/**
 * The mail daemon is woken up once the mail is committed: before, it would see an empty queue and the mail would wait for the next run
 */
public class MailServiceTransactionTest extends LuteceTestCase
{
    private static final long NO_RUN_WAIT_MS = 1000L;
    private static final long RUN_WAIT_MS = 10000L;

    // The queue injected in MailService is a mock in the tests: the mails are also written in the real one
    private static final IMailQueue _databaseQueue = new DatabaseQueue( );

    private DaemonEntry _mailDaemonEntry;
    private boolean _bMailDaemonRunning;

    @BeforeEach
    public void replaceMailDaemon( ) throws Exception
    {
        _mailDaemonEntry = AppDaemonService.getDaemonEntries( ).stream( ).filter( entry -> MailSenderDaemon.DAEMON_ID.equals( entry.getId( ) ) ).findFirst( )
                .orElse( null );

        if ( _mailDaemonEntry != null )
        {
            _bMailDaemonRunning = _mailDaemonEntry.isRunning( );
            AppDaemonService.unregisterDaemon( MailSenderDaemon.DAEMON_ID );
        }

        DaemonEntry entry = new DaemonEntry( );
        entry.setId( MailSenderDaemon.DAEMON_ID );
        entry.setNameKey( MailSenderDaemon.DAEMON_ID );
        entry.setDescriptionKey( MailSenderDaemon.DAEMON_ID );
        entry.setClassName( ProbeDaemon.class.getName( ) );
        entry.setPluginName( "core" );
        AppDaemonService.registerDaemon( entry );
        // started without a schedule: it only runs when it is signaled
        entry.setIsRunning( true );

        emptyQueue( );
        ProbeDaemon._starts.clear( );
        ProbeDaemon._mailsSeen.clear( );
    }

    @AfterEach
    public void restoreMailDaemon( ) throws Exception
    {
        TransactionManager.rollBackEveryTransaction( );
        TransactionManager.clear( );
        emptyQueue( );
        AppDaemonService.unregisterDaemon( MailSenderDaemon.DAEMON_ID );

        if ( _mailDaemonEntry != null )
        {
            AppDaemonService.registerDaemon( _mailDaemonEntry );

            if ( _bMailDaemonRunning )
            {
                AppDaemonService.startDaemon( MailSenderDaemon.DAEMON_ID );
            }
        }
    }

    /**
     * Without a transaction the daemon is woken up at once
     */
    @Test
    public void testWithoutTransaction( ) throws Exception
    {
        sendMail( );

        assertEquals( 1, ProbeDaemon._mailsSeen.poll( RUN_WAIT_MS, TimeUnit.MILLISECONDS ) );
    }

    /**
     * In a transaction, nested or not, the daemon is woken up after the outermost commit and it sees the mail
     */
    @Test
    public void testDaemonWokenUpAfterTheCommit( ) throws Exception
    {
        TransactionManager.beginTransaction( null );
        TransactionManager.beginTransaction( null );
        sendMail( );
        TransactionManager.commitTransaction( null );
        assertNull( ProbeDaemon._starts.poll( NO_RUN_WAIT_MS, TimeUnit.MILLISECONDS ), "daemon woken up before the commit" );

        TransactionManager.commitTransaction( null );

        Integer nMailsSeen = ProbeDaemon._mailsSeen.poll( RUN_WAIT_MS, TimeUnit.MILLISECONDS );
        assertNotNull( nMailsSeen, "daemon not woken up after the commit" );
        assertEquals( 1, nMailsSeen );
    }

    /**
     * The mail of a rolled back transaction does not exist: the daemon is not woken up
     */
    @Test
    public void testDaemonNotWokenUpAfterARollBack( ) throws Exception
    {
        TransactionManager.beginTransaction( null );
        sendMail( );
        TransactionManager.rollBack( null );

        assertNull( ProbeDaemon._starts.poll( NO_RUN_WAIT_MS, TimeUnit.MILLISECONDS ) );
        assertEquals( 0, _databaseQueue.size( ) );
    }

    private static void sendMail( )
    {
        _databaseQueue.send( new MailItem( ) );
        MailService.sendMailText( "to@example.com", "sender", "sender@example.com", "subject", "message" );
    }

    private static void emptyQueue( )
    {
        while ( _databaseQueue.consume( ) != null )
        {
            // empty the queue
        }
    }

    /**
     * Records each run and the number of mails it sees, in place of sending them
     */
    public static class ProbeDaemon extends Daemon
    {
        static final BlockingQueue<Boolean> _starts = new LinkedBlockingQueue<>( );
        static final BlockingQueue<Integer> _mailsSeen = new LinkedBlockingQueue<>( );

        @Override
        public void run( )
        {
            _starts.add( Boolean.TRUE );
            _mailsSeen.add( _databaseQueue.size( ) );
        }
    }
}
