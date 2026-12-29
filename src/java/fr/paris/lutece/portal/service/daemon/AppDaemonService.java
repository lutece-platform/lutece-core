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
package fr.paris.lutece.portal.service.daemon;

import java.lang.reflect.InvocationTargetException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.init.LuteceInitException;
import fr.paris.lutece.portal.service.init.StartupLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import jakarta.enterprise.inject.spi.CDI;

/**
 * this class provides methods to manage daemons services
 */
public final class AppDaemonService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String PROPERTY_MAX_INITIAL_START_DELAY = "daemon.maxInitialStartDelay";
    private static final String PROPERTY_DAEMON_ON_STARTUP = ".onStartUp";
    private static final String PROPERTY_DAEMON_INTERVAL = ".interval";
    private static final String PROPERTY_DAEMON_CRON = ".cron";
    private static final String KEY_DAEMON = "daemon.";
    private static final String KEY_DAEMON_PREFIX = "core." + KEY_DAEMON;
    private static final String DEFAULT_DAEMON_INTERVAL = "10";

    /** Maximum interval of a daemon, in seconds: the schedulers handle the interval as an int */
    public static final long MAX_DAEMON_INTERVAL = Integer.MAX_VALUE;
    private static final Map<String, DaemonEntry> _mapDaemonEntries = new HashMap<>( );
    private static final Random _random = new Random( );
    private static boolean _bInit;
    private static IDaemonScheduler _executor;

    /** Private constructor */
    private AppDaemonService( )
    {
    }

    /**
     * Performs initialization of the DaemonFactory. Note that this should return right away so that processing can continue (IE thread off everything)
     * 
     * @throws LuteceInitException
     *             If an error occurred
     */
    public static synchronized void init( )
    {
        // already initialized
        if ( _bInit )
        {
            return;
        }

        _executor = CDI.current().select(IDaemonScheduler.class).get();
        if ( _mapDaemonEntries.size( ) > 0 )
        {
            // Unsynchronized daemon start
            int nInitialDaemon = 0;

            for ( DaemonEntry entry : _mapDaemonEntries.values( ) )
            {
                if ( entry.onStartup( ) )
                {
                    nInitialDaemon++;
                }
            }

            int nDelay = AppPropertiesService.getPropertyInt( PROPERTY_MAX_INITIAL_START_DELAY, 30 );

            if ( nInitialDaemon > 0 )
            {
                nDelay = nDelay / nInitialDaemon;
            }

            int nInitialDelay = 0;

            // Register daemons
            for ( DaemonEntry entry : _mapDaemonEntries.values( ) )
            {
                // starts any daemon declared as startup daemons
                if ( entry.onStartup( ) )
                {
                    nInitialDelay += nDelay;

                    try
                    {
                        scheduleThread( entry, nInitialDelay );
                    }
                    catch( RuntimeException e )
                    {
                        // a daemon that cannot be scheduled must not abort the initialization of the other ones
                        entry.setIsRunning( false );
                        LOGGER.error( "Unable to schedule daemon {}", entry.getId( ), e );
                    }
                }
            }
        }

        _bInit = true;
    }

    /**
     * Register a daemon by its entry
     * 
     * @param entry
     *            The daemon entry
     * @throws LuteceInitException
     *             If an error occurred
     */
    public static void registerDaemon( DaemonEntry entry ) throws LuteceInitException
    {
        if ( _mapDaemonEntries.containsKey( entry.getId( ) ) )
        {
            LOGGER.error( "Ignoring attempt to register already registered daemon {}", entry.getId( ) );
            return;
        }
        String strIntervalKey = getIntervalKey( entry.getId( ) );
        String strIntervalKeyDefaultValue = null;

        // init interval value if no exists
        if ( !DatastoreService.existsInstanceKey( strIntervalKey ) )
        {
            strIntervalKeyDefaultValue = getDefaultInterval( entry.getId( ) );
            // another instance starting at the same time may write it first: its value is kept
            DatastoreService.insertInstanceDataValueIfAbsent( strIntervalKey, strIntervalKeyDefaultValue );
        }

        String strIntervalKeyValue = DatastoreService.getInstanceDataValue( strIntervalKey, strIntervalKeyDefaultValue );

        if ( !isValidInterval( strIntervalKeyValue ) )
        {
            // an invalid stored interval must never abort the initialization: fall back to the default one
            String strDefaultInterval = getDefaultInterval( entry.getId( ) );
            LOGGER.error( "Invalid interval '{}' stored for daemon {}, the default interval {} is used instead", strIntervalKeyValue, entry.getId( ),
                    strDefaultInterval );
            strIntervalKeyValue = strDefaultInterval;
            DatastoreService.setInstanceDataValue( strIntervalKey, strIntervalKeyValue );
        }

        long lInterval = Long.parseLong( strIntervalKeyValue );

        String strOnStartupKey = getOnStartupKey( entry.getId( ) );
        String strOnStartupDefaultValue = null;

        // init onStartup value if no exists
        if ( !DatastoreService.existsInstanceKey( strOnStartupKey ) )
        {
            strOnStartupDefaultValue = AppPropertiesService.getProperty( KEY_DAEMON + entry.getId( ) + ".onstartup", "0" ).equals( "1" )
                    ? DatastoreService.VALUE_TRUE
                    : DatastoreService.VALUE_FALSE;
            DatastoreService.insertInstanceDataValueIfAbsent( strOnStartupKey, strOnStartupDefaultValue );
        }

        String strOnStarupvalue = DatastoreService.getInstanceDataValue( strOnStartupKey, strOnStartupDefaultValue );
        boolean bOnStartup = Boolean.parseBoolean( strOnStarupvalue );

        entry.setInterval( lInterval );
        entry.setOnStartUp( bOnStartup );

        String strCronKey = getCronExpressionKey( entry.getId( ) );
        String strCronKeyDefaultValue = null;
        // init cron value if no exists
        if ( !DatastoreService.existsInstanceKey( strCronKey ) )
        {
            strCronKeyDefaultValue = AppPropertiesService.getProperty( KEY_DAEMON + entry.getId( ) + PROPERTY_DAEMON_CRON, "" );
            DatastoreService.insertInstanceDataValueIfAbsent( strCronKey, strCronKeyDefaultValue );
        }
        String strCronKeyValue = DatastoreService.getInstanceDataValue( strCronKey, strCronKeyDefaultValue );
        entry.setCron( strCronKeyValue );
        
        try
        {
            entry.loadDaemon( );
        }
        catch( IllegalAccessException | InstantiationException | ClassNotFoundException | InvocationTargetException | NoSuchMethodException e )
        {
            throw new LuteceInitException( "Couldn't instantiate daemon: " + entry.getId( ), e );
        }

        // Add plugin name to Daemon class
        if ( entry.getPluginName( ) != null )
        {
            entry.getDaemon( ).setPluginName( entry.getPluginName( ) );
        }

        _mapDaemonEntries.put( entry.getId( ), entry );

        StartupLog.COMPONENTS.debug( "New Daemon registered : {} ", entry.getId( ) );
    }

    /**
     * Unregister a daemon
     * 
     * @param strDaemonKey
     *            The daemon key
     */
    public static void unregisterDaemon( String strDaemonKey )
    {
        unScheduleThread( _mapDaemonEntries.get( strDaemonKey ) );
        _mapDaemonEntries.remove( strDaemonKey );
    }

    /**
     * Starts a daemon
     * 
     * @param strDaemonKey
     *            The daemon key
     */
    public static void startDaemon( String strDaemonKey )
    {
        scheduleThread( _mapDaemonEntries.get( strDaemonKey ) );
    }

    /**
     * Stops a daemon
     * 
     * @param strDaemonKey
     *            The daemon key
     */
    public static void stopDaemon( String strDaemonKey )
    {
        unScheduleThread( _mapDaemonEntries.get( strDaemonKey ) );
    }

    /**
     * Tells whether the coordinator thread of the daemons is alive: when it is dead no daemon runs anymore and only a restart repairs it
     *
     * @return true if the coordinator is alive, and true before the daemons are initialized
     */
    public static boolean isDaemonCoordinatorAlive( )
    {
        return _executor == null || _executor.isCoordinatorAlive( );
    }

    /**
     * Counts the daemon schedules that ended without being unscheduled
     *
     * @return the number of ended schedules, 0 before the daemons are initialized
     */
    public static int countEndedDaemonSchedules( )
    {
        return ( _executor == null ) ? 0 : _executor.countEndedSchedules( );
    }

    /**
     * Tells whether a daemon is running, i.e. scheduled for execution.
     *
     * @param strDaemonKey
     *            The daemon key
     * @return <code>true</code> if the daemon is registered and scheduled, <code>false</code> otherwise
     */
    public static boolean isDaemonRunning( String strDaemonKey )
    {
        DaemonEntry entry = _mapDaemonEntries.get( strDaemonKey );

        return entry != null && entry.isRunning( );
    }

    /**
     * Signal a daemon for execution in the immediate future.
     * <p>
     * This can fail is resources are limited, which should be exceptional.
     *
     * @param strDaemonKey
     *            the daemon key
     * @return <code>true</code> if the daemon was successfully signaled, <code>false</code> otherwise
     * @since 6.0.0
     */
    public static boolean signalDaemon( String strDaemonKey )
    {
        return signalDaemon( strDaemonKey, 0L, TimeUnit.MILLISECONDS );
    }

    /**
     * Signal a daemon for execution in the immediate future.
     * <p>
     * This can fail is resources are limited, which should be exceptional.
     *
     * @param strDaemonKey
     *            the daemon key
     * @param nDelay
     *            the delay before execution
     * @param unit
     *            the unit of <code>nDelay</code> argument
     * @return <code>true</code> if the daemon was successfully signaled, <code>false</code> otherwise
     * @since 6.0.0
     */
    public static boolean signalDaemon( String strDaemonKey, long nDelay, TimeUnit unit )
    {
        return _executor.enqueue( _mapDaemonEntries.get( strDaemonKey ), nDelay, unit );
    }

    /**
     * modify daemon interval
     * 
     * @param strDaemonKey
     *            The daemon key
     * @param strDaemonInterval
     *            the daemon interval
     */
    public static void modifyDaemonInterval( String strDaemonKey, String strDaemonInterval )
    {
        DaemonEntry entry = _mapDaemonEntries.get( strDaemonKey );

        if ( !isValidInterval( strDaemonInterval ) )
        {
            LOGGER.error( "Invalid interval '{}' ignored for daemon {}", strDaemonInterval, strDaemonKey );
            return;
        }

        if ( entry != null )
        {
            entry.setInterval( Long.valueOf( strDaemonInterval ) );
            entry.setCron( "" );
            DatastoreService.setInstanceDataValue( getIntervalKey( entry.getId( ) ), strDaemonInterval );
            // the stored cron would win over the interval at the next start
            DatastoreService.setInstanceDataValue( getCronExpressionKey( entry.getId( ) ), "" );
            LOGGER.debug( "Interval set to {} seconds for daemon {} ", strDaemonInterval, strDaemonKey );
            rescheduleThread( entry );
        }
    }
    
    /**
     * Modify daemon cron expression
     * 
     * @param strDaemonKey
     *            The daemon key
     * @param strDaemonCron
     *            The daemon cron expression
     */
    public static void modifyDaemonCron( String strDaemonKey, String strDaemonCron )
    {
        DaemonEntry entry = _mapDaemonEntries.get( strDaemonKey );

        if ( entry != null )
        {
            entry.setCron( strDaemonCron );
            DatastoreService.setInstanceDataValue( getCronExpressionKey( entry.getId( ) ), strDaemonCron );
            LOGGER.debug( "Cron set to {} for daemon {} ", strDaemonCron, strDaemonKey );
            rescheduleThread( entry );
        }
    }

    /**
     * Add daemon to schedule's queue
     * 
     * @param entry
     *            The DaemonEntry
     */
    private static void scheduleThread( DaemonEntry entry )
    {
        scheduleThread( entry, _random.nextInt( AppPropertiesService.getPropertyInt( PROPERTY_MAX_INITIAL_START_DELAY, 30 ) ) );
    }

    /**
     * Add daemon to schedule's queue
     * 
     * @param entry
     *            The DaemonEntry
     * @param nInitialDelay
     *            Initial start delay
     */
    private static void scheduleThread( DaemonEntry entry, int nInitialDelay )
    {
        StartupLog.COMPONENTS.debug( "Scheduling daemon {} ; first run in {} seconds", entry.getId( ), nInitialDelay );
        entry.setIsRunning( true );
        _executor.schedule( entry, nInitialDelay, TimeUnit.SECONDS );
        // update onStartup property
        DatastoreService.setInstanceDataValue( getOnStartupKey( entry.getId( ) ), DatastoreService.VALUE_TRUE );
    }

    /**
     * Schedules again a running daemon, so that a new interval or cron applies now and not at the next start of the daemon
     * 
     * @param entry
     *            The DaemonEntry
     */
    private static void rescheduleThread( DaemonEntry entry )
    {
        if ( entry.isRunning( ) && ( _executor != null ) )
        {
            cancelScheduledThread( entry.getId( ) );
            scheduleThread( entry );
        }
    }

    /**
     * Remove daemon from schedule's queue
     * 
     * @param entry
     *            The DaemonEntry
     */
    private static void unScheduleThread( DaemonEntry entry )
    {
        cancelScheduledThread( entry.getId( ) );
        entry.setIsRunning( false );
        // update onStartup property
        DatastoreService.setInstanceDataValue( getOnStartupKey( entry.getId( ) ), DatastoreService.VALUE_FALSE );
        StartupLog.COMPONENTS.debug( "Stopping daemon '{}'", entry.getId( ) );
    }

    /**
     * Cancel scheduled thread (don't interrupt if it is running )
     * 
     * @param strEntryId
     *            The DaemonEntry Id
     */
    protected static void cancelScheduledThread( String strEntryId )
    {
        _executor.unSchedule( _mapDaemonEntries.get( strEntryId ) );
    }

    /**
     * Get the current known DaemonEntries within the DaemonFactory
     *
     * @return the entries list of daemons declaration
     */
    public static Collection<DaemonEntry> getDaemonEntries( )
    {
        return _mapDaemonEntries.values( );
    }
    
    /**
     * Get the DaemonEntry within the current known DaemonEntries within the DaemonFactory
     * 
     * @param strDaemonKey
     *            The daemon key
     * @return the corresponding DaemonEntry
     */
    public static DaemonEntry getDaemonEntry( String strDaemonKey )
    {
        return _mapDaemonEntries.get( strDaemonKey );
    }

    /**
     * Performs the shutdown of the DaemonFactory.
     */
    public static void shutdown( )
    {
        // nothing to stop if the startup failed before the daemons were initialized
        if ( _executor != null )
        {
            _executor.shutdown( );
        }
        ThreadLauncherDaemon.logLostTasks( );
    }

    /**
     * Gets a daemon object from its key name
     *
     * @param strDaemonKey
     *            The daemon key
     * @return The daemon
     */
    public static Daemon getDaemon( String strDaemonKey )
    {
        DaemonEntry entry = _mapDaemonEntries.get( strDaemonKey );

        // no entry when the startup failed before the daemons were registered
        return entry == null ? null : entry.getDaemon( );
    }

    /**
     * Tells whether a daemon interval is valid: a number of seconds between 1 and {@link #MAX_DAEMON_INTERVAL}
     *
     * @param strInterval
     *            The interval
     * @return <code>true</code> if the interval is valid, <code>false</code> otherwise
     */
    public static boolean isValidInterval( String strInterval )
    {
        if ( !StringUtils.isNumeric( strInterval ) )
        {
            return false;
        }

        try
        {
            long lInterval = Long.parseLong( strInterval );

            return lInterval > 0 && lInterval <= MAX_DAEMON_INTERVAL;
        }
        catch( NumberFormatException e )
        {
            // more digits than a long
            return false;
        }
    }

    /**
     * Returns the default interval of a daemon, read from the properties
     *
     * @param strDaemonKey
     *            The daemon key
     * @return The default interval, or {@value #DEFAULT_DAEMON_INTERVAL} if the property is missing or invalid
     */
    private static String getDefaultInterval( String strDaemonKey )
    {
        String strInterval = AppPropertiesService.getProperty( KEY_DAEMON + strDaemonKey + PROPERTY_DAEMON_INTERVAL, DEFAULT_DAEMON_INTERVAL );

        if ( strInterval != null )
        {
            strInterval = strInterval.trim( );
        }

        return isValidInterval( strInterval ) ? strInterval : DEFAULT_DAEMON_INTERVAL;
    }

    /**
     * return the OnStartup key link to the daemon
     * 
     * @param strDaemonKey
     *            The daemon key
     * @return The key
     */
    private static String getOnStartupKey( String strDaemonKey )
    {
        return KEY_DAEMON_PREFIX + strDaemonKey + PROPERTY_DAEMON_ON_STARTUP;
    }

    /**
     * return the Interval key link to the daemon
     * 
     * @param strDaemonKey
     *            The daemon key
     * @return The key
     */
    private static String getIntervalKey( String strDaemonKey )
    {
        return KEY_DAEMON_PREFIX + strDaemonKey + PROPERTY_DAEMON_INTERVAL;
    }
    
    /**
     * Return the Cron key link to the daemon
     * 
     * @param strDaemonKey
     *            The daemon key
     * @return
     *         The key
     */
    private static String getCronExpressionKey( String strDaemonKey )
    {
        return KEY_DAEMON_PREFIX + strDaemonKey + PROPERTY_DAEMON_CRON;
    }

    /**
     * Validates a cron expression against the daemon scheduler
     * 
     * @param strDaemonCron
     *            The cron expression to validate
     * @return
     *         True if the expression is valid
     */
    public static boolean isValidCronExpression( String strDaemonCron )
    {
        return _executor.isValidCronExpression( strDaemonCron );
    }
}
