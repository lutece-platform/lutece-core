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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.BeforeDestroyed;
import jakarta.enterprise.context.Destroyed;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Default;
import jakarta.enterprise.inject.spi.EventMetadata;
import jakarta.enterprise.inject.spi.InjectionPoint;
import jakarta.servlet.ServletContext;

/**
 * Tests of the Payara fallback of the initialization: initialization events only, and only if the initialization was never attempted
 */
public class AppInitListenerTest
{
    /** counts the initializations instead of running them */
    private static class CountingListener extends AppInitListener
    {
        private final boolean _bAttempted;
        private int _nInit;
        private int _nOtherInit;

        CountingListener( boolean bAttempted )
        {
            _bAttempted = bAttempted;
        }

        @Override
        protected boolean isInitAttempted( )
        {
            return _bAttempted;
        }

        @Override
        public void initializedService( ServletContext context )
        {
            _nInit++;
        }

        @Override
        public void initializedOtherService( ServletContext context )
        {
            _nOtherInit++;
        }
    }

    private static EventMetadata metadata( Annotation... qualifiers )
    {
        return new EventMetadata( ) {
            @Override
            public Set<Annotation> getQualifiers( )
            {
                return Set.of( qualifiers );
            }

            @Override
            public InjectionPoint getInjectionPoint( )
            {
                return null;
            }

            @Override
            public Type getType( )
            {
                return ServletContext.class;
            }
        };
    }

    @Test
    public void testIsInitializationEvent( )
    {
        assertTrue( AppInitListener.isInitializationEvent( Set.of( Initialized.Literal.APPLICATION, Any.Literal.INSTANCE ) ) );
        // the event fired by ServletContextInitNotifier (Payara)
        assertTrue( AppInitListener.isInitializationEvent( Set.of( Default.Literal.INSTANCE, Any.Literal.INSTANCE ) ) );
        assertFalse( AppInitListener.isInitializationEvent( Set.of( BeforeDestroyed.Literal.APPLICATION, Any.Literal.INSTANCE ) ) );
        assertFalse( AppInitListener.isInitializationEvent( Set.of( Destroyed.Literal.APPLICATION, Any.Literal.INSTANCE ) ) );
    }

    @Test
    public void testFallbackRunsWhenNeverAttempted( )
    {
        CountingListener listener = new CountingListener( false );
        listener.initializedServiceFallback( null, metadata( Initialized.Literal.of( ApplicationScoped.class ), Any.Literal.INSTANCE ) );
        assertEquals( 1, listener._nInit );
        assertEquals( 1, listener._nOtherInit );
    }

    @Test
    public void testFallbackDoesNotRerunAnAttemptedInit( )
    {
        // a failed initialization is final: the following ServletContext events do not run it again
        CountingListener listener = new CountingListener( true );
        listener.initializedServiceFallback( null, metadata( Initialized.Literal.APPLICATION, Any.Literal.INSTANCE ) );
        listener.initializedServiceFallback( null, metadata( Default.Literal.INSTANCE, Any.Literal.INSTANCE ) );
        assertEquals( 0, listener._nInit );
        assertEquals( 0, listener._nOtherInit );
    }

    @Test
    public void testFallbackNeverRunsAtShutdown( )
    {
        CountingListener listener = new CountingListener( false );
        listener.initializedServiceFallback( null, metadata( BeforeDestroyed.Literal.APPLICATION, Any.Literal.INSTANCE ) );
        listener.initializedServiceFallback( null, metadata( Destroyed.Literal.APPLICATION, Any.Literal.INSTANCE ) );
        assertEquals( 0, listener._nInit );
        assertEquals( 0, listener._nOtherInit );
    }
}
