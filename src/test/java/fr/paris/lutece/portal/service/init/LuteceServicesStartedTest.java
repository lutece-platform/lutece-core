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
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.page.PageCacheService;
import fr.paris.lutece.portal.service.security.SecurityTokenHandler;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockServletContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Destroyed;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.spi.BeanManager;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.enterprise.inject.spi.ObserverMethod;
import jakarta.servlet.ServletContext;

/**
 * LUT-36272: the observers @Initialized(ApplicationScoped.class) ServletContext of the Lutece beans run once the services are started, through
 * the @LuteceServicesStarted event fired once by the startup
 */
public class LuteceServicesStartedTest extends LuteceTestCase
{
    @Test
    public void testLuteceObserversAreRequalified( )
    {
        Set<Annotation> initialized = Set.of( Initialized.Literal.APPLICATION );
        assertTrue( LuteceServicesStartedExtension.isToRequalify( PageCacheService.class, initialized ) );
        assertTrue( LuteceServicesStartedExtension.isToRequalify( TestInitializedServletContextObserver.class, initialized ) );
        // the same qualifier built another way
        assertTrue( LuteceServicesStartedExtension.isToRequalify( PageCacheService.class, Set.of( Initialized.Literal.of( ApplicationScoped.class ) ) ) );
    }

    @Test
    public void testOtherObserversAreNotRequalified( )
    {
        Set<Annotation> initialized = Set.of( Initialized.Literal.APPLICATION );
        // AppInitListener starts the services
        assertFalse( LuteceServicesStartedExtension.isToRequalify( AppInitListener.class, initialized ) );
        // a bean outside the fr.paris.lutece packages
        assertFalse( LuteceServicesStartedExtension.isToRequalify( String.class, initialized ) );
        assertFalse( LuteceServicesStartedExtension.isToRequalify( org.junit.jupiter.api.Assertions.class, initialized ) );
        // a synthetic observer without bean class
        assertFalse( LuteceServicesStartedExtension.isToRequalify( null, initialized ) );
        // another event: another scope, the destruction, no qualifier
        assertFalse( LuteceServicesStartedExtension.isToRequalify( PageCacheService.class, Set.of( Initialized.Literal.REQUEST ) ) );
        assertFalse( LuteceServicesStartedExtension.isToRequalify( PageCacheService.class, Set.of( Initialized.Literal.of( RequestScoped.class ) ) ) );
        assertFalse( LuteceServicesStartedExtension.isToRequalify( PageCacheService.class, Set.of( Destroyed.Literal.APPLICATION ) ) );
        assertFalse( LuteceServicesStartedExtension.isToRequalify( PageCacheService.class, Set.of( ) ) );
    }

    @Test
    public void testRequalifiedQualifiers( )
    {
        assertEquals( Set.of( LuteceServicesStarted.Literal.INSTANCE ),
                LuteceServicesStartedExtension.requalifiedQualifiers( Set.of( Initialized.Literal.APPLICATION ) ) );
        assertEquals( Set.of( Any.Literal.INSTANCE, LuteceServicesStarted.Literal.INSTANCE ),
                LuteceServicesStartedExtension.requalifiedQualifiers( Set.of( Initialized.Literal.APPLICATION, Any.Literal.INSTANCE ) ) );
    }

    @Test
    public void testObserversResolvedByTheContainer( )
    {
        BeanManager beanManager = CDI.current( ).getBeanManager( );
        ServletContext context = new MockServletContext( );

        // the @Initialized(ApplicationScoped.class) ServletContext event of the container reaches AppInitListener only, among the Lutece beans
        Set<Class<?>> initialized = servletContextObservers( beanManager.resolveObserverMethods( context, Initialized.Literal.APPLICATION ) );
        assertTrue( initialized.contains( AppInitListener.class ), initialized.toString( ) );
        assertTrue( initialized.stream( ).filter( c -> c.getName( ).startsWith( LuteceServicesStartedExtension.LUTECE_PACKAGE_PREFIX ) )
                .allMatch( AppInitListener.class::equals ), initialized.toString( ) );

        // the observers of the core and of the plugins are moved to @LuteceServicesStarted
        Set<Class<?>> started = servletContextObservers( beanManager.resolveObserverMethods( context, LuteceServicesStarted.Literal.INSTANCE ) );
        assertTrue( started.contains( PageCacheService.class ), started.toString( ) );
        assertTrue( started.contains( SecurityTokenHandler.class ), started.toString( ) );
        assertTrue( started.contains( TestInitializedServletContextObserver.class ), started.toString( ) );
        assertFalse( started.contains( AppInitListener.class ) );

        assertTrue( beanManager.getExtension( LuteceServicesStartedExtension.class ).getRequalifiedCount( ) >= 10 );
    }

    @Test
    public void testFiredOnce( )
    {
        ServletContext context = new MockServletContext( );
        AtomicBoolean bFired = new AtomicBoolean( );
        int nCount = TestInitializedServletContextObserver.COUNT.get( );
        assertTrue( AppInit.fireServicesStartedEvent( context, bFired ) );
        assertEquals( nCount + 1, TestInitializedServletContextObserver.COUNT.get( ) );
        assertFalse( AppInit.fireServicesStartedEvent( context, bFired ) );
        assertEquals( nCount + 1, TestInitializedServletContextObserver.COUNT.get( ) );
    }

    @Test
    public void testNotFiredWithoutServletContext( )
    {
        // the unit tests start the services without servlet context
        AtomicBoolean bFired = new AtomicBoolean( );
        int nCount = TestInitializedServletContextObserver.COUNT.get( );
        assertFalse( AppInit.fireServicesStartedEvent( null, bFired ) );
        assertFalse( bFired.get( ) );
        assertEquals( nCount, TestInitializedServletContextObserver.COUNT.get( ) );
    }

    @Test
    public void testNotFiredByTheTestStartup( )
    {
        // the startup of the test services has no servlet context: the observers did not run, and the state is STARTED
        assertEquals( StartupState.STARTED, AppInit.getStartupState( ) );
        assertFalse( AppInit.isStartupInterruptedByShutdown( ) );
    }

    private static Set<Class<?>> servletContextObservers( Set<? extends ObserverMethod<?>> observers )
    {
        return observers.stream( ).filter( o -> o.getObservedType( ) == ServletContext.class ).map( ObserverMethod::getBeanClass )
                .collect( Collectors.toSet( ) );
    }
}
