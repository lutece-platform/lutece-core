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
package fr.paris.lutece.portal.service.util;

import fr.paris.lutece.portal.service.init.StartupLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.MessageFormat;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;
import java.util.stream.Collectors;

import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.resource.LuteceResource;
import fr.paris.lutece.plugins.resource.ResourceManager;
import fr.paris.lutece.plugins.resource.loader.FileResourceLoader;
import fr.paris.lutece.plugins.resource.loader.ResourceNotFoundException;
import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.message.SiteMessageService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.stream.StreamUtil;
import fr.paris.lutece.util.string.StringUtil;
import fr.paris.lutece.util.url.UrlItem;
import fr.paris.lutece.util.http.SessionAttributeCache;

/**
 * this class provides services for locate repository or url
 */
public final class AppPathService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog URL_WARNINGS = new RepeatedErrorLog( LOGGER );
    public static final String SESSION_BASE_URL = "base_url";
    private static final String MSG_LOG_PROPERTY_NOT_FOUND = "Property {0} not found in the properties file ";
    private static final String MSG_LOG_PROPERTY_EMPTY = "Property {0} is declared with an empty value in the properties file, which the configuration API resolves as undefined. Set a value, or remove the declaration if the setting is optional. ";
    private static final String KEY_PROD_URL_REFUSED = "prodUrl.hostRefused";
    private static final String KEY_ADMIN_PROD_URL_REFUSED = "adminProdUrl.hostRefused";
    private static final int PORT_NUMBER_HTTP = 80;
    private static final String PROPERTY_BASE_URL = "lutece.base.url";
    private static final String PROPERTY_ALLOWED_HOSTS = "lutece.security.allowedHosts";
    private static final String PROPERTY_PORTAL_URL = "lutece.portal.path";
    private static final String PROPERTY_SITE_MESSAGE_URL = "lutece.siteMessage.path";
    private static final String PROPERTY_ADMIN_URL = "lutece.admin.path";
    private static final String PROPERTY_ADMIN_MENU_URL = "lutece.admin.menu.url";
    private static final String PROPERTY_PORTAL_REDIRECT_URL = "lutece.portal.redirect.url";
    private static final String PROPERTY_VIRTUAL_HOST_KEYS = "virtualHostKeys";
    private static final String PROPERTY_VIRTUAL_HOST_KEY_PARAMETER = "virtualHostKey.parameterName";
    private static final String PROPERTY_VIRTUAL_HOST = "virtualHost.";
    private static final String PROPERTY_PREFIX_URL = "url.";
    private static final String PROPERTY_PROD_BASE_URL = "lutece.prod.url";
    private static final String PROPERTY_ADMIN_PROD_BASE_URL = "lutece.admin.prod.url";
    private static final String PROPERTY_INSTANCE = "lutece.webapp.instance";
    private static final String PROPERTY_EXPORT_PATH = "lutece.export.path";
    private static final String INSTANCE_DEFAULT = "default";
    private static final String SUFFIX_BASE_URL = ".baseUrl";
    private static final String SUFFIX_DESCRIPTION = ".description";
    private static final String SLASH = "/";
    private static final String PATH_ADMIN = "/jsp/admin/";
    private static final String DOUBLE_POINTS = ":";
    private static final String SYSTEM_TMP_DIR = "java.io.tmpdir";

    // Datastore keys
    private static final String KEY_ADMIN_HOME_URL = "portal.site.site_property.admin_home_url";
    private static final String KEY_PORTAL_HOME_URL = "portal.site.site_property.home_url";
    private static String _strWebAppPath = normalizeWebappPath(
           AppPathService.class.getProtectionDomain( ).getCodeSource( ).getLocation( ).getFile( ).split( "/WEB-INF/" ) [0] );
    private static ResourceManager _resourceManager;
    
    /**
     * Creates a new AppPathService object.
     */
    private AppPathService( )
    {
    }

    /**
     * Initialize The path service
     *
     * @param context
     *            The servlet context
     */
    public static void init( ServletContext context )
    {
        String strRealPath = context.getRealPath( "/" );
        initResourceManager( );
        //The real path is null when the deployed web application is an archive (.war file)
        if(strRealPath != null && !strRealPath.isEmpty( )) {
        	_strWebAppPath = normalizeWebappPath( strRealPath );
            _resourceManager.addSearchPath(FileResourceLoader.ID, _strWebAppPath);
        }
    }
    public static void initResourceManager( ) {
    	if( _resourceManager == null ) {
    		_resourceManager = CDI.current().select(ResourceManager.class).get( ); 
            _resourceManager.addSearchPath(FileResourceLoader.ID, _strWebAppPath);
    	}
    }

    /**
     * Initialize The webapppath
     *
     * @param strWebAppPath
     *            The Webapp path
     */
    public static void init( String strWebAppPath )
    {
        _strWebAppPath = normalizeWebappPath( strWebAppPath );
    }

   
    /**
     * Returns the webapp path from the properties file
     *
     * @return the webapp path
     */
    public static String getWebAppPath( )
    {
        return _strWebAppPath;
    }
    /**
     * Returns the absolute path of a repository from a relative definition in properties file
     *
     *
     * @return the repository absolute path else return null
     * @param strKey
     *            the repository key definied in properties file
     * @throws PathNotFoundException if the resource cannot be found
     */
    public static String getPath( String strKey ) 
    {
        String strDirectory = getRelativePath( strKey );
        try {
			return getRealPath( strDirectory );
		} catch (ResourceNotFoundException e) {
			LOGGER.debug("Path not found :{} ",strDirectory, e);
			throw new PathNotFoundException("Path not found: "+strDirectory,e);
		}
    }
    /**
     * Returns the absolute path of file from its relative definition in properties file.
     *
     * @param strKey
     *            the repository key defined in properties file
     * @param strFilename
     *            The name of file
     * @return the absolute path of file else null if file not found
     * @throws ResourceNotFoundException if the resource cannot be found
     */
    public static String getPath( String strKey, String strFilename ) 
    {
    	String strDirectory = getRelativePath( strKey );
        try {
			return getRealPath( strDirectory+ SLASH + strFilename );
		} catch (ResourceNotFoundException e) {
			LOGGER.debug("File not found :{}/{}",strDirectory, strFilename, e);
			throw new PathNotFoundException("File not found at path: "+strDirectory, e);
		}
    }
    /**
     * Returns the absolute path of a repository from a relative path
     *
     *
     * @return the repository absolute path
     * @param strDirectory
     *            the relative path
     * @throws ResourceNotFoundException  if the resource cannot be found
     */
    public static String getAbsolutePathFromRelativePath( String strDirectory ) 
    {
        try {
			return getRealPath( strDirectory );
		} catch (ResourceNotFoundException e) {
			LOGGER.debug("Path not found :{}",strDirectory, e);
			throw new PathNotFoundException("Absolute Path not found at the relative path: "+strDirectory, e);
		}
    }
    /**
     * Retrieves the resource paths for a given relative path within the web application.
     * <p>
     * The path provided should be relative to the web application's root, and the method 
     * will return a set of resource paths matching that location.
     * </p>
     *
     * @param relativePath The relative path to the resource(s) within the web application.
     * @return A set of resource paths as strings, or an empty set if no resources are found.
     * @throws ResourceNotFoundException if the resource cannot be found
     */
    public static Set<String> getResourcesPathsFromRelativePath( String relativePath ) throws ResourceNotFoundException
    {
    		Set<URL> listURL= getResourceURLFromRelativePath( relativePath );
    		return listURL.stream()
                    .map(URL::getPath) 
                    .collect(Collectors.toSet());
    }
    /**
     * Retrieves the resource paths as a Set<URL> from a given directory.
     * This method reads the files in the specified directory, converts their paths to URLs,
     * and returns them in a Set. If no resources are found, a {@link ResourceNotFoundException}
     * will be thrown.
     *
     * @param path The base path in the file system, which can be either relative or absolute.
     *                 This path is used to locate the directory containing the resources.
     *                 The path must start with a "/".
     * @return A Set containing the URLs of the resources found in the directory.
     * @throws ResourceNotFoundException If no resources are found or if an error occurs while reading
     *                                    the directory or converting paths to URLs.
     */
    public static Set<URL> getResourceURLFromRelativePath(String path) throws ResourceNotFoundException{
    	return _resourceManager.getResourceURL(path );
    }
	/**
	 * Retrieves a list of files for a given relative path within the web application.
	 * <p>
	 * This method constructs the full path to each file based on the relative path provided, 
	 * and adds the corresponding files to a set. It assumes that the resources are accessible 
	 * via the servlet context and converts them to file objects.
	 * </p>
	 * <p>
	 * Note: The paths used in this method are relative to the web application, and the method
	 * processes the paths using the servlet context.
	 * </p>
	 *
	 * @param relativePath The relative path to the resources within the web application.
	 * @return A set of {@link File} objects corresponding to the resources found at the specified path.
	 * @throws ResourceNotFoundException if the resource cannot be found
	 */
    public static Set<File> getlistFilesFromRelativePath( String relativePath ) throws ResourceNotFoundException
    {
    	Set<String> resourcePaths = null;
        Set<File> listFiles = new HashSet<>( ); 
		resourcePaths = getResourcesPathsFromRelativePath( relativePath );
    	if (resourcePaths != null) {
             for (String resourcePath : resourcePaths) {
                 File file;
				try {
					file = new File (_resourceManager.getResource(resourcePath).getURL().getPath());			
					listFiles.add(file);  
				} catch (IOException e) {
					LOGGER.error( "The path of the resource {} cannot be read", resourcePath, e );
					throw new AppException( e.getMessage(), e );
				}         		         
              }
        }
        return  listFiles;
    }
    
   
    /**
     * Gets a file as stream
     * This method is deprecated use {@link #getResourceStream(String, String)}
     * @param strPath
     *            the path
     * @param strFilename
     *            The name of file
     * @return a FileInput Stream object
     * @throws ResourceNotFoundException if the resource cannot be found
     * @deprecatedUse {@link #getResourceStream(String, String)} instead
     */
    @Deprecated
    public static FileInputStream getResourceAsStream( String strPath, String strFilename )
    {
        FileInputStream fis = null;
        try
        {
        	File file = new File (_resourceManager.getResource(strPath + strFilename).getURL().getPath());			
            fis = new FileInputStream( file );

            return fis;
        }
        catch( IOException e )
        {
            StreamUtil.safeClose( fis );
            throw new AppException( "Unable to get file : " + strPath+ strFilename);
        } catch (ResourceNotFoundException e) {
            throw new AppException( "Unable to get file : " + strPath+ strFilename);
		}
    }
    /**
     * Retrieves an input stream for a resource based on a path and a file name.
     *
     * @param strPath     the relative path to the directory containing the resource
     * @param strFilename the name of the file to load
     * @return an input stream representing the requested resource
     * @throws ResourceNotFoundException if the resource cannot be found
     */
    public static InputStream getResourceStream(String strPath, String strFilename) throws ResourceNotFoundException {
        return getResourceStream(strPath + strFilename);
    }

    /**
     * Retrieves an input stream for a resource based solely on its relative path.
     *
     * @param strFilename the relative path of the file to load
     * @return an input stream representing the requested resource
     * @throws ResourceNotFoundException if the resource cannot be found
     */
    public static InputStream getResourceStream(String strFilename) throws ResourceNotFoundException {
        return _resourceManager.getResourceAsInputStream(strFilename);
    }

    /**
     * Retrieves a Lutece resource based on its relative path.
     *
     * @param relativePath the relative path of the resource to retrieve
     * @return an instance of {@link LuteceResource} representing the resource
     * @throws ResourceNotFoundException if the resource cannot be found
     */
    public static LuteceResource getLuteceResource(String relativePath) throws ResourceNotFoundException {
        return _resourceManager.getResource(relativePath);
    }

    /**
     * Return the path requested inside the webapp (servlet path followed by the path info), without its leading slash, so that it can be appended to
     * {@link #getBaseUrl(HttpServletRequest)}. Never fails when the container reports an empty servlet path (root request or "/*" servlet mapping).
     *
     * @param request
     *            The HttpServletRequest
     * @return the requested path relative to the webapp root, empty if none
     */
    public static String getRequestedPath( HttpServletRequest request )
    {
        String strPath = StringUtils.defaultString( request.getServletPath( ) ) + StringUtils.defaultString( request.getPathInfo( ) );

        return strPath.startsWith( SLASH ) ? strPath.substring( 1 ) : strPath;
    }

    /**
     * Return the url of the webapp, built from the request
     *
     * @param request
     *            The HttpServletRequest
     * @return strBase the webapp url
     */
    public static String getBaseUrl( HttpServletRequest request )
    {
        if ( request == null )
        {
            return getBaseUrl( );
        }

        String strBase;

        // Search for a Virtual Host Base Url defined in the request
        strBase = getVirtualHostBaseUrl( request );

        // If not found, get the base url from session
        if ( ( strBase == null ) || strBase.equals( StringUtils.EMPTY ) )
        {
            // Called many times while building a page: read once per request (network call with a distributed session)
            strBase = (String) SessionAttributeCache.getAttribute( request, SESSION_BASE_URL );
        }

        // If not found, get the base url from the config.properties
        if ( ( strBase == null ) || ( strBase.equals( StringUtils.EMPTY ) ) )
        {
            strBase = AppPropertiesService.getProperty( PROPERTY_BASE_URL );
        }

        if ( ( strBase == null ) || ( strBase.equals( StringUtils.EMPTY ) ) )
        {
            // Dynamic base URL if not defined in the properties
            strBase = getRequestBaseUrl( request );
        }

        if ( !strBase.endsWith( SLASH ) )
        {
            strBase += SLASH;
        }

        return strBase;
    }

    /**
     * Return the url of the webapp to write in a link that leaves the request, such as the link of an e-mail of the front office. Unlike
     * {@link #getBaseUrl(HttpServletRequest)}, the url never comes from the request alone: the base url of the virtual host, then the
     * 'lutece.base.url' property, then the url of the request only when its host is listed in 'lutece.security.allowedHosts', then the
     * 'lutece.prod.url' property. The base url stored in session is not used, being computed from a request too.
     *
     * @param request
     *            The HttpServletRequest
     * @return the webapp url ending with a slash, or null when no configured url applies and the host of the request is not allowed
     */
    public static String getTrustedBaseUrl( HttpServletRequest request )
    {
        return getTrustedBaseUrl( request, false );
    }

    /**
     * Return the url of the webapp to write in a link of an e-mail of the back office: as {@link #getTrustedBaseUrl(HttpServletRequest)},
     * with the 'lutece.admin.prod.url' property before 'lutece.prod.url', for a back office that has its own host.
     *
     * @param request
     *            The HttpServletRequest
     * @return the webapp url ending with a slash, or null when no configured url applies and the host of the request is not allowed
     */
    public static String getTrustedAdminBaseUrl( HttpServletRequest request )
    {
        return getTrustedBaseUrl( request, true );
    }

    /**
     * Return the url of the webapp to write in a link that leaves the request
     *
     * @param request
     *            The HttpServletRequest, may be null
     * @param bAdmin
     *            true for a link of the back office
     * @return the webapp url ending with a slash, or null
     */
    private static String getTrustedBaseUrl( HttpServletRequest request, boolean bAdmin )
    {
        String strBase = ( request != null ) ? getVirtualHostBaseUrl( request ) : null;

        if ( StringUtils.isEmpty( strBase ) )
        {
            strBase = AppPropertiesService.getProperty( PROPERTY_BASE_URL );
        }

        // the allowed host the request came through is right for the back office as for the front office: before the prod urls
        if ( StringUtils.isEmpty( strBase ) && ( request != null ) && isAllowedHostAndPort( request ) )
        {
            // a configured url of the same host gives the scheme and the context path: behind a proxy whose forwarded headers are not
            // read, the request is seen in http, and a link of the request would carry its key in clear
            strBase = getConfiguredUrlOfHost( request.getServerName( ), bAdmin );

            if ( StringUtils.isBlank( strBase ) )
            {
                strBase = getRequestBaseUrl( request );
            }
        }

        if ( StringUtils.isBlank( strBase ) )
        {
            strBase = getConfiguredProdUrl( bAdmin );
        }

        if ( StringUtils.isBlank( strBase ) )
        {
            return null;
        }

        strBase = strBase.trim( );

        return strBase.endsWith( SLASH ) ? strBase : ( strBase + SLASH );
    }

    /**
     * Return the url of the webapp for a link, when none of the properties read first by the caller is set: the base url of the virtual host, the base url
     * of the virtual host chosen at the login, 'lutece.base.url', then the url of a request whose host is listed in 'lutece.security.allowedHosts'. When this
     * list is empty, it is {@link #getBaseUrl(HttpServletRequest)}.
     *
     * @param request
     *            The HttpServletRequest
     * @param bAdmin
     *            true for a link to the back office
     * @return the webapp url, or null when the host of the request is not one of the list
     */
    private static String getLinkBaseUrl( HttpServletRequest request, boolean bAdmin )
    {
        if ( StringUtils.isBlank( AppPropertiesService.getProperty( PROPERTY_ALLOWED_HOSTS ) ) )
        {
            return getBaseUrl( request );
        }

        String strBase = StringUtils.firstNonBlank( getVirtualHostBaseUrl( request ), getSessionVirtualHostBaseUrl( request ),
                AppPropertiesService.getProperty( PROPERTY_BASE_URL ) );

        if ( ( strBase == null ) && isAllowedHostAndPort( request ) )
        {
            // a configured url of the same host gives the scheme and the context path, as for the links of the e-mails
            strBase = StringUtils.firstNonBlank( getConfiguredUrlOfHost( request.getServerName( ), bAdmin ), getRequestBaseUrl( request ) );
        }

        return strBase;
    }

    /**
     * Return the base url stored in session when it is the one of a configured virtual host: the virtual host may have been chosen at the login only
     *
     * @param request
     *            The HttpServletRequest
     * @return the base url of the virtual host, or null
     */
    private static String getSessionVirtualHostBaseUrl( HttpServletRequest request )
    {
        String strKeys = AppPropertiesService.getProperty( PROPERTY_VIRTUAL_HOST_KEYS );

        if ( StringUtils.isBlank( strKeys ) )
        {
            return null;
        }

        String strSessionUrl = (String) SessionAttributeCache.getAttribute( request, SESSION_BASE_URL );

        if ( StringUtils.isBlank( strSessionUrl ) )
        {
            return null;
        }

        for ( String strKey : strKeys.split( "," ) )
        {
            String strUrl = AppPropertiesService.getProperty( PROPERTY_VIRTUAL_HOST + strKey.trim( ) + SUFFIX_BASE_URL );

            if ( StringUtils.isNotBlank( strUrl ) && addSlash( strUrl ).equals( addSlash( strSessionUrl ) ) )
            {
                return strUrl;
            }
        }

        return null;
    }

    /**
     * Return an url ending with a slash
     *
     * @param strUrl
     *            the url
     * @return the url without spaces around it, ending with a slash
     */
    private static String addSlash( String strUrl )
    {
        String strTrimmed = strUrl.trim( );

        return strTrimmed.endsWith( SLASH ) ? strTrimmed : ( strTrimmed + SLASH );
    }

    /**
     * Return the prod url of the configuration: 'lutece.admin.prod.url' then 'lutece.prod.url' for the back office, 'lutece.prod.url' for
     * the front office
     *
     * @param bAdmin
     *            true for the back office
     * @return the prod url, or null if none is set
     */
    private static String getConfiguredProdUrl( boolean bAdmin )
    {
        String strUrl = bAdmin ? AppPropertiesService.getProperty( PROPERTY_ADMIN_PROD_BASE_URL ) : null;

        if ( StringUtils.isBlank( strUrl ) )
        {
            strUrl = AppPropertiesService.getProperty( PROPERTY_PROD_BASE_URL );
        }

        return StringUtils.isBlank( strUrl ) ? null : strUrl;
    }

    /**
     * Return the configured prod url whose host is the given host: 'lutece.admin.prod.url' then 'lutece.prod.url' for the back office,
     * the other way round for the front office
     *
     * @param strHost
     *            the host of the request
     * @param bAdmin
     *            true for the back office
     * @return the configured url of that host, or null
     */
    private static String getConfiguredUrlOfHost( String strHost, boolean bAdmin )
    {
        String strAdmin = AppPropertiesService.getProperty( PROPERTY_ADMIN_PROD_BASE_URL );
        String strFront = AppPropertiesService.getProperty( PROPERTY_PROD_BASE_URL );

        for ( String strUrl : bAdmin ? new String [ ] { strAdmin, strFront } : new String [ ] { strFront, strAdmin } )
        {
            if ( StringUtils.isNotBlank( strUrl ) && StringUtils.isNotBlank( strHost ) && strHost.equalsIgnoreCase( getHost( strUrl.trim( ) ) ) )
            {
                return strUrl;
            }
        }

        return null;
    }

    /**
     * Return the host of an url
     *
     * @param strUrl
     *            the url
     * @return the host, or null if the url cannot be parsed
     */
    private static String getHost( String strUrl )
    {
        try
        {
            return new java.net.URI( strUrl ).getHost( );
        }
        catch( java.net.URISyntaxException e )
        {
            LOGGER.debug( "Not an url: {}", strUrl, e );
            return null;
        }
    }

    /**
     * Logs at startup the url written in the links of the e-mails (lost password, lost login, account creation, unblocking), so that an
     * operator sees it, or an error naming the properties to set when no url can be trusted
     */
    public static void logTrustedBaseUrls( )
    {
        String strBaseUrl = AppPropertiesService.getProperty( PROPERTY_BASE_URL );
        boolean bAllowedHosts = StringUtils.isNotBlank( AppPropertiesService.getProperty( PROPERTY_ALLOWED_HOSTS ) );
        String strFront = StringUtils.isNotBlank( strBaseUrl ) ? strBaseUrl : getConfiguredProdUrl( false );
        String strAdmin = StringUtils.isNotBlank( strBaseUrl ) ? strBaseUrl : getConfiguredProdUrl( true );

        if ( StringUtils.isBlank( strFront ) && !bAllowedHosts )
        {
            LOGGER.error( "No trusted url for the links of the e-mails: the mails of lost password, lost login, account creation, unblocking and confirmation of a subscription"
                    + " are not sent, and the links of the notifications depend on the request. Set " + PROPERTY_PROD_BASE_URL + " (and " + PROPERTY_ADMIN_PROD_BASE_URL
                    + " if the back office has its own host) or " + PROPERTY_ALLOWED_HOSTS + "." );
            return;
        }

        StartupLog.MILESTONES.info( "Links of the e-mails: {}front office {}, back office {}",
                bAllowedHosts ? ( "the allowed host of the request (" + PROPERTY_ALLOWED_HOSTS + "), otherwise " ) : StringUtils.EMPTY,
                StringUtils.defaultIfBlank( strFront, "none" ), StringUtils.defaultIfBlank( strAdmin, "none" ) );

        List<String> listOtherHosts = getProdUrlsOfAnotherHost( );

        if ( !listOtherHosts.isEmpty( ) )
        {
            LOGGER.warn( "{} is set and does not have the same host as {}: links to the front office or to the back office may have the wrong host. On a site"
                    + " whose back office and front office have different hosts, do not set {}, list both hosts in {}. On a site with one host, give the same host to"
                    + " all these properties", PROPERTY_BASE_URL, String.join( " and ", listOtherHosts ), PROPERTY_BASE_URL, PROPERTY_ALLOWED_HOSTS );
        }
    }

    /**
     * Return the names of the prod url properties whose host is not the one of 'lutece.base.url'
     *
     * @return the names of the properties, empty if 'lutece.base.url' is not set or if all the hosts are the same
     */
    static List<String> getProdUrlsOfAnotherHost( )
    {
        List<String> listNames = new ArrayList<>( );
        String strBaseUrl = AppPropertiesService.getProperty( PROPERTY_BASE_URL );
        String strHost = StringUtils.isNotBlank( strBaseUrl ) ? getHost( strBaseUrl.trim( ) ) : null;

        if ( strHost != null )
        {
            for ( String strName : new String [ ] { PROPERTY_PROD_BASE_URL, PROPERTY_ADMIN_PROD_BASE_URL } )
            {
                String strUrl = AppPropertiesService.getProperty( strName );

                if ( StringUtils.isNotBlank( strUrl ) && !strHost.equalsIgnoreCase( getHost( strUrl.trim( ) ) ) )
                {
                    listNames.add( strName );
                }
            }
        }

        return listNames;
    }

    /**
     * Tells whether the host and the port of a request can be written in a link: the host and the port both come from the Host header. An
     * entry 'host:port' of 'lutece.security.allowedHosts' allows that port; an entry 'host' allows the default port of the scheme (80, 443)
     * or the port the request was really received on.
     *
     * @param request
     *            the request
     * @return true if the host and the port are allowed
     */
    private static boolean isAllowedHostAndPort( HttpServletRequest request )
    {
        String strHost = request.getServerName( );
        int nPort = request.getServerPort( );

        if ( isAllowedHost( strHost + DOUBLE_POINTS + nPort ) )
        {
            return true;
        }

        boolean bDefaultPort = ( nPort == PORT_NUMBER_HTTP && "http".equalsIgnoreCase( request.getScheme( ) ) )
                || ( nPort == 443 && "https".equalsIgnoreCase( request.getScheme( ) ) ) || nPort == request.getLocalPort( );

        return bDefaultPort && isAllowedHost( strHost );
    }

    /**
     * Tells whether a host is listed in the 'lutece.security.allowedHosts' property (comma separated, case-insensitive)
     *
     * @param strHost
     *            the host name of a request
     * @return true if the host is listed
     */
    private static boolean isAllowedHost( String strHost )
    {
        String strAllowedHosts = AppPropertiesService.getProperty( PROPERTY_ALLOWED_HOSTS );

        if ( StringUtils.isBlank( strHost ) || StringUtils.isBlank( strAllowedHosts ) )
        {
            return false;
        }

        for ( String strAllowed : strAllowedHosts.split( "," ) )
        {
            if ( strHost.equalsIgnoreCase( strAllowed.trim( ) ) )
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Build the url of the webapp from the scheme, the host, the port and the context path of the request
     *
     * @param request
     *            The HttpServletRequest
     * @return the webapp url, without a final slash
     */
    private static String getRequestBaseUrl( HttpServletRequest request )
    {
        String strBase = request.getScheme( ) + DOUBLE_POINTS + SLASH + SLASH + request.getServerName( );

        int nPort = request.getServerPort( );

        boolean bDefaultPort = ( nPort == PORT_NUMBER_HTTP && "http".equalsIgnoreCase( request.getScheme( ) ) )
                || ( nPort == 443 && "https".equalsIgnoreCase( request.getScheme( ) ) );

        if ( !bDefaultPort )
        {
            strBase += ( DOUBLE_POINTS + nPort );
        }

        return strBase + request.getContextPath( );
    }

    /**
     * Return the url of the webapp. The method should only be used out of request context (by daemons for example). If there is a request context, use
     * {@link AppPathService#getBaseUrl(HttpServletRequest)} instead.
     *
     * @return The webapp url, or null if the 'lutece.base.url' property has not been set.
     * @deprecated Use {@link AppPathService#getBaseUrl(HttpServletRequest)} instead
     */
    @Deprecated
    public static String getBaseUrl( )
    {
        HttpServletRequest request = LocalVariables.getRequest( );

        if ( request != null )
        {
            return getBaseUrl( request );
        }

        // FIXME : lutece.base.url is only set when using WSSO
        String strBaseUrl = AppPropertiesService.getProperty( PROPERTY_BASE_URL );

        if ( strBaseUrl == null )
        {
            strBaseUrl = StringUtils.EMPTY;
        }
        else
        {
            if ( !strBaseUrl.endsWith( SLASH ) )
            {
                strBaseUrl += SLASH;
            }
        }

        return strBaseUrl;
    }

    /**
     * Return the webapp prod url (or the base url if no prod url has been definied): the url of the front office. Without a prod url, a
     * request of the back office gives the url of the back office. For a link to the back office, see {@link #getAdminProdUrl(HttpServletRequest)}.
     * <p>
     * When 'lutece.security.allowedHosts' is set, the url of the request is used only if this property lists its host. Otherwise the url is empty, with an
     * error in the logs: set 'lutece.prod.url'.
     * </p>
     *
     * @param request
     *            The HTTP request. If null, the current request of the thread, if any
     * @return The prod url, ending with a slash, or an empty string
     */
    public static String getProdUrl( HttpServletRequest request )
    {
        String strBaseUrl = AppPropertiesService.getProperty( PROPERTY_PROD_BASE_URL );

        if ( StringUtils.isBlank( strBaseUrl ) )
        {
            HttpServletRequest requestUsed = ( request != null ) ? request : LocalVariables.getRequest( );
            strBaseUrl = ( requestUsed != null ) ? getLinkBaseUrl( requestUsed, false ) : getBaseUrl( request );
        }

        if ( strBaseUrl == null )
        {
            URL_WARNINGS.errorWithoutException( KEY_PROD_URL_REFUSED, "The url of the front office is not known, the links to it have no host: "
                    + PROPERTY_PROD_BASE_URL + " is not set, and the host of the request is not in " + PROPERTY_ALLOWED_HOSTS + ". Set "
                    + PROPERTY_PROD_BASE_URL + ". Complete " + PROPERTY_ALLOWED_HOSTS + " only with a host of the site." );

            // really empty: a slash alone would give an url of another server once a path is added
            return StringUtils.EMPTY;
        }

        return addSlash( strBaseUrl );
    }

    /**
     * Return the webapp prod url. If no prod URL has been defined, then the base URL is returned, as it is given: a caller that has a request uses
     * {@link #getProdUrl(HttpServletRequest)}, which applies 'lutece.security.allowedHosts'.
     *
     * @param strBaseUrl
     *            The base URL
     * @return The prod url
     */
    public static String getProdUrl( String strBaseUrl )
    {
        String strProdUrl = AppPropertiesService.getProperty( PROPERTY_PROD_BASE_URL );

        if ( StringUtils.isBlank( strProdUrl ) )
        {
            strProdUrl = strBaseUrl;
        }

        if ( ( strProdUrl != null ) && !strProdUrl.endsWith( SLASH ) )
        {
            strProdUrl += SLASH;
        }

        return strProdUrl;
    }

    /**
     * Return the url of the back office, to write in a link to the back office that leaves the request, such as the link of a notification. It is the
     * counterpart of {@link #getProdUrl(HttpServletRequest)}, which gives the url of the front office: the side a link leads to gives the url, not the side
     * the action was done on. The first of these that is set:
     * <ol>
     * <li>the 'lutece.admin.prod.url' property;</li>
     * <li>the 'lutece.base.url' property, which gives the same url to both sides: a site whose back office has its own host does not set it;</li>
     * <li>the url of the request, as {@link #getBaseUrl(HttpServletRequest)}, when it was received by the back office;</li>
     * <li>the 'lutece.prod.url' property, with a warning in the logs;</li>
     * <li>the url of the request, as {@link #getBaseUrl(HttpServletRequest)}, for a request of the front office, with a warning in the logs.</li>
     * </ol>
     * When 'lutece.security.allowedHosts' is set, the url of the request is used only if this property lists its host. If no url is left, an error is written
     * in the logs: set 'lutece.admin.prod.url'.
     *
     * @param request
     *            The HTTP request. If null, the current request of the thread, if any
     * @return the url, ending with a slash, or an empty string if there is neither a property nor a url of a request (a daemon)
     */
    public static String getAdminProdUrl( HttpServletRequest request )
    {
        HttpServletRequest requestUsed = ( request != null ) ? request : LocalVariables.getRequest( );
        boolean bAdmin = isAdminRequest( requestUsed );
        // the request is read only when the properties that come before it are not set
        boolean bRequestNeeded = ( requestUsed != null )
                && StringUtils.isAllBlank( AppPropertiesService.getProperty( PROPERTY_ADMIN_PROD_BASE_URL ), AppPropertiesService.getProperty( PROPERTY_BASE_URL ),
                        bAdmin ? null : AppPropertiesService.getProperty( PROPERTY_PROD_BASE_URL ) );
        String strBaseUrl = bRequestNeeded ? getLinkBaseUrl( requestUsed, true ) : null;

        return getAdminProdUrl( bAdmin ? strBaseUrl : null, bAdmin ? null : strBaseUrl, bRequestNeeded && ( strBaseUrl == null ) );
    }

    /**
     * Return the url of the back office, as {@link #getAdminProdUrl(HttpServletRequest)}, for a caller that only has the url the back office was called with.
     * This url is used as it is given: a caller that has a request uses {@link #getAdminProdUrl(HttpServletRequest)}, which applies
     * 'lutece.security.allowedHosts'.
     *
     * @param strAdminBaseUrl
     *            The base url of a request received by the back office, may be null
     * @return the url, ending with a slash, or an empty string if there is no url
     */
    public static String getAdminProdUrl( String strAdminBaseUrl )
    {
        return getAdminProdUrl( strAdminBaseUrl, null, false );
    }

    /**
     * Tell if a request was received by a page of the back office. A servlet or a REST resource called by the back office is not recognized.
     *
     * @param request
     *            The HTTP request, may be null
     * @return true for a page of the back office
     */
    private static boolean isAdminRequest( HttpServletRequest request )
    {
        return request != null && StringUtils.startsWith( request.getServletPath( ), PATH_ADMIN );
    }

    /**
     * Return the url of the back office
     *
     * @param strAdminBaseUrl
     *            The base url of a request of the back office, may be null
     * @param strFrontBaseUrl
     *            The base url of a request of the front office, may be null
     * @param bHostRefused
     *            true if there is a request whose host is not one of the allowed hosts
     * @return the url, ending with a slash, or an empty string if there is no url
     */
    private static String getAdminProdUrl( String strAdminBaseUrl, String strFrontBaseUrl, boolean bHostRefused )
    {
        String strUrl = StringUtils.firstNonBlank( AppPropertiesService.getProperty( PROPERTY_ADMIN_PROD_BASE_URL ),
                AppPropertiesService.getProperty( PROPERTY_BASE_URL ), strAdminBaseUrl );

        if ( strUrl == null )
        {
            String strProdUrl = AppPropertiesService.getProperty( PROPERTY_PROD_BASE_URL );
            strUrl = StringUtils.firstNonBlank( strProdUrl, strFrontBaseUrl );

            if ( ( strUrl == null ) && bHostRefused )
            {
                URL_WARNINGS.errorWithoutException( KEY_ADMIN_PROD_URL_REFUSED, "The url of the back office is not known, the links to it have no host: "
                        + PROPERTY_ADMIN_PROD_BASE_URL + " is not set, and the host of the request is not in " + PROPERTY_ALLOWED_HOSTS + ". Set "
                        + PROPERTY_ADMIN_PROD_BASE_URL + ". Complete " + PROPERTY_ALLOWED_HOSTS + " only with a host of the site." );

                return StringUtils.EMPTY;
            }

            String strUsed = "have no host, unless the caller has another url";

            if ( StringUtils.isNotBlank( strProdUrl ) )
            {
                strUsed = "use " + PROPERTY_PROD_BASE_URL;
            }
            else if ( strUrl != null )
            {
                strUsed = "use the url of the request, received by the front office";
            }

            URL_WARNINGS.warnWithoutException( strUsed, "The url of the back office is not known, the links to it " + strUsed + ". Set "
                    + PROPERTY_ADMIN_PROD_BASE_URL + ", even when the back office and the front office have the same url." );
        }

        if ( strUrl == null )
        {
            return StringUtils.EMPTY;
        }

        return addSlash( strUrl );
    }

    /**
     * Return the url of the webapp, built from the request
     *
     * @param request
     *            The HttpServletRequest
     * @return strBase the webapp url
     */
    public static String getSiteMessageUrl( HttpServletRequest request )
    {
        // Set the site message url
        return SiteMessageService.setSiteMessageUrl( getBaseUrl( request ) + getSiteMessageUrl( ) );
    }

    /**
     * Returns the portal page relative url (jsp/site/Portal.jsp) defined in lutece.properties
     *
     * @return the Portal Url
     */
    public static String getPortalUrl( )
    {
        return AppPropertiesService.getProperty( PROPERTY_PORTAL_URL );
    }

    /**
     * Returns the forward URL for webapp's root path. Default is (jsp/site/Portal.jsp) defined in lutece.properties
     *
     * @return the Portal Root forward Url
     */
    public static String getRootForwardUrl( )
    {
        return DatastoreService.getDataValue( KEY_PORTAL_HOME_URL, AppPropertiesService.getProperty( PROPERTY_PORTAL_REDIRECT_URL ) );
    }

    /**
     * Returns the Site Message relative url (jsp/site/SiteMessage.jsp) defined in lutece.properties
     *
     * @return the SiteMessage Url
     */
    public static String getSiteMessageUrl( )
    {
        return AppPropertiesService.getProperty( PROPERTY_SITE_MESSAGE_URL );
    }

    /**
     * Returns the admin portal page relative url (jsp/admin/site/AdminSite.jsp) defined in lutece.properties
     *
     * @return the Portal Url
     */
    public static String getAdminPortalUrl( )
    {
        return AppPropertiesService.getProperty( PROPERTY_ADMIN_URL );
    }

    /**
     * Returns the admin menu page relative url (jsp/admin/site/AdminMenu.jsp) defined in lutece.properties
     *
     * @return the Admin Menu Url
     */
    public static String getAdminMenuUrl( )
    {
        return DatastoreService.getDataValue( KEY_ADMIN_HOME_URL, AppPropertiesService.getProperty( PROPERTY_ADMIN_MENU_URL ) );
    }

    /**
     * Normalizes the Webapp Path
     *
     * @param strPath
     *            The path to normalize
     * @return The normalized path
     */
    private static String normalizeWebappPath( String strPath )
    {
        String strNormalized = strPath;

        // For windows, remove the leading \
        if ( ( strNormalized.length( ) > 3 ) && ( strNormalized.indexOf( ':' ) == 2 ) )
        {
            strNormalized = strNormalized.substring( 1 );
        }

        // convert Windows path separator if present
        strNormalized = StringUtil.substitute( strNormalized, "/", "\\" );

        // remove the ending separator if present
        if ( strNormalized.endsWith( "/" ) )
        {
            strNormalized = strNormalized.substring( 0, strNormalized.length( ) - 1 );
        }

        return strNormalized;
    }

    // //////////////////////////////////////////////////////////////////////////
    // Multiple virtual hosts configuration management
    /**
     * Gets available virtual hosts defined in the config.properties
     *
     * @return A reference list containing the key and the description of each virtual host configuration. The list is empty if there is no configuration
     *         defined.
     */
    public static ReferenceList getAvailableVirtualHosts( )
    {
        ReferenceList list = null;

        // Get keys list form config.properties
        String strKeysList = AppPropertiesService.getProperty( PROPERTY_VIRTUAL_HOST_KEYS );

        if ( strKeysList != null )
        {
            list = new ReferenceList( );

            // Extracts each key (separated by a comma)
            StringTokenizer strTokens = new StringTokenizer( strKeysList, "," );

            while ( strTokens.hasMoreTokens( ) )
            {
                String strHostKey = strTokens.nextToken( );
                String strHostKeyDescription = AppPropertiesService.getProperty( PROPERTY_VIRTUAL_HOST + strHostKey + SUFFIX_DESCRIPTION );
                list.addItem( strHostKey, strHostKeyDescription );
            }
        }

        return list;
    }

    /**
     * Gets a Virtual Host Key if the request contains a virtual host key
     *
     * @param request
     *            The HTTP request
     * @return A Virtual Host Key if present, otherwise null.
     */
    public static String getVirtualHostKey( HttpServletRequest request )
    {
        String strVirtalHostKey = null;

        // Get from config.properties the parameter name for virtual host keys
        String strVirtualHostKeyParameter = AppPropertiesService.getProperty( PROPERTY_VIRTUAL_HOST_KEY_PARAMETER );

        if ( ( request != null ) && ( strVirtualHostKeyParameter != null ) && ( !strVirtualHostKeyParameter.equals( "" ) ) )
        {
            // Search for this parameter into the request
            strVirtalHostKey = request.getParameter( strVirtualHostKeyParameter );
        }

        return strVirtalHostKey;
    }

    
    /**
     * Build the url item to use for a url that includes the redirection parameter for reconnection.
     *
     * @param strRootUrl
     *            the root part of the url, to build an absolute url
     * @param strUrlPropertySuffixKey
     *            The property suffix to retrieve the url
     * @return an absolute url, completed with the redirectUrl parameter (contains the relative part of the url), as an UrlItem
     */
    public static UrlItem buildRedirectUrlItem( String strRootUrl, String strUrlPropertySuffixKey )
    {
        String strUrl = AppPropertiesService.getProperty( PROPERTY_PREFIX_URL + strUrlPropertySuffixKey );
        UrlItem url = new UrlItem( strRootUrl + strUrl );
        url.addParameter( Parameters.REDIRECT_URL, strUrlPropertySuffixKey );

        return url;
    }

    /**
     * Retrieve the url to redirect to after login. It is given by the redirectUrl parameter if found. The request parameters are copied (except the login and
     * acces code and token). This is to be used by the doLogin method of AdminLoginJspBean.
     *
     * @param request
     *            the http request
     * @param strDefaultRedirectUrl
     *            the default url to go to after login
     * @return an UrlItem corresponding to the url to redirect to after login.
     */
    public static UrlItem resolveRedirectUrl( HttpServletRequest request, String strDefaultRedirectUrl )
    {
        String strUrl = strDefaultRedirectUrl;

        String strUrlKey = request.getParameter( Parameters.REDIRECT_URL );
        String strRedirectUrl = null;

        if ( strUrlKey != null )
        {
            strRedirectUrl = AppPropertiesService.getProperty( PROPERTY_PREFIX_URL + strUrlKey );
        }

        if ( strRedirectUrl != null )
        {
            strUrl = strRedirectUrl;
        }

        Enumeration<String> enumParams = request.getParameterNames( );
        UrlItem url = new UrlItem( getBaseUrl( request ) + strUrl );

        String strParamName;

        while ( enumParams.hasMoreElements( ) )
        {
            strParamName = (String) enumParams.nextElement( );

            if ( !strParamName.equals( Parameters.REDIRECT_URL ) && !strParamName.equals( Parameters.ACCESS_CODE )
                    && !strParamName.equals( Parameters.PASSWORD ) && !strParamName.equals( SecurityTokenService.PARAMETER_TOKEN ) )
            {
                url.addParameter( strParamName, request.getParameter( strParamName ) );
            }
        }

        return url;
    }

    /**
     * Returns the absolute url corresponding to the given one, if the later was found to be relative. An url starting with "http://" is absolute. A relative
     * url should be given relatively to the webapp root.
     *
     * @param request
     *            the http request (provides the base path if needed)
     * @param strUrl
     *            the url to transform
     * @return the corresonding absolute url
     *
     *
     */
    public static String getAbsoluteUrl( HttpServletRequest request, String strUrl )
    {
        if ( ( strUrl != null ) && !strUrl.startsWith( "http://" ) && !strUrl.startsWith( "https://" ) )
        {
            return AppPathService.getBaseUrl( request ) + strUrl;
        }

        return strUrl;
    }

    /**
     * Gets the webapp instance defined in the config.properties file with the key lutece.webapp.instance
     *
     * @return The instance name
     * @since 4.1
     */
    public static String getWebappInstance( )
    {
        String strInstance = AppPropertiesService.getProperty( PROPERTY_INSTANCE );

        if ( ( strInstance != null ) && ( !strInstance.equals( StringUtils.EMPTY ) ) )
        {
            return strInstance;
        }

        return INSTANCE_DEFAULT;
    }

    /**
     * Returns whether the current instance is the default webapp instance
     *
     * @return true if default, otherwise false
     */
    public static boolean isDefaultWebappInstance( )
    {
        return INSTANCE_DEFAULT.equals( getWebappInstance( ) );
    }
    /**
     * Gets a Base Url for a virtual host if the request contains a virtual host key
     *
     * @param request
     *            The HTTP request
     * @return A virtual host base url if present, otherwise null.
     */
    private static String getVirtualHostBaseUrl( HttpServletRequest request )
    {
        String strBaseUrl = null;
        String strVirtalHostKey = getVirtualHostKey( request );

        if ( ( strVirtalHostKey != null ) && ( !strVirtalHostKey.equals( "" ) ) )
        {
            // If found gets the Base url for this virtual host by its key
            strBaseUrl = AppPropertiesService.getProperty( PROPERTY_VIRTUAL_HOST + strVirtalHostKey + SUFFIX_BASE_URL );
        }

        return strBaseUrl;
    }

    /**
     * Returns the absolute path of a repository from a relative definition in properties file
     *
     *
     * @return the repository absolute path
     * @param strKey
     *            the repository key definied in properties file
     */
    private static String getRelativePath( String strKey )
    {
        // Adds relative path found from strKey
        String strDirectory = AppPropertiesService.getProperty( strKey );

        if ( strDirectory == null )
        {
            throw new AppException( getUndefinedPropertyMessage( strKey ) );
        }

        return strDirectory;
    }

    /**
     * Builds the diagnostic for a property key that {@link AppPropertiesService#getProperty(String) getProperty} resolved to <code>null</code>.
     *
     * The configuration API maps a key declared with an empty value to <code>null</code>, exactly as it maps a key that is absent altogether, so the resolved
     * value alone cannot tell the two apart : only {@link AppPropertiesService#isPropertyDeclared(String) isPropertyDeclared} can.
     *
     * @param strKey
     *            the property key that could not be resolved
     * @return the message explaining why the key could not be resolved
     */
    private static String getUndefinedPropertyMessage( String strKey )
    {
        String strPattern = AppPropertiesService.isPropertyDeclared( strKey ) ? MSG_LOG_PROPERTY_EMPTY : MSG_LOG_PROPERTY_NOT_FOUND;
        Object [ ] propertyKey = {
                strKey
        };

        return MessageFormat.format( strPattern, propertyKey );
    }

    private static String getRealPath( String relativePath ) throws ResourceNotFoundException
    {
    	try {
			return _resourceManager.getResource(relativePath).getURL().getPath();
		} catch (IOException e) {			
			LOGGER.error( "The path of the resource {} cannot be read", relativePath, e );
			throw new PathNotFoundException("Get url exception form relativePath: "+relativePath,e);
		}
    }

    /**
     * Resolves a configured path starting with java.io.tmpdir to the temporary directory of the JVM
     * (java.io.tmpdir/index becomes /tmp/index). Any other path is returned unchanged.
     *
     * @param strPath
     *            the configured path
     * @return the resolved path
     */
    public static String resolveTemporaryDirectory( String strPath )
    {
        if ( strPath != null && strPath.startsWith( SYSTEM_TMP_DIR ) )
        {
            return new File( System.getProperty( SYSTEM_TMP_DIR ), strPath.substring( SYSTEM_TMP_DIR.length( ) ) ).getAbsolutePath( );
        }
        return strPath;
    }

    /**
     * Returns the lutece global export path, defined in lutece.export.path property: an absolute path, a path starting
     * with java.io.tmpdir (located in the temporary directory of the JVM), or no value for the temporary directory
     * itself. The directory is created when missing.
     * 
     * @return The export path
     */
    public static String getExportPath( )
    {
        String strConfigured = AppPropertiesService.getProperty( PROPERTY_EXPORT_PATH, SYSTEM_TMP_DIR );
        String strPath = StringUtils.isBlank( strConfigured ) ? System.getProperty( SYSTEM_TMP_DIR )
                : resolveTemporaryDirectory( strConfigured.trim( ) );
        File f = new File( strPath );
        f.mkdirs( );
        return f.getAbsolutePath( );
    }

}
