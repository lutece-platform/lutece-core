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
package fr.paris.lutece.portal.business.portlet;

import fr.paris.lutece.portal.service.message.SiteMessageException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.xml.XmlUtil;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import fr.paris.lutece.portal.service.security.SecurityService;
import fr.paris.lutece.portal.business.page.PageHome;
import fr.paris.lutece.portal.business.page.Page;

/**
 * This class represents business objects AliasPortlet
 */
public class AliasPortlet extends Portlet
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // the aliases already logged as showing nothing (one line per alias)
    private static final java.util.Set<Integer> LOGGED_HIDDEN_ALIASES = java.util.concurrent.ConcurrentHashMap.newKeySet( );

    // ///////////////////////////////////////////////////////////////////////////////
    // Constants
    private int _nAliasId;

    /**
     * Sets the identifier of the portlet type to the value specified in the AliasPortletHome class
     */
    public AliasPortlet( )
    {
        setPortletTypeId( AliasPortletHome.getInstance( ).getPortletTypeId( ) );
    }

    /**
     * Sets the alias identifier of the portlet with the specified int value
     *
     * @param nAliasId
     *            the Alias identifier
     */
    public void setAliasId( int nAliasId )
    {
        _nAliasId = nAliasId;
    }

    /**
     * Returns the alias identifier of the portlet
     *
     * @return the Alias identifier
     */
    public int getAliasId( )
    {
        return _nAliasId;
    }

    /**
     * {@inheritDoc}
     */
    /**
     * Finds the portlet this alias shows: the alias of an alias is followed. An alias whose chain comes back to a portlet already met, or ends
     * on a missing portlet, shows nothing
     *
     * @return the portlet shown, or null if there is none
     */
    private Portlet getTargetPortlet( )
    {
        Set<Integer> setVisited = new HashSet<>( );
        setVisited.add( getId( ) );

        Portlet portlet = PortletHome.findByPrimaryKey( getAliasId( ) );

        while ( portlet instanceof AliasPortlet )
        {
            if ( !setVisited.add( portlet.getId( ) ) )
            {
                LOGGER.error( "The alias portlet {} is in a loop of aliases", getId( ) );
                return null;
            }
            portlet = PortletHome.findByPrimaryKey( ( (AliasPortlet) portlet ).getAliasId( ) );
        }

        if ( ( portlet == null ) || !setVisited.add( portlet.getId( ) ) )
        {
            LOGGER.error( "The alias portlet {} shows no portlet", getId( ) );
            return null;
        }

        return portlet;
    }

    @Override
    public boolean isContentGeneratedByXmlAndXsl( )
    {
        Portlet portletParent = getTargetPortlet( );
        return ( portletParent != null ) && portletParent.isContentGeneratedByXmlAndXsl( );
    }

    /**
     * Returns the html content code of the Alias portlet
     *
     * @param request
     *            The HTTP servlet request
     * @return the Html content code of the Alias portlet content
     */
    /**
     * Gives the target of the alias when the visitor may see it: the target is published, accepts aliases, and its role and the role of its
     * page are satisfied by the visitor. An alias never shows more than its target would show.
     *
     * @param request
     *            the HTTP request, may be null (indexing)
     * @return the target, or null if the alias shows nothing
     */
    private Portlet getVisibleTarget( HttpServletRequest request )
    {
        Portlet portlet = getTargetPortlet( );

        if ( portlet == null )
        {
            return null;
        }

        if ( ( portlet.getStatus( ) != Portlet.STATUS_PUBLISHED ) || ( portlet.getAcceptAlias( ) != 1 ) )
        {
            // logged once per alias, so that an alias no longer shown is visible to the administrators
            if ( LOGGED_HIDDEN_ALIASES.add( getId( ) ) )
            {
                LOGGER.info( "The alias portlet {} shows nothing: its target {} is unpublished or does not accept aliases", getId( ), portlet.getId( ) );
            }

            return null;
        }

        Page page = PageHome.getPage( portlet.getPageId( ) );

        if ( !isVisitorInRole( request, portlet.getRole( ) ) || ( ( page != null ) && !isVisitorInRole( request, page.getRole( ) ) ) )
        {
            return null;
        }

        return portlet;
    }

    /**
     * Tells whether the visitor satisfies a role, as the portal does for the portlets and the pages
     *
     * @param request
     *            the HTTP request, may be null
     * @param strRole
     *            the role
     * @return true if no role is required, if the front office authentication is off, or if the visitor has the role
     */
    private static boolean isVisitorInRole( HttpServletRequest request, String strRole )
    {
        return ( strRole == null ) || Page.ROLE_NONE.equals( strRole ) || !SecurityService.isAuthenticationEnable( )
                || ( ( request != null ) && SecurityService.getInstance( ).isUserInRole( request, strRole ) );
    }

    /**
     * The content of an alias depends on the roles of the visitor when its target or the page of its target requires a role: it is then not put in a
     * cache shared between connected users, whatever the cache key service of the site.
     *
     * @return false if the target or its page requires a role
     */
    @Override
    public boolean canBeCachedForConnectedUsers( )
    {
        Portlet portlet = getTargetPortlet( );

        if ( portlet == null )
        {
            return true;
        }

        Page page = PageHome.getPage( portlet.getPageId( ) );

        return isRoleNone( portlet.getRole( ) ) && ( ( page == null ) || isRoleNone( page.getRole( ) ) ) && portlet.canBeCachedForConnectedUsers( );
    }

    /**
     * An alias is cached for the anonymous visitors only when its target is: a content its target declares not shareable (bound to the
     * session) is not shared through an alias.
     *
     * @return the answer of the target, true without target
     */
    @Override
    public boolean canBeCachedForAnonymousUsers( )
    {
        Portlet portlet = getTargetPortlet( );

        return ( portlet == null ) || portlet.canBeCachedForAnonymousUsers( );
    }

    private static boolean isRoleNone( String strRole )
    {
        return ( strRole == null ) || Page.ROLE_NONE.equals( strRole );
    }

    @Override
    public String getHtmlContent( HttpServletRequest request )
    {
        Portlet portlet = getVisibleTarget( request );
        if ( portlet == null )
        {
            return StringUtils.EMPTY;
        }
        if(this.getDisplayPortletTitle() == 1){
            portlet.setName(StringUtils.EMPTY);
        }
        return portlet.getHtmlContent( request );
    }

    /**
     * Returns the Xml code of the Alias portlet without XML heading
     *
     * @param request
     *            The HTTP servlet request
     * @return the Xml code of the Alias portlet content
     * @throws SiteMessageException
     *             occurs when a site message need to be displayed
     */
    public String getXml( HttpServletRequest request ) throws SiteMessageException
    {
        // gets the portlet parent, when the visitor may see it
        Portlet portlet = getVisibleTarget( request );
        StringBuffer buffXml = new StringBuffer( );

        if ( portlet == null )
        {
            XmlUtil.beginElement( buffXml, TAG_PORTLET );
            XmlUtil.addElement( buffXml, TAG_PORTLET_NAME, getName( ) );
            XmlUtil.endElement( buffXml, TAG_PORTLET );

            return buffXml.toString( );
        }

        String strXmlAlias = portlet.getXml( request );
        String strTagPortletName = "</" + TAG_PORTLET_NAME + ">";
        int indexDeb = strXmlAlias.indexOf( strTagPortletName );
        int indexFin = strXmlAlias.indexOf( "</" + TAG_PORTLET + ">" );
        strXmlAlias = strXmlAlias.substring( indexDeb + strTagPortletName.length( ), indexFin );

        XmlUtil.beginElement( buffXml, TAG_PORTLET );
        XmlUtil.addElement( buffXml, TAG_PORTLET_NAME, getName( ) );
        buffXml.append( strXmlAlias );
        XmlUtil.endElement( buffXml, TAG_PORTLET );

        return buffXml.toString( );
    }

    /**
     * Returns the Xml code of the Alias portlet with XML heading
     *
     * @param request
     *            The HTTP Servlet request
     * @return the Xml code of the Alias portlet
     * @throws SiteMessageException
     *             occurs when a site message need to be displayed
     */
    public String getXmlDocument( HttpServletRequest request ) throws SiteMessageException
    {
        return XmlUtil.getXmlHeader( ) + getXml( request );
    }

    /**
     * Gets the XSl parameters of the alias portlet and returns them in form of a dictionnary
     *
     * @return the Xsl params
     */
    @Override
    public Map<String, String> getXslParams( )
    {

        // gets the portlet parent
        Portlet portlet = getTargetPortlet( );

        return ( portlet != null ) ? portlet.getXslParams( ) : new HashMap<>( );
    }

    /**
     * Updates the current instance of the AliasPortlet object
     */
    public void update( )
    {
        AliasPortletHome.getInstance( ).update( this );
    }

    /**
     * Removes the current instance of the AliasPortlet object
     */
    public void remove( )
    {
        AliasPortletHome.getInstance( ).remove( this );
    }

}
