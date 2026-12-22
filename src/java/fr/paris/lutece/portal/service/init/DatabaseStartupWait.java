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

import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.sql.SQLException;
import java.util.function.BooleanSupplier;

import org.apache.logging.log4j.Logger;

/**
 * Waits for the database at startup, before the services that use it (Liquibase scripts for instance): the attempt (pool creation and
 * first connection) is made several times with a delay, as long as the failure is a connection failure. Any other failure is final at
 * once.
 *
 * Properties: <code>lutece.startup.database.attempts</code> (default {@value #DEFAULT_ATTEMPTS}) and
 * <code>lutece.startup.database.delay</code> in seconds (default {@value #DEFAULT_DELAY_SECONDS}).
 *
 * The wait ends with a {@link StartupInterruptedException}, without logging a database failure, when the application is stopped during it: the
 * stop is read before each attempt and after a failed attempt, and the delay between two attempts ends at once when the thread is interrupted.
 */
final class DatabaseStartupWait
{
    static final String PROPERTY_ATTEMPTS = "lutece.startup.database.attempts";
    static final String PROPERTY_DELAY = "lutece.startup.database.delay";
    static final int DEFAULT_ATTEMPTS = 5;
    static final int DEFAULT_DELAY_SECONDS = 5;

    /**
     * One attempt to reach the database
     */
    @FunctionalInterface
    interface Attempt
    {
        /**
         * @throws Exception
         *             if the database could not be reached
         */
        void run( ) throws Exception;
    }

    /**
     * Waits between two attempts
     */
    @FunctionalInterface
    interface Sleeper
    {
        /**
         * @param lMillis
         *            the delay in milliseconds
         * @throws InterruptedException
         *             if the thread is interrupted
         */
        void sleep( long lMillis ) throws InterruptedException;
    }

    private DatabaseStartupWait( )
    {
    }

    /**
     * Runs the attempt until it succeeds, at most nAttempts times, waiting lDelayMillis between two attempts. The first failure is logged
     * with its stack, the later ones on one line.
     *
     * @param attempt
     *            the attempt
     * @param nAttempts
     *            the maximum number of attempts (at least 1)
     * @param lDelayMillis
     *            the delay between two attempts
     * @param sleeper
     *            waits between two attempts
     * @param logger
     *            the logger
     * @throws DatabaseUnavailableException
     *             if the database is still not reachable after the last attempt (already logged)
     * @throws Exception
     *             the failure of the attempt, unchanged, if it is not a connection failure (not retried, not logged here)
     */
    static void waitForDatabase( Attempt attempt, int nAttempts, long lDelayMillis, Sleeper sleeper, Logger logger ) throws Exception
    {
        waitForDatabase( attempt, nAttempts, lDelayMillis, sleeper, logger, null );
    }

    /**
     * Same as {@link #waitForDatabase(Attempt, int, long, Sleeper, Logger)}, with a log-only watchdog: while the wait runs, a warning is logged
     * after lWatchdogMillis, then every minute (see {@link DatabaseStartupWatchdog}). The watchdog is stopped when the wait ends, whatever the
     * outcome.
     *
     * @param attempt
     *            the attempt
     * @param nAttempts
     *            the maximum number of attempts (at least 1)
     * @param lDelayMillis
     *            the delay between two attempts
     * @param sleeper
     *            waits between two attempts
     * @param logger
     *            the logger
     * @param lWatchdogMillis
     *            the delay before the first warning of the watchdog; 0 or less: no watchdog
     * @throws Exception
     *             see {@link #waitForDatabase(Attempt, int, long, Sleeper, Logger)}
     */
    static void waitForDatabase( Attempt attempt, int nAttempts, long lDelayMillis, Sleeper sleeper, Logger logger, long lWatchdogMillis )
            throws Exception
    {
        waitForDatabase( attempt, nAttempts, lDelayMillis, sleeper, logger, lWatchdogMillis, ( ) -> false );
    }

    /**
     * Same as {@link #waitForDatabase(Attempt, int, long, Sleeper, Logger, long)}, ended by the stop of the application: before each attempt and
     * after a failed attempt, the wait ends with a {@link StartupInterruptedException} if stopRequested gives true.
     *
     * @param attempt
     *            the attempt
     * @param nAttempts
     *            the maximum number of attempts (at least 1)
     * @param lDelayMillis
     *            the delay between two attempts
     * @param sleeper
     *            waits between two attempts
     * @param logger
     *            the logger
     * @param lWatchdogMillis
     *            the delay before the first warning of the watchdog; 0 or less: no watchdog
     * @param stopRequested
     *            tells whether the stop of the application is requested
     * @throws StartupInterruptedException
     *             if the stop is requested, or the delay is interrupted
     * @throws Exception
     *             see {@link #waitForDatabase(Attempt, int, long, Sleeper, Logger)}
     */
    static void waitForDatabase( Attempt attempt, int nAttempts, long lDelayMillis, Sleeper sleeper, Logger logger, long lWatchdogMillis,
            BooleanSupplier stopRequested ) throws Exception
    {
        try ( DatabaseStartupWatchdog watchdog = new DatabaseStartupWatchdog( lWatchdogMillis, DatabaseStartupWatchdog.REPEAT_MILLIS,
                Math.max( 1, nAttempts ), logger::warn ) )
        {
            waitForDatabase( attempt, nAttempts, lDelayMillis, sleeper, logger, watchdog, stopRequested );
        }
    }

    /**
     * Runs the attempts, telling the watchdog (if any) the current attempt
     */
    static void waitForDatabase( Attempt attempt, int nAttempts, long lDelayMillis, Sleeper sleeper, Logger logger, DatabaseStartupWatchdog watchdog )
            throws Exception
    {
        waitForDatabase( attempt, nAttempts, lDelayMillis, sleeper, logger, watchdog, ( ) -> false );
    }

    /**
     * Runs the attempts, telling the watchdog (if any) the current attempt, until the stop of the application is requested
     */
    static void waitForDatabase( Attempt attempt, int nAttempts, long lDelayMillis, Sleeper sleeper, Logger logger, DatabaseStartupWatchdog watchdog,
            BooleanSupplier stopRequested ) throws Exception
    {
        int nMax = Math.max( 1, nAttempts );
        long lDelay = Math.max( 0, lDelayMillis );
        for ( int i = 1;; i++ )
        {
            if ( stopRequested.getAsBoolean( ) )
            {
                throw new StartupInterruptedException( );
            }
            if ( watchdog != null )
            {
                watchdog.setAttempt( i );
            }
            try
            {
                attempt.run( );
                if ( i > 1 )
                {
                    logger.info( "The database is reachable (attempt {}/{})", i, nMax );
                }
                return;
            }
            catch( Exception e )
            {
                if ( stopRequested.getAsBoolean( ) )
                {
                    // the attempt failed because, or while, the application stops: not a database failure to report
                    StartupInterruptedException interrupted = new StartupInterruptedException( );
                    interrupted.addSuppressed( e );
                    throw interrupted;
                }
                if ( !isConnectionFailure( e ) )
                {
                    throw e;
                }
                boolean bLast = i >= nMax;
                String strNext = bLast ? "no more attempt" : ( "next attempt in " + lDelay + " ms" );
                if ( i == 1 )
                {
                    logger.error( "The database is not reachable (attempt 1/{}), {}", nMax, strNext, e );
                }
                else
                {
                    logger.error( "The database is still not reachable (attempt {}/{}), {}: {}", i, nMax, strNext, e.getMessage( ) );
                }
                if ( bLast )
                {
                    throw new DatabaseUnavailableException( "The database is not reachable after " + nMax + " attempts", e );
                }
            }
            try
            {
                sleeper.sleep( lDelay );
            }
            catch( InterruptedException e )
            {
                // only the stop of the application interrupts the startup
                Thread.currentThread( ).interrupt( );
                StartupInterruptedException interrupted = new StartupInterruptedException( );
                interrupted.addSuppressed( e );
                throw interrupted;
            }
        }
    }

    /**
     * Tells whether a failure is a failure to reach the database (that may heal), rather than a configuration error
     *
     * @param e
     *            the failure
     * @return true for a connection failure
     */
    static boolean isConnectionFailure( Throwable e )
    {
        Throwable t = e;
        int nDepth = 0;
        while ( t != null && nDepth++ < 20 )
        {
            if ( t instanceof SQLException || t instanceof SocketException || t instanceof SocketTimeoutException
                    || t instanceof UnknownHostException )
            {
                return true;
            }
            t = t.getCause( );
        }
        return false;
    }
}
