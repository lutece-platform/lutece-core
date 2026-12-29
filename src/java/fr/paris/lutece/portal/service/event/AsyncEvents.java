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

import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.event.NotificationOptions;

/**
 * Fires the asynchronous events. {@link Event#fireAsync(Object)} keeps the exceptions of the observers in the stage it returns : when nobody reads it, the work
 * of the observer is not done and nothing says it.
 */
public final class AsyncEvents
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog REPEATED_ERRORS = new RepeatedErrorLog( LOGGER );

    /**
     * Private constructor
     */
    private AsyncEvents( )
    {
    }

    /**
     * Fires an asynchronous event, and logs the errors of its observers. While the server stops, its executor refuses the notifications : the observers are
     * then notified in the current thread, the operation that fires the event is already done and must not fail.
     *
     * @param <T>
     *            the type of the event
     * @param event
     *            the event, with its qualifiers
     * @param payload
     *            the object sent to the observers
     */
    public static <T> void fire( Event<T> event, T payload )
    {
        try
        {
            event.fireAsync( payload ).exceptionally( e -> failed( payload, e ) );
        }
        catch( RejectedExecutionException e )
        {
            LOGGER.debug( "Executor unavailable (server stopping): event {} notified in the current thread", payload.getClass( ).getSimpleName( ) );
            event.fireAsync( payload, NotificationOptions.ofExecutor( Runnable::run ) ).exceptionally( t -> failed( payload, t ) );
        }
    }

    /**
     * Logs the errors of the observers : CDI puts one of them, or all of them as suppressed exceptions, in a {@link CompletionException}
     */
    private static <T> T failed( T payload, Throwable e )
    {
        String strEvent = payload.getClass( ).getSimpleName( );
        Throwable [ ] observers = e.getSuppressed( ).length > 0 ? e.getSuppressed( ) : new Throwable [ ] { e instanceof CompletionException && e.getCause( ) != null ? e.getCause( ) : e };
        for ( Throwable observer : observers )
        {
            REPEATED_ERRORS.error( "event.async." + strEvent, "An observer of the asynchronous event " + strEvent + " failed, its work is not done", observer );
        }
        return payload;
    }
}
