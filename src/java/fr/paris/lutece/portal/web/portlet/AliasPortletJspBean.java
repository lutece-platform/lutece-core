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
package fr.paris.lutece.portal.web.portlet;

import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.business.portlet.AliasPortlet;
import fr.paris.lutece.portal.business.portlet.AliasPortletHome;
import fr.paris.lutece.portal.business.portlet.Portlet;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.HtmlTemplate;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.portal.service.portlet.PortletResourceIdService;

/**
 * This class provides the user interface to manage Alias Portlet
 */
@RequestScoped
@Named
public class AliasPortletJspBean extends PortletJspBean
{
    // //////////////////////////////////////////////////////////////////////////
    // Constants

    // Right
    public static final String RIGHT_MANAGE_ADMIN_SITE = "CORE_ADMIN_SITE";
    private static final long serialVersionUID = 1894295808070813451L;
    private static final String PARAM_PORTLET_NAME = "portlet_name";
    private static final String PARAM_ORDER = "order";
    private static final String PARAM_COLUMN = "column";
    private static final String PARAM_ALIAS_ID = "alias_id";
    private static final String PARAM_ACCEPT_ALIAS = "accept_alias";
    private static final String MARK_ALIAS_PORTLETS_LIST = "alias_portlets_list";
    private static final String MARK_ALIAS_PORTLET = "alias_portlet";
    private static final String LABEL_ALIAS_PORTLET_NAME = "portal.site.portlet_alias.portlet.name.label";
    
    private static final String JSP_ADMIN_SITE = "AdminSite.jsp";
    private static final String JSP_PATH = "jsp/admin/site/";

    /**
     * Process portlet's creation
     *
     * @param request
     *            The Http request
     * @return The management url
     */
    @Override
    public String doCreate( HttpServletRequest request )
    {
        AliasPortlet aliasPortlet = new AliasPortlet( );
        String strAliasId = request.getParameter( PARAM_ALIAS_ID );

        // if no portlet has the accept alias field true
        if ( strAliasId == null )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_STOP );
        }

        // Gets the parameters of the alias portlet posted in the request
        String strName = request.getParameter( PARAM_PORTLET_NAME );

        // mandatory field
        if ( ( strName == null ) || strName.trim( ).equals( "" ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_STOP );
        }

        String strOrder = request.getParameter( PARAM_ORDER );
        int nOrder = Integer.parseInt( strOrder );
        String strColumn = request.getParameter( PARAM_COLUMN );
        int nColumn = Integer.parseInt( strColumn );
        String strAcceptAlias = request.getParameter( PARAM_ACCEPT_ALIAS );
        int nAcceptAlias = Integer.parseInt( strAcceptAlias );
        aliasPortlet.setName( strName );
        aliasPortlet.setOrder( nOrder );
        aliasPortlet.setColumn( nColumn );
        aliasPortlet.setAcceptAlias( nAcceptAlias );

        String strDisplayPortletTitle = request.getParameter(Parameters.DISPLAY_PORTLET_TITLE);
        int nDisplayPortletTitle= Integer.parseInt( strDisplayPortletTitle );
        aliasPortlet.setDisplayPortletTitle(nDisplayPortletTitle);

        int nPageId = getPostedPageId( request );

        if ( nPageId < 0 )
        {
            return getInvalidPageIdMessageUrl( request );
        }

        int nAliasId = Integer.parseInt( strAliasId );
        aliasPortlet.setPageId( nPageId );
        aliasPortlet.setAliasId( nAliasId );
        aliasPortlet.setRole( StringUtils.defaultIfBlank( request.getParameter( Parameters.ROLE ), Page.ROLE_NONE ) );
        aliasPortlet.setDeviceDisplayFlags( getDeviceDisplayFlags( request ) );

        // gets the style of the parent portlet
        Portlet portlet = PortletHome.findByPrimaryKey( nAliasId );

        if ( portlet == null )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH + JSP_ADMIN_SITE, AdminMessage.TYPE_STOP );
        }

        aliasPortlet.setStyleId( portlet.getStyleId( ) );

        // the target must accept aliases (the form offers only those)
        if ( portlet.getAcceptAlias( ) != 1 )
        {
            return AdminMessageService.getMessageUrl( request, Messages.USER_ACCESS_DENIED, JSP_PATH + JSP_ADMIN_SITE, AdminMessage.TYPE_STOP );
        }

        // the permission to create an alias portlet, on a page in the perimeter of the user, showing a portlet of a page in his perimeter
        String strDenied = checkPortletPermission( request, aliasPortlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_CREATE, nPageId,
                portlet.getPageId( ) );

        if ( strDenied != null )
        {
            return strDenied;
        }

        // The common form carries the token of the creation: checked last, so that a form sent back after an error can be sent again
        String strTokenError = checkPortletToken( request, aliasPortlet );

        if ( strTokenError != null )
        {
            return strTokenError;
        }

        // creates the alias portlet
        AliasPortletHome.getInstance( ).create( aliasPortlet );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_CREATE, "lutece.admin.createAliasPortlet", Map.of( "id_portlet", aliasPortlet.getId( ), "id_page", nPageId, "id_target", nAliasId ) );

        // Displays the page with the new portlet
        return getPageUrl( nPageId );
    }

    /**
     * Process portlet's modification
     *
     * @param request
     *            The http request
     * @return Management's Url
     */
    @Override
    public String doModify( HttpServletRequest request )
    {
        // recovers portlet attributes
        String strPortletId = request.getParameter( PARAMETER_PORTLET_ID );
        int nPortletId = Integer.parseInt( strPortletId );
        AliasPortlet portlet = (AliasPortlet) PortletHome.findByPrimaryKey( nPortletId );

        // Gets the parameters of the alias portlet posted in the request
        String strName = request.getParameter( PARAM_PORTLET_NAME );
        String strOrder = request.getParameter( PARAM_ORDER );
        int nOrder = Integer.parseInt( strOrder );
        String strColumn = request.getParameter( PARAM_COLUMN );
        int nColumn = Integer.parseInt( strColumn );

        // mandatory field
        if ( ( strName == null ) || strName.trim( ).equals( "" ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_STOP );
        }

        portlet.setName( strName );
        portlet.setOrder( nOrder );
        portlet.setColumn( nColumn );

        String strIdAlias = request.getParameter( PARAM_ALIAS_ID );
        int nIdAlias = Integer.parseInt( strIdAlias );
        portlet.setAliasId( nIdAlias );

        String strDisplayPortletTitle = request.getParameter(Parameters.DISPLAY_PORTLET_TITLE);
        int nDisplayPortletTitle= Integer.parseInt( strDisplayPortletTitle );
        portlet.setDisplayPortletTitle(nDisplayPortletTitle);


        int nPageId = getPostedPageId( request );

        if ( nPageId < 0 )
        {
            return getInvalidPageIdMessageUrl( request );
        }

        Portlet rub = PortletHome.findByPrimaryKey( nIdAlias );

        if ( rub == null )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH + JSP_ADMIN_SITE, AdminMessage.TYPE_STOP );
        }

        // the target must accept aliases (the form offers only those)
        if ( rub.getAcceptAlias( ) != 1 )
        {
            return AdminMessageService.getMessageUrl( request, Messages.USER_ACCESS_DENIED, JSP_PATH + JSP_ADMIN_SITE, AdminMessage.TYPE_STOP );
        }

        // the permission to manage the alias portlet, on its current page and on the page posted, both in the perimeter of the user, and the
        // page of its target in his perimeter too
        String strDenied = checkPortletPermission( request, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE, portlet.getPageId( ),
                nPageId, rub.getPageId( ) );

        if ( strDenied != null )
        {
            return strDenied;
        }

        // The common form carries the token of the modification: checked last, so that a form sent back after an error can be sent again
        String strTokenError = checkPortletToken( request, portlet );

        if ( strTokenError != null )
        {
            return strTokenError;
        }

        portlet.setStyleId( rub.getStyleId( ) );
        // The page, the role and the devices of the common form
        portlet.setPageId( nPageId );
        portlet.setRole( StringUtils.defaultIfBlank( request.getParameter( Parameters.ROLE ), portlet.getRole( ) ) );
        portlet.setDeviceDisplayFlags( getDeviceDisplayFlags( request ) );

        // updates the portlet
        portlet.update( );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "lutece.admin.modifyAliasPortlet", Map.of( "id_portlet", nPortletId, "id_page", nPageId, "id_target", nIdAlias ) );

        // Displays the page with the portlet updated
        return getPageUrl( portlet.getPageId( ) );
    }

    /**
     * Returns the Alias portlet creation form
     *
     * @param request
     *            The http request
     * @return The HTML form
     */
    @Override
    public String getCreate( HttpServletRequest request )
    {
        String strIdPage = request.getParameter( PARAMETER_PAGE_ID );
        String strIdPortletType = request.getParameter( PARAMETER_PORTLET_TYPE_ID );
        Map<String, Object> model = new HashMap<>( );
        model.put( MARK_ALIAS_PORTLETS_LIST, buildAliasPortletList( ) );

        HtmlTemplate template = getCreateTemplate( strIdPage, strIdPortletType, model );

        return template.getHtml( );
    }

    /**
     * Returns the Alias portlet modification form
     *
     * @param request
     *            The Http request
     * @return The HTML form, or a message telling that no alias portlet has this id
     */
    @Override
    public String getModify( HttpServletRequest request )
    {
        String strIdPortlet = request.getParameter( PARAMETER_PORTLET_ID );
        Portlet portlet = PortletHome.findByPrimaryKey( NumberUtils.toInt( strIdPortlet, -1 ) );
        Map<String, Object> model = new HashMap<>( );

        if ( !( portlet instanceof AliasPortlet aliasPortlet ) )
        {
            // No alias portlet has this id: the page tells it instead of the form
            return getModifyTemplate( null, model ).getHtml( );
        }

        model.put( MARK_ALIAS_PORTLETS_LIST, buildAliasPortletList( ) );
        model.put( MARK_ALIAS_PORTLET, aliasPortlet.getAliasId( ) );

        HtmlTemplate template = getModifyTemplate( portlet, model );

        return template.getHtml( );
    }

    /**
     * Returns the Reference List of Portlets accepting Alias.
     *
     * @return The Reference List
     */
    private ReferenceList buildAliasPortletList( )
    {

        ReferenceList refList = new ReferenceList( );

        for ( Portlet portlet : AliasPortletHome.getAcceptAliasPortletList( ) )
        {
            refList.addItem( portlet.getId( ), I18nService.getLocalizedString( LABEL_ALIAS_PORTLET_NAME, new String [ ] {
                    String.valueOf( portlet.getPageId( ) ), portlet.getName( )
            }, getLocale( ) ) );
        }
        return refList;
    }
}
