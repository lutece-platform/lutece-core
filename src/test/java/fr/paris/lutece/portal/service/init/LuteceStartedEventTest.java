/*
 * Copyright (c) 2002-2025, City of Paris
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

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;

/**
 * The {@link LuteceStartedEvent} is fired once, after the services are started, never after a failed startup (LUT-36268)
 */
public class LuteceStartedEventTest extends LuteceTestCase
{
    private static final String LOGGER_INIT = "lutece.init";

    @AfterEach
    public void resetObserver( )
    {
        TestLuteceStartedObserver._bThrow = false;
    }

    @Test
    public void testFiredOnceByTheStartup( ) throws Exception
    {
        // the startup of the test services fired it, and a new call of the startup (Payara fallback) does not fire it again
        assertEquals( StartupState.STARTED, AppInit.getStartupState( ) );
        assertTrue( getFiredFlag( ).get( ) );
        int nCount = TestLuteceStartedObserver.COUNT.get( );
        AppInit.initServices( null, "WEB-INF/conf/" );
        assertEquals( nCount, TestLuteceStartedObserver.COUNT.get( ) );
    }

    @Test
    public void testFiredOnceAfterStarted( )
    {
        StartupStatus status = startedStatus( );
        AtomicBoolean bFired = new AtomicBoolean( );
        int nCount = TestLuteceStartedObserver.COUNT.get( );
        assertTrue( AppInit.fireStartedEvent( status, bFired, 10, LogManager.getLogger( LOGGER_INIT ) ) );
        assertEquals( nCount + 1, TestLuteceStartedObserver.COUNT.get( ) );
        assertFalse( AppInit.fireStartedEvent( status, bFired, 10, LogManager.getLogger( LOGGER_INIT ) ) );
        assertEquals( nCount + 1, TestLuteceStartedObserver.COUNT.get( ) );
    }

    @Test
    public void testNotFiredWhenFailedOrStarting( )
    {
        int nCount = TestLuteceStartedObserver.COUNT.get( );
        StartupStatus status = new StartupStatus( );
        status.begin( );
        AtomicBoolean bFired = new AtomicBoolean( );
        assertFalse( AppInit.fireStartedEvent( status, bFired, 10, LogManager.getLogger( LOGGER_INIT ) ) );
        status.failed( new IllegalStateException( "database down" ) );
        // a failure is final: started( ) does not change it
        status.started( );
        assertEquals( StartupState.FAILED, status.getState( ) );
        assertFalse( AppInit.fireStartedEvent( status, bFired, 10, LogManager.getLogger( LOGGER_INIT ) ) );
        assertFalse( bFired.get( ) );
        assertEquals( nCount, TestLuteceStartedObserver.COUNT.get( ) );
    }

    @Test
    public void testThrowingObserverIsLogged( )
    {
        StartupStatus status = startedStatus( );
        TestLuteceStartedObserver._bThrow = true;
        int nCount = TestLuteceStartedObserver.COUNT.get( );
        List<LogEvent> listErrors = new CopyOnWriteArrayList<>( );
        LoggerContext context = (LoggerContext) LogManager.getContext( false );
        LoggerConfig loggerConfig = context.getConfiguration( ).getLoggerConfig( LOGGER_INIT );
        AbstractAppender appender = new AbstractAppender( "luteceStartedEventTest", null, null, true, Property.EMPTY_ARRAY )
        {
            @Override
            public void append( LogEvent event )
            {
                if ( LOGGER_INIT.equals( event.getLoggerName( ) ) && event.getLevel( ).isMoreSpecificThan( Level.ERROR ) )
                {
                    listErrors.add( event.toImmutable( ) );
                }
            }
        };
        appender.start( );
        loggerConfig.addAppender( appender, Level.ALL, null );
        context.updateLoggers( );
        try
        {
            Logger logger = LogManager.getLogger( LOGGER_INIT );
            assertTrue( AppInit.fireStartedEvent( status, new AtomicBoolean( ), 10, logger ) );
        }
        finally
        {
            loggerConfig.removeAppender( "luteceStartedEventTest" );
            context.updateLoggers( );
            appender.stop( );
        }
        assertEquals( nCount + 1, TestLuteceStartedObserver.COUNT.get( ) );
        assertEquals( StartupState.STARTED, status.getState( ) );
        assertEquals( 1, listErrors.size( ) );
        assertEquals( Level.ERROR, listErrors.get( 0 ).getLevel( ) );
        assertNotNull( listErrors.get( 0 ).getThrown( ) );
    }

    private static StartupStatus startedStatus( )
    {
        StartupStatus status = new StartupStatus( );
        status.begin( );
        status.started( );
        assertEquals( StartupState.STARTED, status.getState( ) );
        return status;
    }

    private static AtomicBoolean getFiredFlag( ) throws ReflectiveOperationException
    {
        Field field = AppInit.class.getDeclaredField( "_bStartedEventFired" );
        field.setAccessible( true );
        return (AtomicBoolean) field.get( null );
    }
}
