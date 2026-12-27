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
package fr.paris.lutece.portal.web.includes;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.portal.business.style.Theme;
import fr.paris.lutece.portal.service.content.PageData;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.includes.PageInclude;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.CryptoService;
import fr.paris.lutece.portal.web.xpages.XPageApplicationEntry;
import fr.paris.lutece.util.html.HtmlTemplate;

/**
 * Page include that insert links into the head part of HTML pages
 */
public class LinksInclude implements PageInclude
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String ALGORITHM = "SHA-256";

    // Parameters
    private static final String PARAMETER_PAGE = "page";

    // Markers
    private static final String MARK_FAVOURITE = "favourite";
    private static final String MARK_PORTAL_NAME = "lutece_name";
    private static final String MARK_PLUGIN_THEME_CSS = "plugin_theme";
    private static final String MARK_PLUGINS_CSS_LINKS = "plugins_css_links";
    private static final String MARK_PLUGINS_JAVASCRIPT_LINKS = "plugins_javascript_links";
    private static final String MARK_PLUGIN_CSS_STYLESHEET = "plugin_css_stylesheet";
    private static final String MARK_PLUGIN_JAVASCRIPT_FILE = "plugin_javascript_file";

    // Templates
    private static final String TEMPLATE_PLUGIN_CSS_LINK = "skin/site/plugin_css_link.html";
    private static final String TEMPLATE_PLUGIN_JAVASCRIPT_LINK = "skin/site/plugin_javascript_link.html";
    private static final String PREFIX_PLUGINS_CSS = "css/plugins/";
    private static final String PREFIX_PLUGINS_JAVASCRIPT = "js/plugins/";

    /**
     * Substitue specific bookmarks in the page template.
     * 
     * @param rootModel
     *            The data model
     * @param data
     *            A PageData object containing applications data
     * @param nMode
     *            The current mode
     * @param request
     *            The HTTP request
     */
    public void fillTemplate( Map<String, Object> rootModel, PageData data, int nMode, HttpServletRequest request )
    {
        if ( request == null )
        {
            return;
        }
        // Add links coming from the data object
        String strFavourite = ( data.getFavourite( ) != null ) ? data.getFavourite( ) : PortalService.getSiteName( );
        String strPortalName = PortalService.getSiteName( );
        rootModel.put( MARK_FAVOURITE, strFavourite );
        rootModel.put( MARK_PORTAL_NAME, strPortalName );

        // Add CSS links coming from plugins
        Collection<Plugin> listPlugins = PluginService.getPluginList( );
        listPlugins.add( PluginService.getCore( ) );

        String strPage = request.getParameter( PARAMETER_PAGE );

        List<Plugin> installedPlugins = listPlugins.stream( ).filter( Plugin::isInstalled ).collect( Collectors.toList( ) );

        for ( Plugin plugin : installedPlugins )
        {
            Theme xpageTheme = plugin.getXPageTheme( request );

            if ( ( strPage != null ) && ( xpageTheme != null ) )
            {
                for ( XPageApplicationEntry entry : plugin.getApplications( ) )
                {
                    if ( strPage.equals( entry.getId( ) ) )
                    {
                        rootModel.put( MARK_PLUGIN_THEME_CSS, xpageTheme );
                    }
                }
            }
        }

        Map<String, Object> links = buildLinks( request, strPage, nMode, installedPlugins );
        links.forEach( ( strKey, value ) -> rootModel.put( strKey, ( value instanceof String ) ? HtmlMarkup.of( (String) value ) : value ) );
    }

    /**
     * Builds the CSS and JavaScript links of the plugins, as HTML strings (cached as such, a markup value is not
     * serializable).
     *
     * @param request
     *            the HTTP request
     * @param strPage
     *            the XPage name, or null
     * @param nMode
     *            the current mode
     * @param installedPlugins
     *            the installed plugins
     * @return the links by marker
     */
    private Map<String, Object> buildLinks( HttpServletRequest request, String strPage, int nMode, List<Plugin> installedPlugins )
    {
        Locale locale = request.getLocale( );
        Map<String, Object> links;
        LinksIncludeCacheService cacheService = CDI.current().select(LinksIncludeCacheService.class).get( );
    	String strKey = cacheService.getCacheKey( nMode, getCacheKeyPage( strPage, installedPlugins ), getCacheKeyLocale( locale ) );
        if(cacheService.isCacheEnable() && !cacheService.isClosed( )) {
        	links = cacheService.get( strKey );
        	if ( links != null )
            {
                return links;
            }
        }
        StringBuilder sbCssLinks = new StringBuilder( );
        StringBuilder sbJsLinks = new StringBuilder( );

        for ( Plugin plugin : installedPlugins )
        {
            boolean bXPage = isPluginXPage( strPage, plugin );

            if ( plugin.isCssStylesheetsScopePortal( ) || ( bXPage && plugin.isCssStylesheetsScopeXPage( ) ) )
            {
                List<String> cssFiles = new ArrayList<>( );
                cssFiles.addAll( plugin.getCssStyleSheets( ) );
                cssFiles.addAll( plugin.getCssStyleSheets( nMode ) );

                cssFiles.stream( ).forEach( file -> appendStyleSheet( request.getServletContext( ), sbCssLinks, file, locale ) );
            }

            if ( plugin.isJavascriptFilesScopePortal( ) || ( bXPage && plugin.isJavascriptFilesScopeXPage( ) ) )
            {
                List<String> jsFiles = new ArrayList<>( );
                jsFiles.addAll( plugin.getJavascriptFiles( ) );
                jsFiles.addAll( plugin.getJavascriptFiles( nMode ) );

                jsFiles.stream( ).forEach( file -> appendJavascriptFile( request.getServletContext( ), sbJsLinks, file, locale ) );
            }
        }

        links = new HashMap<>( 2 );
        links.put( MARK_PLUGINS_CSS_LINKS, sbCssLinks.toString( ) );
        links.put( MARK_PLUGINS_JAVASCRIPT_LINKS, sbJsLinks.toString( ) );
        if(cacheService.isCacheEnable() && !cacheService.isClosed( )) {
        	cacheService.put( strKey, links );
        }
        return links;
    }

    /**
     * Append a script to the links
     * 
     * @param servletContext
     *            servlet context
     * @param sbJsLinks
     *            links in construction
     * @param strJavascriptFile
     *            the script to append
     * @param locale
     *            the locale
     */
    private void appendJavascriptFile( ServletContext servletContext, StringBuilder sbJsLinks, String strJavascriptFile, Locale locale )
    {
        URI javascripFileURI = getURI( servletContext, strJavascriptFile, PREFIX_PLUGINS_JAVASCRIPT );

        if ( javascripFileURI == null )
        {
            return;
        }

        Map<String, String> model = new HashMap<>( 1 );
        model.put( MARK_PLUGIN_JAVASCRIPT_FILE, javascripFileURI.toString( ) );

        HtmlTemplate tJs = AppTemplateService.getTemplate( TEMPLATE_PLUGIN_JAVASCRIPT_LINK, locale, model );
        sbJsLinks.append( tJs.getHtml( ) );
    }

    /**
     * Append a css to the stylesheets
     * 
     * @param servletContext
     *            servlet context
     * @param sbCssLinks
     *            stylesheets in construction
     * @param strCssStyleSheet
     *            the stylesheet to append
     * @param locale
     *            the locale
     */
    private void appendStyleSheet( ServletContext servletContext, StringBuilder sbCssLinks, String strCssStyleSheet, Locale locale )
    {
        URI styleSheetURI = getURI( servletContext, strCssStyleSheet, PREFIX_PLUGINS_CSS );

        if ( styleSheetURI == null )
        {
            return;
        }

        Map<String, String> model = new HashMap<>( 2 );
        model.put( MARK_PLUGIN_CSS_STYLESHEET, styleSheetURI.toString( ) );

        HtmlTemplate tCss = AppTemplateService.getTemplate( TEMPLATE_PLUGIN_CSS_LINK, locale, model );
        sbCssLinks.append( tCss.getHtml( ) );
    }

    /**
     * Get a URI for a resource. If the resource is provided by this site, a hash of its content is added as query parameter so that changes to the content are
     * picked up by browsers.
     * 
     * @param servletContext
     *            the servlet context
     * @param strResourceURI
     *            the resource URI as string
     * @param strURIPrefix
     *            a prefix to add to the URI if it is not absolute
     * @return the URI or <code>null</code> if it cannot be parsed
     */
    private URI getURI( ServletContext servletContext, String strResourceURI, String strURIPrefix )
    {
        try
        {
            URI resourceURI = new URI( strResourceURI );
            if ( !resourceURI.isAbsolute( ) && resourceURI.getHost( ) == null )
            {
                if ( strURIPrefix != null )
                {
                    resourceURI = new URI( strURIPrefix + strResourceURI );
                }
                resourceURI = addHashToUri( servletContext, resourceURI, strResourceURI );
            }
            return resourceURI;
        }
        catch( URISyntaxException e )
        {
            LOGGER.error( "Invalid cssStyleSheetURI : {}", strResourceURI, e );
            return null;
        }
    }

    private URI addHashToUri( ServletContext servletContext, URI resourceURI, String strResourceURI ) throws URISyntaxException
    {
        try ( InputStream inputStream = servletContext.getResourceAsStream( resourceURI.getPath( ) ) )
        {
            if ( inputStream != null )
            {
                String hash = CryptoService.digest( inputStream, ALGORITHM );
                if ( hash != null )
                {
                    char separator = '?';
                    if ( resourceURI.getQuery( ) != null )
                    {
                        separator = '&';
                    }
                    resourceURI = new URI( resourceURI.toString( ) + separator + "lutece_h=" + hash );
                }
            }
        }
        catch( IOException e )
        {
            LOGGER.error( "Error while closing stream for {}", strResourceURI, e );
        }
        return resourceURI;
    }

    /**
     * Returns the page part of the links cache key. The page changes the links only when it is the id of an XPage of an installed plugin: any other value
     * gives the links of no page, so it shares their cache entry instead of adding one per value.
     * 
     * @param strPage
     *            the page parameter of the request
     * @param installedPlugins
     *            the installed plugins
     * @return the page, or <code>null</code> when it is not the id of an XPage of an installed plugin
     */
    String getCacheKeyPage( String strPage, List<Plugin> installedPlugins )
    {
        return installedPlugins.stream( ).anyMatch( plugin -> isPluginXPage( strPage, plugin ) ) ? strPage : null;
    }

    /**
     * Returns the locale part of the links cache key: the available locale of the same language as the request locale, or the default locale. The request
     * locale comes from the client, so it is never used as is in the key.
     * 
     * @param locale
     *            the request locale
     * @return an available locale
     */
    Locale getCacheKeyLocale( Locale locale )
    {
        if ( locale != null )
        {
            for ( Locale availableLocale : I18nService.getAdminAvailableLocales( ) )
            {
                if ( availableLocale.getLanguage( ).equals( locale.getLanguage( ) ) )
                {
                    return availableLocale;
                }
            }
        }

        return I18nService.getDefaultLocale( );
    }

    /**
     * Check if the page is a valid plugin's page
     * 
     * @param strPage
     *            The page
     * @param plugin
     *            The plugin
     * @return true if valid otherwise false
     */
    private boolean isPluginXPage( String strPage, Plugin plugin )
    {
        if ( ( strPage != null ) )
        {
            for ( XPageApplicationEntry app : plugin.getApplications( ) )
            {
                if ( strPage.equals( app.getId( ) ) )
                {
                    return true;
                }
            }
        }

        return false;
    }
}
