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

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Runs the startup of the services once, in the background or on the current thread, and stops it when the application is stopped during it.
 * <p>
 * The stop sets a flag that the startup reads between its phases ({@link #isStopRequested( )}); the thread of the startup is interrupted only
 * while it runs an interruptible section ({@link #runInterruptibly(Section)}: the wait for the database), never inside a phase that changes the
 * database (Liquibase scripts for instance), which runs to its end. The stop then waits, for a bounded time, for the end of the startup.
 * </p>
 */
final class StartupRunner
{
    /** What the stop did */
    enum StopOutcome
    {
        /** the startup was not running: never submitted, or already ended */
        NOT_RUNNING,
        /** the startup was submitted but had not begun: it will not run */
        CANCELLED_BEFORE_BEGIN,
        /** the startup was running and has ended */
        STOPPED,
        /** the startup was running and has not ended within the delay */
        TIMEOUT
    }

    /**
     * A section of the startup
     */
    @FunctionalInterface
    interface Section
    {
        /**
         * @throws Exception
         *             if the section fails
         */
        void run( ) throws Exception;
    }

    private enum State
    {
        NEW, SUBMITTED, RUNNING, ENDED, CANCELLED
    }

    private State _state = State.NEW;
    private volatile boolean _bStopRequested;
    private Thread _interruptibleThread;
    private Thread _runningThread;
    private Future<?> _future;
    private final CountDownLatch _end = new CountDownLatch( 1 );

    /**
     * Submits the startup to the executor: it runs on a thread of the executor
     *
     * @param executor
     *            the executor
     * @param startup
     *            the startup
     * @return false if the startup was already submitted or run
     * @throws java.util.concurrent.RejectedExecutionException
     *             if the executor refuses the task (the startup can then be run on the current thread)
     */
    boolean submit( ExecutorService executor, Runnable startup )
    {
        synchronized( this )
        {
            if ( _state != State.NEW )
            {
                return false;
            }
            _state = State.SUBMITTED;
        }
        try
        {
            Future<?> future = executor.submit( ( ) -> run( startup ) );
            synchronized( this )
            {
                _future = future;
            }
        }
        catch( RuntimeException e )
        {
            synchronized( this )
            {
                _state = State.NEW;
            }
            throw e;
        }
        return true;
    }

    /**
     * Runs the startup on the current thread, unless it was stopped before it began or it has already run
     *
     * @param startup
     *            the startup
     * @return true if the startup ran
     */
    boolean run( Runnable startup )
    {
        synchronized( this )
        {
            if ( _state != State.NEW && _state != State.SUBMITTED )
            {
                return false;
            }
            _state = State.RUNNING;
            _runningThread = Thread.currentThread( );
        }
        try
        {
            startup.run( );
        }
        finally
        {
            synchronized( this )
            {
                _state = State.ENDED;
                _interruptibleThread = null;
                _runningThread = null;
            }
            // the thread may be a thread of a pool: it must not keep the interruption of the stop
            Thread.interrupted( );
            _end.countDown( );
        }
        return true;
    }

    /**
     * Runs a section that the stop may interrupt (a wait). If the stop is already requested, the section does not run.
     *
     * @param section
     *            the section
     * @throws StartupInterruptedException
     *             if the stop is already requested
     * @throws Exception
     *             the failure of the section
     */
    void runInterruptibly( Section section ) throws Exception
    {
        synchronized( this )
        {
            if ( _bStopRequested )
            {
                throw new StartupInterruptedException( );
            }
            _interruptibleThread = Thread.currentThread( );
        }
        try
        {
            section.run( );
        }
        finally
        {
            synchronized( this )
            {
                _interruptibleThread = null;
            }
            if ( _bStopRequested )
            {
                // the interruption of the stop is consumed here: the flag is enough for the rest of the startup
                Thread.interrupted( );
            }
        }
    }

    /**
     * Tells whether the stop is requested
     *
     * @return true if the stop is requested
     */
    boolean isStopRequested( )
    {
        return _bStopRequested;
    }

    /**
     * Requests the stop of the startup, and waits for its end
     *
     * @param lTimeoutMillis
     *            the maximum time to wait for the end of a running startup
     * @return what the stop did
     */
    StopOutcome stop( long lTimeoutMillis )
    {
        synchronized( this )
        {
            _bStopRequested = true;
            switch( _state )
            {
                case SUBMITTED:
                    _state = State.CANCELLED;
                    if ( _future != null )
                    {
                        _future.cancel( false );
                    }
                    return StopOutcome.CANCELLED_BEFORE_BEGIN;
                case RUNNING:
                    if ( _runningThread == Thread.currentThread( ) )
                    {
                        // stopped from the startup itself: the flag ends it at the next phase, nothing to wait for
                        return StopOutcome.NOT_RUNNING;
                    }
                    if ( _interruptibleThread != null )
                    {
                        _interruptibleThread.interrupt( );
                    }
                    break;
                default:
                    return StopOutcome.NOT_RUNNING;
            }
        }
        try
        {
            return _end.await( Math.max( 0, lTimeoutMillis ), TimeUnit.MILLISECONDS ) ? StopOutcome.STOPPED : StopOutcome.TIMEOUT;
        }
        catch( InterruptedException e )
        {
            Thread.currentThread( ).interrupt( );
            return StopOutcome.TIMEOUT;
        }
    }
}
