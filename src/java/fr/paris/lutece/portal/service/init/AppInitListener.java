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

import java.util.Map;
import java.util.concurrent.ExecutorService;

import javax.naming.InitialContext;
import javax.naming.NamingException;

import org.apache.logging.log4j.LogManager;

import fr.paris.lutece.portal.service.cache.CacheService;
import fr.paris.lutece.portal.service.daemon.AppDaemonService;
import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.mail.MailService;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import jakarta.annotation.Priority;
import jakarta.enterprise.concurrent.ManagedExecutors;
import jakarta.enterprise.concurrent.ManagedTask;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.BeforeDestroyed;
import jakarta.enterprise.context.Destroyed;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.servlet.ServletContext;

/**
 * Starts and stops the Lutece services with the application.
 * <p>
 * The startup does not block the deployment: on the {@code @Initialized(ApplicationScoped.class)} event, the services are started in the
 * background, on a thread of the default managed executor of the server (Jakarta Concurrency). Until they are started, the startup state is
 * STARTING and StartupStateFilter answers 503; then it is STARTED or FAILED. The observers {@code @Initialized(ApplicationScoped.class)} of the
 * other Lutece beans run on the startup thread once the services are started (see {@link LuteceServicesStarted}). No request context is
 * active on that thread.
 * </p>
 * <p>
 * If the application stops while the services are starting, the startup is stopped (at once during the wait for the database, otherwise at the
 * end of the current phase), what it started is stopped, and the log says that the startup was stopped, not that it failed.
 * </p>
 */
@ApplicationScoped
public class AppInitListener
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // ////////////////////////////////////////////////////////////////////////////////
    // Constants
    private static final String PATH_CONF = "/WEB-INF/conf/";
    static final String JNDI_DEFAULT_MANAGED_EXECUTOR = "java:comp/DefaultManagedExecutorService";
    static final String PROPERTY_STOP_TIMEOUT_SECONDS = "lutece.startup.stop.timeout";
    static final int DEFAULT_STOP_TIMEOUT_SECONDS = 20;
    static final String TASK_NAME = "Lutece services startup";
    /** when the stop was requested (nanoTime), 0 before */
    private static volatile long _lStopRequested;

    /**
     * Starts the services of the application in the background
     *
     * @param context
     *            the servlet context
     */
    public void initializedService( @Observes @Initialized( ApplicationScoped.class ) @Priority( value = 1 ) ServletContext context )
    {
        StartupLog.COMPONENTS.debug( "Started initializing services" );
        AppPathService.init( context );
        AppInit.startServicesInBackground( lookupManagedExecutor( ), managedTask( ( ) -> startServices( context ) ) );
    }

    /**
     * Stops the startup of the services if the application stops while it runs, before the beans are destroyed
     *
     * @param context
     *            the servlet context
     */
    public void beforeDestroyed( @Observes @BeforeDestroyed( ApplicationScoped.class ) @Priority( value = 1 ) ServletContext context )
    {
        logStopRequested( );
        AppInit.stopStartup( getStopTimeoutMillis( ) );
    }

    /**
     * Logs the beginning of the stop, once: the application may be destroyed without the event that precedes it
     */
    private void logStopRequested( )
    {
        if ( _lStopRequested == 0 )
        {
            _lStopRequested = System.nanoTime( );
            StartupLog.MILESTONES.info( "Application stop requested" );
        }
    }

    /**
     * Shutdown the application
     *
     * @param context
     *            the servlet context
     */
    public void contextDestroyed( @Observes @Priority( value = 1 ) @Destroyed( ApplicationScoped.class ) ServletContext context )
    {
        logStopRequested( );
        // already done on @BeforeDestroyed: does nothing once the startup has ended
        stopService( "startup", ( ) -> AppInit.stopStartup( getStopTimeoutMillis( ) ) );
        stopService( "mails", MailService::shutdown );
        stopService( "daemons", AppDaemonService::shutdown );
        stopService( "services of the plugins", ShutdownServiceManager::shutdown );
        stopService( "caches", CacheService::shutdown );
        stopService( "connection pools", AppConnectionService::releasePool );
        StartupLog.MILESTONES.info( "Application stopped in {} ms", ( System.nanoTime( ) - _lStopRequested ) / 1_000_000 );
        LogManager.shutdown( );
        if ( AppInit.isLog4jConfigurationFileSet( ) )
        {
            System.clearProperty( AppInit.LOG4J_CONFIGURATION_FILE_PROPERTY );
        }
        UninstalledPluginExtension.clearSystemProperties( );
    }

    /**
     * Stops a service. A failure is written and does not prevent the stop of the next ones, nor the last lines of the log.
     *
     * @param strName
     *            what is stopped
     * @param stop
     *            the stop
     */
    private static void stopService( String strName, Runnable stop )
    {
        try
        {
            stop.run( );
        }
        catch( Throwable e )
        {
            // an error too (a class no longer available at the stop): the next steps close the connections and the log
            LOGGER.error( "The stop of the {} failed, the stop of the application goes on", strName, e );
        }
    }

    /**
     * Starts the services, on the startup thread. No request context is active on this thread: a service that uses a request scoped bean during
     * the startup fails (ContextNotActiveException), and must be fixed.
     *
     * @param context
     *            the servlet context
     */
    static void startServices( ServletContext context )
    {
        AppInit.initServices( context, PATH_CONF );
        StartupLog.COMPONENTS.debug( "End initializing services" );
    }

    /**
     * Gives the default managed executor of the server
     *
     * @return the executor, null if the server has none (the services are then started on the deployment thread)
     */
    static ExecutorService lookupManagedExecutor( )
    {
        try
        {
            return (ExecutorService) new InitialContext( ).lookup( JNDI_DEFAULT_MANAGED_EXECUTOR );
        }
        catch( NamingException | RuntimeException | NoClassDefFoundError e )
        {
            LOGGER.debug( "No default managed executor ({})", JNDI_DEFAULT_MANAGED_EXECUTOR, e );
            return null;
        }
    }

    /**
     * Gives the startup as a managed task: named, and long running (it may wait for the database)
     *
     * @param startup
     *            the startup
     * @return the task
     */
    static Runnable managedTask( Runnable startup )
    {
        try
        {
            return ManagedExecutors.managedTask( startup, Map.of( ManagedTask.IDENTITY_NAME, TASK_NAME, ManagedTask.LONGRUNNING_HINT, "true" ), null );
        }
        catch( RuntimeException | LinkageError e )
        {
            return startup;
        }
    }

    /**
     * @return the maximum time to wait for the end of the startup when the application stops during it
     */
    static long getStopTimeoutMillis( )
    {
        try
        {
            return AppPropertiesService.getPropertyInt( PROPERTY_STOP_TIMEOUT_SECONDS, DEFAULT_STOP_TIMEOUT_SECONDS ) * 1000L;
        }
        catch( RuntimeException e )
        {
            return DEFAULT_STOP_TIMEOUT_SECONDS * 1000L;
        }
    }
}
