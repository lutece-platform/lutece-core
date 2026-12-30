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
package fr.paris.lutece.util.http;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * For the tests: a session shared by simultaneous requests, on a server that stores the sessions in a cache. Its id is changed, then the session is stored
 * again; the store refuses an id it already has. Each request gets its own HttpSession object.
 */
public class SharedSession
{
    private static final int REQUESTS = 6;

    private final Map<String, Object> _attributes = new ConcurrentHashMap<>( );
    private final Map<String, Object> _store = new ConcurrentHashMap<>( );
    private final AtomicInteger _nRenewals = new AtomicInteger( );
    private final String _strFirstId;
    private volatile String _strId;

    public SharedSession( )
    {
        this( UUID.randomUUID( ).toString( ) );
    }

    public SharedSession( String strId )
    {
        _strFirstId = strId;
        _strId = strId;
        _store.put( strId, this );
    }

    /** @return the number of ids given to the session after the first one */
    public int renewals( )
    {
        return _nRenewals.get( );
    }

    /** Counts again the new ids from zero, once a test has prepared the session */
    public void resetRenewals( )
    {
        _nRenewals.set( 0 );
    }

    /** @return true if the first id still gives the session */
    public boolean isFirstIdValid( )
    {
        return _store.containsKey( _strFirstId );
    }

    /** @return the current id */
    public String id( )
    {
        return _strId;
    }

    /** @return true if the current id gives the session */
    public boolean isStored( )
    {
        return _store.containsKey( _strId ) && _store.size( ) == 1;
    }

    /** @return a new request sent by the browser with the first id */
    public MockHttpServletRequest request( )
    {
        return request( _strFirstId );
    }

    /**
     * @param strRequestedId
     *            the id sent by the browser
     * @return a new request
     */
    public MockHttpServletRequest request( String strRequestedId )
    {
        HttpSession facade = facade( );
        return new MockHttpServletRequest( )
        {
            @Override
            public HttpSession getSession( boolean bCreate )
            {
                return facade;
            }

            @Override
            public HttpSession getSession( )
            {
                return facade;
            }

            @Override
            public String getRequestedSessionId( )
            {
                return strRequestedId;
            }

            @Override
            public String changeSessionId( )
            {
                return changeId( );
            }
        };
    }

    /**
     * @param strRequestedId
     *            the id sent by the browser
     * @return a request that finds no session, one is created when it asks for it
     */
    public static MockHttpServletRequest requestWithoutSession( String strRequestedId )
    {
        return new MockHttpServletRequest( )
        {
            private SharedSession _session;
            private HttpSession _facade;

            @Override
            public HttpSession getSession( boolean bCreate )
            {
                if ( _session == null && bCreate )
                {
                    _session = new SharedSession( strRequestedId );
                    _facade = _session.facade( );
                }
                return _facade;
            }

            @Override
            public HttpSession getSession( )
            {
                return getSession( true );
            }

            @Override
            public String getRequestedSessionId( )
            {
                return strRequestedId;
            }

            @Override
            public String changeSessionId( )
            {
                if ( _session == null )
                {
                    throw new IllegalStateException( "The request has no session" );
                }
                return _session.changeId( );
            }
        };
    }

    /**
     * Runs an action for several simultaneous requests of the browser
     *
     * @param action
     *            the action
     * @param sessions
     *            the sessions, with the same number of requests for each one
     * @return the result of each request: what the action returns, or its exception
     * @throws Exception
     *             if a request does not end
     */
    public static List<Object> simultaneously( RequestAction action, SharedSession... sessions ) throws Exception
    {
        ExecutorService executor = Executors.newFixedThreadPool( REQUESTS * sessions.length );
        CyclicBarrier barrier = new CyclicBarrier( REQUESTS * sessions.length );
        try
        {
            List<Future<Object>> listFutures = new ArrayList<>( );
            for ( SharedSession session : sessions )
            {
                for ( int i = 0; i < REQUESTS; i++ )
                {
                    listFutures.add( executor.submit( (Callable<Object>) ( ) -> {
                        MockHttpServletRequest request = session.request( );
                        barrier.await( 10, TimeUnit.SECONDS );
                        try
                        {
                            return action.run( request );
                        }
                        catch( Exception e )
                        {
                            return e;
                        }
                    } ) );
                }
            }
            List<Object> listResults = new ArrayList<>( );
            for ( Future<Object> future : listFutures )
            {
                listResults.add( future.get( 60, TimeUnit.SECONDS ) );
            }
            return listResults;
        }
        finally
        {
            executor.shutdownNow( );
        }
    }

    /**
     * What a request does
     */
    @FunctionalInterface
    public interface RequestAction
    {
        /**
         * @param request
         *            the request
         * @return the result, not null
         * @throws Exception
         *             a refusal or a failure
         */
        Object run( MockHttpServletRequest request ) throws Exception;
    }

    private String changeId( )
    {
        _nRenewals.incrementAndGet( );
        String strOld = _strId;
        _strId = UUID.randomUUID( ).toString( );
        _store.remove( strOld );
        try
        {
            // the time of the call to the store
            Thread.sleep( 1 );
        }
        catch( InterruptedException e )
        {
            Thread.currentThread( ).interrupt( );
        }
        String strId = _strId;
        if ( _store.putIfAbsent( strId, this ) != null )
        {
            throw new IllegalStateException( "The session is already stored" );
        }
        return strId;
    }

    private HttpSession facade( )
    {
        return (HttpSession) Proxy.newProxyInstance( SharedSession.class.getClassLoader( ), new Class<?> [ ] {
                HttpSession.class
        }, ( proxy, method, args ) -> switch( method.getName( ) )
        {
            case "getId" -> _strId;
            case "getAttribute" -> _attributes.get( args [0] );
            case "setAttribute" -> {
                _attributes.put( (String) args [0], args [1] );
                yield null;
            }
            case "removeAttribute" -> {
                _attributes.remove( args [0] );
                yield null;
            }
            case "isNew" -> false;
            case "hashCode" -> System.identityHashCode( proxy );
            case "equals" -> proxy == args [0];
            default -> null;
        } );
    }
}
