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

import java.lang.annotation.Annotation;
import java.util.Set;

import org.apache.logging.log4j.LogManager;

import fr.paris.lutece.portal.service.cache.CacheService;
import fr.paris.lutece.portal.service.daemon.AppDaemonService;
import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.mail.MailService;
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.portal.service.util.AppPathService;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.BeforeDestroyed;
import jakarta.enterprise.context.Destroyed;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.spi.EventMetadata;
import jakarta.servlet.ServletContext;

/**
 * The initialization class of the application. This class is declared load-on-startup in the downloadFile web.xml
 */
@ApplicationScoped
public class AppInitListener 
{
    // ////////////////////////////////////////////////////////////////////////////////
    // Constants
    private static final String PATH_CONF = "/WEB-INF/conf/";
    
    /**
     * Initialize the service of application
     * 
     * @param context
     *            the context servlet initialized event
     */
	public void initializedService(@Observes @Initialized(ApplicationScoped.class) @Priority(value=1)
	ServletContext context){		
        AppLogService.info( "Started initializing services");
        AppPathService.init( context );    
     }
	
    /**
     * Initialize the service of application
     * 
     * @param context
     *            the context servlet initialized event
     */
	public void initializedOtherService(@Observes @Priority(value=3) @Initialized(ApplicationScoped.class) 
		ServletContext context){
	    // Initializes lutece services
	    AppInit.initServices(context, PATH_CONF );
        AppLogService.info( "End initializing services");
   	}
	
    /**
     * Shutdown the application
     * 
     * @param destroyed
     *            context event
     */

	public void contextDestroyed(@Observes @Priority(value=1) @Destroyed(ApplicationScoped.class) 
		ServletContext context){
		MailService.shutdown( );
        AppDaemonService.shutdown( );
        ShutdownServiceManager.shutdown( );
        CacheService.shutdown( );
        AppConnectionService.releasePool( );
        AppLogService.info( "Application stopped" );
        LogManager.shutdown();
        if(AppInit.isLog4jConfigurationFileSet()) {
        	System.clearProperty(AppInit.LOG4J_CONFIGURATION_FILE_PROPERTY);
        }
        UninstalledPluginExtension.clearSystemProperties( );
	}
	
    /**
     * Initialize the service of application. This method is a workaround to the Glassfish / Payara Issue https://github.com/payara/Payara/issues/5968:
     * the initialization runs here if the container did not run it on the @Initialized event. It runs only on an initialization event (the
     * CDI @Initialized event, or the event fired by {@link ServletContextInitNotifier}), never on the shutdown events, and only if the
     * initialization has never been attempted: a failed initialization is not run again.
     * 
     * @param context
     *            the context servlet event
     * @param metadata
     *            the metadata of the event (its qualifiers)
     */
    public void initializedServiceFallback( @Observes @Priority( value = 6 ) ServletContext context, EventMetadata metadata )
    {
        if ( isInitializationEvent( metadata.getQualifiers( ) ) && !isInitAttempted( ) )
        {
            AppLogService.info( "The services were not initialized by the @Initialized event: initializing them now" );
            initializedService( context );
            initializedOtherService( context );
        }
    }

    /**
     * Tells whether the initialization of the services has been attempted
     * 
     * @return true if attempted
     */
    protected boolean isInitAttempted( )
    {
        return AppInit.isInitAttempted( );
    }

    /**
     * Tells whether a ServletContext event is an initialization event: the CDI @Initialized event, or the event with no lifecycle qualifier
     * fired by {@link ServletContextInitNotifier}; not the @BeforeDestroyed and @Destroyed events
     * 
     * @param qualifiers
     *            the qualifiers of the event
     * @return true for an initialization event
     */
    static boolean isInitializationEvent( Set<Annotation> qualifiers )
    {
        for ( Annotation qualifier : qualifiers )
        {
            Class<? extends Annotation> type = qualifier.annotationType( );
            if ( type == Destroyed.class || type == BeforeDestroyed.class )
            {
                return false;
            }
        }
        return true;
    }
}
