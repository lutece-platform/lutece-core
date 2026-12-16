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
package fr.paris.lutece.portal.service.securityheader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.plugin.PluginService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

/**
 * Collects the Content-Security-Policy sources declared by the plugins ({@link IContentSecurityPolicySourceProvider}) and keeps the
 * refusals of the administrator.
 */
@ApplicationScoped
public class ContentSecurityPolicySourceService
{
    /** Prefix of the datastore keys that hold the refusal of the sources of a plugin by the administrator */
    public static final String DATASTORE_KEY_REFUSED_PREFIX = "core.securityheader.csp.sources.refused.";

    private static final Logger LOGGER = LogManager.getLogger( "lutece.securityHeader" );

    @Inject
    private Instance<IContentSecurityPolicySourceProvider> _providers;

    // The providers are CDI beans of the deployed plugins: they are read and validated once
    private volatile List<ContentSecurityPolicySource> _listDeclaredSources;

    /**
     * Returns the valid sources declared by the providers, whatever the state of their plugin
     *
     * @return the sources, in the order of the providers
     */
    public List<ContentSecurityPolicySource> getDeclaredSources( )
    {
        List<ContentSecurityPolicySource> listSources = _listDeclaredSources;
        if ( listSources == null )
        {
            listSources = Collections.unmodifiableList( collect( _providers ) );
            _listDeclaredSources = listSources;
        }
        return listSources;
    }

    /**
     * Returns the sources to merge into the policies: those of the plugins installed and enabled, not refused by the administrator
     *
     * @return the active sources
     */
    public List<ContentSecurityPolicySource> getActiveSources( )
    {
        return ContentSecurityPolicyMerger.filterActive( getDeclaredSources( ), PluginService::isPluginEnable, this::isRefused );
    }

    /**
     * Tells whether the administrator refused the sources of a plugin
     *
     * @param strPluginName
     *            the plugin name
     * @return true if refused
     */
    public boolean isRefused( String strPluginName )
    {
        return DatastoreService.VALUE_TRUE.equals( DatastoreService.getInstanceDataValue( DATASTORE_KEY_REFUSED_PREFIX + strPluginName, DatastoreService.VALUE_FALSE ) );
    }

    /**
     * Refuses or allows again the sources of a plugin. The caller rebuilds the security headers.
     *
     * @param strPluginName
     *            the plugin name
     * @param bRefused
     *            true to refuse, false to allow
     */
    void setRefused( String strPluginName, boolean bRefused )
    {
        if ( bRefused )
        {
            DatastoreService.setInstanceDataValue( DATASTORE_KEY_REFUSED_PREFIX + strPluginName, DatastoreService.VALUE_TRUE );
        }
        else
        {
            DatastoreService.removeInstanceData( DATASTORE_KEY_REFUSED_PREFIX + strPluginName );
        }
    }

    /**
     * Tells whether a plugin declares sources
     *
     * @param strPluginName
     *            the plugin name
     * @return true if at least one valid source of the plugin is declared
     */
    public boolean isDeclaringPlugin( String strPluginName )
    {
        return getDeclaredSources( ).stream( ).anyMatch( source -> source.getPluginName( ).equals( strPluginName ) );
    }

    /**
     * Reads and validates the sources of the providers. A refused source, or a provider that fails, is logged as an error and left out.
     *
     * @param providers
     *            the providers
     * @return the valid sources
     */
    static List<ContentSecurityPolicySource> collect( Iterable<? extends IContentSecurityPolicySourceProvider> providers )
    {
        List<ContentSecurityPolicySource> listSources = new ArrayList<>( );
        for ( IContentSecurityPolicySourceProvider provider : providers )
        {
            try
            {
                collect( provider, listSources );
            }
            catch( RuntimeException e )
            {
                LOGGER.error( "The Content-Security-Policy sources of the provider {} could not be read", provider.getClass( ).getName( ), e );
            }
        }
        return listSources;
    }

    /**
     * Reads and validates the sources of a provider
     *
     * @param provider
     *            the provider
     * @param listSources
     *            the list the valid sources are added to
     */
    private static void collect( IContentSecurityPolicySourceProvider provider, List<ContentSecurityPolicySource> listSources )
    {
        String strPluginName = provider.getPluginName( );
        Map<String, List<String>> mapSources = provider.getSources( );
        if ( strPluginName == null || strPluginName.isBlank( ) )
        {
            LOGGER.error( "Content-Security-Policy sources of {} refused: no plugin name", provider.getClass( ).getName( ) );
            return;
        }
        if ( mapSources == null )
        {
            return;
        }
        for ( Map.Entry<String, List<String>> entry : mapSources.entrySet( ) )
        {
            String strDirective = ContentSecurityPolicyMerger.normalizeDirective( entry.getKey( ) );
            List<String> listValues = ( entry.getValue( ) == null ) ? List.of( ) : entry.getValue( );
            for ( String strSource : listValues )
            {
                String strRefusal = ContentSecurityPolicyMerger.validate( strDirective, strSource );
                if ( strRefusal != null )
                {
                    LOGGER.error( "Content-Security-Policy source refused for the plugin {}: {} {} ({})", strPluginName, entry.getKey( ), strSource, strRefusal );
                }
                else if ( listSources.stream( ).noneMatch( source -> source.getPluginName( ).equals( strPluginName )
                        && source.getDirective( ).equals( strDirective ) && source.getSource( ).equalsIgnoreCase( strSource ) ) )
                {
                    listSources.add( new ContentSecurityPolicySource( strPluginName, strDirective, strSource ) );
                }
            }
        }
    }
}
