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

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * A task launched in the background that fails is written with its key: nothing else tells it
 */
public class BackgroundTaskLogTest extends LuteceTestCase
{
    @Test
    public void testFailedTaskIsWritten( )
    {
        try ( LogCapture log = new LogCapture( RunnableQueueItem.class.getName( ) ) )
        {
            assertFalse( new RunnableQueueItem( ( ) -> {
                throw new NoClassDefFoundError( "junit" );
            }, "junitKey", null ).execute( ) );
            assertEquals( 1, log.messages( Level.ERROR ).size( ) );
            assertTrue( log.messages( Level.ERROR ).get( 0 ).contains( "junitKey" ) );

            assertTrue( new RunnableQueueItem( ( ) -> {
            }, "junitKey", null ).execute( ) );
            assertEquals( 1, log.messages( Level.ERROR ).size( ) );
        }
    }

    /**
     * The threads without a key are counted one by one: a second one must not hide the first one
     */
    @Test
    public void testTasksWithoutKeyAreAllCounted( ) throws Exception
    {
        CountDownLatch started = new CountDownLatch( 2 );
        CountDownLatch end = new CountDownLatch( 1 );
        Runnable task = ( ) -> {
            started.countDown( );
            try
            {
                end.await( );
            }
            catch( InterruptedException e )
            {
                Thread.currentThread( ).interrupt( );
            }
        };
        ThreadLauncherDaemon daemon = new ThreadLauncherDaemon( );
        try
        {
            ThreadLauncherDaemon.addItemToQueue( task, null, null );
            ThreadLauncherDaemon.addItemToQueue( task, null, null );
            daemon.run( );
            // the daemon of the application may have taken one of them
            assertTrue( started.await( 30, TimeUnit.SECONDS ), "The two tasks run at the same time" );
            Field threads = ThreadLauncherDaemon.class.getDeclaredField( "_mapThreadByKey" );
            threads.setAccessible( true );
            assertFalse( ( (Map<?, ?>) threads.get( daemon ) ).containsKey( null ) );
        }
        finally
        {
            end.countDown( );
        }
    }
}
