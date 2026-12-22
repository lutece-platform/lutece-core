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

import org.junit.jupiter.api.Test;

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
}
