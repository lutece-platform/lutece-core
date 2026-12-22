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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import jakarta.enterprise.concurrent.ManagedTask;

/**
 * LUT-36272: the startup of the services runs in the background, as a managed task
 */
public class AppInitListenerTest
{
    @Test
    public void testNoManagedExecutorOutsideTheServer( )
    {
        // no JNDI in the unit tests: the services are started on the deployment thread
        assertNull( AppInitListener.lookupManagedExecutor( ) );
    }

    @Test
    public void testManagedTask( )
    {
        AtomicInteger nRun = new AtomicInteger( );
        Runnable task = AppInitListener.managedTask( nRun::incrementAndGet );
        ManagedTask managed = assertInstanceOf( ManagedTask.class, task );
        assertEquals( AppInitListener.TASK_NAME, managed.getExecutionProperties( ).get( ManagedTask.IDENTITY_NAME ) );
        assertEquals( "true", managed.getExecutionProperties( ).get( ManagedTask.LONGRUNNING_HINT ) );
        task.run( );
        assertEquals( 1, nRun.get( ) );
    }

    @Test
    public void testStopTimeout( )
    {
        assertEquals( AppInitListener.DEFAULT_STOP_TIMEOUT_SECONDS * 1000L, AppInitListener.getStopTimeoutMillis( ) );
    }
}
