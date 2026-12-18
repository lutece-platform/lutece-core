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
package fr.paris.lutece.portal.service.init;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.Test;

/**
 * Log-only watchdog of the wait for the database (LUT-36243, a database that accepts the connection but never answers)
 */
public class DatabaseStartupWatchdogTest
{
    private static final Logger LOGGER = LogManager.getLogger( DatabaseStartupWatchdogTest.class );

    @Test
    public void testWarningAfterTheDelayThenRepeated( ) throws Exception
    {
        List<String> warnings = new CopyOnWriteArrayList<>( );
        DatabaseStartupWatchdog watchdog = new DatabaseStartupWatchdog( 50, 50, 5, warnings::add );
        try
        {
            watchdog.setAttempt( 2 );
            long lEnd = System.currentTimeMillis( ) + 5000;
            while ( warnings.size( ) < 2 && System.currentTimeMillis( ) < lEnd )
            {
                Thread.sleep( 10 );
            }
            assertTrue( warnings.size( ) >= 2 );
            String strWarning = warnings.get( 0 );
            assertTrue( strWarning.startsWith( "Still waiting for the database after " ), strWarning );
            assertTrue( strWarning.contains( " s (attempt 2/5): a database that accepts the connection but does not answer is bounded only by the"
                    + " timeouts of the datasource (login/connect timeout)" ), strWarning );
            assertTrue( isWatchdogThreadAlive( ) );
        }
        finally
        {
            watchdog.close( );
        }
        assertTrue( watchdog.awaitTermination( 5000 ) );
        int nWarnings = warnings.size( );
        Thread.sleep( 150 );
        assertEquals( nWarnings, warnings.size( ) );
        assertFalse( isWatchdogThreadAlive( ) );
    }

    @Test
    public void testNoWarningBeforeTheDelay( ) throws Exception
    {
        List<String> warnings = new CopyOnWriteArrayList<>( );
        DatabaseStartupWatchdog watchdog = new DatabaseStartupWatchdog( TimeUnit.SECONDS.toMillis( 30 ), 60_000, 5, warnings::add );
        watchdog.close( );
        assertTrue( watchdog.awaitTermination( 5000 ) );
        assertTrue( warnings.isEmpty( ) );
    }

    @Test
    public void testDisabled( ) throws Exception
    {
        int nThreads = countWatchdogThreads( );
        DatabaseStartupWatchdog watchdog = new DatabaseStartupWatchdog( 0, 60_000, 5, s -> {
        } );
        assertEquals( nThreads, countWatchdogThreads( ) );
        watchdog.close( );
        assertTrue( watchdog.awaitTermination( 0 ) );
    }

    @Test
    public void testStoppedWhenTheWaitSucceeds( ) throws Exception
    {
        // the attempt blocks longer than the watchdog delay, then the database answers
        DatabaseStartupWait.waitForDatabase( ( ) -> Thread.sleep( 200 ), 5, 1, l -> {
        }, LOGGER, 50 );
        assertNoWatchdogThreadLeft( );
    }

    @Test
    public void testStoppedWhenTheWaitFails( ) throws Exception
    {
        assertThrows( DatabaseUnavailableException.class, ( ) -> DatabaseStartupWait.waitForDatabase( ( ) -> {
            Thread.sleep( 100 );
            throw new SQLException( "down" );
        }, 2, 1, l -> {
        }, LOGGER, 50 ) );
        assertNoWatchdogThreadLeft( );
    }

    @Test
    public void testAttemptNumberGivenToTheWatchdog( ) throws Exception
    {
        List<String> warnings = new CopyOnWriteArrayList<>( );
        int [ ] calls = {
                0
        };
        try ( DatabaseStartupWatchdog watchdog = new DatabaseStartupWatchdog( 60_000, 60_000, 3, warnings::add ) )
        {
            DatabaseStartupWait.waitForDatabase( ( ) -> {
                if ( ++calls [0] < 3 )
                {
                    throw new SQLException( "down" );
                }
            }, 3, 1, l -> {
            }, LOGGER, watchdog );
            assertTrue( watchdog.getMessage( ).contains( "(attempt 3/3)" ), watchdog.getMessage( ) );
        }
    }

    private static void assertNoWatchdogThreadLeft( ) throws InterruptedException
    {
        long lEnd = System.currentTimeMillis( ) + 5000;
        while ( isWatchdogThreadAlive( ) && System.currentTimeMillis( ) < lEnd )
        {
            Thread.sleep( 10 );
        }
        assertFalse( isWatchdogThreadAlive( ) );
    }

    private static boolean isWatchdogThreadAlive( )
    {
        return countWatchdogThreads( ) > 0;
    }

    private static int countWatchdogThreads( )
    {
        return (int) Thread.getAllStackTraces( ).keySet( ).stream( )
                .filter( t -> DatabaseStartupWatchdog.THREAD_NAME.equals( t.getName( ) ) && t.isAlive( ) ).count( );
    }
}
