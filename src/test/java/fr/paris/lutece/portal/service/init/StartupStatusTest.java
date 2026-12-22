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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;

/**
 * Tests of the startup state machine
 */
public class StartupStatusTest
{
    @Test
    public void testInitialState( )
    {
        StartupStatus status = new StartupStatus( );
        assertEquals( StartupState.STARTING, status.getState( ) );
        assertFalse( status.isAttempted( ) );
        assertNull( status.getFailureCause( ) );
    }

    @Test
    public void testStartupIsAttemptedOnce( )
    {
        StartupStatus status = new StartupStatus( );
        assertTrue( status.begin( ) );
        assertTrue( status.isAttempted( ) );
        assertEquals( StartupState.STARTING, status.getState( ) );
        assertFalse( status.begin( ) );
    }

    @Test
    public void testStarted( )
    {
        StartupStatus status = new StartupStatus( );
        status.begin( );
        status.started( );
        assertEquals( StartupState.STARTED, status.getState( ) );
        assertFalse( status.begin( ) );
        assertEquals( StartupState.STARTED, status.getState( ) );
    }

    @Test
    public void testFailedIsFinal( )
    {
        StartupStatus status = new StartupStatus( );
        status.begin( );
        status.failed( new LuteceInitException( "pool failed", new RuntimeException( "wrapper", new SQLException( "connection refused" ) ) ) );
        assertEquals( StartupState.FAILED, status.getState( ) );
        assertEquals( "pool failed", status.getFailureCause( ) );
        assertEquals( "connection refused", status.getFailureDetails( ) );

        // neither a later success nor a new attempt changes a failure
        status.started( );
        assertEquals( StartupState.FAILED, status.getState( ) );
        assertFalse( status.begin( ) );
        assertEquals( StartupState.FAILED, status.getState( ) );
    }

    @Test
    public void testFailedWithoutCause( )
    {
        StartupStatus status = new StartupStatus( );
        status.begin( );
        status.failed( new IllegalStateException( "boom" ) );
        assertEquals( "boom", status.getFailureCause( ) );
        assertNull( status.getFailureDetails( ) );
    }

    @Test
    public void testInterruptedByStop( )
    {
        // LUT-36272: a startup stopped by the stop of the application is FAILED, and known as interrupted
        StartupStatus status = new StartupStatus( );
        status.begin( );
        assertFalse( status.isInterrupted( ) );
        status.failed( new StartupInterruptedException( ) );
        assertEquals( StartupState.FAILED, status.getState( ) );
        assertTrue( status.isInterrupted( ) );
        assertEquals( StartupInterruptedException.MESSAGE, status.getFailureCause( ) );

        StartupStatus failed = new StartupStatus( );
        failed.begin( );
        failed.failed( new IllegalStateException( "plugin failure" ) );
        assertFalse( failed.isInterrupted( ) );
    }

    @Test
    public void testStoppedBeforeBegin( )
    {
        // LUT-36272: the application stopped before the startup task began: attempted, FAILED as interrupted, never run afterwards
        StartupStatus status = new StartupStatus( );
        status.stoppedBeforeBegin( );
        assertTrue( status.isAttempted( ) );
        assertEquals( StartupState.FAILED, status.getState( ) );
        assertTrue( status.isInterrupted( ) );
        assertFalse( status.begin( ) );

        // once begun, it does nothing
        StartupStatus begun = new StartupStatus( );
        begun.begin( );
        begun.stoppedBeforeBegin( );
        assertEquals( StartupState.STARTING, begun.getState( ) );
    }
}
