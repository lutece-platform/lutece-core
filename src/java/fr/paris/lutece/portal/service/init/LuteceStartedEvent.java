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

/**
 * CDI event fired once, on the startup thread, when the Lutece services are started (the startup state is
 * {@link StartupState#STARTED}): the database, the plugins, the caches, the daemons and the other core services are
 * ready. It is never fired when the startup failed.
 * <p>
 * A plugin can observe it for work that needs the database or another Lutece service, instead of an eager
 * {@code @PostConstruct}, which may run before the services are started or after a failed startup. The services start
 * in the background: an {@code @Observes @Initialized(ApplicationScoped.class) ServletContext} method of a Lutece bean
 * is moved by the core to the {@link LuteceServicesStarted} ServletContext event, fired once on the same thread just
 * before the state becomes STARTED; this event follows it, once the state is STARTED:
 * </p>
 *
 * <pre>
 * public void onStarted( &#64;Observes LuteceStartedEvent event )
 * {
 *     // read the database, fill a cache...
 * }
 * </pre>
 * <p>
 * An exception thrown by an observer is logged by the core and does not change the startup state.
 * </p>
 */
public final class LuteceStartedEvent
{
    private final long _lStartupDurationMillis;

    /**
     * Constructor: the event is fired by the core only
     *
     * @param lStartupDurationMillis
     *            the duration of the startup of the services, in milliseconds
     */
    LuteceStartedEvent( long lStartupDurationMillis )
    {
        _lStartupDurationMillis = lStartupDurationMillis;
    }

    /**
     * Gives the duration of the startup of the services
     *
     * @return the duration in milliseconds
     */
    public long getStartupDurationMillis( )
    {
        return _lStartupDurationMillis;
    }
}
