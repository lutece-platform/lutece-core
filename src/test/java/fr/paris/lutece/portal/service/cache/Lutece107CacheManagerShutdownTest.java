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
package fr.paris.lutece.portal.service.cache;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import javax.cache.CacheManager;
import javax.cache.Caching;
import javax.cache.configuration.MutableConfiguration;
import javax.cache.spi.CachingProvider;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Shutdown of the cache manager by its @PreDestroy and by the cache service shutdown event, in any order (LUT-36267)
 */
public class Lutece107CacheManagerShutdownTest
{
    private static final String EHCACHE = "org.ehcache.jsr107.EhcacheCachingProvider";
    private static final String CACHE_NAME = "lut36267";

    private URLClassLoader _classLoader;
    private CacheManager _jcacheManager;
    private ScheduledExecutorService _refresh;
    private Lutece107CacheManager _manager;

    @BeforeEach
    public void setUp( ) throws Exception
    {
        // a class loader of its own gives a cache manager of its own: the manager shared by the other tests is never closed here
        _classLoader = new URLClassLoader( new URL [ 0], getClass( ).getClassLoader( ) );
        CachingProvider provider = Caching.getCachingProvider( EHCACHE );
        _jcacheManager = provider.getCacheManager( provider.getDefaultURI( ), _classLoader );
        _jcacheManager.createCache( CACHE_NAME, new MutableConfiguration<String, String>( ).setTypes( String.class, String.class ) );
        // stands for the "lutece-cache-status-refresh" thread started with a shared provider
        _refresh = Executors.newSingleThreadScheduledExecutor( );
        _refresh.scheduleWithFixedDelay( ( ) -> {
        }, 1, 1, TimeUnit.HOURS );
        _manager = new Lutece107CacheManager( );
        setField( "_manager", _jcacheManager );
        setField( "_statusRefresh", _refresh );
    }

    @AfterEach
    public void tearDown( ) throws Exception
    {
        _refresh.shutdownNow( );
        if ( !_jcacheManager.isClosed( ) )
        {
            _jcacheManager.close( );
        }
        _classLoader.close( );
    }

    @Test
    public void testPreDestroyAlone( ) throws Exception
    {
        assertDoesNotThrow( _manager::preDestroy );
        assertStopped( );
    }

    @Test
    public void testPreDestroyAfterShutdownEvent( ) throws Exception
    {
        _manager.cacheShutDownEvent( new CacheService.ShutDownEvent( ) );
        assertStopped( );
        assertDoesNotThrow( _manager::preDestroy );
        assertStopped( );
    }

    @Test
    public void testPreDestroyBeforeShutdownEvent( ) throws Exception
    {
        _manager.preDestroy( );
        assertStopped( );
        assertDoesNotThrow( ( ) -> _manager.cacheShutDownEvent( new CacheService.ShutDownEvent( ) ) );
        assertDoesNotThrow( _manager::close );
        assertStopped( );
    }

    @Test
    public void testNoRefreshThread( ) throws Exception
    {
        // Ehcache: no refresh thread is started
        setField( "_statusRefresh", null );
        assertDoesNotThrow( _manager::preDestroy );
        assertTrue( _jcacheManager.isClosed( ) );
        assertDoesNotThrow( _manager::preDestroy );
    }

    @Test
    public void testNeverCreated( )
    {
        // the @PostConstruct failed before the manager was created
        Lutece107CacheManager manager = new Lutece107CacheManager( );
        assertDoesNotThrow( manager::preDestroy );
        assertDoesNotThrow( ( ) -> manager.cacheShutDownEvent( new CacheService.ShutDownEvent( ) ) );
        assertTrue( manager.isClosed( ) );
        assertNull( manager.getCache( CACHE_NAME ) );
    }

    @Test
    public void testCacheAccessAfterClose( ) throws Exception
    {
        assertTrue( _manager.getCache( CACHE_NAME ) != null );
        _manager.preDestroy( );
        // a bean destroyed after the manager may still touch a cache from its own @PreDestroy
        assertDoesNotThrow( ( ) -> assertNull( _manager.getCache( CACHE_NAME ) ) );
        assertDoesNotThrow( ( ) -> assertNull( _manager.getCache( CACHE_NAME, String.class, String.class ) ) );
        assertDoesNotThrow( ( ) -> assertNull(
                _manager.createCache( "lut36267-other", new MutableConfiguration<String, String>( ).setTypes( String.class, String.class ) ) ) );
        assertDoesNotThrow( ( ) -> assertFalse( _manager.getCacheNames( ).iterator( ).hasNext( ) ) );
        assertDoesNotThrow( ( ) -> _manager.destroyCache( CACHE_NAME ) );
        assertDoesNotThrow( ( ) -> _manager.enableManagement( CACHE_NAME, true ) );
        assertDoesNotThrow( ( ) -> _manager.enableStatistics( CACHE_NAME, true ) );
        assertTrue( _manager.isClosed( ) );
    }

    private void assertStopped( ) throws InterruptedException
    {
        assertTrue( _refresh.awaitTermination( 10, TimeUnit.SECONDS ), "the refresh executor is terminated" );
        assertTrue( _jcacheManager.isClosed( ), "the cache manager is closed" );
        assertTrue( _manager.isClosed( ) );
    }

    private void setField( String strName, Object value ) throws ReflectiveOperationException
    {
        Field field = Lutece107CacheManager.class.getDeclaredField( strName );
        field.setAccessible( true );
        field.set( _manager, value );
    }

    /**
     * A component that closes the shared manager is not the stop of the site: the caches that do nothing any more are told
     */
    @Test
    public void testOnlyTheStopOfTheSiteIsSilent( ) throws Exception
    {
        _manager.close( );
        assertStopped( );
        java.lang.reflect.Field field = Lutece107CacheManager.class.getDeclaredField( "_bStopped" );
        field.setAccessible( true );
        assertFalse( field.getBoolean( _manager ) );
        _manager.preDestroy( );
        assertTrue( field.getBoolean( _manager ) );
    }
}
