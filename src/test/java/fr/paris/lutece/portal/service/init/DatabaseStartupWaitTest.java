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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.util.AppException;

/**
 * Tests of the attempts to reach the database at startup: a fake attempt and a fake sleeper, no real wait
 */
public class DatabaseStartupWaitTest
{
    private static final Logger LOGGER = LogManager.getLogger( DatabaseStartupWaitTest.class );

    /** fails nFailures times with the given failure, then succeeds */
    private static DatabaseStartupWait.Attempt failing( AtomicInteger calls, int nFailures, Exception failure )
    {
        return ( ) -> {
            if ( calls.incrementAndGet( ) <= nFailures )
            {
                throw failure;
            }
        };
    }

    @Test
    public void testFirstAttemptSucceeds( ) throws Exception
    {
        AtomicInteger calls = new AtomicInteger( );
        List<Long> sleeps = new ArrayList<>( );
        DatabaseStartupWait.waitForDatabase( failing( calls, 0, null ), 5, 5000, sleeps::add, LOGGER );
        assertEquals( 1, calls.get( ) );
        assertTrue( sleeps.isEmpty( ) );
    }

    @Test
    public void testDatabaseComesUpWithinTheAttempts( ) throws Exception
    {
        AtomicInteger calls = new AtomicInteger( );
        List<Long> sleeps = new ArrayList<>( );
        Exception down = new LuteceInitException( "Error initializing pool", new AppException( "SQL Error", new SQLException( "Connection refused" ) ) );
        DatabaseStartupWait.waitForDatabase( failing( calls, 2, down ), 5, 5000, sleeps::add, LOGGER );
        assertEquals( 3, calls.get( ) );
        assertEquals( List.of( 5000L, 5000L ), sleeps );
    }

    @Test
    public void testDatabaseStillDownAfterTheAttempts( )
    {
        AtomicInteger calls = new AtomicInteger( );
        List<Long> sleeps = new ArrayList<>( );
        SQLException down = new SQLException( "Connection refused" );
        DatabaseUnavailableException e = assertThrows( DatabaseUnavailableException.class,
                ( ) -> DatabaseStartupWait.waitForDatabase( failing( calls, Integer.MAX_VALUE, down ), 3, 2, sleeps::add, LOGGER ) );
        assertEquals( 3, calls.get( ) );
        assertEquals( List.of( 2L, 2L ), sleeps );
        assertSame( down, e.getCause( ) );
    }

    @Test
    public void testConfigurationErrorIsNotRetried( )
    {
        AtomicInteger calls = new AtomicInteger( );
        List<Long> sleeps = new ArrayList<>( );
        // the properties file cannot be read: no connection failure in the causes
        Exception config = new LuteceInitException( "Can't read the properties file", new NullPointerException( ) );
        LuteceInitException e = assertThrows( LuteceInitException.class,
                ( ) -> DatabaseStartupWait.waitForDatabase( failing( calls, Integer.MAX_VALUE, config ), 5, 5000, sleeps::add, LOGGER ) );
        assertSame( config, e );
        assertEquals( 1, calls.get( ) );
        assertTrue( sleeps.isEmpty( ) );
    }

    @Test
    public void testOtherFailureIsRethrownUnchanged( )
    {
        AtomicInteger calls = new AtomicInteger( );
        IllegalStateException failure = new IllegalStateException( "not a connection failure" );
        IllegalStateException e = assertThrows( IllegalStateException.class,
                ( ) -> DatabaseStartupWait.waitForDatabase( failing( calls, Integer.MAX_VALUE, failure ), 5, 1, l -> {
                }, LOGGER ) );
        assertSame( failure, e );
        assertEquals( 1, calls.get( ) );
    }

    @Test
    public void testAtLeastOneAttempt( )
    {
        AtomicInteger calls = new AtomicInteger( );
        assertThrows( DatabaseUnavailableException.class,
                ( ) -> DatabaseStartupWait.waitForDatabase( failing( calls, Integer.MAX_VALUE, new SQLException( "down" ) ), 0, -1, l -> {
                }, LOGGER ) );
        assertEquals( 1, calls.get( ) );
    }

    @Test
    public void testInterruptedWait( )
    {
        AtomicInteger calls = new AtomicInteger( );
        // LUT-36272: only the stop of the application interrupts the startup: the wait ends as stopped, not as a database failure
        StartupInterruptedException e = assertThrows( StartupInterruptedException.class,
                ( ) -> DatabaseStartupWait.waitForDatabase( failing( calls, Integer.MAX_VALUE, new SQLException( "down" ) ), 5, 1, l -> {
                    throw new InterruptedException( );
                }, LOGGER ) );
        assertInstanceOf( InterruptedException.class, e.getSuppressed( )[0] );
        assertEquals( 1, calls.get( ) );
        // the interruption is kept for the caller
        assertTrue( Thread.interrupted( ) );
    }

    @Test
    public void testIsConnectionFailure( )
    {
        assertTrue( DatabaseStartupWait.isConnectionFailure( new SQLException( "down" ) ) );
        assertTrue( DatabaseStartupWait.isConnectionFailure( new AppException( "x", new ConnectException( "refused" ) ) ) );
        assertTrue( DatabaseStartupWait.isConnectionFailure( new RuntimeException( new UnknownHostException( "db" ) ) ) );
        assertFalse( DatabaseStartupWait.isConnectionFailure( new RuntimeException( "LiquibaseRunner failed stopping startup process" ) ) );
        assertFalse( DatabaseStartupWait.isConnectionFailure( new NumberFormatException( "maxconns" ) ) );
    }
}
