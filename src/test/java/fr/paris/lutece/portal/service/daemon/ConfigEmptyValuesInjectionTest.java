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
package fr.paris.lutece.portal.service.daemon;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.eclipse.microprofile.config.spi.ConfigProviderResolver;
import org.jboss.weld.environment.se.Weld;
import org.jboss.weld.environment.se.WeldContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import fr.paris.lutece.portal.service.file.implementation.DefaultFileStoreServiceProviderProducer;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;
import io.smallrye.config.inject.ConfigExtension;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.enterprise.concurrent.ManagedThreadFactory;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.inject.Produces;

/**
 * Configuration properties of the daemons and of the default file store provider given an empty value by the operator (configDropins or
 * environment variable, empty entry of a Kubernetes ConfigMap), or missing: the deployment does not fail and the default values apply
 * (LUT-36318).
 * <p>
 * As in Lutece107CacheManagerConfigInjectionTest (LUT-36274): a Weld container of its own, with a configuration of its own registered for a class
 * loader of its own. SmallRye validates the {@code @ConfigProperty} injection points when the container starts. The Lutece test runner shares one
 * container between the test classes of the JVM: it is not touched.
 * </p>
 */
public class ConfigEmptyValuesInjectionTest
{
    private static final String [ ] PROPERTIES = {
            "daemon.zoneId", "daemon.ScheduledThreadCorePoolSize", "daemon.maximumPoolSize", "daemon.keepAliveTime", "daemon.timeUnit",
            "lutece.defaultFileServiceProvider.fileStoreService", "lutece.defaultFileServiceProvider.rbacService",
            "lutece.defaultFileServiceProvider.downloadService"
    };

    private ClassLoader _previousClassLoader;
    private URLClassLoader _classLoader;
    private WeldContainer _container;
    private SmallRyeConfig _config;

    @BeforeEach
    public void setUp( )
    {
        _previousClassLoader = Thread.currentThread( ).getContextClassLoader( );
        _classLoader = new URLClassLoader( new URL [ 0], getClass( ).getClassLoader( ) );
    }

    @AfterEach
    public void tearDown( ) throws Exception
    {
        try
        {
            if ( _container != null && _container.isRunning( ) )
            {
                _container.shutdown( );
            }
        }
        finally
        {
            if ( _config != null )
            {
                ConfigProviderResolver.instance( ).releaseConfig( _config );
            }
            Thread.currentThread( ).setContextClassLoader( _previousClassLoader );
            _classLoader.close( );
        }
    }

    /**
     * Every property empty or blank: the container starts, and the executor of the daemons gets the default values
     *
     * @param strValue
     *            the value given by the operator
     */
    @ParameterizedTest
    @ValueSource( strings = {
            "", " "
    } )
    public void testEmptyValues( String strValue )
    {
        Map<String, String> properties = new HashMap<>( );
        for ( String strProperty : PROPERTIES )
        {
            properties.put( strProperty, strValue );
        }
        assertDoesNotThrow( ( ) -> start( properties ) );
        assertExecutor( 1, 30, 60 );
    }

    /**
     * No property at all (lutece.defaultFileServiceProvider.* had no default value): the container starts with the default values
     */
    @Test
    public void testMissingValues( )
    {
        assertDoesNotThrow( ( ) -> start( Map.of( ) ) );
        assertExecutor( 1, 30, 60 );
    }

    /**
     * Real values are kept
     */
    @Test
    public void testRealValues( )
    {
        assertDoesNotThrow( ( ) -> start( Map.of( "daemon.zoneId", "Europe/Paris", "daemon.ScheduledThreadCorePoolSize", " 2 ", "daemon.maximumPoolSize",
                "5", "daemon.keepAliveTime", "3", "daemon.timeUnit", "MINUTES", "lutece.defaultFileServiceProvider.fileStoreService",
                "localDatabaseFileService" ) ) );
        assertExecutor( 2, 5, TimeUnit.MINUTES.toSeconds( 3 ) );
    }

    /**
     * A value that is not a number: an error that names the property, not SRCFG00029
     */
    @Test
    public void testInvalidNumber( )
    {
        start( Map.of( "daemon.maximumPoolSize", "thirty" ) );
        DaemonExecutorProducer producer = _container.select( DaemonExecutorProducer.class ).get( );
        RuntimeException e = assertThrows( RuntimeException.class, producer::executorServiceProduces );
        assertTrue( messages( e ).contains( "daemon.maximumPoolSize" ), messages( e ) );
    }

    private void assertExecutor( int nCorePoolSize, int nMaximumPoolSize, long lKeepAliveSeconds )
    {
        ExecutorService executor = _container.select( DaemonExecutorProducer.class ).get( ).executorServiceProduces( );
        try
        {
            ThreadPoolExecutor pool = (ThreadPoolExecutor) executor;
            assertEquals( nCorePoolSize, pool.getCorePoolSize( ) );
            assertEquals( nMaximumPoolSize, pool.getMaximumPoolSize( ) );
            assertEquals( lKeepAliveSeconds, pool.getKeepAliveTime( TimeUnit.SECONDS ) );
        }
        finally
        {
            executor.shutdownNow( );
        }
    }

    private static String messages( Throwable e )
    {
        StringBuilder sb = new StringBuilder( );
        for ( Throwable t = e; t != null; t = t.getCause( ) )
        {
            sb.append( t.getMessage( ) ).append( '\n' );
        }
        return sb.toString( );
    }

    private void start( Map<String, String> properties )
    {
        _config = new SmallRyeConfigBuilder( ).forClassLoader( _classLoader ).withSources( new PropertiesConfigSource( properties, "lut36318", 500 ) )
                .build( );
        ConfigProviderResolver.instance( ).registerConfig( _config, _classLoader );
        Thread.currentThread( ).setContextClassLoader( _classLoader );
        _container = new Weld( "lut36318-" + System.nanoTime( ) ).disableDiscovery( ).addExtension( new ConfigExtension( ) )
                .addBeanClasses( DaemonScheduler.class, DaemonExecutorProducer.class, DaemonThreadFactory.class,
                        DefaultFileStoreServiceProviderProducer.class, ConcurrencyProducer.class )
                .initialize( );
    }

    /**
     * Stands for the concurrency resources of the application server, never created by the test
     */
    @Dependent
    public static class ConcurrencyProducer
    {
        @Produces
        ManagedThreadFactory produceThreadFactory( )
        {
            return null;
        }

        @Produces
        ManagedScheduledExecutorService produceScheduledExecutorService( )
        {
            return null;
        }
    }
}
