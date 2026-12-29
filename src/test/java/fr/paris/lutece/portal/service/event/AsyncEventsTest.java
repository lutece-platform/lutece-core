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
package fr.paris.lutece.portal.service.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.enterprise.inject.spi.CDI;

/**
 * The error of an asynchronous observer is written
 */
public class AsyncEventsTest extends LuteceTestCase
{
    private static final List<String> RECEIVED = new CopyOnWriteArrayList<>( );

    private final List<LogEvent> _listEvents = new CopyOnWriteArrayList<>( );
    private org.apache.logging.log4j.core.Logger _logger;
    private AbstractAppender _appender;

    /** An event */
    public static class TestAsyncEvent
    {
        private final boolean _bFail;

        TestAsyncEvent( boolean bFail )
        {
            _bFail = bFail;
        }
    }

    /** An observer, that fails on demand */
    @ApplicationScoped
    public static class TestAsyncObserver
    {
        void on( @ObservesAsync TestAsyncEvent event )
        {
            if ( event._bFail )
            {
                throw new IllegalStateException( "refused by the database" );
            }
            RECEIVED.add( "done" );
        }
    }

    @BeforeEach
    void startCapture( )
    {
        RECEIVED.clear( );
        // LuteceTestCase keeps the same instance for all the tests
        _listEvents.clear( );
        _logger = (org.apache.logging.log4j.core.Logger) LogManager.getLogger( AsyncEvents.class );
        _appender = new AbstractAppender( "AsyncEventsTest", null, null, true, Property.EMPTY_ARRAY )
        {
            @Override
            public void append( LogEvent event )
            {
                _listEvents.add( event.toImmutable( ) );
            }
        };
        _appender.start( );
        _logger.addAppender( _appender );
    }

    @AfterEach
    void stopCapture( )
    {
        _logger.removeAppender( _appender );
        _appender.stop( );
    }

    private static void fire( boolean bFail )
    {
        AsyncEvents.fire( CDI.current( ).getBeanManager( ).getEvent( ).select( TestAsyncEvent.class ), new TestAsyncEvent( bFail ) );
    }

    private static void waitFor( List<?> list ) throws InterruptedException
    {
        for ( int i = 0; i < 100 && list.isEmpty( ); i++ )
        {
            TimeUnit.MILLISECONDS.sleep( 50 );
        }
    }

    @Test
    public void testErrorOfAnObserverIsWritten( ) throws InterruptedException
    {
        fire( true );
        waitFor( _listEvents );
        assertEquals( 1, _listEvents.size( ) );
        assertEquals( Level.ERROR, _listEvents.get( 0 ).getLevel( ) );
        assertTrue( _listEvents.get( 0 ).getMessage( ).getFormattedMessage( ).contains( "TestAsyncEvent" ) );
        assertTrue( _listEvents.get( 0 ).getThrown( ) instanceof IllegalStateException );
    }

    @Test
    public void testNothingIsWrittenWhenTheObserverSucceeds( ) throws InterruptedException
    {
        fire( false );
        waitFor( RECEIVED );
        assertEquals( List.of( "done" ), RECEIVED );
        assertTrue( _listEvents.isEmpty( ) );
    }
}
