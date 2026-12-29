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

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.Logger;

/**
 * Logs an error that comes back as long as its cause lasts (a server that cannot be reached, a daemon that fails at each run) without filling the logs: it is
 * written at the ERROR level the first time, then the 10th, 100th, 1000th time, and at least every 15 minutes, with the number of times. The other times are
 * written at the DEBUG level, without the stack.
 * <p>
 * The key names the condition. It is a constant of the code or the identifier of a component: never a value received in a request. The number of keys is
 * bounded, beyond it the errors are counted together by level and cause. Not to be used for the security rejections, which may come from different sources.
 */
public final class RepeatedErrorLog
{
    private static final int MAX_KEYS = 100;
    /** The number of free keys that ends a saturation, so that a number of keys around the limit does not tell it each time */
    private static final int FREE_KEYS = 10;
    /** The errors that come when MAX_KEYS keys are already followed are counted together under this key */
    private static final String KEY_OTHERS = RepeatedErrorLog.class.getName( ) + ".others";
    private static final String LUTECE_PACKAGE = "fr.paris.lutece.";
    private static final long REMINDER_NANOS = Duration.ofMinutes( 15 ).toNanos( );
    /** For each key, one condition by class of root cause: two causes that alternate are each counted */
    private final Map<String, Map<String, Condition>> _mapConditions = new ConcurrentHashMap<>( );
    private final AtomicBoolean _bSaturated = new AtomicBoolean( );
    private final Logger _logger;
    private final LongSupplier _clock;

    /**
     * Constructor
     *
     * @param logger
     *            the logger of the class that meets the errors
     */
    public RepeatedErrorLog( Logger logger )
    {
        this( logger, System::nanoTime );
    }

    /**
     * Constructor for the tests
     *
     * @param logger
     *            the logger
     * @param clock
     *            the clock, in nanoseconds
     */
    RepeatedErrorLog( Logger logger, LongSupplier clock )
    {
        _logger = logger;
        _clock = clock;
    }

    /**
     * Logs an occurrence of the error. A root cause of a class not met yet is a new condition, written at once and counted apart.
     *
     * @param strKey
     *            the key of the condition
     * @param strMessage
     *            the message, already formatted
     * @param t
     *            the cause
     */
    public void error( String strKey, String strMessage, Throwable t )
    {
        log( Level.ERROR, strKey, strMessage, t, t );
    }

    /**
     * Logs an occurrence of the error with its stack but without any message of the exception and of its causes, which may quote what a user typed. The
     * condition is known by the real cause: use this method rather than {@link #error(String, String, Throwable)} with {@link #withoutMessages(Throwable)},
     * whose cause is always of the same class.
     *
     * @param strKey
     *            the key of the condition
     * @param strMessage
     *            the message, already formatted
     * @param t
     *            the cause
     */
    public void errorWithoutMessages( String strKey, String strMessage, Throwable t )
    {
        log( Level.ERROR, strKey, strMessage, t, withoutMessages( t ) );
    }

    /**
     * Logs an occurrence of the error without its exception, whose message or causes may hold a value that must not be written (an address)
     *
     * @param strKey
     *            the key of the condition
     * @param strMessage
     *            the message, already formatted, which tells the cause
     * @param t
     *            the cause, used to know whether it is the same condition
     */
    public void errorWithoutException( String strKey, String strMessage, Throwable t )
    {
        log( Level.ERROR, strKey, strMessage, t, null );
    }

    /**
     * Logs, at the WARN level and without its exception, an occurrence of a failure that a user can cause or that leaves the user a way to go on
     *
     * @param strKey
     *            the key of the condition
     * @param strMessage
     *            the message, already formatted, which tells the cause
     * @param t
     *            the cause, used to know whether it is the same condition
     */
    public void warnWithoutException( String strKey, String strMessage, Throwable t )
    {
        log( Level.WARN, strKey, strMessage, t, null );
    }

    /**
     * Logs an occurrence of a failure that has no exception
     *
     * @param strKey
     *            the key of the condition
     * @param strMessage
     *            the message, already formatted
     */
    public void errorWithoutException( String strKey, String strMessage )
    {
        log( Level.ERROR, strKey, strMessage, null, null );
    }

    /**
     * Logs, at the WARN level, an occurrence of a failure that has no exception and that a user can cause or that leaves a way to go on
     *
     * @param strKey
     *            the key of the condition
     * @param strMessage
     *            the message, already formatted
     */
    public void warnWithoutException( String strKey, String strMessage )
    {
        log( Level.WARN, strKey, strMessage, null, null );
    }

    /**
     * Names the class of an exception, the one of its root cause and the first place of the Lutece code where it happened, for a line that must hold neither
     * their messages nor their stack
     *
     * @param t
     *            the exception
     * @return the names of the classes, and the class, the method and the line when they are known
     */
    public static String describe( Throwable t )
    {
        Throwable root = ExceptionUtils.getRootCause( t );
        boolean bCause = root != null && root != t;
        String strPlace = bCause ? place( root ) : "";
        return t.getClass( ).getName( ) + ( bCause ? ", caused by " + root.getClass( ).getName( ) : "" ) + ( strPlace.isEmpty( ) ? place( t ) : strPlace );
    }

    /**
     * Gives an exception to write in the log in place of an error whose messages may quote what a user typed: the place of the failure is
     * kept, the messages of the error and of its causes are not.
     *
     * @param t
     *            the error
     * @return an exception with the description of the error and the stack of its root cause, without a cause
     */
    public static Throwable withoutMessages( Throwable t )
    {
        Throwable root = ExceptionUtils.getRootCause( t );
        RuntimeException result = new RuntimeException( describe( t ) );
        result.setStackTrace( ( root == null ? t : root ).getStackTrace( ) );
        return result;
    }

    private static String place( Throwable t )
    {
        for ( StackTraceElement element : t.getStackTrace( ) )
        {
            if ( element.getClassName( ).startsWith( LUTECE_PACKAGE ) )
            {
                return ", at " + element.getClassName( ) + "." + element.getMethodName( ) + ":" + element.getLineNumber( );
            }
        }

        return "";
    }

    private void log( Level level, String strKey, String strMessage, Throwable t, Throwable logged )
    {
        long lNow = _clock.getAsLong( );
        boolean bOwnKey = _mapConditions.containsKey( strKey ) || _mapConditions.size( ) < MAX_KEYS;
        Throwable root = ExceptionUtils.getRootCause( t );
        String strCause = t == null ? "" : ( root == null ? t : root ).getClass( ).getName( );
        Condition [ ] occurrence = new Condition [ 1];
        _mapConditions.compute( bOwnKey ? strKey : KEY_OTHERS + level, ( key, previous ) -> {
            Map<String, Condition> mapCauses = previous == null ? new HashMap<>( ) : previous;
            occurrence [0] = mapCauses.compute( strCause, ( cause, last ) -> last == null ? new Condition( 1, lNow, true ) : last.next( lNow ) );
            return mapCauses;
        } );
        Condition condition = occurrence [0];

        if ( !bOwnKey && _bSaturated.compareAndSet( false, true ) )
        {
            _logger.warn( "More than {} repeated errors are followed at the same time: the next ones are counted together, each of them is written at debug",
                    MAX_KEYS );
        }

        if ( condition._nCount == 1 )
        {
            _logger.log( level, strMessage, logged );
        }
        else
        {
            Object message = strMessage + " (" + condition._nCount + ( bOwnKey ? " times on this instance)" : " errors counted together on this instance)" );

            if ( condition._bWritten )
            {
                _logger.log( level, message, logged );
            }
            else
            {
                _logger.debug( message );
            }
        }
    }

    /**
     * Tells that the condition is over: the next error is written at once
     *
     * @param strKey
     *            the key of the condition
     * @return the number of errors since the condition began, all causes together, 0 if there was none
     */
    public long end( String strKey )
    {
        Map<String, Condition> mapCauses = _mapConditions.remove( strKey );
        if ( _bSaturated.get( ) && _mapConditions.keySet( ).stream( ).filter( key -> !key.startsWith( KEY_OTHERS ) ).count( ) < MAX_KEYS - FREE_KEYS )
        {
            // there is room again: a next saturation is told, and counted from the start
            _mapConditions.keySet( ).removeIf( key -> key.startsWith( KEY_OTHERS ) );
            _bSaturated.set( false );
        }
        return mapCauses == null ? 0 : mapCauses.values( ).stream( ).mapToLong( condition -> condition._nCount ).sum( );
    }

    /**
     * The state of a condition after an occurrence
     */
    private static final class Condition
    {
        private final long _nCount;
        private final long _lLastWritten;
        private final boolean _bWritten;

        Condition( long nCount, long lLastWritten, boolean bWritten )
        {
            _nCount = nCount;
            _lLastWritten = lLastWritten;
            _bWritten = bWritten;
        }

        Condition next( long lNow )
        {
            long nCount = _nCount + 1;
            boolean bWritten = isPowerOfTen( nCount ) || lNow - _lLastWritten >= REMINDER_NANOS;
            return new Condition( nCount, bWritten ? lNow : _lLastWritten, bWritten );
        }

        private static boolean isPowerOfTen( long nCount )
        {
            long n = nCount;

            while ( n >= 10 && n % 10 == 0 )
            {
                n /= 10;
            }

            return n == 1;
        }
    }
}
