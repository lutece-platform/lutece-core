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
package fr.paris.lutece.portal.service.datastore;

import fr.paris.lutece.portal.service.util.LoggedName;
import org.apache.commons.lang3.StringUtils;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.portal.business.datastore.DataEntity;
import fr.paris.lutece.portal.business.datastore.DataEntityHome;
import fr.paris.lutece.portal.service.cache.ILuteceCacheManager;
import fr.paris.lutece.portal.service.cache.Lutece107Cache;
import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.init.AppInit;
import fr.paris.lutece.portal.service.init.StartupState;
import fr.paris.lutece.portal.service.template.FreeMarkerTemplateService;
import fr.paris.lutece.portal.service.init.StartupLog;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.NoDatabaseException;
import fr.paris.lutece.util.ReferenceList;
import jakarta.enterprise.inject.spi.CDI;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.cache.configuration.Configuration;
import javax.cache.configuration.MutableConfiguration;

/**
 * Datastore Service
 */

public final class DatastoreService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog TEMPLATE_KEYS = new RepeatedErrorLog( LOGGER );
    private static final RepeatedErrorLog IGNORED_WRITES = new RepeatedErrorLog( LOGGER );
    private static final String KEY_IGNORED_WRITES = "ignoredWrites";
    private static final String CACHE_SERVICE_NAME = "Datastore Cache Service";
    public static final String VALUE_TRUE = "true";
    public static final String VALUE_FALSE = "false";
    private static final String DATASTORE_KEY = "dskey";
    private static final Pattern PATTERN_DATASTORE_KEY = Pattern.compile( "#" + DATASTORE_KEY + "\\{(.*?)\\}" );
    private static final String SUFFIX_TEXT_BLOCK = ".textblock";
    private static final String SUFFIX_HTML_BLOCK = ".htmlblock";
    // a script URL, ignoring the leading spaces and control characters the browsers ignore
    private static final Pattern PATTERN_SCRIPT_URL = Pattern.compile( "[\\x00-\\x20]*((javascript|vbscript)[\\x00-\\x20]*:|data[\\x00-\\x20]*:(?!image/))",
            Pattern.CASE_INSENSITIVE );
    static final String VALUE_MISSING = "DS Value Missing";
    private static final String TEMPLATE_KEY_PART = ".site_property.";
    private static final List<String> TEMPLATE_KEY_PREFIXES = Arrays.asList( "theme.globalTheme", "mylutece.security.public_url.", "library.insert_service_" );
    private static final String PROPERTY_TEMPLATE_KEY_PREFIXES = "datastore.template.allowedKeyPrefixes";
    private static final int LOGGED_KEY_MAX_LENGTH = 100;
    private static final DataEntity ENTITY_MISSING = new DataEntity( null, null );
    public static Lutece107Cache<String,DataEntity> _cache;
    private static boolean _bDatabase = true;
    private static final String LOGGER_INIT = "lutece.init";
    // the failed startup is logged once by the datastore
    private static final AtomicBoolean _bStartupFailureLogged = new AtomicBoolean( );
    // a read before the database pool exists (bean created during the deployment) is logged once
    private static final AtomicBoolean _bEarlyAccessLogged = new AtomicBoolean( );

    /**
     * Tells whether the datastore reads and writes the database. After a failed startup (final, every request answered with 503), the database
     * is not used: the reads give the default values and the writes are ignored, so that the beans created at the end of the deployment (eager
     * caches reading their status) do not fail the deployment and the 503 page can be served.
     *
     * @return true if the database is used
     */
    private static boolean isDatabaseUsable( )
    {
        if ( !_bDatabase )
        {
            return false;
        }
        StartupState state = AppInit.getStartupState( );
        if ( state == StartupState.STARTING && AppConnectionService.getDefaultConnectionService( ) == null )
        {
            // the services start in the background: a bean created by the container during the deployment (JAX-RS, bean validation...) may
            // read the datastore before the pool exists. The default value is given, nothing is cached, the datastore stays enabled
            logEarlyAccess( );
            return false;
        }
        if ( state == StartupState.FAILED )
        {
            if ( _bStartupFailureLogged.compareAndSet( false, true ) )
            {
                logDatabaseNotUsed( LogManager.getLogger( LOGGER_INIT ), AppInit.isStartupInterruptedByShutdown( ) );
            }
            return false;
        }
        return true;
    }

    /**
     * Logs that the datastore does not use the database after a failed startup: a warning, or a debug line only when the startup was stopped by
     * the stop of the application (already logged as such by AppInit, not a failure)
     *
     * @param logger
     *            the logger
     * @param bInterruptedByShutdown
     *            true if the startup was stopped by the stop of the application
     */
    static void logDatabaseNotUsed( Logger logger, boolean bInterruptedByShutdown )
    {
        if ( bInterruptedByShutdown )
        {
            logger.debug( "The startup of the Lutece services was stopped by the stop of the application: the datastore does not use the database" );
        }
        else
        {
            logger.warn( "The startup of the Lutece services failed: the datastore does not use the database, the default values are used" );
        }
    }

    /**
     * Tells whether the cache can be used
     *
     * @return true when the cache exists and is open
     */
    private static boolean isCacheUsable( )
    {
        return _cache != null && _cache.isCacheEnable( ) && !_cache.isClosed( );
    }

    /**
     * Get an entity from the cache
     *
     * @param strKey
     *            The entity's key
     * @return The cached entity, the missing marker for a key known not to exist, null when the key
     *         has not been looked up yet
     */
    private static DataEntity getCachedEntity( String strKey )
    {
        return isCacheUsable( ) ? _cache.get( strKey ) : null;
    }

    /**
     * Put an entity in the cache
     *
     * @param strKey
     *            The entity's key
     * @param entity
     *            The entity to cache, or the missing marker
     */
    private static void cacheEntity( String strKey, DataEntity entity )
    {
        if ( isCacheUsable( ) )
        {
            _cache.put( strKey, entity );
        }
    }

    /**
     * Drop a key from the cache, whether it held a value or the missing marker
     *
     * Called by DataEntityHome on every write so a caller that stores an entity through the home
     * rather than through this service does not leave a stale entry behind.
     *
     * @param strKey
     *            The entity's key
     */
    public static void evictCachedKey( String strKey )
    {
        // A disabled cache still forwards the removal to the cache shared with the other instances
        if ( _cache != null )
        {
            _cache.remove( strKey );
        }
    }

    /**
     * Tells whether a cached entity is the marker of a key known not to exist
     *
     * @param entity
     *            The cached entity
     * @return true for the missing marker, whose key is null while a stored row always has one
     */
    private static boolean isMissing( DataEntity entity )
    {
        return entity != null && entity.getKey( ) == null;
    }
    

    /**
     * Private constructor
     */
    private DatastoreService( )
    {
    }

    /**
     * initialize the service
     */
    public static void init( )
    {
        FreeMarkerTemplateService.getInstance( ).setSharedVariable( DATASTORE_KEY, new DatastoreTemplateMethod( ) );
    }

    /**
     * Get entity
     *
     * @param strKey
     *            The entity's key
     * @param strDefault
     *            The default value
     * @return The value
     */
    public static String getDataValue( String strKey, String strDefault )
    {
        try
        {
            if ( isDatabaseUsable( ) )
            {
                DataEntity entity = getCachedEntity( strKey );

                if ( entity == null )
                {
                    entity = DataEntityHome.findByPrimaryKey( strKey );

                    if ( entity == null )
                    {
                        entity = ENTITY_MISSING;
                    }

                    cacheEntity( strKey, entity );
                }

                return isMissing( entity ) ? strDefault : entity.getValue( );
            }
        }
        catch( NoDatabaseException e )
        {
            disableDatastore( e );
        }

        return strDefault;
    }

    /**
     * Get entity depending the current web app instance
     *
     * @param strKey
     *            The entity's key
     * @param strDefault
     *            The default value
     * @return The value
     */
    public static String getInstanceDataValue( String strKey, String strDefault )
    {
        String strInstanceKey = getInstanceKey( strKey );

        return getDataValue( strInstanceKey, strDefault );
    }

    /**
     * Set entity
     *
     * @param strKey
     *            The entity's key
     * @param strValue
     *            The value
     */
    public static void setDataValue( String strKey, String strValue )
    {
        try
        {
            if ( isDatabaseUsable( ) )
            {
                DataEntity p = new DataEntity( strKey, strValue );
                DataEntity entity = DataEntityHome.findByPrimaryKey( strKey );

                if ( entity != null || !DataEntityHome.createIfAbsent( p ) )
                {
                    DataEntityHome.update( p );
                }
            }
            else
            {
                IGNORED_WRITES.warnWithoutException( KEY_IGNORED_WRITES, "The datastore is not usable: the value of a key " + StringUtils.substringBeforeLast( strKey, "." ) + ".* is not saved" );
            }
        }
        catch( NoDatabaseException e )
        {
            disableDatastore( e );
        }
    }

    /**
     * Set entity depending the current web app instance
     *
     * @param strKey
     *            The entity's key
     * @param strValue
     *            The value
     */
    public static void setInstanceDataValue( String strKey, String strValue )
    {
        String strInstanceKey = getInstanceKey( strKey );
        setDataValue( strInstanceKey, strValue );
    }

    /**
     * Atomically sets a value only if the key does not already exist in the
     * datastore. Safe under concurrent calls from multiple application
     * instances (multi-instance deployment) — relies on the database-level
     * primary key uniqueness of {@code core_datastore.entity_key}.
     * <p>
     * Unlike {@link #setDataValue(String, String)} which performs an upsert
     * (and therefore overwrites the existing value), this method never
     * overwrites. Use it for one-shot initialization of cluster-shared values
     * (RSA keys, cluster tokens, ...).
     * </p>
     *
     * @param strKey
     *            The entity's key
     * @param strValue
     *            The value to insert if the key is absent
     * @return {@code true} if the value was stored, {@code false} if the key
     *         already existed (in which case the stored value is left
     *         untouched)
     * @since 8.0
     */
    public static boolean insertDataValueIfAbsent( String strKey, String strValue )
    {
        try
        {
            if ( isDatabaseUsable( ) )
            {
                return DataEntityHome.createIfAbsent( new DataEntity( strKey, strValue ) );
            }
        }
        catch ( NoDatabaseException e )
        {
            disableDatastore( e );
        }
        return false;
    }

    /**
     * Same as {@link #insertDataValueIfAbsent(String, String)} for a key that depends on the current web app instance: writes a default value
     * once, the first writer wins (another instance starting at the same time keeps the stored value), and a value set by an administrator is
     * never overwritten
     *
     * @param strKey
     *            The entity's key
     * @param strValue
     *            The default value to insert if the key is absent
     * @return {@code true} if the value was stored, {@code false} if the key already existed
     * @since 8.1
     */
    public static boolean insertInstanceDataValueIfAbsent( String strKey, String strValue )
    {
        return insertDataValueIfAbsent( getInstanceKey( strKey ), strValue );
    }

    /**
     * Remove a give key
     *
     * @param strKey
     *            The key
     */
    public static void removeData( String strKey )
    {
        try
        {
            if ( isDatabaseUsable( ) )
            {
                DataEntityHome.remove( strKey );
            }
        }
        catch( NoDatabaseException e )
        {
            disableDatastore( e );
        }
    }

    /**
     * Remove a give key depending the current web app instance
     *
     * @param strKey
     *            The key
     */
    public static void removeInstanceData( String strKey )
    {
        String strInstanceKey = getInstanceKey( strKey );
        removeData( strInstanceKey );
    }

    /**
     * Remove all data where keys begin with a given prefix
     *
     * @param strPrefix
     *            The prefix
     */
    public static void removeDataByPrefix( String strPrefix )
    {
        try
        {
            if ( isDatabaseUsable( ) )
            {
                List<DataEntity> listEntities = DataEntityHome.findAll( );

                for ( DataEntity entity : listEntities )
                {
                    if ( entity.getKey( ).startsWith( strPrefix ) )
                    {
                        removeData( entity.getKey( ) );
                    }
                }
            }
        }
        catch( NoDatabaseException e )
        {
            disableDatastore( e );
        }
    }

    /**
     * Remove all data where keys begin with a given prefix depending the current web app instance
     *
     * @param strPrefix
     *            The prefix
     */
    public static void removeInstanceDataByPrefix( String strPrefix )
    {
        String strInstancePrefix = getInstanceKey( strPrefix );
        removeDataByPrefix( strInstancePrefix );
    }

    /**
     * Gets a list of key/value where keys are matching a given prefix
     *
     * @param strPrefix
     *            The prefix
     * @return The list
     */
    public static ReferenceList getDataByPrefix( String strPrefix )
    {
        ReferenceList list = new ReferenceList( );

        try
        {
            if ( isDatabaseUsable( ) )
            {
                DataEntityHome.findByPrefix( strPrefix )
                        .forEach( ( DataEntity entity ) -> list.addItem( entity.getKey( ), entity.getValue( ) ) );

            }
        }
        catch ( NoDatabaseException e )
        {
            disableDatastore( e );
        }

        return list;
    }

    /**
     * Gets a list of key/value where keys are matching a given prefix depending the current web app instance
     *
     * @param strPrefix
     *            The prefix
     * @return The list
     */
    public static ReferenceList getInstanceDataByPrefix( String strPrefix )
    {
        String strInstancePrefix = getInstanceKey( strPrefix );

        return getDataByPrefix( strInstancePrefix );
    }

    /**
     * This method replace keys by their value into a given content
     *
     * @param strSource
     *            The string that contains datastore keys
     * @return The string with keys replaced
     */
    public static String replaceKeys( String strSource )
    {
        String result = strSource;

        if ( strSource != null )
        {
            Matcher matcher = PATTERN_DATASTORE_KEY.matcher( strSource );

            if ( matcher.find( ) )
            {
                StringBuffer sb = new StringBuffer( );

                do
                {
                    String strKey = matcher.group( 1 );
                    String strValue;

                    if ( isTemplateKey( strKey ) )
                    {
                        strValue = DatastoreService.getDataValue( strKey, VALUE_MISSING );

                        if ( VALUE_MISSING.equals( strValue ) )
                        {
                            // read at each rendering of the template: written once, then counted
                            TEMPLATE_KEYS.warnWithoutException( "missing " + LoggedName.of( strKey ), "Datastore Key missing : " + LoggedName.of( strKey ) + " - Please fix to avoid performance issues." );
                        }
                    }
                    else
                    {
                        logKeyNotAllowed( strKey );
                        strValue = matcher.group( );
                    }

                    if ( isTemplateKey( strKey ) )
                    {
                        strValue = getMarkerValue( strKey, strValue );
                    }

                    matcher.appendReplacement( sb, Matcher.quoteReplacement( strValue ) );
                }
                while ( matcher.find( ) );

                matcher.appendTail( sb );
                result = sb.toString( );
            }
        }

        return result;
    }

    /**
     * Gives the value written in place of a <code>#dskey{key}</code> marker. The marker is replaced after the rendering, outside the
     * auto-escaping of the templates, in any context (text, attribute, script string, style): the blocks of HTML (keys ending with
     * <code>.textblock</code> or <code>.htmlblock</code>) are sanitized as a rich text; the other values are escaped (HTML special
     * characters, quote and backslash), and a value starting with a script URL (javascript:, vbscript:, data: other than an image) is dropped.
     *
     * @param strKey
     *            the key
     * @param strValue
     *            the stored value
     * @return the value to write
     */
    static String getMarkerValue( String strKey, String strValue )
    {
        if ( strKey.endsWith( SUFFIX_TEXT_BLOCK ) || strKey.endsWith( SUFFIX_HTML_BLOCK ) )
        {
            try
            {
                return fr.paris.lutece.portal.service.editor.RichTextContentService.getContent( strValue );
            }
            catch( fr.paris.lutece.portal.service.editor.RichTextParsingException | RuntimeException e )
            {
                LOGGER.error( "Datastore key {} written as text: its value could not be sanitized", strKey, e );
                return escapeMarkerValue( strValue );
            }
        }

        if ( PATTERN_SCRIPT_URL.matcher( strValue ).lookingAt( ) )
        {
            LOGGER.error( "Datastore key {} not written: its value is a script URL", strKey );
            return "";
        }

        return escapeMarkerValue( strValue );
    }

    private static String escapeMarkerValue( String strValue )
    {
        return org.apache.commons.text.StringEscapeUtils.escapeHtml4( strValue ).replace( "'", "&#39;" ).replace( "\\", "&#92;" );
    }

    /**
     * Tells whether a datastore key can be read from a template, by the <code>#dskey{key}</code> marker or the <code>dskey( key )</code> method. Templates
     * read the site properties (keys containing <code>.site_property.</code>) and the keys starting with a prefix of the core or of the property
     * <code>datastore.template.allowedKeyPrefixes</code> (comma separated).
     *
     * @param strKey
     *            the key
     * @return true if a template can read the key
     */
    public static boolean isTemplateKey( String strKey )
    {
        if ( strKey == null )
        {
            return false;
        }

        if ( strKey.contains( TEMPLATE_KEY_PART ) || TEMPLATE_KEY_PREFIXES.stream( ).anyMatch( strKey::startsWith ) )
        {
            return true;
        }

        String strPrefixes = AppPropertiesService.getProperty( PROPERTY_TEMPLATE_KEY_PREFIXES, "" );

        return Arrays.stream( strPrefixes.split( "," ) ).map( String::trim ).anyMatch( strPrefix -> !strPrefix.isEmpty( ) && strKey.startsWith( strPrefix ) );
    }

    /**
     * Logs a key that a template is not allowed to read. The key may come from the content of the page, so it is logged shortened and on one line.
     *
     * @param strKey
     *            the key
     */
    static void logKeyNotAllowed( String strKey )
    {
        String strLogged = strKey.replaceAll( "\\p{Cntrl}", " " );

        if ( strLogged.length( ) > LOGGED_KEY_MAX_LENGTH )
        {
            strLogged = strLogged.substring( 0, LOGGED_KEY_MAX_LENGTH ) + "...";
        }

        // the key may come from the content of a page: all of them are counted together
        TEMPLATE_KEYS.warnWithoutException( "not allowed", "Datastore key not readable from a template, left unresolved : " + strLogged );
    }

    /**
     * Check if a key is available in the datastore
     *
     * @param strKey
     *            The key
     * @return True if the key is found otherwise false
     */
    public static boolean existsKey( String strKey )
    {
        try
        {
            if ( isDatabaseUsable( ) )
            {
                DataEntity entity = getCachedEntity( strKey );

                if ( entity == null )
                {
                    entity = DataEntityHome.findByPrimaryKey( strKey );

                    if ( entity == null )
                    {
                        entity = ENTITY_MISSING;
                    }

                    cacheEntity( strKey, entity );
                }

                return !isMissing( entity );
            }
        }
        catch( NoDatabaseException e )
        {
            disableDatastore( e );
        }

        return false;
    }

    /**
     * Check if a key is available in the datastore depending the current web app instance
     *
     * @param strKey
     *            The key
     * @return True if the key is found otherwise false
     */
    public static boolean existsInstanceKey( String strKey )
    {
        String strInstanceKey = getInstanceKey( strKey );

        return existsKey( strInstanceKey );
    }
    /**
     * Start cache. NB : Cache can't be created at DataStore creation because CacheService uses DatastoreService (Circular reference)
     */
    public static void startCache( )
    {
    	ILuteceCacheManager luteceCacheManager= CDI.current( ).select(ILuteceCacheManager.class).get( );
        // Cached entities are never modified: they are stored by reference, the copy of every read is avoided
        Configuration<String, DataEntity> con = new MutableConfiguration<String, DataEntity>( ).setTypes( String.class, DataEntity.class )
                .setStoreByValue( false );
    	_cache = luteceCacheManager.createCache(CACHE_SERVICE_NAME,con, true );      		
        StartupLog.COMPONENTS.debug( "Datastore's cache started." );
    }

    /**
     * Tells whether a NoDatabaseException disables the datastore: only once the startup has ended, never while the services are starting
     *
     * @param state
     *            the startup state
     * @return true if the datastore is disabled
     */
    static boolean isToDisable( StartupState state )
    {
        return state != StartupState.STARTING;
    }

    /**
     * Logs once that the datastore was read before the database pool exists
     */
    private static void logEarlyAccess( )
    {
        if ( _bEarlyAccessLogged.compareAndSet( false, true ) )
        {
            LogManager.getLogger( LOGGER_INIT ).info( "The datastore is read before the database is ready (a bean created during the deployment):"
                    + " the default values are given until the Lutece services are started" );
        }
    }

    /**
     * Tells whether the datastore uses the database (it is disabled for good by a NoDatabaseException once the startup has ended)
     *
     * @return true if enabled
     */
    static boolean isEnabled( )
    {
        return _bDatabase;
    }

    /**
     * Disable the Datastore if a NoDatabaseException is catched
     * 
     * @param e
     *            The NoDatabaseException
     */
    private static void disableDatastore( NoDatabaseException e )
    {
        if ( !isToDisable( AppInit.getStartupState( ) ) )
        {
            // during the startup, the pool may not exist yet: the datastore is never disabled for good before the end of the startup
            logEarlyAccess( );
            LOGGER.debug( "Datastore read during the startup without database", e );
            return;
        }
        _bDatabase = false;
        LOGGER.error( "##### CRITICAL ERROR ##### : Datastore has been disabled due to a NoDatabaseException catched", e );
    }

    /**
     * Return a datastore key for the current webapp instance
     * 
     * @param strKey
     *            The key
     * @return The key for the current instance
     */
    private static String getInstanceKey( String strKey )
    {
        if ( !AppPathService.isDefaultWebappInstance( ) )
        {
            StringBuilder sbInstanceKey = new StringBuilder( );
            sbInstanceKey.append( AppPathService.getWebappInstance( ) ).append( "." ).append( strKey );

            return sbInstanceKey.toString( );
        }

        return strKey;
    }
}
