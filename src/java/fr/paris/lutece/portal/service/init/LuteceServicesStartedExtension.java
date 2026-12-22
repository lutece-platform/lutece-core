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

import java.lang.annotation.Annotation;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.logging.log4j.LogManager;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.spi.AfterDeploymentValidation;
import jakarta.enterprise.inject.spi.Extension;
import jakarta.enterprise.inject.spi.ObserverMethod;
import jakarta.enterprise.inject.spi.ProcessObserverMethod;
import jakarta.servlet.ServletContext;

/**
 * Portable extension that moves the observers {@code @Observes @Initialized(ApplicationScoped.class) ServletContext} of the Lutece beans (bean
 * class in a {@code fr.paris.lutece.} package, core and plugins) to the {@link LuteceServicesStarted} qualifier, so that they run once the
 * Lutece services are started, on the startup thread, instead of during the deployment, before the services started in the background
 * ({@link AppInitListener}). The observers of {@link AppInitListener}, which start the services, are left unchanged, as are the observers of
 * the beans of other packages and the observers of another type than ServletContext.
 */
public class LuteceServicesStartedExtension implements Extension
{
    static final String LUTECE_PACKAGE_PREFIX = "fr.paris.lutece.";
    private final AtomicInteger _nRequalified = new AtomicInteger( );

    /**
     * Moves an observer of the {@code @Initialized(ApplicationScoped.class)} ServletContext event of a Lutece bean to {@link LuteceServicesStarted}
     *
     * @param event
     *            the event of the observer method (observed type ServletContext)
     */
    void requalify( @Observes ProcessObserverMethod<ServletContext, ?> event )
    {
        ObserverMethod<ServletContext> observer = event.getObserverMethod( );
        if ( isToRequalify( observer.getBeanClass( ), observer.getObservedQualifiers( ) ) )
        {
            event.configureObserverMethod( ).qualifiers( requalifiedQualifiers( observer.getObservedQualifiers( ) ) );
            _nRequalified.incrementAndGet( );
            LogManager.getLogger( AppInit.LOGGER_LUTECE_INIT ).debug( "Observer of @Initialized(ApplicationScoped.class) ServletContext of {} moved to @LuteceServicesStarted",
                    observer.getBeanClass( ).getName( ) );
        }
    }

    /**
     * Logs the number of observers moved to {@link LuteceServicesStarted}
     *
     * @param event
     *            the event
     */
    void logRequalified( @Observes AfterDeploymentValidation event )
    {
        LogManager.getLogger( AppInit.LOGGER_LUTECE_INIT ).info( "{} observers of @Initialized(ApplicationScoped.class) ServletContext run once the Lutece services are started (@LuteceServicesStarted)",
                _nRequalified.get( ) );
    }

    /**
     * Gives the number of observers moved to {@link LuteceServicesStarted}
     *
     * @return the number
     */
    int getRequalifiedCount( )
    {
        return _nRequalified.get( );
    }

    /**
     * Tells whether an observer of a ServletContext event is moved to {@link LuteceServicesStarted}: it observes
     * {@code @Initialized(ApplicationScoped.class)} and its bean class is a Lutece class, other than {@link AppInitListener}
     *
     * @param beanClass
     *            the class of the bean that declares the observer (null for a synthetic observer without bean)
     * @param qualifiers
     *            the observed qualifiers
     * @return true if the observer is moved
     */
    static boolean isToRequalify( Class<?> beanClass, Set<Annotation> qualifiers )
    {
        if ( beanClass == null || !beanClass.getName( ).startsWith( LUTECE_PACKAGE_PREFIX ) || AppInitListener.class.isAssignableFrom( beanClass ) )
        {
            return false;
        }
        return qualifiers.stream( ).anyMatch( LuteceServicesStartedExtension::isInitializedApplicationScoped );
    }

    /**
     * Gives the qualifiers of a moved observer: its qualifiers without {@code @Initialized(ApplicationScoped.class)}, plus {@link LuteceServicesStarted}
     *
     * @param qualifiers
     *            the observed qualifiers
     * @return the new qualifiers
     */
    static Set<Annotation> requalifiedQualifiers( Set<Annotation> qualifiers )
    {
        Set<Annotation> result = new HashSet<>( );
        for ( Annotation qualifier : qualifiers )
        {
            if ( !isInitializedApplicationScoped( qualifier ) )
            {
                result.add( qualifier );
            }
        }
        result.add( LuteceServicesStarted.Literal.INSTANCE );
        return result;
    }

    private static boolean isInitializedApplicationScoped( Annotation qualifier )
    {
        return qualifier instanceof Initialized && ( (Initialized) qualifier ).value( ) == ApplicationScoped.class;
    }
}
