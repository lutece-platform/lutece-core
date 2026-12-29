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
package fr.paris.lutece.portal.service.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * An error that comes back is written the 1st, 10th, 100th time and every 15 minutes
 */
public class RepeatedErrorLogTest extends LuteceTestCase
{
    private static final String KEY = "junit";
    private static final String MESSAGE = "junit repeated error {}";
    private final AtomicLong _clock = new AtomicLong( );

    /**
     * The exception written in place of an error keeps the place of the failure and none of the messages
     */
    @Test
    public void testWithoutMessages( )
    {
        Throwable error = new IllegalStateException( "canary", new IllegalArgumentException( "canary", new java.io.IOException( "canary" ) ) );
        error.addSuppressed( new RuntimeException( "canary" ) );

        for ( Throwable t : List.of( error, new IllegalStateException( "canary" ) ) )
        {
            String strStack = org.apache.commons.lang3.exception.ExceptionUtils.getStackTrace( RepeatedErrorLog.withoutMessages( t ) );
            assertTrue( !strStack.contains( "canary" ), strStack );
            assertTrue( strStack.contains( IllegalStateException.class.getName( ) ), strStack );
            assertTrue( strStack.contains( "\tat " + RepeatedErrorLogTest.class.getName( ) + ".testWithoutMessages" ), strStack );
        }
    }

    @Test
    public void testFirstTenthHundredth( )
    {
        RepeatedErrorLog errors = new RepeatedErrorLog( LogManager.getLogger( ), _clock::get );

        try ( LogCapture log = new LogCapture( RepeatedErrorLogTest.class.getName( ) ) )
        {
            for ( int i = 0; i < 100; i++ )
            {
                errors.error( KEY, MESSAGE, new IllegalStateException( ) );
            }

            assertEquals( List.of( MESSAGE, MESSAGE + " (10 times on this instance)", MESSAGE + " (100 times on this instance)" ), written( log ) );
        }

        assertEquals( 100, errors.end( KEY ) );
        assertEquals( 0, errors.end( KEY ) );
    }

    @Test
    public void testWrittenAgainAfterFifteenMinutes( )
    {
        RepeatedErrorLog errors = new RepeatedErrorLog( LogManager.getLogger( ), _clock::get );

        try ( LogCapture log = new LogCapture( RepeatedErrorLogTest.class.getName( ) ) )
        {
            errors.error( KEY, MESSAGE, new IllegalStateException( ) );
            _clock.addAndGet( Duration.ofMinutes( 14 ).toNanos( ) );
            errors.error( KEY, MESSAGE, new IllegalStateException( ) );
            assertEquals( 1, written( log ).size( ) );
            _clock.addAndGet( Duration.ofMinutes( 1 ).toNanos( ) );
            errors.error( KEY, MESSAGE, new IllegalStateException( ) );
            assertEquals( List.of( MESSAGE, MESSAGE + " (3 times on this instance)" ), written( log ) );
        }
    }

    @Test
    public void testNewConditionIsWrittenAtOnce( )
    {
        RepeatedErrorLog errors = new RepeatedErrorLog( LogManager.getLogger( ), _clock::get );

        try ( LogCapture log = new LogCapture( RepeatedErrorLogTest.class.getName( ) ) )
        {
            errors.error( KEY, MESSAGE, new IllegalStateException( ) );
            errors.error( KEY, MESSAGE, new IllegalStateException( new IllegalArgumentException( ) ) );
            assertEquals( 2, written( log ).size( ), "another root cause" );
            errors.end( KEY );
            errors.error( KEY, MESSAGE, new IllegalArgumentException( ) );
            assertEquals( 3, written( log ).size( ), "the condition was over" );
        }
    }

    @Test
    public void testAlternatingCausesAreCounted( )
    {
        RepeatedErrorLog errors = new RepeatedErrorLog( LogManager.getLogger( ), _clock::get );

        try ( LogCapture log = new LogCapture( RepeatedErrorLogTest.class.getName( ) ) )
        {
            for ( int i = 0; i < 9; i++ )
            {
                errors.error( KEY, MESSAGE, new IllegalStateException( ) );
                errors.error( KEY, MESSAGE, new IllegalArgumentException( ) );
            }

            assertEquals( List.of( MESSAGE, MESSAGE ), written( log ), "one line for each cause" );
        }

        assertEquals( 18, errors.end( KEY ), "all causes together" );
    }

    @Test
    public void testTheErrorsBeyondTheNumberOfKeysAreCountedTogether( )
    {
        RepeatedErrorLog errors = new RepeatedErrorLog( LogManager.getLogger( ), _clock::get );

        try ( LogCapture log = new LogCapture( RepeatedErrorLogTest.class.getName( ) ) )
        {
            for ( int i = 0; i < 100; i++ )
            {
                errors.error( KEY + i, MESSAGE, new IllegalStateException( ) );
            }

            int nBefore = written( log ).size( );

            for ( int i = 0; i < 10; i++ )
            {
                errors.error( "oneMore" + i, MESSAGE, new IllegalStateException( ) );
            }

            assertEquals( 1, log.messages( Level.WARN ).stream( ).filter( s -> s.contains( "repeated errors are followed" ) ).count( ) );
            assertEquals( List.of( MESSAGE, MESSAGE + " (10 errors counted together on this instance)" ),
                    written( log ).subList( nBefore, written( log ).size( ) ), "a bad choice of keys does not fill the log" );
            assertEquals( 0, errors.end( "oneMore0" ) );
            errors.error( KEY + 0, MESSAGE, new IllegalStateException( ) );
            assertTrue( errors.end( KEY + 0 ) == 2, "a known key is still counted" );

            for ( int i = 1; i < 100; i++ )
            {
                errors.end( KEY + i );
            }
            for ( int i = 0; i < 101; i++ )
            {
                errors.error( KEY + i, MESSAGE, new IllegalStateException( ) );
            }
            assertEquals( 2, log.messages( Level.WARN ).stream( ).filter( s -> s.contains( "repeated errors are followed" ) ).count( ), "a second saturation is told" );
        }
    }

    @Test
    public void testWarningWithoutTheMessageOfTheException( )
    {
        RepeatedErrorLog errors = new RepeatedErrorLog( LogManager.getLogger( ), _clock::get );
        Exception e = new IllegalStateException( "secret", new IllegalArgumentException( "secret" ) );

        try ( LogCapture log = new LogCapture( RepeatedErrorLogTest.class.getName( ) ) )
        {
            for ( int i = 0; i < 10; i++ )
            {
                errors.warnWithoutException( KEY, RepeatedErrorLog.describe( e ), e );
            }

            String strLine = RepeatedErrorLog.describe( e );
            assertTrue( strLine.startsWith( "java.lang.IllegalStateException, caused by java.lang.IllegalArgumentException, at " + getClass( ).getName( ) + "." ),
                    strLine );
            assertEquals( List.of( strLine, strLine + " (10 times on this instance)" ), log.messages( Level.WARN ) );
            assertTrue( log.messages( Level.ERROR ).isEmpty( ) );
        }

        assertTrue( RepeatedErrorLog.describe( new IllegalStateException( ) )
                .matches( "java\\.lang\\.IllegalStateException, at " + getClass( ).getName( ).replace( ".", "\\." ) + "\\.\\w+:\\d+" ) );

        IllegalStateException outside = new IllegalStateException( "junit message" );
        outside.setStackTrace( new StackTraceElement [ 0] );
        assertEquals( "java.lang.IllegalStateException", RepeatedErrorLog.describe( outside ) );
    }

    /**
     * The messages are not written, and a new cause is written at once
     */
    @Test
    public void testNewCauseIsSeenWithoutTheMessages( )
    {
        RepeatedErrorLog errors = new RepeatedErrorLog( LogManager.getLogger( ), _clock::get );

        try ( LogCapture log = new LogCapture( RepeatedErrorLogTest.class.getName( ) ) )
        {
            errors.errorWithoutMessages( KEY, "junit repeated error", new IllegalStateException( "secret" ) );
            errors.errorWithoutMessages( KEY, "junit repeated error", new IllegalStateException( "secret" ) );
            errors.errorWithoutMessages( KEY, "junit repeated error", new IllegalArgumentException( "secret" ) );

            assertEquals( List.of( "junit repeated error", "junit repeated error" ), log.messages( Level.ERROR ) );
        }
    }

    private static List<String> written( LogCapture log )
    {
        return log.messages( Level.ERROR ).stream( ).filter( s -> s.startsWith( "junit repeated error" ) ).toList( );
    }
}
