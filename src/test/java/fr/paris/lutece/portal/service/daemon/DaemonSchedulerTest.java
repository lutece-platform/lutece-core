/*
 * Copyright (c) 2002-2022, City of Paris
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

import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.daemon.mocks.ExecutorServiceForDaemonTests;
import fr.paris.lutece.portal.service.daemon.mocks.TestExecutorService;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.enterprise.concurrent.ManagedThreadFactory;
import jakarta.inject.Inject;

public class DaemonSchedulerTest extends LuteceTestCase
{
    private @Inject ManagedThreadFactory _managedThreadFactory;
    private @Inject ManagedScheduledExecutorService _managedScheduledExecutorService;
    
    @Test
    public void testEnqueueCoalesce()
            throws ClassNotFoundException, InstantiationException, IllegalAccessException, InterruptedException, BrokenBarrierException, TimeoutException
    {
        testEnqueueCoalesce(false);
    }

    @Test
    public void testEnqueueCoalesceDaemonThrows()
            throws ClassNotFoundException, InstantiationException, IllegalAccessException, InterruptedException, BrokenBarrierException, TimeoutException
    {
        testEnqueueCoalesce(true);
    }

    /**
     * test if the enqueue coalesce service does not fail when a daemon throws a RunTimeException
     *
     * @throws ClassNotFoundException
     * @throws InstantiationException
     * @throws IllegalAccessException
     * @throws InterruptedException
     * @throws BrokenBarrierException
     * @throws TimeoutException
     */
    private void testEnqueueCoalesce(boolean shouldThrow)
            throws ClassNotFoundException, InstantiationException, IllegalAccessException, InterruptedException, BrokenBarrierException, TimeoutException
    {
        String strMethodName = new Object()
        {
        }.getClass().getEnclosingMethod().getName();
        DaemonScheduler scheduler = buildDaemonScheduler();
        try
        {
            DaemonEntry executing = TestDaemon.makeDaemonEntry("JUNIT-executing" + strMethodName + shouldThrow);
            TestDaemon executingDaemon = (TestDaemon) executing.getDaemon();
            executingDaemon.setRunThrows(shouldThrow);
            assertTrue(scheduler.enqueue(executing, 0L, TimeUnit.MILLISECONDS));
            executingDaemon.go();
            DaemonEntry inqueue = TestDaemon.makeDaemonEntry("JUNIT-inqueue");
            TestDaemon inqueueDaemon = (TestDaemon) inqueue.getDaemon();
            inqueueDaemon.setRunThrows(shouldThrow);
            assertTrue(scheduler.enqueue(inqueue, 0L, TimeUnit.MILLISECONDS));
            assertTrue(scheduler.enqueue(inqueue, 0L, TimeUnit.MILLISECONDS));
            executingDaemon.waitForCompletion();
            inqueueDaemon.go();
            inqueueDaemon.waitForCompletion();
            try
            {
                inqueueDaemon.go(200, TimeUnit.MILLISECONDS);
                fail("Daemon started twice but should have been coalesced");
            } catch (TimeoutException e)
            {

            }
        } catch (InterruptedException | BrokenBarrierException | TimeoutException | InvocationTargetException | NoSuchMethodException e  )
        {
            fail(e.getMessage());
        } finally
        {
            scheduler.shutdown();
        }
    }
    
    /**
     * Unscheduling a daemon that is no longer scheduled (it was stopped while one of its runs was already planned) is a
     * normal race: it must not be logged as an error.
     */
    @Test
    public void testUnscheduleOfADaemonNotScheduledLogsNoError( ) throws Exception
    {
        DaemonScheduler scheduler = buildDaemonScheduler( );
        try ( fr.paris.lutece.portal.service.util.ErrorLogCapture capture = new fr.paris.lutece.portal.service.util.ErrorLogCapture( ) )
        {
            scheduler.unSchedule( TestDaemon.makeDaemonEntry( "JUNIT-never-scheduled" ) );
            assertTrue( capture.getErrors( ).isEmpty( ), "errors logged: " + capture.getErrors( ) );
        }
        finally
        {
            scheduler.shutdown( );
        }
    }

    /**
     * LUT-36335: a run refused by the executor is logged and does not end the coordinator thread; its slot is freed, so the daemon can run again
     */
    @Test
    public void testCoordinatorSurvivesARefusedRun( ) throws Exception
    {
        java.util.concurrent.atomic.AtomicBoolean bRefuse = new java.util.concurrent.atomic.AtomicBoolean( true );
        java.util.concurrent.CountDownLatch refusal = new java.util.concurrent.CountDownLatch( 1 );
        ExecutorService executor = new ExecutorServiceForDaemonTests( ( ) -> new TestExecutorService( runnable -> {
            if ( bRefuse.getAndSet( false ) )
            {
                refusal.countDown( );
                throw new java.util.concurrent.RejectedExecutionException( "refused by the test" );
            }
            new Thread( runnable ).start( );
        } ) );
        DaemonScheduler scheduler = new DaemonScheduler( );
        scheduler.initDaemonScheduler( new LinkedBlockingQueue<>( ), executor, _managedThreadFactory, _managedScheduledExecutorService );
        try ( fr.paris.lutece.portal.service.util.ErrorLogCapture capture = new fr.paris.lutece.portal.service.util.ErrorLogCapture( ) )
        {
            DaemonEntry refused = TestDaemon.makeDaemonEntry( "JUNIT-refused-run" );
            assertTrue( scheduler.enqueue( refused, 0L, TimeUnit.MILLISECONDS ) );

            // wait for the refusal: runs queued together are started in any order, the other daemon could be the refused one
            assertTrue( refusal.await( 10, TimeUnit.SECONDS ), "the run was not refused" );

            // the coordinator is still alive: another daemon runs
            DaemonEntry other = TestDaemon.makeDaemonEntry( "JUNIT-after-refused-run" );
            TestDaemon otherDaemon = (TestDaemon) other.getDaemon( );
            assertTrue( scheduler.enqueue( other, 0L, TimeUnit.MILLISECONDS ) );
            otherDaemon.go( );
            otherDaemon.waitForCompletion( );

            // the slot of the refused run was freed: the daemon runs again
            TestDaemon refusedDaemon = (TestDaemon) refused.getDaemon( );
            assertTrue( scheduler.enqueue( refused, 0L, TimeUnit.MILLISECONDS ) );
            refusedDaemon.go( );
            refusedDaemon.waitForCompletion( );

            assertTrue( capture.getErrors( ).stream( ).anyMatch( strError -> strError.contains( "JUNIT-refused-run" ) ),
                    "the refused run is logged: " + capture.getErrors( ) );
        }
        finally
        {
            scheduler.shutdown( );
        }
    }

    /**
     * LUT-36335: when the periodic task of a scheduled daemon fails to enqueue a run, the schedule goes on and the next period runs the daemon
     */
    @Test
    public void testScheduleSurvivesAFailedEnqueue( ) throws Exception
    {
        java.util.concurrent.atomic.AtomicBoolean bFail = new java.util.concurrent.atomic.AtomicBoolean( true );
        BlockingQueue<DaemonEntry> queue = new LinkedBlockingQueue<>( )
        {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean offer( DaemonEntry entry )
            {
                if ( bFail.getAndSet( false ) )
                {
                    throw new IllegalStateException( "enqueue failed by the test" );
                }
                return super.offer( entry );
            }
        };
        ExecutorService executor = new ExecutorServiceForDaemonTests( ( ) -> new TestExecutorService( runnable -> new Thread( runnable ).start( ) ) );
        DaemonScheduler scheduler = new DaemonScheduler( );
        scheduler.initDaemonScheduler( queue, executor, _managedThreadFactory, _managedScheduledExecutorService );
        DaemonEntry entry = TestDaemon.makeDaemonEntry( "JUNIT-schedule-after-failed-enqueue" );
        try ( fr.paris.lutece.portal.service.util.ErrorLogCapture capture = new fr.paris.lutece.portal.service.util.ErrorLogCapture( ) )
        {
            scheduler.schedule( entry, 0L, TimeUnit.MILLISECONDS );
            // the first period fails, the next one (1 s later) runs the daemon
            TestDaemon daemon = (TestDaemon) entry.getDaemon( );
            daemon.go( );
            daemon.waitForCompletion( );
            assertTrue( capture.getErrors( ).stream( ).anyMatch( strError -> strError.contains( "JUNIT-schedule-after-failed-enqueue" ) ),
                    "the failed enqueue is logged: " + capture.getErrors( ) );
        }
        finally
        {
            scheduler.unSchedule( entry );
            scheduler.shutdown( );
        }
    }

    /**
     * LUT-36336: the health of the scheduler tells when the coordinator thread is dead, and not during the shutdown
     */
    @Test
    public void testCoordinatorHealth( ) throws Exception
    {
        DaemonScheduler scheduler = buildDaemonScheduler( );
        try
        {
            assertTrue( scheduler.isCoordinatorAlive( ) );
            assertEquals( 0, scheduler.countEndedSchedules( ) );
            Thread coordinator = scheduler.getCoordinatorThread( );
            coordinator.interrupt( );
            coordinator.join( 10_000L );
            assertFalse( scheduler.isCoordinatorAlive( ), "the coordinator ended without a shutdown: it is reported dead" );
        }
        finally
        {
            scheduler.shutdown( );
        }
        assertTrue( scheduler.isCoordinatorAlive( ), "no false dead coordinator during the shutdown" );
    }

    /**
     * Build DaemonScheduler
     * 
     * @return
     */
    private DaemonScheduler buildDaemonScheduler( )
    {
        BlockingQueue<DaemonEntry> queue = new LinkedBlockingQueue<>( );
        ExecutorService executor = new ExecutorServiceForDaemonTests( ( ) -> new TestExecutorService( Runnable::run ) );
        DaemonScheduler scheduler = new DaemonScheduler( );
        scheduler.initDaemonScheduler( queue, executor, _managedThreadFactory, _managedScheduledExecutorService );
        return scheduler;
    }
}
