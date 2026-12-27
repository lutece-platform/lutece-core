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

import fr.paris.lutece.portal.business.template.AutoImport;
import fr.paris.lutece.portal.business.template.AutoInclude;
import fr.paris.lutece.portal.business.template.CommonsImport;
import fr.paris.lutece.portal.business.template.CommonsInclude;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.util.date.DateUtil;
import java.util.ArrayList;
import java.util.List;

import java.util.Locale;
import java.util.Map;

/**
 * Template service based on the Freemarker template engine
 */
public class FreeMarkerTemplateService extends AbstractFreeMarkerTemplateService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String PROPERTY_TEMPLATE_UPDATE_DELAY = "service.freemarker.templateUpdateDelay";
    private static final String PROPERTY_TEMPLATE_AUTO_ESCAPE = "service.freemarker.templateAutoEscape";
    private static final int TEMPLATE_UPDATE_DELAY = AppPropertiesService.getPropertyInt( PROPERTY_TEMPLATE_UPDATE_DELAY, 5 );
    private static FreeMarkerTemplateService _singleton;

    /**
     * Get the instance of the freemarker template service
     * 
     * @return the instance of the freemarker template service
     */
    public static synchronized FreeMarkerTemplateService getInstance( )
    {
        if ( _singleton == null )
        {
            FreeMarkerTemplateService service = new FreeMarkerTemplateService( );
            service.setTemplateUpdateDelay( TEMPLATE_UPDATE_DELAY );
            service.setTemplateAutoEscape( isAutoEscapeRequested( ) );
            _singleton = service;
        }

        return _singleton;
    }

    /**
     * HTML auto-escaping is always on: the templates of the core rely on it (they use ?no_esc, a parse error without
     * it) and no longer escape by hand. The former property is only read to warn an instance that still turns it off.
     *
     * @return always true
     */
    private static boolean isAutoEscapeRequested( )
    {
        if ( !AppPropertiesService.getPropertyBoolean( PROPERTY_TEMPLATE_AUTO_ESCAPE, true ) )
        {
            LOGGER.error( "{}=false is no longer supported and is ignored: FreeMarker HTML auto-escaping is always on", PROPERTY_TEMPLATE_AUTO_ESCAPE );
        }

        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getAbsolutePathFromRelativePath( String strPath )
    {
		return AppPathService.getAbsolutePathFromRelativePath( strPath );	
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDefaultPattern( Locale locale )
    {
        return DateUtil.getDefaultPattern( locale );
    }

    /**
     * Load the data of all the autoInclude objects and returns them as a list
     * 
     * @return the list which contains the data of all the autoInclude objects
     */
    public List<AutoInclude> getAutoIncludesList( )
    {
        CommonsInclude ciCurrent = CommonsService.getCurrentCommonsInclude( );
        List<AutoInclude> list = new ArrayList<>( );
        for ( String strAutoIncludePath : getAutoIncludes( ) )
        {
            AutoInclude include = new AutoInclude( strAutoIncludePath );
            for ( String strFile : ciCurrent.getFiles( ) )
            {
                if ( strFile.equals( include.getFilePath( ) ) )
                {
                    include.setOwner( ciCurrent.getName( ) );
                }
            }
            list.add( include );

        }
        return list;
    }

    /**
     * Load the data of all the autoImport objects and returns them as a list
     * 
     * @return the list which contains the data of all the autoImport objects
     */
    public List<AutoImport> getAutoImportsMap( )
    {
        CommonsImport ciCurrent = CommonsService.getCurrentCommonsImport( );
        List<AutoImport> list = new ArrayList<>( );
        
        Map<String,String> mapAutoImports = getAutoImports ( );
        
        for ( String autoImportkey : mapAutoImports.keySet ( ) )
        {
            AutoImport autoImport = new AutoImport( autoImportkey, mapAutoImports.get (  autoImportkey ) );
            for ( String strFileKey : ciCurrent.getMapFiles( ).keySet ( ) )
            {
                if ( ciCurrent.getMapFiles( ).get ( strFileKey ).equals( autoImport.getFilePath( ) ) )
                {
                    autoImport.setOwner( ciCurrent.getName( ) );
                }
            }
            list.add( autoImport );

        }
        return list;
    }
}
