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
package fr.paris.lutece.portal.service.cache;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.portal.service.page.PageEvent;
import fr.paris.lutece.portal.web.constants.Parameters;

/**
 * XPage path cache service
 */
@ApplicationScoped
public class PathCacheService extends AbstractCacheableService<String,String>
{
	/** Bean name */
    private String BEAN_NAME = "pathCacheService";
    
    @PostConstruct
    public void init( )
    {
        initCache( BEAN_NAME, String.class, String.class );
    }
    
    @Override
    public String getName( )
    {
        return BEAN_NAME;
    }

    public String getKey( String strXPageName, int nMode, HttpServletRequest request )
    {
        return getKey( strXPageName, nMode, null, request );
    }

    public String getKey( String strXPageName, int nMode, String strTitlesUrls, HttpServletRequest request )
    {
        if ( !isCacheEnable( ) )
        {
            return null;
        }
        StringBuilder builder = new StringBuilder( );
        builder.append( "[XPageName:" ).append( strXPageName ).append( ']' );
        builder.append( "[mode:" ).append( nMode ).append( ']' );
        if ( strTitlesUrls != null )
        {
            builder.append( "[titleUrls:" ).append( strTitlesUrls ).append( ']' );
        }
        if ( request != null )
        {
            builder.append( "[locale:" ).append( request.getLocale( ) ).append( ']' );
            // The key holds the page whose path is rendered, as PortalService.getXPagePathContent finds it, never the raw values of the
            // request: each distinct value would add an entry (0005, unknown ids, any text)
            builder.append( "[path_page:" ).append( getPathPageKey( request ) ).append( ']' );
        }
        return builder.toString( );
    }
    /**
     * Gives the page whose path an XPage renders: the page_id parameter when it is a number (the page, or "unknown"), otherwise the page of
     * the portlet_id parameter when it is a number (its page, or "unknown"), otherwise none
     *
     * @param request
     *            the request
     * @return the part of the key
     */
    private static String getPathPageKey( HttpServletRequest request )
    {
        String strPageId = request.getParameter( Parameters.PAGE_ID );

        if ( StringUtils.isNotBlank( strPageId ) && StringUtils.isNumeric( strPageId ) )
        {
            int nPageId = org.apache.commons.lang3.math.NumberUtils.toInt( strPageId, -1 );
            return ( nPageId >= 0 && fr.paris.lutece.portal.business.page.PageHome.checkPageExist( nPageId ) ) ? String.valueOf( nPageId ) : "unknown";
        }

        String strPortletId = request.getParameter( Parameters.PORTLET_ID );

        if ( StringUtils.isNotBlank( strPortletId ) && StringUtils.isNumeric( strPortletId ) )
        {
            int nPortletId = org.apache.commons.lang3.math.NumberUtils.toInt( strPortletId, -1 );
            fr.paris.lutece.portal.business.portlet.Portlet portlet = ( nPortletId >= 0 )
                    ? fr.paris.lutece.portal.business.portlet.PortletHome.findByPrimaryKey( nPortletId )
                    : null;
            return ( portlet != null ) ? String.valueOf( portlet.getPageId( ) ) : "unknown";
        }

        return "none";
    }

    /**
     * Process a page event
     *
     * @param event
     *            The event to process
     */
    public void processPageEvent( @Observes PageEvent event )
    {
    	// some cached paths might contain page info that need invalidation, but not for
        // a page which was just created; reset whatever the status of the cache on this instance
    	if ( event.getEventType( ) != PageEvent.PAGE_CREATED )
        {
    	  resetCache( );
        }
    }
    
    /**
     * This method observes the initialization of the {@link ApplicationScoped} context.
     * It ensures that this CDI beans are instantiated at the application startup.
     *
     * <p>This method is triggered automatically by CDI when the {@link ApplicationScoped} context is initialized,
     * which typically occurs during the startup of the application server.</p>
     *
     * @param context the {@link ServletContext} that is initialized. This parameter is observed
     *                and injected automatically by CDI when the {@link ApplicationScoped} context is initialized.
     */
    public void initializedService(@Observes @Initialized(ApplicationScoped.class) ServletContext context) {
        // This method is intentionally left empty to trigger CDI bean instantiation
    }
}
