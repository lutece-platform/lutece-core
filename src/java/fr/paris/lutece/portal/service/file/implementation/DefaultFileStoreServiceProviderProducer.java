/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.portal.service.file.implementation;

import java.util.Optional;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import fr.paris.lutece.portal.service.file.IFileDownloadUrlService;
import fr.paris.lutece.portal.service.file.IFileRBACService;
import fr.paris.lutece.portal.service.file.IFileStoreService;
import fr.paris.lutece.portal.service.file.IFileStoreServiceProvider;
import fr.paris.lutece.portal.service.init.StartupLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.CdiHelper;
import fr.paris.lutece.portal.service.util.ConfigValueUtil;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * Producer for default file store service provider.
 * Creates and configures a FileStoreServiceProvider instance using CDI injection
 * instead of manual service lookup.
 */
@ApplicationScoped
public class DefaultFileStoreServiceProviderProducer {
    private static final Logger LOGGER = LogManager.getLogger( );
    /** Name of the provider of the public images, also the origin of their files */
    public static final String PUBLIC_IMAGE_PROVIDER_NAME = "publicImageFileStoreProvider";

    
    private static final String PROPERTY_FILE_STORE_SERVICE = "lutece.defaultFileServiceProvider.fileStoreService";
    private static final String PROPERTY_RBAC_SERVICE = "lutece.defaultFileServiceProvider.rbacService";
    private static final String PROPERTY_DOWNLOAD_SERVICE = "lutece.defaultFileServiceProvider.downloadService";
    // the values of the core configuration (config.properties)
    static final String DEFAULT_FILE_STORE_SERVICE = "localDatabaseFileService";
    static final String DEFAULT_RBAC_SERVICE = "defaultFileNoRBACService";
    static final String DEFAULT_DOWNLOAD_SERVICE = "defaultFileDownloadService";

    // Optional: a property missing or given an empty value by the operator (configDropins or environment variable, empty entry of a
    // Kubernetes ConfigMap) made the deployment fail (SRCFG02000, SRCFG00040); it is now the service of the core configuration (LUT-36318)
    @Inject
    @ConfigProperty( name = PROPERTY_FILE_STORE_SERVICE )
    private Optional<String> fileStoreImplValue = Optional.empty( );

    @Inject
    @ConfigProperty( name = PROPERTY_RBAC_SERVICE )
    private Optional<String> rbacImplValue = Optional.empty( );

    @Inject
    @ConfigProperty( name = PROPERTY_DOWNLOAD_SERVICE )
    private Optional<String> downloadImplValue = Optional.empty( );

    private String fileStoreImplName;
    private String rbacImplName;
    private String downloadImplName;
    
    // CDI service injection using Instance<T> for optional dependencies
    @Inject
    private Instance<IFileStoreService> fileStoreServices;
    
    @Inject
    private Instance<IFileDownloadUrlService> downloadServices;
    
    @Inject
    private Instance<IFileRBACService> rbacServices;
    
    @PostConstruct
    private void validateConfiguration() {
    	 StartupLog.COMPONENTS.debug("Initializing DefaultFileStoreServiceProviderProducer");
    	 fileStoreImplName = getImplName( fileStoreImplValue, PROPERTY_FILE_STORE_SERVICE, DEFAULT_FILE_STORE_SERVICE );
    	 rbacImplName = getImplName( rbacImplValue, PROPERTY_RBAC_SERVICE, DEFAULT_RBAC_SERVICE );
    	 downloadImplName = getImplName( downloadImplValue, PROPERTY_DOWNLOAD_SERVICE, DEFAULT_DOWNLOAD_SERVICE );
    	 StartupLog.COMPONENTS.debug("Configuration validated successfully");
    }
    
    /**
     * Produces a configured FileStoreServiceProvider instance.
     * Uses CDI Instance&lt;T&gt; to safely resolve services with proper error handling.
     *
     * @return configured IFileStoreServiceProvider instance
     * @throws IllegalStateException if required services cannot be resolved
     */
    @Produces
    @ApplicationScoped
    @Named("defaultDatabaseFileStoreProvider")
    public IFileStoreServiceProvider createFileStoreServiceProvider() {
        
        LOGGER.debug("Creating FileStoreServiceProvider with services: {}, {}, {}", 
            fileStoreImplName, downloadImplName, rbacImplName);
        
        // Resolve services using CDI Instance<T> with proper error handling
        IFileStoreService fileStoreService = CdiHelper.resolve(
            fileStoreServices, fileStoreImplName
        );
        
        IFileDownloadUrlService downloadService = CdiHelper.resolve(
            downloadServices, downloadImplName
        );
        
        IFileRBACService rbacService = CdiHelper.resolve(
            rbacServices, rbacImplName
        );
        
        // Create provider with resolved services
        FileStoreServiceProvider provider = new FileStoreServiceProvider(
            "defaultDatabaseFileStoreProvider",
            fileStoreService,
            downloadService, 
            rbacService,
            true
        );
        
        LOGGER.debug("FileStoreServiceProvider '{}' created successfully", 
            provider.getName());
        
        return provider;
    }
    
    /**
     * Produces the provider of the public images (resource type public_image_resource): the same services as the default provider, with
     * its own name, so that its files are stored with their own origin and only them are served to anonymous visitors by /image
     *
     * @return the provider of the public images
     */
    @Produces
    @ApplicationScoped
    @Named( PUBLIC_IMAGE_PROVIDER_NAME )
    public IFileStoreServiceProvider createPublicImageFileStoreServiceProvider( )
    {
        return new FileStoreServiceProvider( PUBLIC_IMAGE_PROVIDER_NAME, CdiHelper.resolve( fileStoreServices, fileStoreImplName ),
                CdiHelper.resolve( downloadServices, downloadImplName ), CdiHelper.resolve( rbacServices, rbacImplName ), false );
    }

    /**
     * Gives the name of the implementation of a service: the configured name, or the service of the core configuration if the property is
     * missing, empty or blank
     *
     * @param configured
     *            the injected value
     * @param strProperty
     *            the name of the property, for the log
     * @param strDefault
     *            the service of the core configuration
     * @return the name of the implementation
     */
    static String getImplName( Optional<String> configured, String strProperty, String strDefault )
    {
        return ConfigValueUtil.getValue( configured ).orElseGet( ( ) -> {
            StartupLog.COMPONENTS.debug( "Property {} not set or empty: service {} used", strProperty, strDefault );
            return strDefault;
        } );
    }
    
    @PreDestroy
    private void cleanup() {
        LOGGER.debug("DefaultFileStoreServiceProviderProducer is being destroyed");
    }
}
