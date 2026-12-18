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
package fr.paris.lutece.util;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

/**
 * Test of AppInitPropertiesService initialization
 */
public class AppInitPropertiesServiceTest
{
    private static final String PATH_CONF = "WEB-INF/conf/";
    private static final String FIELD_BASE = "_basePropertiesService";
    private static final String FIELD_OVERRIDE = "_overridePropertiesService";

    /**
     * Loading the first properties file can re-enter MicroProfile Config (AppPathService static initializer -&gt; StringUtil
     * static initializer -&gt; ConfigProvider.getConfig( )), which builds the Lutece config sources again and reads their property
     * names while init( ) is still running. Both sources must be usable at that point.
     *
     * @throws Exception
     *             if the reflection fails
     */
    @Test
    public void testNestedConfigSourceDuringInit( ) throws Exception
    {
        Field fieldBase = AppInitPropertiesService.class.getDeclaredField( FIELD_BASE );
        Field fieldOverride = AppInitPropertiesService.class.getDeclaredField( FIELD_OVERRIDE );
        fieldBase.setAccessible( true );
        fieldOverride.setAccessible( true );

        Object savedBase = fieldBase.get( null );
        Object savedOverride = fieldOverride.get( null );
        Thread thread = Thread.currentThread( );
        ClassLoader savedLoader = thread.getContextClassLoader( );

        AtomicBoolean nestedCalled = new AtomicBoolean( false );
        AtomicReference<Throwable> nestedError = new AtomicReference<>( );

        ClassLoader reentrantLoader = new ClassLoader( savedLoader )
        {
            @Override
            public InputStream getResourceAsStream( String strName )
            {
                if ( nestedCalled.compareAndSet( false, true ) )
                {
                    // What a nested ConfigProvider.getConfig( ) does with the Lutece config sources
                    try
                    {
                        new LuteceConfigSource( ).getPropertyNames( );
                        new LuteceOverrideConfigSource( ).getPropertyNames( );
                    }
                    catch( Throwable t )
                    {
                        nestedError.set( t );
                    }
                }

                InputStream is = super.getResourceAsStream( strName );

                // Never fall back on AppPathService in this test
                return ( is != null ) ? is : new ByteArrayInputStream( new byte [ 0] );
            }
        };

        try
        {
            fieldBase.set( null, null );
            fieldOverride.set( null, null );
            thread.setContextClassLoader( reentrantLoader );

            AppInitPropertiesService.init( PATH_CONF );

            assertTrue( nestedCalled.get( ), "The nested config source should have been built during init" );
            assertNull( nestedError.get( ), "The nested config source failed: " + nestedError.get( ) );
            assertNotNull( AppInitPropertiesService.getBasePropertiesName( ) );
            assertNotNull( AppInitPropertiesService.getOverridePropertiesName( ) );
        }
        finally
        {
            thread.setContextClassLoader( savedLoader );
            fieldBase.set( null, savedBase );
            fieldOverride.set( null, savedOverride );
        }
    }
}
