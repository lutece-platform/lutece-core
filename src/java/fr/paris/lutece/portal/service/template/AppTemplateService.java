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
package fr.paris.lutece.portal.service.template;

import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.editor.RichTextContentMethod;
import fr.paris.lutece.portal.service.html.SafeSvgMethod;
import fr.paris.lutece.portal.service.editor.RichTextEditorBackOfficeMethod;
import fr.paris.lutece.portal.service.editor.RichTextEditorFrontOfficeMethod;
import fr.paris.lutece.portal.service.editor.RichTextEditorProfileMethod;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.i18n.I18nTemplateMethod;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.security.SecurityTokenHandler;
import fr.paris.lutece.portal.service.init.StartupLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.plugins.resource.loader.ResourceNotFoundException;
import fr.paris.lutece.util.html.HtmlTemplate;
import jakarta.servlet.ServletContext;

import java.util.Locale;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

/**
 * This Service is used to retreive HTML templates, stored as files in the WEB-INF/templates directory of the webapp, to build the user interface. It provides a
 * cache feature to prevent from loading file each time it is asked.
 */
public final class AppTemplateService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // Variables
    private static String _strTemplateDefaultPath;
    private static final String SHARED_VARIABLE_RICH_TEXT_EDITOR_BO = "richTextEditorBackOffice";
    private static final String SHARED_VARIABLE_RICH_TEXT = "richText";
    private static final String SHARED_VARIABLE_RICH_TEXT_EDITOR_FO = "richTextEditorFrontOffice";
    private static final String SHARED_VARIABLE_RICH_TEXT_EDITOR_PROFILE = "richTextEditorProfile";
    private static final String SHARED_VARIABLE_HTML_ATTRIBUTES = "htmlAttributes";
    private static final String PROPERTY_PARAMS_STRICT = "portal.template.params.strict";
    private static IFreeMarkerTemplateService _freeMarkerTemplateService;
    private static ServletContext _context;

    /**
     * Protected constructor
     */
    private AppTemplateService( )
    {
    }

    /**
     * Initializes the service with the templates's path
     * 
     * @param strTemplatePath
     *            The template path
     */
    public static void init( String strTemplatePath, final ServletContext context )
    {
    	_context= context;
        _strTemplateDefaultPath = strTemplatePath;
        getFreeMarkerTemplateService(  ).setSharedVariable( "i18n", new I18nTemplateMethod( ) );
        // Exposed as shared variables : the ?new built-in is disabled (deny-all class resolver)
        getFreeMarkerTemplateService(  ).setSharedVariable( SHARED_VARIABLE_RICH_TEXT_EDITOR_BO, new RichTextEditorBackOfficeMethod( ) );
        getFreeMarkerTemplateService(  ).setSharedVariable( SHARED_VARIABLE_RICH_TEXT_EDITOR_FO, new RichTextEditorFrontOfficeMethod( ) );
        getFreeMarkerTemplateService(  ).setSharedVariable( SHARED_VARIABLE_RICH_TEXT_EDITOR_PROFILE, new RichTextEditorProfileMethod( ) );
        getFreeMarkerTemplateService(  ).setSharedVariable( SHARED_VARIABLE_RICH_TEXT, new RichTextContentMethod( ) );
        getFreeMarkerTemplateService(  ).setSharedVariable( "safeSvg", new SafeSvgMethod( ) );
        getFreeMarkerTemplateService(  ).setSharedVariable( SHARED_VARIABLE_HTML_ATTRIBUTES,
                new HtmlAttributesMethod( AppPropertiesService.getPropertyBoolean( PROPERTY_PARAMS_STRICT, false ) ) );
    }

    /**
     * Tells whether a template exists at a path relative to the templates directory (WEB-INF/templates), wherever it is served from : the webapp or a
     * plugin jar. A path climbing out of the templates directory is never considered to exist.
     *
     * @param strTemplate
     *            the template path, relative to the templates directory (e.g. skin/plugins/html/portlet_html.html)
     * @return true when the template exists
     */
    public static boolean isTemplateExists( String strTemplate )
    {
        if ( StringUtils.isBlank( strTemplate ) || strTemplate.contains( ".." ) )
        {
            return false;
        }

        String strPath = StringUtils.appendIfMissing( _strTemplateDefaultPath, "/" ) + StringUtils.removeStart( strTemplate.trim( ), "/" );

        try
        {
            return AppPathService.getLuteceResource( strPath ) != null;
        }
        catch( ResourceNotFoundException e )
        {
            LOGGER.debug( "Template not found : {}", strPath, e );

            return false;
        }
    }

    /**
     * Initializes auto-includes and auto-imports for plugins.
     */
    public static void initMacros( )
    {
        // Drop any Configuration built before this point : auto-includes are only
        // copied into a Configuration when it is built, so a template processed
        // earlier in the startup sequence would leave a Configuration without the
        // plugin macros (cTpl & co) for the whole application lifetime
        resetConfiguration( );

        // register core (commons declared in core.xml)
        Plugin corePlugin = PluginService.getCore( );
        addPluginAutoIncludes( corePlugin );
        addPluginAutoImports( corePlugin );

        // register plugins
        for ( Plugin plugin : PluginService.getPluginList( ) )
        {
            addPluginAutoIncludes( plugin );
            addPluginAutoImports( plugin );
        }

        // activate current commons stored in the datastore
        CommonsService.activateCommons( CommonsService.getCurrentCommonsKey( ) );
    }

    /**
     * Adds the plugin auto-includes.
     *
     * @param plugin
     *            the plugin
     */
    private static void addPluginAutoIncludes( Plugin plugin )
    {
        for ( String strFileName : plugin.getFreeMarkerAutoIncludes( ) )
        {
            StartupLog.COMPONENTS.debug( "New freemarker autoinclude : {} from {}", strFileName, plugin.getName( ) );
            getFreeMarkerTemplateService( ).addPluginAutoInclude( strFileName );
        }
    }

    /**
     * Adds the plugin auto-imports.
     *
     * @param plugin
     *            the plugin
     */
    private static void addPluginAutoImports( Plugin plugin )
    {
        for ( Map.Entry<String, String> importEntry : plugin.getFreeMarkerAutoImports( ).entrySet( ) )
        {
            StartupLog.COMPONENTS.debug( "New freemarker autoimport : {} as {} from {}", importEntry.getValue( ), importEntry.getKey( ), plugin.getName( ) );
            getFreeMarkerTemplateService( ).addPluginAutoImport( importEntry.getKey( ), importEntry.getValue( ) );
        }
    }

    /**
     * Reset the cache
     */
    public static void resetCache( )
    {
        getFreeMarkerTemplateService( ).resetCache( );
        LOGGER.debug( "Freemarker Template service cache has been reset" );
    }

    /**
     * Resets the configuration cache
     */
    public static void resetConfiguration( )
    {
        getFreeMarkerTemplateService( ).resetConfiguration( );
        LOGGER.debug( "Freemarker Template service _mapConfigurations has been reset" );
    }

    /**
     * Returns a reference on a template object (load the template or get it from the cache if present.)
     *
     * @param strTemplate
     *            The name of the template
     * @return The template object.
     */
    public static HtmlTemplate getTemplate( String strTemplate )
    {
        return getTemplate( strTemplate, _strTemplateDefaultPath );
    }

    /**
     * Returns a reference on a template object (load the template or get it from the cache if present.)
     *
     * @param strTemplate
     *            The name of the template
     * @param strPath
     *            The specific path to load the template
     * @return The template object.
     * @since 1.3.1
     */
    public static HtmlTemplate getTemplate( String strTemplate, String strPath )
    {
        return getTemplate( strTemplate, strPath, null, null );
    }

    // //////////////////////////////////////////////////////////////////////////
    // v1.5

    /**
     * Returns a reference on a template object (load the template or get it from the cache if present.)
     *
     * @param strTemplate
     *            The name of the template
     * @param locale
     *            The current locale to localize the template
     * @return The template object.
     * @since 1.5
     */
    public static HtmlTemplate getTemplate( String strTemplate, Locale locale )
    {
        return getTemplate( strTemplate, _strTemplateDefaultPath, locale, null );
    }

    /**
     * Returns a reference on a template object (load the template or get it from the cache if present.)
     * 
     * @param strTemplate
     *            The name of the template
     * @param locale
     *            The current locale to localize the template
     * @param model
     *            the model to use for loading
     * @return The template object.
     * @since 1.5
     */
    public static HtmlTemplate getTemplate( String strTemplate, Locale locale, Object model )
    {
        HtmlTemplate template;

        // Load the template from the file
        template = getTemplate( strTemplate, _strTemplateDefaultPath, locale, model );

        return template;
    }

    /**
     * Returns a reference on a template object (load the template or get it from the cache if present.)
     *
     * @param strTemplate
     *            The name of the template
     * @param strPath
     *            The specific path to load the template
     * @param locale
     *            The current locale to localize the template
     * @param model
     *            the model to use for loading
     * @return The template object.
     * @since 1.5
     */
    public static HtmlTemplate getTemplate( String strTemplate, String strPath, Locale locale, Object model )
    {
        HtmlTemplate template;

        // Load the template from the file
        template = loadTemplate( strPath, strTemplate, locale, model );

        return template;
    }

    /**
     * Returns a reference on a template object  using the template data passed in parameter or getting from cache if present
     *
     *
     * @param strFreemarkerTemplateData
     *            The content of the template
     * @param locale
     *            The current {@link Locale} to localize the template
     * @param model
     *            The model
     * @return The template object
     * @since 1.5
     */
    public static HtmlTemplate getTemplateFromStringFtl( String strFreemarkerTemplateData, Locale locale, Object model )
    {
        HtmlTemplate template = getFreeMarkerTemplateService( ).loadTemplateFromStringFtl( strFreemarkerTemplateData, locale, model );

        if ( locale != null )
        {
            String strLocalized = I18nService.localize( template.getHtml( ), locale );
            template = new HtmlTemplate( strLocalized );
        }
        if ( null != model )
        {
            String strLocalized = SecurityTokenHandler.addSecurityToken( template.getHtml( ), model );
            template = new HtmlTemplate( strLocalized );
        }
        return template;
    }
    
    
    /**
     * Returns a reference on a template object using the template data passed in parameter or getting from cache if present
     *
     * @param strFreemarkerTemplateName The name of the template ( Must be a Fully qualified name for example skin.plugins.myplugin.manage_my_objects )
     * @param strFreemarkerTemplateData
     *            The content of the template
     * @param locale
     *            The current {@link Locale} to localize the template
     * @param model
     *            The model
     * @param bResetCache true if the template stored in cache must be updated by the content of the strFreemarkerTemplateDa            
     * @return The template object
     * @since 7.0.5
     */
    public static HtmlTemplate getTemplateFromStringFtl( String strFreemarkerTemplateName,String strFreemarkerTemplateData, Locale locale, Object model,boolean bResetCache )
    {
        HtmlTemplate template = getFreeMarkerTemplateService( ).loadTemplateFromStringFtl( strFreemarkerTemplateName,strFreemarkerTemplateData, locale, model,bResetCache );

        if ( locale != null )
        {
            String strLocalized = I18nService.localize( template.getHtml( ), locale );
            template = new HtmlTemplate( strLocalized );
        }
        if ( null != model )
        {
            String strLocalized = SecurityTokenHandler.addSecurityToken( template.getHtml( ), model );
            template = new HtmlTemplate( strLocalized );
        }
        return template;
    }

    /**
     * Load the template from the file
     * 
     * @param strTemplate
     *            The name of the template
     * @param strPath
     *            The specific path to load the template
     * @param locale
     *            The current locale to localize the template
     * @param model
     *            the model to use for loading
     * @return The loaded template
     */
    private static HtmlTemplate loadTemplate( String strPath, String strTemplate, Locale locale, Object model )
    {
        HtmlTemplate template;
        template = getFreeMarkerTemplateService( ).loadTemplate( strPath, strTemplate, locale, model );
        if ( locale != null )
        {
            String strLocalized = I18nService.localize( template.getHtml( ), locale );
            template = new HtmlTemplate( strLocalized );
        }
        if ( null != model )
        {
            String strLocalized = SecurityTokenHandler.addSecurityToken( template.getHtml( ), model );
            template = new HtmlTemplate( strLocalized );
        }

        template = new HtmlTemplate( DatastoreService.replaceKeys( template.getHtml( ) ) );

        return template;
    }

    /**
     * Get the instance of free marker template service
     * 
     * @return the instance of free marker template service
     */
    private static IFreeMarkerTemplateService getFreeMarkerTemplateService(  )
    {
        if ( _freeMarkerTemplateService == null )
        {
            _freeMarkerTemplateService = FreeMarkerTemplateService.getInstance( );
            _freeMarkerTemplateService.init( _strTemplateDefaultPath, _context );
        }

        return _freeMarkerTemplateService;
    }
}
