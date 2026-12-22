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

/**
 * The startup state of the application: one attempt, then STARTED or FAILED for good.
 */
final class StartupStatus
{
    private volatile StartupState _state = StartupState.STARTING;
    private volatile boolean _bAttempted;
    private volatile String _strFailureCause;
    private volatile String _strFailureDetails;
    private volatile boolean _bInterrupted;

    /**
     * Marks the beginning of the startup
     *
     * @return true if the startup can begin, false if it has already been attempted (the startup is run only once)
     */
    synchronized boolean begin( )
    {
        if ( _bAttempted )
        {
            return false;
        }
        _bAttempted = true;
        _state = StartupState.STARTING;
        return true;
    }

    /**
     * Marks the startup as successful, unless it has already failed
     */
    synchronized void started( )
    {
        if ( _state == StartupState.STARTING )
        {
            _state = StartupState.STARTED;
        }
    }

    /**
     * Marks the startup as failed: final
     *
     * @param cause
     *            the cause of the failure
     */
    synchronized void failed( Throwable cause )
    {
        _state = StartupState.FAILED;
        _bInterrupted = cause instanceof StartupInterruptedException;
        _strFailureCause = ( cause != null ) ? cause.getMessage( ) : null;
        String strDetails = null;
        Throwable t = ( cause != null ) ? cause.getCause( ) : null;
        while ( t != null )
        {
            strDetails = t.getMessage( );
            t = t.getCause( );
        }
        _strFailureDetails = strDetails;
    }

    /**
     * Marks a startup that was stopped before it began (the application stopped first): attempted, and failed as interrupted. Does nothing if
     * the startup has already begun.
     */
    synchronized void stoppedBeforeBegin( )
    {
        if ( !_bAttempted )
        {
            _bAttempted = true;
            failed( new StartupInterruptedException( ) );
        }
    }

    /**
     * @return true if the startup failed because it was stopped by the stop of the application
     */
    boolean isInterrupted( )
    {
        return _bInterrupted;
    }

    /**
     * @return the state
     */
    StartupState getState( )
    {
        return _state;
    }

    /**
     * @return true if the startup has been attempted
     */
    boolean isAttempted( )
    {
        return _bAttempted;
    }

    /**
     * @return the message of the failure, null if none
     */
    String getFailureCause( )
    {
        return _strFailureCause;
    }

    /**
     * @return the message of the deepest cause of the failure, null if none
     */
    String getFailureDetails( )
    {
        return _strFailureDetails;
    }
}
