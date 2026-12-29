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
package fr.paris.lutece.portal.service.cache;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URI;
import java.util.Collections;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import javax.cache.Cache;
import javax.cache.CacheException;
import javax.cache.CacheManager;
import javax.cache.Caching;
import javax.cache.configuration.Configuration;
import javax.cache.spi.CachingProvider;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.microprofile.config.ConfigProvider;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.init.AppInit;
import fr.paris.lutece.portal.service.init.StartupState;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.ConfigValueUtil;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;

/**
 * Provides cache object for cacheable services.
 * <p>
 * The JCache CacheManager is closed when the application stops (cache service shutdown event or destruction of the bean, whichever comes first),
 * with every provider. With Hazelcast and lutece.cache.jcache.config.uri, the provider gets the property hazelcast.config.location, and closing
 * the manager also shuts down the Hazelcast instance it created. The Hazelcast setups measured on the multi-instance bench (LUT-36267):
 * </p>
 * <ul>
 * <li>client provider (com.hazelcast.client.cache.HazelcastClientCachingProvider) with the configuration of a client: the multi-instance setup.
 * The client is created for the Lutece cache, owned by Lutece and shut down when the application stops: a restart leaves no client behind;</li>
 * <li>member provider with a member owned by Lutece (its own configuration and port): shut down when the application stops, likewise;</li>
 * <li>NOT supported: a member provider configured with the configuration of the Liberty sessionCache member. The Hazelcast library of the
 * application (another class loader) does not find the session member: it starts a second member, which fails to bind the port, and the
 * application does not start.</li>
 * </ul>
 * <p>
 * A Hazelcast provider given as a shared library, without lutece.cache.jcache.config.uri, has not been tested.
 * </p>
 */
@ApplicationScoped
public class Lutece107CacheManager implements ILutece107CacheManager
{
    private static final String PROPERTY_PATH_CONF = "path.conf";
    private static final String FILE_CACHES_STATUS = "caches.dat";
    private static final String KEY_CACHES = "caches";
    private static final String KEY_PLUGINS = "plugins";
    
    // Datastore
    private static final String KEY_PREFIX = "core.cache.status.";
  
    private final static String DEFAULT_JSR107_CACHING_PROVIDER="org.ehcache.jsr107.EhcacheCachingProvider";
    private static final String VALUE_NULL = "null";
   
    private static final Logger logger = LogManager.getLogger(CacheConfigUtil.CACHE_LOGGER_NAME);
    private static final RepeatedErrorLog REFRESH_ERRORS = new RepeatedErrorLog( logger );
    /** True once the stop of the site closed the manager: a call to close by a component is not a stop */
    private volatile boolean _bStopped;

    private static final String EHCACHE_PACKAGE = "org.ehcache.";
    private static final String PROPERTY_STATUS_REFRESH = "lutece.cache.status.refreshSeconds";
    private static final int DEFAULT_STATUS_REFRESH_SECONDS = 30;

    private volatile CacheManager _manager;
    private volatile ScheduledExecutorService _statusRefresh;
 
    // Optional: a property given an empty value by the operator (configDropins or environment variable, empty entry of a Kubernetes ConfigMap)
    // is missing for MicroProfile Config, and a String injection point would make the deployment fail (LUT-36274)
    @Inject
    @ConfigProperty( name = "lutece.cache.jcache.cachingprovider" )
    private Optional<String> cachingProviderClass = Optional.empty( );

    @Inject
    @ConfigProperty( name = "lutece.cache.jcache.config.uri" )
    private Optional<String> uriValue = Optional.empty( );


    /**
     * Requests a {@link CacheManager} configured according to the implementation
     * specific {@link URI} be made available that uses the provided
     * {@link ClassLoader} for loading underlying classes. 
     * @throws CacheException    when a {@link CacheManager} for the
     *                           specified arguments could not be produced
     * @throws SecurityException when the operation could not be performed
     *                           due to the current security settings
     */
    @PostConstruct
    public void initCacheService() {
    		logger.debug("start init Lutece107CacheManager");
    		loadCachesConfig( );
            CachingProvider cachingProvider = Caching.getCachingProvider( getCachingProviderClass( cachingProviderClass ) );
            Properties properties = new Properties();
            URI uri = null;
			try {
				uri = CacheConfigUtil.preConfigureCacheManager( getConfigUri( uriValue ), cachingProvider, properties );
			} catch (IOException e) {
				logger.error( "The configuration file of the cache provider cannot be read: the caches use the default configuration of the provider and may not be shared", e );
			}
            _manager = cachingProvider.getCacheManager(uri, null, properties);
            startStatusRefresh( cachingProvider );
    		logger.info( "Cache manager ready: provider {}", cachingProvider.getClass( ).getName( ) );

    }
    /**
     * Gives the class name of the caching provider: an empty or blank value, or no value, is the default provider (Ehcache)
     *
     * @param configured
     *            the value of lutece.cache.jcache.cachingprovider
     * @return the class name of the caching provider
     */
    static String getCachingProviderClass( Optional<String> configured )
    {
        return ConfigValueUtil.getValue( configured, DEFAULT_JSR107_CACHING_PROVIDER );
    }

    /**
     * Gives the URI of the configuration of the caching provider: an empty or blank value, "null" or no value means no URI
     *
     * @param configured
     *            the value of lutece.cache.jcache.config.uri
     * @return the URI, trimmed, or null if there is none
     */
    static String getConfigUri( Optional<String> configured )
    {
        return ConfigValueUtil.getValue( configured ).filter( strValue -> !VALUE_NULL.equalsIgnoreCase( strValue ) ).orElse( null );
    }

    /**
     * Closing the cache manager when the web application stops
     *
     * @param event
     *            the shutdown event fired by {@link CacheService#shutdown( )}
     */
    public void cacheShutDownEvent( @Observes CacheService.ShutDownEvent event )
    {
        _bStopped = true;
        shutdown( "the cache service shutdown event" );
    }

    /**
     * Stops the status refresh and closes the cache manager when the container destroys this bean, in case the cache service shutdown event was not
     * fired (the context is destroyed without AppInitListener.contextDestroyed, or before it). Does nothing more if the shutdown event already did it.
     */
    @PreDestroy
    public void preDestroy( )
    {
        _bStopped = true;
        shutdown( "the destruction of the bean" );
    }

    /**
     * Stops the status refresh thread and closes the cache manager. Idempotent: the shutdown event and the destruction of the bean both call it, in
     * any order. A failure of the caching provider while closing is logged, never thrown.
     *
     * @param strOrigin
     *            what asked for the shutdown, for the log
     */
    private synchronized void shutdown( String strOrigin )
    {
        ScheduledExecutorService statusRefresh = _statusRefresh;
        if ( statusRefresh != null && !statusRefresh.isShutdown( ) )
        {
            statusRefresh.shutdownNow( );
            logger.debug( "Cache status refresh stopped by {}", strOrigin );
        }
        CacheManager manager = _manager;
        if ( manager == null || manager.isClosed( ) )
        {
            logger.debug( "Cache manager already closed or never created when {} asked to close it", strOrigin );
            return;
        }
        try
        {
            manager.close( );
            logger.debug( "Cache manager closed by {}", strOrigin );
        }
        catch( RuntimeException e )
        {
            logger.warn( "Error while closing the cache manager on {}: {}", strOrigin, e.toString( ) );
            logger.debug( "Cache manager close error", e );
        }
    }

    /**
     * Tells whether the cache manager is closed (or was never created): after the shutdown, a bean destroyed later may still touch a cache from its
     * own @PreDestroy; the manager then answers as if there were no cache instead of throwing
     *
     * @param strOperation
     *            the operation asked, for the log
     * @return true if the manager is closed
     */
    private boolean isClosedFor( String strOperation )
    {
        CacheManager manager = _manager;
        if ( manager == null || manager.isClosed( ) )
        {
            logger.debug( "Cache manager closed: {} ignored", strOperation );
            if ( manager == null || !_bStopped )
            {
                // not the stop of the site: the caches do nothing any more
                REFRESH_ERRORS.warnWithoutException( "closed", "The cache manager is " + ( manager == null ? "not started" : "closed" ) + ", the site works without its caches" );
            }
            return true;
        }
        return false;
    }

    /**
     * Gives the period of the refresh of the cache and plugin status from the database. No refresh after a failed startup: the services are not
     * started, and an unmanaged thread reading the database would outlive a deployment that fails afterwards.
     *
     * @param strProviderClassName
     *            the class name of the caching provider
     * @param nConfigured
     *            the period set by lutece.cache.status.refreshSeconds, null if not set
     * @param state
     *            the state of the startup of the services
     * @return the period in seconds, 0 or less for no refresh
     */
    static int getStatusRefreshSeconds( String strProviderClassName, Integer nConfigured, StartupState state )
    {
        if ( state == StartupState.FAILED )
        {
            return 0;
        }
        if ( nConfigured != null )
        {
            return nConfigured;
        }
        return strProviderClassName.startsWith( EHCACHE_PACKAGE ) ? 0 : DEFAULT_STATUS_REFRESH_SECONDS;
    }

    /**
     * With a provider shared by several instances (any provider but Ehcache), reads periodically the status of the
     * caches saved in the database, so that enabling or disabling a cache from the back office of one instance applies
     * to every instance. Property lutece.cache.status.refreshSeconds: the period, 30 s by default with a shared
     * provider, 0 (no refresh) with Ehcache.
     *
     * @param cachingProvider
     *            the caching provider
     */
    private void startStatusRefresh( CachingProvider cachingProvider )
    {
        StartupState state = AppInit.getStartupState( );
        int nSeconds = getStatusRefreshSeconds( cachingProvider.getClass( ).getName( ),
                ConfigProvider.getConfig( ).getOptionalValue( PROPERTY_STATUS_REFRESH, Integer.class ).orElse( null ), state );
        if ( state == StartupState.FAILED )
        {
            logger.warn( "The startup of the Lutece services failed: the cache and plugin status are not refreshed from the database" );
        }
        if ( nSeconds <= 0 )
        {
            return;
        }
        _statusRefresh = Executors.newSingleThreadScheduledExecutor( runnable -> {
            Thread thread = new Thread( runnable, "lutece-cache-status-refresh" );
            thread.setDaemon( true );
            return thread;
        } );
        _statusRefresh.scheduleWithFixedDelay( ( ) -> {
            try
            {
                CDI.current( ).select( ManageCacheService.class ).get( ).refreshStatuses( );
                refreshWorks( KEY_CACHES );
            }
            catch( RuntimeException e )
            {
                REFRESH_ERRORS.warnWithoutException( KEY_CACHES, "The status of the caches cannot be refreshed from the database, the last known one is used: "
                        + RepeatedErrorLog.describe( e ), e );
            }
            try
            {
                // The plugins installed or uninstalled from another instance
                PluginService.refreshPluginsStatus( );
                refreshWorks( KEY_PLUGINS );
            }
            catch( RuntimeException e )
            {
                REFRESH_ERRORS.warnWithoutException( KEY_PLUGINS, "The status of the plugins cannot be refreshed from the database, the last known one is used: "
                        + RepeatedErrorLog.describe( e ), e );
            }
        }, nSeconds, nSeconds, TimeUnit.SECONDS );
        logger.info( "Cache and plugin status refreshed from the database every {} s", nSeconds );
    }

    /**
     * {@inheritDoc }
     */
    @Override
    public <K, V, C extends Configuration<K, V>> Cache<K, V> createCache( String strCacheName, C configuration ) throws IllegalArgumentException 
    {
        if ( isClosedFor( "createCache " + strCacheName ) )
        {
            return null;
        }
        return _manager.createCache(strCacheName, configuration);
    }
    /**
     * {@inheritDoc }
     */
    @Override
    public void close( )
    {
        if ( !_bStopped )
        {
            // not the stop of the site: a component closed the manager that all the caches share
            logger.warn( "The cache manager is closed by a call to close: the site works without its caches until it is started again" );
        }
        shutdown( "a call to close" );
    }
    /**
     * {@inheritDoc }
     */
	@Override
	public CachingProvider getCachingProvider() {
		return _manager.getCachingProvider( );
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public URI getURI() {
		return _manager.getURI( );
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public ClassLoader getClassLoader() {
		return _manager.getClassLoader( );
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public Properties getProperties() {
		return _manager.getProperties( );
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public <K, V> Cache<K, V> getCache(String cacheName) {
		if ( isClosedFor( "getCache " + cacheName ) )
		{
			return null;
		}
		return _manager.getCache(cacheName);
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public Iterable<String> getCacheNames() {
		if ( isClosedFor( "getCacheNames" ) )
		{
			return Collections.emptyList( );
		}
		return _manager.getCacheNames( );
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public void destroyCache(String cacheName) {
		if ( isClosedFor( "destroyCache " + cacheName ) )
		{
			return;
		}
		_manager.destroyCache(cacheName);
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public void enableManagement(String cacheName, boolean enabled) {
		if ( isClosedFor( "enableManagement " + cacheName ) )
		{
			return;
		}
		_manager.enableManagement(cacheName, enabled);
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public void enableStatistics(String cacheName, boolean enabled) {
		if ( isClosedFor( "enableStatistics " + cacheName ) )
		{
			return;
		}
		_manager.enableStatistics(cacheName, enabled);
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public boolean isClosed() {
		CacheManager manager = _manager;
		return manager == null || manager.isClosed( );
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public <T> T unwrap(Class<T> clazz) {
		return _manager.unwrap(clazz);
	}
	/**
     * {@inheritDoc }
     */
	@Override
	public <K, V> Cache<K, V> getCache(String cacheName, Class<K> keyType, Class<V> valueType) {
		if ( isClosedFor( "getCache " + cacheName ) )
		{
			return null;
		}
		return _manager.getCache(cacheName, keyType, valueType);
	}
    /**
     * Tells that a refresh works again after failures
     *
     * @param strKey
     *            the refresh: caches or plugins
     */
    private static void refreshWorks( String strKey )
    {
        long nErrors = REFRESH_ERRORS.end( strKey );
        if ( nErrors > 0 )
        {
            logger.info( "The status of the {} is refreshed again after {} failure(s) on this instance", strKey, nErrors );
        }
    }

	 /**
     * Load caches status
     */
    private void loadCachesConfig( )
    {
    	logger.debug("Load caches status");

        try 
        {
            Properties properties = new Properties( );
            properties.load( AppPathService.getResourceStream(AppPropertiesService.getProperty( PROPERTY_PATH_CONF ), FILE_CACHES_STATUS) );

            // If the keys aren't found in the datastore then create a key in it
            for ( String strKey : properties.stringPropertyNames( ) )
            {
                String strDSKey = KEY_PREFIX + strKey;

                if ( !DatastoreService.existsInstanceKey( strDSKey ) )
                {
                    String strValue = properties.getProperty( strKey );
                    // another instance starting at the same time may write it first: its value is kept
                    if ( DatastoreService.insertInstanceDataValueIfAbsent( strDSKey, strValue ) )
                    {
                        logger.debug( "create a key '{}' with value '{}' in datastore ", strKey, strValue );
                    }
                }
            }
        }
        catch( FileNotFoundException e )
        {
        	logger.info( "No file {} in the directory of the property {}: the status of the caches comes from the database only", FILE_CACHES_STATUS, PROPERTY_PATH_CONF );
        }
        catch( Exception e )
        {
        	logger.error( "The status of the caches cannot be read from the file {} in the directory of the property {}", FILE_CACHES_STATUS, PROPERTY_PATH_CONF, e );
        }
    }
}
