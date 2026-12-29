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
package fr.paris.lutece.portal.web.admin;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.portal.business.portlet.Portlet;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.business.portlet.PortletType;
import fr.paris.lutece.portal.business.portlet.PortletTypeHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.message.MessageHtml;
import fr.paris.lutece.portal.service.portlet.PortletResourceIdService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.web.portlet.PortletJspBean;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.BeanUtils;
import fr.paris.lutece.portal.service.util.RemovalListenerService;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.util.url.UrlItem;

/**
 * This class provides the admin interface to manage administration of portlet on the pages
 */
@RequestScoped
@Named
public class AdminPagePortletJspBean extends AdminFeaturesPageJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog PORTLET_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final long serialVersionUID = -7578155683931873195L;
    // Right
    public static final String RIGHT_MANAGE_ADMIN_SITE = "CORE_ADMIN_SITE";
    private static final String PROPERTY_MESSAGE_WARNING_PORTLET_ALIAS = "portal.site.message.warningPortletAlias";
    private static final String PROPERTY_MESSAGE_CONFIRM_REMOVE_PORTLET = "portal.site.message.confirmRemovePortlet";
    private static final String MESSAGE_CANNOT_REMOVE_PORTLET = "portal.site.message.cannotRemovePortlet";
    private static final String MESSAGE_CANNOT_REMOVE_PORTLET_TITLE = "portal.site.message.cannotRemovePortlet.title";
    private static final String PROPERTY_MESSAGE_CONFIRM_MODIFY_STATUS = "portal.site.message.confirmModifyStatus";
    private static final String PORTLET_STATUS = "status";
    private static final String JSP_REMOVE_PORTLET = "jsp/admin/site/DoRemovePortlet.jsp";
    /** The action of the security token of a status change, from the toolbar of the preview or the switch of the portlet form */
    public static final String JSP_DO_MODIFY_STATUS = "jsp/admin/site/DoModifyPortletStatus.jsp";
    /** The action of the security token of a portlet move, from the toolbar of the preview, the preview or the portlets tab */
    public static final String JSP_DO_MODIFY_POSITION = "jsp/admin/site/DoModifyPortletPosition.jsp";
    private static final String JSP_ADMIN_SITE = "AdminSite.jsp";
    private static final String JSP_PATH = "jsp/admin/site/";
    // The page of the messages, as a path the jsp of jsp/admin/ forward to
    private static final String JSP_ADMIN_MESSAGE = "AdminMessage.jsp";
    @Inject 
    @Named(BeanUtils.BEAN_PORTLET_REMOVAL_SERVICE)
    private RemovalListenerService _removalListenerService;
    

    /**
     * Processes the modification of a portlet whose identifier is stored in the http request
     *
     * @param request
     *            The http request
     * @return The jsp url of the process result
     */
    /**
     * Registers the message of an invalid entry and gives the page that shows it, as a path the jsp forwards to
     *
     * @param request
     *            The http request
     * @param strEntry
     *            The invalid entry
     * @return The path of the message page
     */
    private String getInvalidEntryMessage( HttpServletRequest request, String strEntry )
    {
        AdminMessageService.getMessageUrl( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                StringUtils.defaultString( strEntry )
        }, JSP_PATH + JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );

        return JSP_ADMIN_MESSAGE;
    }

    public String doModifyPortlet( HttpServletRequest request )
    {
        String strUrl = null;
        String strPortletId = request.getParameter( Parameters.PORTLET_ID );

        int nPortletId = NumberUtils.toInt( strPortletId, -1 );
        Portlet portlet = ( nPortletId > 0 ) ? PortletHome.findByPrimaryKey( nPortletId ) : null;

        if ( portlet == null )
        {
            return getInvalidEntryMessage( request, strPortletId );
        }

        for ( PortletType portletType : PortletTypeHome.getPortletTypesList( getLocale( ) ) )
        {
            if ( portletType.getId( ).equals( portlet.getPortletTypeId( ) ) )
            {
                UrlItem url = new UrlItem( portletType.getUrlUpdate( ) );
                url.addParameter( Parameters.PORTLET_ID, nPortletId );
                strUrl = url.getUrl( );

                break;
            }
        }

        return strUrl;
    }

    /**
     * Redirects towards the url of the process creation of a portlet according to its type or null if the portlet type doesn't exist.
     *
     * @param request
     *            The http request
     * @return The jsp url of the portlet type process creation
     */
    public String doCreatePortlet( HttpServletRequest request )
    {
        String strUrl = null;
        String strPortletTypeId = request.getParameter( Parameters.PORTLET_TYPE_ID );

        for ( PortletType portletType : PortletTypeHome.getPortletTypesList( getLocale( ) ) )
        {
            if ( portletType.getId( ).equals( strPortletTypeId ) )
            {
                strUrl = portletType.getUrlCreation( );

                break;
            }
        }

        return ( strUrl != null ) ? strUrl : getInvalidEntryMessage( request, strPortletTypeId );
    }

    /**
     * Displays the confirm message for deleting the portlet
     *
     * @param request
     *            The http request
     * @return The confirm page
     * @throws AccessDeniedException
     *             if the user is not authorized to manage the portlet
     */
    public String getRemovePortlet( HttpServletRequest request ) throws AccessDeniedException
    {
        String strPortletId = request.getParameter( Parameters.PORTLET_ID );
        if ( !StringUtils.isNumeric( strPortletId ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_ERROR,
                    getAdminSiteUrl( request ) );
        }
        int nPortletId = Integer.parseInt( strPortletId );
        Portlet portlet = null;
        try
        {
            portlet = PortletHome.findByPrimaryKey( nPortletId );
        }
        catch( NullPointerException e )
        {
            PORTLET_ERRORS.warnWithoutException( "portlet", "The portlet " + nPortletId + " cannot be read: " + RepeatedErrorLog.describe( e ), e );
        }
        if ( portlet == null || portlet.getId( ) != nPortletId )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    nPortletId
            }, AdminMessage.TYPE_ERROR, getAdminSiteUrl( request ) );
        }
        User user = AdminUserService.getAdminUser( request );
        // the permission on the portlet type, and the page of the portlet in the perimeter of the user
        if ( !RBACService.isAuthorized( PortletType.RESOURCE_TYPE, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE, user )
                || !PortletJspBean.isPageInPerimeter( portlet.getPageId( ), (AdminUser) user ) )
        {
            throw new AccessDeniedException( getMessageErrorAuthorization( user, PortletResourceIdService.PERMISSION_MANAGE, nPortletId ) );
        }
        String strUrl = JSP_REMOVE_PORTLET;
        String strTarget = "_top";
        Map<String, Object> parameters = new HashMap<>( );
        parameters.put( Parameters.PORTLET_ID, strPortletId );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, getSecurityTokenService( ).getToken( request, JSP_REMOVE_PORTLET ) );

        if ( PortletHome.hasAlias( nPortletId ) )
        {
            return AdminMessageService.getMessageUrl( request, PROPERTY_MESSAGE_WARNING_PORTLET_ALIAS, new Object [ ] {
                    portlet.getName( )
            }, null, strUrl, strTarget, AdminMessage.TYPE_CONFIRMATION, parameters );
        }

        ArrayList<String> listErrors = new ArrayList<>( );
        Locale locale = AdminUserService.getLocale( request );
        if ( !_removalListenerService.checkForRemoval( strPortletId, listErrors, locale ) )
        {
            MessageHtml cause = AdminMessageService.getFormattedList( listErrors, locale );
            Object [ ] args = {
                    cause, portlet.getName( )
            };

            return AdminMessageService.getMessageUrl( request, MESSAGE_CANNOT_REMOVE_PORTLET, args, MESSAGE_CANNOT_REMOVE_PORTLET_TITLE, strUrl, strTarget,
                    AdminMessage.TYPE_STOP, parameters );
        }

        return AdminMessageService.getMessageUrl( request, PROPERTY_MESSAGE_CONFIRM_REMOVE_PORTLET, new Object [ ] {
                portlet.getName( )
        }, null, strUrl, strTarget, AdminMessage.TYPE_CONFIRMATION, parameters );
    }

    /**
     * Processes the removal of the portlet
     *
     * @param request
     *            The http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             if the user is not authorized to manage the portlet
     */
    public String doRemovePortlet( HttpServletRequest request ) throws AccessDeniedException
    {
        String strPortletId = request.getParameter( Parameters.PORTLET_ID );
        if ( !StringUtils.isNumeric( strPortletId ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );
        }
        int nPortletId = Integer.parseInt( strPortletId );
        Portlet portlet = null;
        try
        {
            portlet = PortletHome.findByPrimaryKey( nPortletId );
        }
        catch( NullPointerException e )
        {
            PORTLET_ERRORS.warnWithoutException( "portlet", "The portlet " + nPortletId + " cannot be read: " + RepeatedErrorLog.describe( e ), e );
        }
        if ( portlet == null || portlet.getId( ) != nPortletId )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    nPortletId
            }, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );
        }
        if ( !getSecurityTokenService( ).validate( request, JSP_REMOVE_PORTLET ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        User user = AdminUserService.getAdminUser( request );
        // the permission on the portlet type, and the page of the portlet in the perimeter of the user
        if ( !RBACService.isAuthorized( PortletType.RESOURCE_TYPE, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE, user )
                || !PortletJspBean.isPageInPerimeter( portlet.getPageId( ), (AdminUser) user ) )
        {
            throw new AccessDeniedException( getMessageErrorAuthorization( user, PortletResourceIdService.PERMISSION_MANAGE, nPortletId ) );
        }
        ArrayList<String> listErrors = new ArrayList<>( );
        Locale locale = AdminUserService.getLocale( request );

        if ( _removalListenerService.checkForRemoval( strPortletId, listErrors, locale ) )
        {
            portlet.remove( );
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_DELETE, "lutece.admin.removePortlet", Map.of( "id_portlet", nPortletId, "portlet_type", String.valueOf( portlet.getPortletTypeId( ) ), "id_page", portlet.getPageId( ) ) );
        }
        else
        {
            LOGGER.warn( "The portlet {} is not removed: a component of the site still uses it and refuses its removal", nPortletId );
        }

        return JSP_ADMIN_SITE + "?" + Parameters.PAGE_ID + "=" + portlet.getPageId( );
    }

    /**
     * Displays the portlet status modification page
     *
     * @param request
     *            The http request
     * @return The confirm page
     * @throws AccessDeniedException
     *             if the user is not authorized to manage the portlet
     */
    public String getModifyPortletStatus( HttpServletRequest request ) throws AccessDeniedException
    {
        String strPortletId = request.getParameter( Parameters.PORTLET_ID );
        String strStatus = request.getParameter( PORTLET_STATUS );
        if ( !StringUtils.isNumeric( strPortletId ) || !StringUtils.isNumeric( strStatus ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_ERROR,
                    getAdminSiteUrl( request ) );
        }
        int nPortletId = Integer.parseInt( strPortletId );
        Portlet portlet = null;
        try
        {
            portlet = PortletHome.findByPrimaryKey( nPortletId );
        }
        catch( NullPointerException e )
        {
            PORTLET_ERRORS.warnWithoutException( "portlet", "The portlet " + nPortletId + " cannot be read: " + RepeatedErrorLog.describe( e ), e );
        }
        if ( portlet == null || portlet.getId( ) != nPortletId )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    nPortletId
            }, AdminMessage.TYPE_ERROR, getAdminSiteUrl( request ) );
        }
        int nStatus = Integer.parseInt( strStatus );
        if ( nStatus != Portlet.STATUS_PUBLISHED && nStatus != Portlet.STATUS_UNPUBLISHED )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    nStatus
            }, AdminMessage.TYPE_ERROR, getAdminSiteUrl( request ) + "?" + Parameters.PAGE_ID + "=" + portlet.getPageId( ) );
        }
        User user = AdminUserService.getAdminUser( request );
        // the permission on the portlet type, and the page of the portlet in the perimeter of the user
        if ( !RBACService.isAuthorized( PortletType.RESOURCE_TYPE, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE, user )
                || !PortletJspBean.isPageInPerimeter( portlet.getPageId( ), (AdminUser) user ) )
        {
            throw new AccessDeniedException( getMessageErrorAuthorization( user, PortletResourceIdService.PERMISSION_MANAGE, nPortletId ) );
        }
        String strUrl = JSP_DO_MODIFY_STATUS;
        String strTarget = "_top";

        Map<String, Object> parameters = new HashMap<>( );
        parameters.put( Parameters.PORTLET_ID, strPortletId );
        parameters.put( PORTLET_STATUS, strStatus );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, getSecurityTokenService( ).getToken( request, JSP_DO_MODIFY_STATUS ) );
        return AdminMessageService.getMessageUrl( request, PROPERTY_MESSAGE_CONFIRM_MODIFY_STATUS, null, null, strUrl, strTarget,
                AdminMessage.TYPE_CONFIRMATION, parameters );
    }

    /**
     * Processes the status definition for portlet : suspended or activated
     *
     * @param request
     *            The http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             if the user is not authorized to manage the portlet
     */
    public String doModifyPortletStatus( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !getSecurityTokenService( ).validate( request, JSP_DO_MODIFY_STATUS ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        String strPortletId = request.getParameter( Parameters.PORTLET_ID );
        String strStatus = request.getParameter( PORTLET_STATUS );
        if ( !StringUtils.isNumeric( strPortletId ) || !StringUtils.isNumeric( strStatus ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );
        }
        int nPortletId = Integer.parseInt( strPortletId );
        Portlet portlet = null;
        try
        {
            portlet = PortletHome.findByPrimaryKey( nPortletId );
        }
        catch( NullPointerException e )
        {
            PORTLET_ERRORS.warnWithoutException( "portlet", "The portlet " + nPortletId + " cannot be read: " + RepeatedErrorLog.describe( e ), e );
        }
        if ( portlet == null || portlet.getId( ) != nPortletId )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    nPortletId
            }, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );
        }
        int nStatus = Integer.parseInt( strStatus );
        if ( nStatus != Portlet.STATUS_PUBLISHED && nStatus != Portlet.STATUS_UNPUBLISHED )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    nStatus
            }, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );
        }
        User user = AdminUserService.getAdminUser( request );
        // the permission on the portlet type, and the page of the portlet in the perimeter of the user
        if ( !RBACService.isAuthorized( PortletType.RESOURCE_TYPE, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE, user )
                || !PortletJspBean.isPageInPerimeter( portlet.getPageId( ), (AdminUser) user ) )
        {
            throw new AccessDeniedException( getMessageErrorAuthorization( user, PortletResourceIdService.PERMISSION_MANAGE, nPortletId ) );
        }

        PortletHome.updateStatus( portlet, nStatus );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "lutece.admin.modifyPortletStatus", Map.of( "id_portlet", nPortletId, "portlet_type", String.valueOf( portlet.getPortletTypeId( ) ), "id_page", portlet.getPageId( ), "status", nStatus ) );

        return JSP_ADMIN_SITE + "?" + Parameters.PAGE_ID + "=" + portlet.getPageId( );
    }
    
    /**
     * Processes the Order and Column Update of the portlet
     *
     * @param request
     *            The http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             if the security token is invalid or if the user is not authorized to manage the portlet
     */
    public String doUpdatePortletPosition( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !getSecurityTokenService( ).validate( request, JSP_DO_MODIFY_POSITION ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        String strPortletId = request.getParameter( Parameters.PORTLET_ID );
        String strColumnId = request.getParameter( Parameters.COLUMN );
        String strOrder = request.getParameter( Parameters.ORDER );

        if ( !StringUtils.isNumeric( strPortletId ) || !StringUtils.isNumeric( strColumnId ) || !StringUtils.isNumeric( strOrder )  )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );
        }
        int nPortletId;
        int nColumnId;
        int nOrder;
        try
        {
            nPortletId = Integer.parseInt( strPortletId );
            nColumnId = Integer.parseInt( strColumnId );
            nOrder = Integer.parseInt( strOrder );
        }
        catch( NumberFormatException e )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );
        }
        Portlet portlet = null;
        try
        {
            portlet = PortletHome.findByPrimaryKey( nPortletId );
        }
        catch( NullPointerException e )
        {
            PORTLET_ERRORS.warnWithoutException( "portlet", "The portlet " + nPortletId + " cannot be read: " + RepeatedErrorLog.describe( e ), e );
        }
        if ( portlet == null || portlet.getId( ) != nPortletId )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    nPortletId
            }, JSP_PATH+JSP_ADMIN_SITE, AdminMessage.TYPE_ERROR );
        }
        User user = AdminUserService.getAdminUser( request );
        // the permission on the portlet type, and the page of the portlet in the perimeter of the user
        if ( !RBACService.isAuthorized( PortletType.RESOURCE_TYPE, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE, user )
                || !PortletJspBean.isPageInPerimeter( portlet.getPageId( ), (AdminUser) user ) )
        {
            throw new AccessDeniedException( getMessageErrorAuthorization( user, PortletResourceIdService.PERMISSION_MANAGE, nPortletId ) );
        }

        PortletHome.updatePosition( portlet, nColumnId, nOrder );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "lutece.admin.movePortlet", Map.of( "id_portlet", nPortletId, "portlet_type", String.valueOf( portlet.getPortletTypeId( ) ), "id_page", portlet.getPageId( ), "column", nColumnId, "order", nOrder ) );

        return JSP_ADMIN_SITE + "?" + Parameters.PAGE_ID + "=" + portlet.getPageId( );
    }

    /**
     * Processes the Order and Column Update of the portlet called by a script, which saves several moves one after the other: the
     * security token is used once, the answer gives the one of the next move
     *
     * @param request
     *            The http request
     * @return The JSON answer: whether the move is saved, and the security token of the next move
     * @throws AccessDeniedException
     *             if the security token is invalid, or if the user is not authorized to manage the portlet
     */
    public String doUpdatePortletPositionJson( HttpServletRequest request ) throws AccessDeniedException
    {
        boolean bSaved = doUpdatePortletPosition( request ).startsWith( JSP_ADMIN_SITE );

        return "{\"saved\":" + bSaved + ",\"token\":\"" + getSecurityTokenService( ).getToken( request, JSP_DO_MODIFY_POSITION ) + "\"}";
    }

    /**
     * Processes the status change of the portlet called by a script, from the switch of the portlet form: the security token is used
     * once, the answer gives the one of the next change
     *
     * @param request
     *            The http request
     * @return The JSON answer: whether the status is saved, and the security token of the next change
     * @throws AccessDeniedException
     *             if the security token is invalid, or if the user is not authorized to manage the portlet
     */
    public String doModifyPortletStatusJson( HttpServletRequest request ) throws AccessDeniedException
    {
        boolean bSaved = doModifyPortletStatus( request ).startsWith( JSP_ADMIN_SITE );

        return "{\"saved\":" + bSaved + ",\"token\":\"" + getSecurityTokenService( ).getToken( request, JSP_DO_MODIFY_STATUS ) + "\"}";
    }

    private String getMessageErrorAuthorization( User user, String permission, int nPortletId )
    {
        return "User " + user + " is not authorized to permission " + permission + " on portlet " + nPortletId;
    }

    /**
     * Returns the URL of the site management screen
     * 
     * @param request
     *            The HTTP request
     * @return the URL of the site management screen
     */
    private String getAdminSiteUrl( HttpServletRequest request )
    {
        return AppPathService.getBaseUrl( request ) + JSP_PATH + JSP_ADMIN_SITE;
    }
}
