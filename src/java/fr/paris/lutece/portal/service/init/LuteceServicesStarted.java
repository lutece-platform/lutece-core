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
package fr.paris.lutece.portal.service.init;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.enterprise.util.AnnotationLiteral;
import jakarta.inject.Qualifier;

/**
 * Qualifier of the {@link jakarta.servlet.ServletContext} event fired by the core, on the startup thread, once the Lutece services are started
 * (database, plugins, caches, daemons), just before the startup state becomes {@link StartupState#STARTED}. It is never fired when the startup
 * fails or is stopped.
 * <p>
 * The services start in the background ({@link AppInitListener}): the {@code @Initialized(ApplicationScoped.class)} event is fired by the
 * container before they are started. So the observers {@code @Observes @Initialized(ApplicationScoped.class) ServletContext} of the beans of the
 * {@code fr.paris.lutece} packages (core and plugins) are moved to this qualifier by {@link LuteceServicesStartedExtension}: they keep running
 * after the services are started, as when the startup was synchronous. A new observer can use it directly:
 * </p>
 *
 * <pre>
 * public void init( &#64;Observes &#64;LuteceServicesStarted ServletContext context )
 * </pre>
 * <p>
 * An exception thrown by such an observer fails the startup. For work that must not fail it, observe {@link LuteceStartedEvent}, fired after the
 * state becomes STARTED.
 * </p>
 */
@Qualifier
@Documented
@Retention( RetentionPolicy.RUNTIME )
@Target( {
        ElementType.PARAMETER, ElementType.FIELD, ElementType.METHOD, ElementType.TYPE
} )
public @interface LuteceServicesStarted
{
    /**
     * Literal of the qualifier
     */
    final class Literal extends AnnotationLiteral<LuteceServicesStarted> implements LuteceServicesStarted
    {
        /** The instance */
        public static final Literal INSTANCE = new Literal( );
        private static final long serialVersionUID = 1L;

        private Literal( )
        {
        }
    }
}
