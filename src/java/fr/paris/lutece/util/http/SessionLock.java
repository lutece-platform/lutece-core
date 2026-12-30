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

import java.util.concurrent.locks.ReentrantLock;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Lets the simultaneous requests of one session sign the user in one at a time: the first one renews the id of the session and registers the user, the
 * others wait, then read the session again.
 * <p>
 * Reserved to the core. Rules for the code that runs under this lock:
 * </p>
 * <ul>
 * <li>take it once the identity of the user is known: never call an authentication module, a listener, an observer or a remote service under it (the session
 * and the caches of the core excepted);</li>
 * <li>never wait for it while holding a database transaction: the request that has the lock needs a connection;</li>
 * <li>take no other lock under it, and release it in a finally block. It is reentrant.</li>
 * </ul>
 * <p>
 * The lock is chosen with the id sent by the browser, the same for all these requests and until the end of each of them, whereas the id of the session changes
 * under the lock and the HttpSession object may differ between requests. The set of locks is fixed, nothing is kept for a session: two sessions may share a
 * lock, one then waits for the sign-in of the other. The lock only holds in this instance.
 * </p>
 */
public final class SessionLock
{
    private static final int LOCKS = 256;
    private static final ReentrantLock [ ] _locks = new ReentrantLock [ LOCKS];

    static
    {
        for ( int i = 0; i < LOCKS; i++ )
        {
            _locks [i] = new ReentrantLock( );
        }
    }

    /**
     * Private constructor
     */
    private SessionLock( )
    {
    }

    /**
     * Gets the lock of the session of a request
     *
     * @param request
     *            The request
     * @return the lock, to be released in a finally block
     */
    public static ReentrantLock of( HttpServletRequest request )
    {
        String strId = request.getRequestedSessionId( );
        // without an id sent by the browser, no other request has this session
        return _locks [Math.floorMod( strId != null ? strId.hashCode( ) : System.identityHashCode( request ), LOCKS )];
    }

    /**
     * Gives a new id to the session of a request before its user is registered. The session is created first if the request has none, so that
     * every request follows the same steps. Call it under the lock.
     *
     * @param request
     *            The request
     * @throws IllegalStateException
     *             if the id of the session was not changed
     */
    public static void renewSessionId( HttpServletRequest request )
    {
        request.getSession( true );
        request.changeSessionId( );

        if ( request.getSession( true ).getId( ).equals( request.getRequestedSessionId( ) ) )
        {
            throw new IllegalStateException( "The id of the session was not renewed, the user is not registered" );
        }
    }
}
