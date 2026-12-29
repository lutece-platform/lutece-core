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
package fr.paris.lutece.portal.service.init;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.text.DateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.microprofile.config.ConfigProvider;

import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.ServletContext;
import fr.paris.lutece.portal.service.cache.CacheService;
import fr.paris.lutece.portal.service.admin.AdminAuthenticationService;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.cache.CacheConfigUtil;
import fr.paris.lutece.portal.service.content.ContentPostProcessorService;
import fr.paris.lutece.portal.service.content.ContentService;
import fr.paris.lutece.portal.service.content.XPageAppService;
import fr.paris.lutece.portal.service.daemon.AppDaemonService;
import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.datastore.CoreDataKeys;
import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.fileimage.FileImageService;
import fr.paris.lutece.portal.service.filter.FilterService;
import fr.paris.lutece.portal.service.mailinglist.AdminMailingListService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.rbac.ResourceTypeManager;
import fr.paris.lutece.portal.service.search.IndexationService;
import fr.paris.lutece.portal.service.security.SecurityService;
import fr.paris.lutece.portal.service.servlet.ServletService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.util.bean.BeanUtil;

/**
 * This class initializes all the application services
 * 
 * @since 1.1
 */
public final class AppInit
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String FILE_PROPERTIES_DATABASE = "db.properties";
    private static final String PATH_TEMPLATES = "/WEB-INF/templates/";
    static final String LOGGER_LUTECE_INIT = "lutece.init";
    private static final String MAIN_LOG_FILE = "log4j2.xml";
    public static final String LOG4J_CONFIGURATION_FILE_PROPERTY = "log4j.configurationFile";


    private static final StartupStatus _status = new StartupStatus( );
    // the LuteceStartedEvent is fired once only, whatever the number of calls of initServices
    private static final AtomicBoolean _bStartedEventFired = new AtomicBoolean( );
    // the @LuteceServicesStarted ServletContext event is fired once only
    private static final AtomicBoolean _bServicesStartedEventFired = new AtomicBoolean( );
    // runs the startup in the background and stops it when the application stops during it
    private static final StartupRunner _runner = new StartupRunner( );
    // the errors that follow a failed startup in the log are consequences of it: the root cause is the startup failure
    static final String MESSAGE_FAILURE_CONSEQUENCES = "The services are not started until a restart (the requests are answered with 503)."
            + " A bean creation or deployment error logged after this line is a consequence of this failure, not its cause";
    private static long startTime;
    private static boolean _bLog4jConfigurationFileSet;

 

    /**
     * Constructor
     */
    private AppInit( )
    {
    }
    /**
     * Initializes the Log4j2 configuration by setting the `log4j.configurationFile` system property.
     * This method should be called first, before any other components or libraries are initialized, 
     * to ensure that the Log4j logging system is properly configured.
     * 
     * If the system property `log4j.configurationFile` is not already set, this method constructs 
     * the configuration file path using the default location or custom plugin log configuration files.
     * 
     * The configuration file will be located at "/WEB-INF/conf/log.xml" by default, 
     * and it can include additional log configuration files specified by plugins.
     * The constructed path will be set as the value for the `log4j.configurationFile` system property.
     * 
     * <p><strong>Usage:</strong> Call this method at the very beginning of the application startup 
     * to ensure that Log4j is configured correctly before any logging occurs.</p>
     * 
     * @see org.apache.logging.log4j.LogManager
     */
    public static void initConfigLog() {
        // Record the start time if it hasn't been set yet
        if (startTime == 0) {
            startTime = System.currentTimeMillis();
        }
        // Check if the log4j configuration file property is already set
        String log4jConfigurationFile = System.getProperty(LOG4J_CONFIGURATION_FILE_PROPERTY);
        if (log4jConfigurationFile == null || log4jConfigurationFile.isBlank()) {
            // Retrieve configuration log files from plugins if available
            Set<String> pathLogFilePlugins = WebConfResourceLocator.getPathConfLog();
            String luteceLog4jConfigurationFile = System.getProperty("log4j.luteceConfigurationFile");

            // Verify if there are plugin paths or a lutece configuration file
            if ((luteceLog4jConfigurationFile != null && !luteceLog4jConfigurationFile.isBlank())
                    || (pathLogFilePlugins != null && !pathLogFilePlugins.isEmpty())) {

                Set<String> paths = new LinkedHashSet<>(); // Ensures insertion order and avoids duplicates
                paths.add(MAIN_LOG_FILE);
                // Add plugin configuration paths if available
                if (pathLogFilePlugins != null) {
                    paths.addAll(pathLogFilePlugins);
                }
                // Add paths specified in the luteceLog4jConfigurationFile property, if present
                if (luteceLog4jConfigurationFile != null && !luteceLog4jConfigurationFile.isBlank()) {
                    paths.addAll(Arrays.asList(luteceLog4jConfigurationFile.split(",")));
                }

                // Construct the configuration paths string and set the system property
                String logConfigPaths = paths.stream()
                                             .map(path -> path.replace("\\", "/"))
                                             .collect(Collectors.joining(","));
                                             
                System.setProperty(LOG4J_CONFIGURATION_FILE_PROPERTY, logConfigPaths);
                _bLog4jConfigurationFileSet = true;
            }
        }
    }
    /**
     * Initializes all the application services (used for junit tests)
     * 
     * @param strConfPath
     *            The relative path to the config files
     */
    public static void initServices( String strConfPath )
    { 	   
    	AppPathService.initResourceManager();
    	initServices( null, strConfPath );
    }

    /**
     * Initializes all the application services
     * 
     * @param context
     *            The servlet context
     * @param strConfPath
     *            The relative path to the config files
     * @param strRealPath
     *            The real path to the config files
     */
    public static void initServices( ServletContext context, String strConfPath)
    {    	  
    	Logger _logger = LogManager.getLogger( LOGGER_LUTECE_INIT );
        // the startup is attempted once: a failure is final, the services are not initialized twice
        if ( !_status.begin( ) )
        {
            _logger.warn( "The startup of the Lutece services has already been attempted (state {}): it is not run again", _status.getState( ) );
            return;
        }
        logConfigProfile( _logger );
        long lDuration = runStartup( _status, ( ) -> startServices( context, strConfPath, _logger ), _runner::isStopRequested, AppDaemonService::shutdown,
                _logger );
        fireStartedEvent( _status, _bStartedEventFired, lDuration, _logger );
    }

    /**
     * Logs the active MicroProfile Config profile, so that the logs of a start tell which profile ({@code %dev.}, {@code %rec.}, {@code %prod.}
     * keys) the site runs with
     *
     * @param logger
     *            the logger of the startup
     */
    static void logConfigProfile( Logger logger )
    {
        String strProfile = getConfigProfile( );
        if ( strProfile != null )
        {
            logger.info( "Configuration profile (mp.config.profile): {}", strProfile );
        }
        else
        {
            logger.info( "Configuration profile (mp.config.profile): none, only the properties without a profile apply" );
        }
    }

    /**
     * @return the active MicroProfile Config profile, or null when none is set
     */
    static String getConfigProfile( )
    {
        return ConfigProvider.getConfig( ).getOptionalValue( "mp.config.profile", String.class ).filter( strValue -> !strValue.isBlank( ) )
                .orElse( null );
    }

    /**
     * Starts the services in the background, on a thread of the executor: the call returns at once, the state stays STARTING (requests answered
     * with 503 by StartupStateFilter) until the startup ends, then becomes STARTED or FAILED. Without executor, or if the executor refuses the
     * task, the startup runs on the current thread.
     *
     * @param executor
     *            the executor (a managed executor of the server), null to run the startup on the current thread
     * @param startup
     *            the startup: calls {@link #initServices(ServletContext, String)}
     */
    static void startServicesInBackground( ExecutorService executor, Runnable startup )
    {
        Logger logger = LogManager.getLogger( LOGGER_LUTECE_INIT );
        if ( executor != null )
        {
            try
            {
                if ( _runner.submit( executor, startup ) )
                {
                    logger.info( "The Lutece services are starting in the background: the requests are answered with 503 until they are started" );
                }
                return;
            }
            catch( RejectedExecutionException | IllegalStateException e )
            {
                logger.warn( "The executor refused the startup of the Lutece services: they are started on the deployment thread", e );
            }
        }
        else
        {
            logger.warn( "No managed executor (Jakarta Concurrency): the Lutece services are started on the deployment thread, which waits for them" );
        }
        _runner.run( startup );
    }

    /**
     * Stops the startup of the services if the application stops while it runs: the startup ends at its next phase (at once during the wait for
     * the database), and the call waits for its end, at most lTimeoutMillis. Does nothing once the startup has ended.
     *
     * @param lTimeoutMillis
     *            the maximum time to wait for the end of the startup
     */
    static void stopStartup( long lTimeoutMillis )
    {
        stopStartup( _status, _runner, lTimeoutMillis, LogManager.getLogger( LOGGER_LUTECE_INIT ) );
    }

    /**
     * Stops the startup run by a runner
     *
     * @param status
     *            the startup status
     * @param runner
     *            the runner of the startup
     * @param lTimeoutMillis
     *            the maximum time to wait for the end of the startup
     * @param logger
     *            the logger
     * @return what the stop did
     */
    static StartupRunner.StopOutcome stopStartup( StartupStatus status, StartupRunner runner, long lTimeoutMillis, Logger logger )
    {
        if ( status.getState( ) != StartupState.STARTING )
        {
            return StartupRunner.StopOutcome.NOT_RUNNING;
        }
        logger.info( "The application is stopping during the startup of the Lutece services: the startup is stopped" );
        StartupRunner.StopOutcome outcome = runner.stop( lTimeoutMillis );
        switch( outcome )
        {
            case CANCELLED_BEFORE_BEGIN:
                status.stoppedBeforeBegin( );
                logger.info( StartupInterruptedException.MESSAGE );
                break;
            case TIMEOUT:
                logger.warn( "The startup of the Lutece services did not stop within {} ms: the application stops anyway", lTimeoutMillis );
                break;
            default:
                break;
        }
        return outcome;
    }

    /**
     * Initializes the services, phase after phase. Between two phases, the startup ends if the application is stopping. The observers of the
     * {@link LuteceServicesStarted} ServletContext event run at the end, before the state becomes STARTED.
     *
     * @param context
     *            The servlet context
     * @param strConfPath
     *            The relative path to the config files
     * @param _logger
     *            the logger
     * @return the duration of the startup in milliseconds
     * @throws Exception
     *             if the startup fails
     */
    private static long startServices( ServletContext context, String strConfPath, Logger _logger ) throws Exception
    {
        // Initialize and run StartUp services
        StartupLog.COMPONENTS.debug( "Running extra startup services ..." );
        // Initializes the template services from the servlet context information
        AppTemplateService.init( PATH_TEMPLATES, context );
        // Initializes the Datastore Service
        DatastoreService.init( );

        // BeanUtil initialization, considering Lutèce availables locales and date
        // format properties
        BeanUtil.init( );
        // Initializes the connection pools and waits for the database, before the services that use it: the wait ends at once when the
        // application is stopping
        _runner.runInterruptibly( ( ) -> initDatabase( strConfPath, _logger ) );
        // the stop of the application is read between the phases, never inside one: a Liquibase run goes to its end
        checkStop( );
        StartUpServiceManager.initializeEarlyInitializationServices( );
        checkStop( );
        // The database scripts ran: the cache settings are read once for the caches created during the startup
        CacheConfigUtil.beginStartupMemo( );
        StartUpServiceManager.init( );
        // Initializes Search Engine Indexation Service
        IndexationService.init( );
        checkStop( );
        // Initializes PluginService
        StartupLog.COMPONENTS.debug( "Initializing plugins ..." );
        PluginService.init( );
        // Initializes FilterService and ServletService
        StartupLog.COMPONENTS.debug( "Initializing plugins filters ..." );
        FilterService.init( context );
        StartupLog.COMPONENTS.debug( "Initializing plugins servlets ..." );
        ServletService.init( context );

        // Trace Contents services loading
        traceContentServicesLoading( );

        // Initializes the SecurityService
        SecurityService.init( );

        // Initializes plugins auto-includes and auto-imports - needs to be launched before the daemons
        // (indexer could fail)
        AppTemplateService.initMacros( );

        checkStop( );
        // Initializes the daemons service
        AppDaemonService.init( );

        // Initializes the admin authentication module
        AdminAuthenticationService.init( );

        // Initialize FileImageService
        FileImageService.init( );

        // Process post startup services
        StartupLog.COMPONENTS.debug( "Running post startup services ..." );
        PostStartUpServiceManager.init( );
        AppPathService.logTrustedBaseUrls( );

        // Initialize Content Post Processor Service
        ContentPostProcessorService.init( );

        CacheConfigUtil.endStartupMemo( );
        checkStop( );
        // The observers @Initialized(ApplicationScoped.class) ServletContext of the Lutece beans (moved to @LuteceServicesStarted) run now,
        // while the requests are still answered with 503: the eager beans (caches, admin controllers) are ready before the first request
        fireServicesStartedEvent( context, _bServicesStartedEventFired );
        checkStop( );
        _status.started( );
        long endTime = System.currentTimeMillis( );
        long duration = endTime - startTime;
        logStartupTime( );
        // Start datastore's cache after all processes that may use Datastore
        DatastoreService.startCache( );
        String strBaseUrl = getBaseUrl( context );
        logComponents( _logger );

        StringBuilder sbBanner = new StringBuilder( );
        sbBanner.append( AppInfo.LUTECE_BANNER_SERVER ).append( "  started successfully" )
                .append( "\n   Front office " )
                .append( strBaseUrl ).append(AppPathService.getPortalUrl( ))
                .append( "\n   Back office  " )
                .append( strBaseUrl ).append( AppPathService.getAdminMenuUrl( ) ).append( "\n" )
                .append("   Lutece https port: ["+AppPropertiesService.getProperty("https.port","")).append("]\n" )
                .append("   Lutece application services started in : ").append(duration/1000.0 ).append(" secondes \n");
        _logger.info( sbBanner.toString( ) );
        return duration;
    }

    /**
     * The startup of the services
     */
    @FunctionalInterface
    interface StartupBody
    {
        /**
         * @return the duration of the startup in milliseconds
         * @throws Exception
         *             if the startup fails
         */
        long run( ) throws Exception;
    }

    /**
     * Runs the startup. A failure is logged as an ERROR and the state becomes FAILED; a startup ended by the stop of the application is logged on
     * one INFO line, without error, and the state becomes FAILED with a cause that says so. In both cases what the startup started (the daemons) is
     * stopped.
     *
     * @param status
     *            the startup status
     * @param body
     *            the startup
     * @param stopRequested
     *            tells whether the application is stopping
     * @param stopStarted
     *            stops what the startup started (the daemons)
     * @param logger
     *            the logger
     * @return the duration of the startup in milliseconds, 0 if it did not end normally
     */
    static long runStartup( StartupStatus status, StartupBody body, BooleanSupplier stopRequested, Runnable stopStarted, Logger logger )
    {
        try
        {
            return body.run( );
        }
        catch( Exception | Error e )
        {
            if ( status.getState( ) != StartupState.STARTED && ( e instanceof StartupInterruptedException || stopRequested.getAsBoolean( ) ) )
            {
                // what fails once the application is stopping (class loader closed, pool released) is a consequence of the stop
                interrupted( status, e, stopStarted, logger );
                if ( e instanceof VirtualMachineError )
                {
                    throw (Error) e;
                }
            }
            else
            {
                CacheConfigUtil.endStartupMemo( );
                fail( status, e, stopStarted, logger );
                if ( e instanceof Error )
                {
                    throw (Error) e;
                }
            }
            return 0;
        }
    }

    /**
     * Fires the {@link LuteceServicesStarted} ServletContext event, once only: the observers {@code @Initialized(ApplicationScoped.class)} of the
     * Lutece beans moved to it by {@link LuteceServicesStartedExtension} run on the current (startup) thread. Not fired without servlet context
     * (unit tests). An exception of an observer is not caught: it fails the startup.
     *
     * @param context
     *            the servlet context
     * @param bFired
     *            true once the event has been fired
     * @return true if the event has been fired by this call
     */
    static boolean fireServicesStartedEvent( ServletContext context, AtomicBoolean bFired )
    {
        if ( context == null || !bFired.compareAndSet( false, true ) )
        {
            return false;
        }
        CDI.current( ).getBeanManager( ).getEvent( ).select( ServletContext.class, LuteceServicesStarted.Literal.INSTANCE ).fire( context );
        return true;
    }

    /**
     * Ends the startup between two phases if the application is stopping
     *
     * @throws StartupInterruptedException
     *             if the application is stopping
     */
    private static void checkStop( )
    {
        if ( _runner.isStopRequested( ) )
        {
            throw new StartupInterruptedException( );
        }
    }

    /**
     * Fires the {@link LuteceStartedEvent} on the current (startup) thread, once only and only if the services are started. An exception thrown by an
     * observer is logged and does not change the startup state.
     *
     * @param status
     *            the startup status
     * @param bFired
     *            true once the event has been fired
     * @param lDurationMillis
     *            the duration of the startup in milliseconds
     * @param logger
     *            the logger
     * @return true if the event has been fired by this call
     */
    static boolean fireStartedEvent( StartupStatus status, AtomicBoolean bFired, long lDurationMillis, Logger logger )
    {
        if ( status.getState( ) != StartupState.STARTED || !bFired.compareAndSet( false, true ) )
        {
            return false;
        }
        try
        {
            CDI.current( ).getBeanManager( ).getEvent( ).fire( new LuteceStartedEvent( lDurationMillis ) );
        }
        catch( RuntimeException e )
        {
            logger.error( "An observer of the Lutece started event failed: the services stay started", e );
        }
        return true;
    }

    /**
     * Initializes the connection pools and waits for the database: the attempt is repeated while the database is not reachable
     * (properties lutece.startup.database.attempts and lutece.startup.database.delay in seconds)
     *
     * @param strConfPath
     *            The relative path to the config files
     * @param logger
     *            the logger
     * @throws Exception
     *             if the pools could not be created or the database is not reachable
     */
    private static void initDatabase( String strConfPath, Logger logger ) throws Exception
    {
        int nAttempts = AppPropertiesService.getPropertyInt( DatabaseStartupWait.PROPERTY_ATTEMPTS, DatabaseStartupWait.DEFAULT_ATTEMPTS );
        long lDelayMillis = AppPropertiesService.getPropertyLong( DatabaseStartupWait.PROPERTY_DELAY, DatabaseStartupWait.DEFAULT_DELAY_SECONDS ) * 1000L;
        DatabaseStartupWait.waitForDatabase( ( ) -> {
            AppConnectionService.init( strConfPath, FILE_PROPERTIES_DATABASE, AppConnectionService.DEFAULT_POOL_NAME );
            AppConnectionService.checkConnection( );
        }, nAttempts, lDelayMillis, Thread::sleep, logger,
                AppPropertiesService.getPropertyLong( DatabaseStartupWatchdog.PROPERTY_WATCHDOG_SECONDS, DatabaseStartupWatchdog.DEFAULT_WATCHDOG_SECONDS )
                        * 1000L, _runner::isStopRequested );
        logDatabase( logger );
    }

    /**
     * Ends a startup stopped because the application is stopping: one INFO line, no error. The state is FAILED (final), its cause says that the
     * startup was stopped. What fails then, and while stopping what the startup started, is a consequence of the stop: logged in debug only.
     *
     * @param status
     *            the startup status
     * @param e
     *            the exception that ended the startup
     * @param stopStarted
     *            stops what the startup started
     * @param logger
     *            the logger
     */
    private static void interrupted( StartupStatus status, Throwable e, Runnable stopStarted, Logger logger )
    {
        try
        {
            CacheConfigUtil.endStartupMemo( );
        }
        catch( RuntimeException | LinkageError ex )
        {
            logger.debug( "Error while ending the startup memo of the caches after the stop", ex );
        }
        logger.info( StartupInterruptedException.MESSAGE );
        if ( !( e instanceof StartupInterruptedException ) )
        {
            logger.debug( "Failure of the startup after the stop of the application", e );
        }
        status.failed( new StartupInterruptedException( ) );
        try
        {
            stopStarted.run( );
        }
        catch( RuntimeException | LinkageError ex )
        {
            logger.debug( "Error while stopping the daemons after the stop of the application", ex );
        }
    }

    /**
     * Marks the startup as failed (final), and stops what the core started before the failure
     *
     * @param status
     *            the startup status
     * @param e
     *            the failure
     * @param stopStarted
     *            stops what the startup started (the daemons)
     * @param logger
     *            the logger
     */
    private static void fail( StartupStatus status, Throwable e, Runnable stopStarted, Logger logger )
    {
        if ( status.getState( ) == StartupState.STARTED )
        {
            // the services started: a failure after that (startup time, banner) does not stop them
            logger.error( "Error after the startup of the services", e );
            return;
        }
        if ( e instanceof DatabaseUnavailableException )
        {
            // the stack of the connection failure is already in the log
            logger.error( "The startup of the Lutece services failed: {}. " + MESSAGE_FAILURE_CONSEQUENCES, e.getMessage( ) );
        }
        else
        {
            logger.error( "The startup of the Lutece services failed. " + MESSAGE_FAILURE_CONSEQUENCES, e );
        }
        status.failed( e );
        try
        {
            stopStarted.run( );
        }
        catch( Exception ex )
        {
            logger.error( "Error while stopping the daemons after the startup failure", ex );
        }
    }
    /**
     * Get a base url to display in start logs
     * 
     * @param context
     *            the servlet context
     * @return the base url
     */
    private static String getBaseUrl( ServletContext context )
    {
        StringBuilder sbBaseUrl=new StringBuilder("http(s)://");
		try {
			sbBaseUrl.append(InetAddress.getLocalHost().getCanonicalHostName( ))
					.append(":").append(AppPropertiesService.getProperty("http.port","port"));
		} catch (UnknownHostException e) {
			LOGGER.error( "The name of the host cannot be resolved, the start message shows no base URL", e );
		}
        if ( context != null )
        {
            sbBaseUrl.append( context.getContextPath( ) );
        }
        return sbBaseUrl.append( '/' ).toString( );
    }

    /**
     * Tells if Lutece Startup was successful
     * 
     * @return True, if no error, otherwise false
     */
    public static boolean isWebappSuccessfullyLoaded( )
    {
        return _status.getState( ) == StartupState.STARTED;
    }

    /**
     * Gives the state of the startup of the services
     *
     * @return STARTING (not started yet or starting), STARTED or FAILED (final; the cause is given by {@link #getLoadingFailureCause( )})
     */
    public static StartupState getStartupState( )
    {
        return _status.getState( );
    }

    /**
     * Tells whether the startup of the services was stopped because the application stopped during it (undeployment, server stopped). The state is
     * then FAILED, but it is not a failure of the application: what follows in the log is a consequence of the stop.
     *
     * @return true if the startup was stopped by the stop of the application
     */
    public static boolean isStartupInterruptedByShutdown( )
    {
        return _status.getState( ) == StartupState.FAILED && _status.isInterrupted( );
    }

    /**
     * Tells whether the startup of the services has been attempted: it is run once only
     *
     * @return true if the startup has been attempted
     */
    public static boolean isInitAttempted( )
    {
        return _status.isAttempted( );
    }
    /**
     * Checks if the system property `log4j.configurationFile` is set.
     * This property determines the configuration file used by Log4j.
     * 
     * @return {@code true} if `log4j.configurationFile` is set, otherwise {@code false}.
     */
    public static boolean isLog4jConfigurationFileSet( )
    {
        return _bLog4jConfigurationFileSet;
    }

    /**
     * Returns the cause of the startup failure
     * 
     * @return the cause of the startup failure
     */
    public static String getLoadingFailureCause( )
    {
        return _status.getFailureCause( );
    }

    /**
     * Returns details of the startup failure
     * 
     * @return details of the startup failure
     */
    public static String getLoadingFailureDetails( )
    {
        return _status.getFailureDetails( );
    }

    /**
     * Logs the product and the version of the database, without its address: a URL may hold a password. Never stops the startup.
     *
     * @param logger
     *            the logger of the startup
     */
    private static void logDatabase( Logger logger )
    {
        String strDatabase = "unknown product";
        Connection connection = null;
        try
        {
            connection = AppConnectionService.getConnection( );
            DatabaseMetaData metaData = connection.getMetaData( );
            strDatabase = metaData.getDatabaseProductName( ) + " " + metaData.getDatabaseProductVersion( );
        }
        catch( SQLException | RuntimeException e )
        {
            StartupLog.COMPONENTS.debug( "The product of the database could not be read", e );
        }
        finally
        {
            if ( connection != null )
            {
                AppConnectionService.freeConnection( connection );
            }
        }
        logger.info( "Connection pool 'portal' created, the database is reachable: {}", strDatabase );
    }

    /**
     * Logs the version of the core and the number of components of each type, read from their registries at the end of the startup. The
     * components are listed one by one at the DEBUG level (see {@link StartupLog#COMPONENTS}).
     *
     * @param logger
     *            the logger of the startup
     */
    static void logComponents( Logger logger )
    {
        long nInstalled = PluginService.getPluginList( ).stream( ).filter( Plugin::isInstalled ).count( );
        logger.info( "Lutece {} components: {} plugins ({} installed), {} XPages, {} daemons, {} resource types, {} filters, {} servlets, {} search indexers, {} caches",
                AppInfo.getVersion( ), PluginService.getPluginList( ).size( ), nInstalled, XPageAppService.getXPageApplicationsList( ).size( ),
                AppDaemonService.getDaemonEntries( ).size( ), ResourceTypeManager.getResourceTypeList( ).size( ),
                FilterService.getInstance( ).getFilters( ).size( ), ServletService.getInstance( ).getServlets( ).size( ),
                IndexationService.getIndexers( ).size( ), CacheService.getCacheableServicesList( ).size( ) );
    }

    /**
     * Traces Content Services loading
     */
    private static void traceContentServicesLoading( )
    {
        for ( ContentService cs : PortalService.getContentServicesList( ) )
        {
            StartupLog.COMPONENTS.debug( "Content Service '{}' is loaded ", cs.getName( ) );
        }
    }

    /**
     * Log startup time.
     */
    private static void logStartupTime( )
    {
        String strStartupTime = DateFormat.getDateTimeInstance( ).format( new Date( ) );
        DatastoreService.setDataValue( CoreDataKeys.KEY_STARTUP_TIME, strStartupTime );
    }
    
}
