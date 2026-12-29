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
package fr.paris.lutece.portal.service.daemon;

import java.util.List;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * Test the DaemonThread class
 */
public class DaemonThreadTest extends LuteceTestCase
{
    private static final String DAEMON_ID = "junitThrowingDaemon";

    /**
     * A daemon whose run fails
     */
    public static final class ThrowingDaemon extends Daemon
    {
        private boolean _bHasRun;

        @Override
        public void run( )
        {
            _bHasRun = true;
            throw new IllegalStateException( "junit daemon failure" );
        }

        /**
         * @return true if the run method was called
         */
        public boolean hasRun( )
        {
            return _bHasRun;
        }
    }

    /**
     * A daemon that throws an exception is no longer in progress after its run, and the thread survives the exception
     *
     * @throws Exception
     *             if the daemon cannot be loaded
     */
    @Test
    public void testFailingDaemonIsNoLongerInProgress( ) throws Exception
    {
        DaemonEntry entry = new DaemonEntry( );
        entry.setId( DAEMON_ID );
        entry.setIsRunning( true );
        entry.setPluginName( "core" );
        entry.setClassName( ThrowingDaemon.class.getName( ) );
        entry.loadDaemon( );
        entry.setInterval( 1 );
        ThrowingDaemon daemon = (ThrowingDaemon) entry.getDaemon( );
        daemon.setPluginName( "core" );

        entry.getDaemonThread( ).run( );

        assertTrue( "The daemon should have run", daemon.hasRun( ) );
        assertFalse( "A daemon that failed must not stay in progress", entry.isInProgress( ) );
        assertFalse( "The start of the failed run should be recorded", entry.getLastRunDate( ).isEmpty( ) );
    }

    /**
     * A daemon that counts what it handles, or fails
     */
    public static final class CountingDaemon extends Daemon
    {
        private int _nItems;
        private boolean _bThrow;

        @Override
        public void run( )
        {
            if ( _bThrow )
            {
                throw new IllegalStateException( "junit daemon failure" );
            }

            setLastRunLogs( "junit run done" );
            countHandled( "item(s) handled", _nItems );

            if ( _nItems > 0 )
            {
                countHandled( "item(s) handled", 1 );
                countFailed( );
            }
        }
    }

    /**
     * One line at INFO for a run that did something, nothing at INFO for the others
     *
     * @throws Exception
     *             if the daemon cannot be loaded
     */
    @Test
    public void testRunIsSummedUpOnlyWhenSomethingWasDone( ) throws Exception
    {
        DaemonEntry entry = countingEntry( "junitCountingDaemon" );
        CountingDaemon daemon = (CountingDaemon) entry.getDaemon( );

        try ( LogCapture log = new LogCapture( "lutece.daemon.junitCountingDaemon" ) )
        {
            entry.getDaemonThread( ).run( );
            assertEquals( 0, log.messages( Level.INFO ).size( ) );

            daemon._nItems = 2;
            entry.getDaemonThread( ).run( );
            daemon._nItems = 0;
            entry.getDaemonThread( ).run( );
            List<String> listInfo = log.messages( Level.INFO );
            assertEquals( 1, listInfo.size( ) );
            assertTrue( listInfo.get( 0 ), listInfo.get( 0 ).startsWith( "Daemon junitCountingDaemon : 3 item(s) handled, 1 error(s), " ) );
        }
    }

    /**
     * A daemon that fails at each run writes its first error, and tells when it works again
     *
     * @throws Exception
     *             if the daemon cannot be loaded
     */
    @Test
    public void testRepeatedFailure( ) throws Exception
    {
        DaemonEntry entry = countingEntry( "junitFailingDaemon" );
        CountingDaemon daemon = (CountingDaemon) entry.getDaemon( );

        try ( LogCapture log = new LogCapture( "lutece.daemon.junitFailingDaemon" ); LogCapture logErrors = new LogCapture( DaemonRunner.class.getName( ) ) )
        {
            daemon._bThrow = true;
            entry.getDaemonThread( ).run( );
            entry.getDaemonThread( ).run( );
            entry.getDaemonThread( ).run( );
            assertEquals( 1, logErrors.messages( Level.ERROR ).stream( ).filter( "Could not process Daemon: junitFailingDaemon"::equals ).count( ) );
            assertEquals( 0, log.messages( Level.INFO ).size( ) );

            daemon._bThrow = false;
            entry.getDaemonThread( ).run( );
            assertEquals( List.of( "Daemon junitFailingDaemon works again after 3 failed run(s) in a row on this instance" ), log.messages( Level.INFO ) );
        }
    }

    /**
     * After a failed run, the entry has the end date and a text about the failure, without the message of the exception, then the logs of the next run
     *
     * @throws Exception
     *             if the daemon cannot be loaded
     */
    @Test
    public void testLogsOfAFailedRun( ) throws Exception
    {
        DaemonEntry entry = countingEntry( "junitFailureLogsDaemon" );
        CountingDaemon daemon = (CountingDaemon) entry.getDaemon( );

        entry.getDaemonThread( ).run( );
        assertEquals( "junit run done", entry.getLastRunLogs( ) );

        daemon._bThrow = true;
        entry.getDaemonThread( ).run( );
        String strLogs = entry.getLastRunLogs( );
        assertTrue( strLogs, strLogs.startsWith( "The run failed (java.lang.IllegalStateException, at " ) );
        assertTrue( strLogs, strLogs.endsWith( "). Search the logs for: Could not process Daemon: junitFailureLogsDaemon" ) );
        assertFalse( strLogs, strLogs.contains( "junit daemon failure" ) );
        assertFalse( "The end of the failed run should be recorded", entry.getLastRunEndDate( ).isEmpty( ) );

        daemon._bThrow = false;
        entry.getDaemonThread( ).run( );
        assertEquals( "junit run done", entry.getLastRunLogs( ) );
    }

    /**
     * A daemon whose run is good, but not the reading of its logs
     */
    public static final class UnreadableLogsDaemon extends Daemon
    {
        @Override
        public void run( )
        {
            // nothing to do
        }

        @Override
        public String getLastRunLogs( )
        {
            throw new IllegalStateException( "junit daemon failure" );
        }
    }

    /**
     * A failure outside of the daemon itself is also shown, with the text of its own line of the logs
     *
     * @throws Exception
     *             if the daemon cannot be loaded
     */
    @Test
    public void testLogsOfAFailureOutsideOfTheDaemon( ) throws Exception
    {
        DaemonEntry entry = entry( "junitUnreadableLogsDaemon", UnreadableLogsDaemon.class );

        entry.getDaemonThread( ).run( );

        String strLogs = entry.getLastRunLogs( );
        assertTrue( strLogs, strLogs.endsWith( "Search the logs for: The run of the daemon junitUnreadableLogsDaemon failed outside of the daemon itself" ) );
        assertFalse( "The end of the failed run should be recorded", entry.getLastRunEndDate( ).isEmpty( ) );
        assertFalse( entry.isInProgress( ) );
    }

    private DaemonEntry countingEntry( String strId ) throws Exception
    {
        return entry( strId, CountingDaemon.class );
    }

    private DaemonEntry entry( String strId, Class<? extends Daemon> daemonClass ) throws Exception
    {
        DaemonEntry entry = new DaemonEntry( );
        entry.setId( strId );
        entry.setIsRunning( true );
        entry.setPluginName( "core" );
        entry.setClassName( daemonClass.getName( ) );
        entry.loadDaemon( );
        entry.getDaemon( ).setPluginName( "core" );
        return entry;
    }
}
