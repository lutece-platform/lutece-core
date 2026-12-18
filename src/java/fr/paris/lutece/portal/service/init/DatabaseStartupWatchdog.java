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

import java.text.MessageFormat;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Log-only watchdog of the wait for the database at startup. An attempt to reach a database that accepts the connection but never answers (a
 * paused server) blocks in a socket read that cannot be interrupted: it is bounded only by the timeouts of the datasource. The wait is not
 * bounded here (an abandoned thread blocked in a socket read would leak); instead, while the wait runs, a single daemon thread logs a warning
 * after a first delay, then every minute, so that a blocked startup is visible in the log. The thread stops when the wait ends, whatever the
 * outcome.
 */
final class DatabaseStartupWatchdog implements AutoCloseable
{
    static final String PROPERTY_WATCHDOG_SECONDS = "lutece.startup.database.watchdog.seconds";
    static final int DEFAULT_WATCHDOG_SECONDS = 30;
    static final long REPEAT_MILLIS = 60_000L;
    static final String THREAD_NAME = "lutece-startup-db-watchdog";
    static final String MESSAGE = "Still waiting for the database after {0} s (attempt {1}/{2}): a database that accepts the connection but does not"
            + " answer is bounded only by the timeouts of the datasource (login/connect timeout)";

    private final ScheduledExecutorService _executor;
    private final long _lStart = System.nanoTime( );
    private final int _nMaxAttempts;
    private volatile int _nAttempt = 1;

    /**
     * Starts the watchdog
     *
     * @param lFirstMillis
     *            the delay before the first warning; 0 or less: no watchdog (no thread)
     * @param lRepeatMillis
     *            the delay between two warnings
     * @param nMaxAttempts
     *            the maximum number of attempts, for the message
     * @param warn
     *            logs a warning
     */
    DatabaseStartupWatchdog( long lFirstMillis, long lRepeatMillis, int nMaxAttempts, Consumer<String> warn )
    {
        _nMaxAttempts = nMaxAttempts;
        if ( lFirstMillis <= 0 )
        {
            _executor = null;
            return;
        }
        _executor = Executors.newSingleThreadScheduledExecutor( runnable -> {
            Thread thread = new Thread( runnable, THREAD_NAME );
            thread.setDaemon( true );
            return thread;
        } );
        _executor.scheduleWithFixedDelay( ( ) -> warn.accept( getMessage( ) ), lFirstMillis, Math.max( 1, lRepeatMillis ), TimeUnit.MILLISECONDS );
    }

    /**
     * Sets the current attempt
     *
     * @param nAttempt
     *            the attempt number, from 1
     */
    void setAttempt( int nAttempt )
    {
        _nAttempt = nAttempt;
    }

    /**
     * @return the warning for the current attempt and elapsed time
     */
    String getMessage( )
    {
        long lSeconds = TimeUnit.NANOSECONDS.toSeconds( System.nanoTime( ) - _lStart );
        return MessageFormat.format( MESSAGE, String.valueOf( lSeconds ), String.valueOf( _nAttempt ), String.valueOf( _nMaxAttempts ) );
    }

    /**
     * Waits for the end of the thread, after {@link #close()}
     *
     * @param lMillis
     *            the maximum time to wait
     * @return true if no thread is running
     * @throws InterruptedException
     *             if interrupted
     */
    boolean awaitTermination( long lMillis ) throws InterruptedException
    {
        return _executor == null || _executor.awaitTermination( lMillis, TimeUnit.MILLISECONDS );
    }

    /**
     * Stops the watchdog: the wait has ended
     */
    @Override
    public void close( )
    {
        if ( _executor != null )
        {
            _executor.shutdownNow( );
        }
    }
}
