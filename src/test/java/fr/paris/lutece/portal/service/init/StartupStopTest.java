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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * LUT-36272: the startup runs in the background and is stopped, not failed, when the application stops during it
 */
public class StartupStopTest
{
    private static final String LOGGER = "lutece.init.test36272.stop";
    private ExecutorService _executor;
    private StartupStatus _status;
    private StartupRunner _runner;
    private AtomicInteger _nStopStarted;

    @BeforeEach
    public void setUp( )
    {
        _executor = Executors.newSingleThreadExecutor( );
        _status = new StartupStatus( );
        _runner = new StartupRunner( );
        _nStopStarted = new AtomicInteger( );
    }

    @AfterEach
    public void tearDown( ) throws InterruptedException
    {
        _executor.shutdownNow( );
        assertTrue( _executor.awaitTermination( 10, TimeUnit.SECONDS ) );
    }

    /** the startup as AppInit.initServices runs it, with the given body */
    private Runnable startup( AppInit.StartupBody body, LogCapture log )
    {
        return ( ) -> {
            if ( _status.begin( ) )
            {
                AppInit.runStartup( _status, body, _runner::isStopRequested, _nStopStarted::incrementAndGet, log.logger( ) );
            }
        };
    }

    @Test
    public void testStopDuringTheDatabaseWait( ) throws Exception
    {
        CountDownLatch firstAttempt = new CountDownLatch( 1 );
        AtomicInteger nAttempts = new AtomicInteger( );
        try ( LogCapture log = new LogCapture( LOGGER ) )
        {
            _runner.submit( _executor, startup( ( ) -> {
                // the wait for a database that is down, 60 s between two attempts
                _runner.runInterruptibly( ( ) -> DatabaseStartupWait.waitForDatabase( ( ) -> {
                    nAttempts.incrementAndGet( );
                    firstAttempt.countDown( );
                    throw new SQLException( "down" );
                }, 100, 60_000L, Thread::sleep, log.logger( ), 0, _runner::isStopRequested ) );
                return 1;
            }, log ) );
            assertTrue( firstAttempt.await( 10, TimeUnit.SECONDS ) );
            assertEquals( StartupState.STARTING, _status.getState( ) );

            long lStart = System.nanoTime( );
            assertEquals( StartupRunner.StopOutcome.STOPPED, AppInit.stopStartup( _status, _runner, 10_000L, log.logger( ) ) );
            // the delay of 60 s is not waited for
            assertTrue( TimeUnit.NANOSECONDS.toMillis( System.nanoTime( ) - lStart ) < 5_000L );
            assertEquals( 1, nAttempts.get( ) );
            assertEquals( StartupState.FAILED, _status.getState( ) );
            assertTrue( _status.isInterrupted( ) );
            assertEquals( StartupInterruptedException.MESSAGE, _status.getFailureCause( ) );
            // what the startup started is stopped
            assertEquals( 1, _nStopStarted.get( ) );
            // "stopped", never "failed"
            assertTrue( log.messages( Level.INFO ).contains( StartupInterruptedException.MESSAGE ), log.messages( Level.INFO ).toString( ) );
            assertTrue( log.messages( Level.ERROR ).stream( ).noneMatch( m -> m.contains( "startup of the Lutece services failed" ) ) );
        }
    }

    @Test
    public void testStopBetweenTwoPhases( ) throws Exception
    {
        CountDownLatch inFirstPhase = new CountDownLatch( 1 );
        CountDownLatch endFirstPhase = new CountDownLatch( 1 );
        AtomicInteger nSecondPhase = new AtomicInteger( );
        try ( LogCapture log = new LogCapture( LOGGER ) )
        {
            _runner.submit( _executor, startup( ( ) -> {
                // a phase that is not interruptible (a Liquibase run): it goes to its end
                inFirstPhase.countDown( );
                endFirstPhase.await( );
                if ( _runner.isStopRequested( ) )
                {
                    throw new StartupInterruptedException( );
                }
                nSecondPhase.incrementAndGet( );
                return 1;
            }, log ) );
            assertTrue( inFirstPhase.await( 10, TimeUnit.SECONDS ) );
            CompletableFuture<StartupRunner.StopOutcome> stop = CompletableFuture
                    .supplyAsync( ( ) -> AppInit.stopStartup( _status, _runner, 10_000L, log.logger( ) ) );
            while ( !_runner.isStopRequested( ) )
            {
                Thread.sleep( 10 );
            }
            // the phase is not interrupted
            assertEquals( 1, endFirstPhase.getCount( ) );
            assertFalse( stop.isDone( ) );
            endFirstPhase.countDown( );
            assertEquals( StartupRunner.StopOutcome.STOPPED, stop.get( 10, TimeUnit.SECONDS ) );
            assertEquals( 0, nSecondPhase.get( ) );
            assertEquals( StartupState.FAILED, _status.getState( ) );
            assertTrue( _status.isInterrupted( ) );
            assertEquals( 1, _nStopStarted.get( ) );
            assertEquals( 0, log.countWarnOrMore( ) );
        }
    }

    @Test
    public void testStopBeforeTheStartupBegins( ) throws Exception
    {
        CountDownLatch blocker = new CountDownLatch( 1 );
        AtomicInteger nRun = new AtomicInteger( );
        try ( LogCapture log = new LogCapture( LOGGER ) )
        {
            // the only thread of the executor is busy: the startup is queued
            _executor.submit( ( ) -> {
                blocker.await( );
                return null;
            } );
            _runner.submit( _executor, startup( ( ) -> nRun.incrementAndGet( ), log ) );
            assertEquals( StartupRunner.StopOutcome.CANCELLED_BEFORE_BEGIN, AppInit.stopStartup( _status, _runner, 10_000L, log.logger( ) ) );
            blocker.countDown( );
            _executor.shutdown( );
            assertTrue( _executor.awaitTermination( 10, TimeUnit.SECONDS ) );
            assertEquals( 0, nRun.get( ) );
            assertEquals( StartupState.FAILED, _status.getState( ) );
            assertTrue( _status.isInterrupted( ) );
            assertEquals( 0, log.countWarnOrMore( ) );
        }
    }

    @Test
    public void testStopTimeout( ) throws Exception
    {
        CountDownLatch inPhase = new CountDownLatch( 1 );
        CountDownLatch endPhase = new CountDownLatch( 1 );
        try ( LogCapture log = new LogCapture( LOGGER ) )
        {
            _runner.submit( _executor, startup( ( ) -> {
                inPhase.countDown( );
                endPhase.await( );
                return 1;
            }, log ) );
            assertTrue( inPhase.await( 10, TimeUnit.SECONDS ) );
            assertEquals( StartupRunner.StopOutcome.TIMEOUT, AppInit.stopStartup( _status, _runner, 100L, log.logger( ) ) );
            assertEquals( 1, log.messages( Level.WARN ).size( ) );
            endPhase.countDown( );
        }
    }

    @Test
    public void testStopAfterTheStartupDoesNothing( )
    {
        try ( LogCapture log = new LogCapture( LOGGER ) )
        {
            assertTrue( _runner.run( startup( ( ) -> {
                _status.started( );
                return 1;
            }, log ) ) );
            assertEquals( StartupRunner.StopOutcome.NOT_RUNNING, AppInit.stopStartup( _status, _runner, 10_000L, log.logger( ) ) );
            assertEquals( StartupState.STARTED, _status.getState( ) );
            assertEquals( 0, _nStopStarted.get( ) );
        }
    }

    @Test
    public void testFailureWithoutStopIsAnError( )
    {
        try ( LogCapture log = new LogCapture( LOGGER ) )
        {
            _runner.run( startup( ( ) -> {
                throw new IllegalStateException( "plugin failure" );
            }, log ) );
            assertEquals( StartupState.FAILED, _status.getState( ) );
            assertFalse( _status.isInterrupted( ) );
            assertEquals( 1, _nStopStarted.get( ) );
            assertEquals( 1, log.messages( Level.ERROR ).size( ) );
            assertTrue( log.messages( Level.ERROR ).get( 0 ).contains( "startup of the Lutece services failed" ) );
        }
    }

    @Test
    public void testFailureAfterTheStopIsNotAnError( )
    {
        try ( LogCapture log = new LogCapture( LOGGER ) )
        {
            _status.begin( );
            // the class loader of the application closes under the startup once the application is stopping
            AppInit.runStartup( _status, ( ) -> {
                throw new NoClassDefFoundError( "org/ehcache/jsr107/EhcacheCachingProvider" );
            }, ( ) -> true, _nStopStarted::incrementAndGet, log.logger( ) );
            assertEquals( StartupState.FAILED, _status.getState( ) );
            assertTrue( _status.isInterrupted( ) );
            assertEquals( 1, _nStopStarted.get( ) );
            assertEquals( 0, log.countWarnOrMore( ) );
            assertEquals( 1, log.messages( Level.INFO ).size( ) );
        }
    }

    @Test
    public void testTheStartupRunsOnce( )
    {
        AtomicInteger nRun = new AtomicInteger( );
        assertTrue( _runner.run( nRun::incrementAndGet ) );
        assertFalse( _runner.run( nRun::incrementAndGet ) );
        assertFalse( _runner.submit( _executor, nRun::incrementAndGet ) );
        assertEquals( 1, nRun.get( ) );
    }

    @Test
    public void testNoAttemptOnceStopped( ) throws Exception
    {
        AtomicInteger nAttempts = new AtomicInteger( );
        try ( LogCapture log = new LogCapture( LOGGER ) )
        {
            assertThrows( StartupInterruptedException.class, ( ) -> DatabaseStartupWait.waitForDatabase( nAttempts::incrementAndGet, 5, 1, l -> {
            }, log.logger( ), 0, ( ) -> true ) );
            assertEquals( 0, nAttempts.get( ) );

            // an attempt that fails once the application is stopping is not a database failure
            AtomicInteger nCalls = new AtomicInteger( );
            boolean [ ] stop = {
                    false
            };
            StartupInterruptedException e = assertThrows( StartupInterruptedException.class, ( ) -> DatabaseStartupWait.waitForDatabase( ( ) -> {
                nCalls.incrementAndGet( );
                stop [0] = true;
                throw new SQLException( "connection closed" );
            }, 5, 1, l -> {
            }, log.logger( ), 0, ( ) -> stop [0] ) );
            assertEquals( 1, nCalls.get( ) );
            assertEquals( 1, e.getSuppressed( ).length );
            assertEquals( 0, log.countWarnOrMore( ) );
        }
    }

    @Test
    public void testStopInterruptsOnlyTheInterruptibleSection( ) throws Exception
    {
        CountDownLatch inSection = new CountDownLatch( 1 );
        CountDownLatch afterSection = new CountDownLatch( 1 );
        CountDownLatch release = new CountDownLatch( 1 );
        boolean [ ] interruptedAfter = {
                true
        };
        _runner.submit( _executor, ( ) -> {
            try
            {
                _runner.runInterruptibly( ( ) -> {
                    inSection.countDown( );
                    Thread.sleep( 60_000L );
                } );
            }
            catch( Exception e )
            {
                // interrupted by the stop
            }
            // the interruption is consumed by the section: the rest of the startup is not interrupted
            interruptedAfter [0] = Thread.currentThread( ).isInterrupted( );
            afterSection.countDown( );
            try
            {
                release.await( );
            }
            catch( InterruptedException e )
            {
                interruptedAfter [0] = true;
            }
        } );
        assertTrue( inSection.await( 10, TimeUnit.SECONDS ) );
        CompletableFuture<StartupRunner.StopOutcome> stop = CompletableFuture.supplyAsync( ( ) -> _runner.stop( 10_000L ) );
        assertTrue( afterSection.await( 10, TimeUnit.SECONDS ) );
        release.countDown( );
        assertEquals( StartupRunner.StopOutcome.STOPPED, stop.get( 10, TimeUnit.SECONDS ) );
        assertFalse( interruptedAfter [0] );
        // a new section does not run once the stop is requested
        assertThrows( StartupInterruptedException.class, ( ) -> _runner.runInterruptibly( ( ) -> {
        } ) );
    }
}
