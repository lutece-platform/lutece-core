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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import javax.cache.spi.CachingProvider;

import org.eclipse.microprofile.config.spi.ConfigProviderResolver;
import org.jboss.weld.environment.se.Weld;
import org.jboss.weld.environment.se.WeldContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import fr.paris.lutece.portal.service.daemon.DaemonExecutorProducer;
import fr.paris.lutece.portal.service.daemon.DaemonThreadFactory;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;
import io.smallrye.config.inject.ConfigExtension;

/**
 * An empty value given by the operator to a configuration property of the cache (configDropins variable, environment variable, empty entry of a
 * Kubernetes ConfigMap) does not make the deployment fail (LUT-36274).
 * <p>
 * The validation of the {@code @ConfigProperty} injection points by SmallRye runs when the container starts: a Weld container of its own, with a
 * configuration of its own registered for a class loader of its own, starts with the bean classes and never creates the beans (their
 * {@code @PostConstruct} would start the cache). The Lutece test runner shares one container between the test classes of the JVM: it is not touched.
 * </p>
 */
public class Lutece107CacheManagerConfigInjectionTest
{
    private static final String PROPERTY_URI = "lutece.cache.jcache.config.uri";
    private static final String PROPERTY_PROVIDER = "lutece.cache.jcache.cachingprovider";
    private static final String PROPERTY_TIME_UNIT = "daemon.timeUnit";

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
            releaseConfig( );
            Thread.currentThread( ).setContextClassLoader( _previousClassLoader );
            _classLoader.close( );
        }
    }

    /**
     * Empty and blank values of the URI, of the provider and of the daemon time unit: the container starts
     *
     * @param strValue
     *            the value given by the operator
     */
    @ParameterizedTest
    @ValueSource( strings = {
            "", " "
    } )
    public void testEmptyValuesDoNotFailTheDeployment( String strValue )
    {
        assertDoesNotThrow( ( ) -> start( Map.of( PROPERTY_URI, strValue, PROPERTY_PROVIDER, strValue, PROPERTY_TIME_UNIT, strValue ) ) );
        assertTrue( _container.isRunning( ) );
    }

    /**
     * The empty URI alone, as in the ticket: the container starts
     */
    @Test
    public void testEmptyUriDoesNotFailTheDeployment( )
    {
        assertDoesNotThrow( ( ) -> start( Map.of( PROPERTY_URI, "" ) ) );
        assertTrue( _container.isRunning( ) );
    }

    /**
     * No property at all, or real values: the container starts
     */
    @Test
    public void testMissingAndRealValuesDoNotFailTheDeployment( )
    {
        assertDoesNotThrow( ( ) -> start( Map.of( ) ) );
        _container.shutdown( );
        releaseConfig( );
        assertDoesNotThrow( ( ) -> start( Map.of( PROPERTY_URI, "file:/hazelcast-client.xml", PROPERTY_PROVIDER,
                "com.hazelcast.client.cache.HazelcastClientCachingProvider", PROPERTY_TIME_UNIT, "SECONDS" ) ) );
        assertTrue( _container.isRunning( ) );
    }

    /**
     * The values that mean no URI: empty, blank, "null", and no property at all
     *
     * @param strValue
     *            the value given by the operator, null for a missing property
     */
    @ParameterizedTest
    @NullSource
    @ValueSource( strings = {
            "", " ", "\t", "null", " null ", "NULL"
    } )
    public void testNoConfigUri( String strValue )
    {
        assertNull( Lutece107CacheManager.getConfigUri( Optional.ofNullable( strValue ) ) );
    }

    /**
     * A real URI is kept, trimmed
     */
    @Test
    public void testConfigUri( )
    {
        assertEquals( "file:/hazelcast-client.xml", Lutece107CacheManager.getConfigUri( Optional.of( "file:/hazelcast-client.xml" ) ) );
        assertEquals( "file:/ehcache.xml", Lutece107CacheManager.getConfigUri( Optional.of( " file:/ehcache.xml " ) ) );
    }

    /**
     * The values that mean the default provider: empty, blank, and no property at all; a provider given is kept, trimmed
     *
     * @param strValue
     *            the value given by the operator, null for a missing property
     */
    @ParameterizedTest
    @NullSource
    @ValueSource( strings = {
            "", " "
    } )
    public void testDefaultCachingProvider( String strValue )
    {
        assertEquals( "org.ehcache.jsr107.EhcacheCachingProvider", Lutece107CacheManager.getCachingProviderClass( Optional.ofNullable( strValue ) ) );
    }

    /**
     * A provider given is kept, trimmed
     */
    @Test
    public void testCachingProvider( )
    {
        assertEquals( "com.hazelcast.client.cache.HazelcastClientCachingProvider",
                Lutece107CacheManager.getCachingProviderClass( Optional.of( " com.hazelcast.client.cache.HazelcastClientCachingProvider " ) ) );
    }

    /**
     * The pre-configuration of a provider other than Ehcache and Hazelcast: a blank URI is no URI (it was an invalid URI before), a real URI is
     * given to the provider, and no property is set
     *
     * @throws Exception
     *             never
     */
    @Test
    public void testPreConfigureOtherProvider( ) throws Exception
    {
        CachingProvider provider = (CachingProvider) Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                CachingProvider.class
        }, ( proxy, method, args ) -> null );
        Properties properties = new Properties( );

        assertNull( CacheConfigUtil.preConfigureCacheManager( null, provider, properties ) );
        assertNull( CacheConfigUtil.preConfigureCacheManager( "", provider, properties ) );
        assertNull( CacheConfigUtil.preConfigureCacheManager( " ", provider, properties ) );
        assertEquals( new URI( "file:/infinispan.xml" ), CacheConfigUtil.preConfigureCacheManager( "file:/infinispan.xml", provider, properties ) );
        assertTrue( properties.isEmpty( ) );
    }

    private void start( Map<String, String> properties )
    {
        _config = new SmallRyeConfigBuilder( ).forClassLoader( _classLoader )
                .withSources( new PropertiesConfigSource( properties, "lut36274", 500 ) ).build( );
        ConfigProviderResolver.instance( ).registerConfig( _config, _classLoader );
        Thread.currentThread( ).setContextClassLoader( _classLoader );
        _container = new Weld( "lut36274-" + System.nanoTime( ) ).disableDiscovery( ).addExtension( new ConfigExtension( ) )
                .addBeanClasses( Lutece107CacheManager.class, DaemonExecutorProducer.class, DaemonThreadFactory.class ).initialize( );
    }

    private void releaseConfig( )
    {
        if ( _config != null )
        {
            ConfigProviderResolver.instance( ).releaseConfig( _config );
            _config = null;
        }
    }
}
