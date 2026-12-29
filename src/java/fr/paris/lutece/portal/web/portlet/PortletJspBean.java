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

import fr.paris.lutece.portal.service.util.LoggedName;
import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.page.IPageService;
import fr.paris.lutece.portal.service.page.PageResourceIdService;
import fr.paris.lutece.portal.service.rbac.RBACService;

import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.business.page.PageHome;
import fr.paris.lutece.portal.business.portlet.Portlet;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.business.portlet.PortletTemplateHome;
import fr.paris.lutece.portal.business.portlet.PortletType;
import fr.paris.lutece.portal.business.portlet.PortletTypeHome;
import fr.paris.lutece.portal.business.role.RoleHome;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.service.security.SecurityTokenHandler;
import jakarta.enterprise.inject.spi.CDI;
import fr.paris.lutece.portal.web.admin.AdminFeaturesPageJspBean;
import fr.paris.lutece.portal.web.admin.AdminMapJspBean;
import fr.paris.lutece.portal.web.admin.AdminPagePortletJspBean;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.portal.web.menu.MenuItem;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.string.StringUtil;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.portal.service.datastore.DatastoreService;

/**
 * This class represents user interface Portlet. It is the base class of all user interface portlets. It is abstract and the implementation of the interface
 * PortletJspBeanInterface is compulsary.
 */
public abstract class PortletJspBean extends AdminFeaturesPageJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // //////////////////////////////////////////////////////////////////////////
    // Constants
    public static final String RIGHT_MANAGE_ADMIN_SITE = "CORE_ADMIN_SITE";
    private static final String PLUGIN_XMLTRANSFORMER = "xmltransformer";

    // Parameters
    protected static final String PARAMETER_PAGE_ID = "page_id";
    protected static final String PARAMETER_PORTLET_ID = "portlet_id";
    protected static final String PARAMETER_PORTLET_TYPE_ID = "portlet_type_id";
    private static final long serialVersionUID = -3546292252642160812L;

    // Markers
    private static final String MARK_PORTLET = "portlet";
    private static final String MARK_PORTLET_TYPE = "portletType";
    private static final String MARK_PORTLET_PAGE_ID = "portlet_page_id";
    private static final String MARK_PORTLET_ORDER_COMBO = "portlet_order_combo";
    private static final String MARK_PORTLET_COLUMNS_COMBO = "portlet_columns_combo";
    private static final String MARK_PORTLET_STYLES_COMBO = "portlet_style_combo";
    private static final String MARK_PORTLET_TEMPLATES_COMBO = "portlet_template_combo";
    private static final String MARK_PORTLET_ROLES_COMBO = "portlet_role_combo";
    private static final String MARK_PORTLET_PAGES_LIST = "portlet_pages_list";
    private static final String MARK_PORTLET_COLUMN_PLACES = "portlet_column_places";
    private static final String MARK_PORTLET_PLACE = "portlet_place";
    private static final String MARK_PORTLET_PAGE_NAME = "portlet_page_name";
    private static final String MARK_SMALL_CHECKED = "small_checked";
    private static final String MARK_NORMAL_CHECKED = "normal_checked";
    private static final String MARK_LARGE_CHECKED = "large_checked";
    private static final String MARK_XLARGE_CHECKED = "xlarge_checked";
    private static final String MARK_STATUS_PUBLISHED = "portlet_status_published";
    private static final String MARK_STATUS_UNPUBLISHED = "portlet_status_unpublished";
    private static final String MARK_STATUS_TOKEN = "status_token";
    private static final String MARK_PORTLET_TOKEN = "portlet_token";
    private static final String VALUE_CHECKED = "checked=\"checked\"";
    private static final String VALUE_UNCHECKED = "";

    // Templates
    private static final String TEMPLATE_CREATE_PORTLET = "admin/portlet/create_portlet.html";
    private static final String TEMPLATE_PORTLET_TYPE_NOT_FOUND = "admin/portlet/portlet_type_not_found.html";
    private static final String TEMPLATE_PORTLET_NOT_FOUND = "admin/portlet/portlet_not_found.html";
    private static final String TEMPLATE_MODIFY_PORTLET = "admin/portlet/modify_portlet.html";

    // Properties
    private static final String PROPERTY_LIST_ORDER_MAX = "list.order.max";
    private static final String PROPERTY_COLUMN_NUM_MAX = "nb.columns";

    // Messages
    private static final String MESSAGE_INVALID_PAGE_ID = "portal.site.message.pageIdInvalid";
    private static final String MESSAGE_INVALID_TEMPLATE = "portal.site.message.portletTemplateInvalid";
    private static final String MESSAGE_NAME_TOO_LONG = "portal.site.message.portletNameTooLong";

    // The title is stored in a column of 70 characters: the setting of the site may not ask for more
    private static final String DSKEY_NAME_MAX_LENGTH = "portal.site.site_property.portlet.title.maxlength";
    private static final int NAME_COLUMN_LENGTH = 70;

    // Jsp
    private static final String JSP_ADMIN_SITE = "../../site/AdminSite.jsp";
    private static final String JSP_ADMIN_SITE_WITH_PATH = "jsp/admin/site/AdminSite.jsp";

    /**
     * Displays the portlet's creation form
     *
     * @param request
     *            The http request
     * @return The html code for displaying the creation form
     */
    public abstract String getCreate( HttpServletRequest request );

    /**
     * Processes portlet's creation
     *
     * @param request
     *            The http request
     * @return The Management jsp url
     */
    public abstract String doCreate( HttpServletRequest request );

    /**
     * Displays the portlet's modification form
     *
     * @param request
     *            The http request
     * @return The html code for displaying the modification form
     */
    public abstract String getModify( HttpServletRequest request );

    /**
     * Processes portlet's modification
     *
     * @param request
     *            The http request
     * @return The Management jsp url
     */
    public abstract String doModify( HttpServletRequest request );

    // //////////////////////////////////////////////////////////////////////////
    // Management of the combos common to all portlets
    // Order combo

    /**
     * Returns a list of orders
     *
     * @return the list of orders in form of ReferenceList
     */
    private ReferenceList getOrdersList( )
    {
        ReferenceList list = new ReferenceList( );
        int nOrderMax = AppPropertiesService.getPropertyInt( PROPERTY_LIST_ORDER_MAX, 15 );

        for ( int i = 1; i <= nOrderMax; i++ )
        {
            list.addItem( i, String.valueOf( i ) );
        }

        return list;
    }

    /**
     * Returns the list of the columns of the page where the portlet can be positioned
     *
     * @return the list of the page columns in form of ReferenceList
     */
    private ReferenceList getColumnsList( )
    {
        ReferenceList list = new ReferenceList( );
        int nColumnNumMax = AppPropertiesService.getPropertyInt( PROPERTY_COLUMN_NUM_MAX, 1 );

        for ( int i = 1; i <= nColumnNumMax; i++ )
        {
            list.addItem( i, String.valueOf( i ) );
        }

        return list;
    }

    /**
     * Recovers the common attributes of the portlet
     *
     * @param request
     *            the http request
     * @param portlet
     *            The instance of the portlet
     * @return An error Key if error, otherwise null.
     */
    protected String setPortletCommonData( HttpServletRequest request, Portlet portlet )
    {
        String strErrorKey = null;

        // get portlet attributes
        String strName = request.getParameter( Parameters.PORTLET_NAME );
        String strStyleId = request.getParameter( Parameters.STYLE );
        String strIdTemplate = request.getParameter( Parameters.PORTLET_TEMPLATE_ID );
        String strColumn = request.getParameter( Parameters.COLUMN );
        String strOrder = request.getParameter( Parameters.ORDER );
        String strAcceptAlias = request.getParameter( Parameters.ACCEPT_ALIAS );
        String strAcceptPortletTitle = request.getParameter( Parameters.DISPLAY_PORTLET_TITLE );
        String strPortletTypeId = request.getParameter( Parameters.PORTLET_TYPE_ID );
        String strRole = request.getParameter( Parameters.ROLE );

        // Check Mandatory fields
        if ( StringUtil.isAnyEmpty( strName, strOrder, strColumn, strAcceptAlias, strAcceptPortletTitle ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
        }

        int nNameMaxLength = getNameMaxLength( );

        if ( strName.length( ) > nNameMaxLength )
        {
            return AdminMessageService.getMessageUrl( request, MESSAGE_NAME_TOO_LONG, new Object [ ] {
                    nNameMaxLength
            }, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
        }

        // style id is not mandatory if the content is not generated from XML and XSL
        if ( portlet.isContentGeneratedByXmlAndXsl( ) && ( strStyleId == null || strStyleId.trim( ).equals( "" ) ) )
        {
            Plugin xmltransformerPlugin = PluginService.getPlugin( PLUGIN_XMLTRANSFORMER ); 
            if (null == xmltransformerPlugin || !xmltransformerPlugin.isInstalled( ))
            {
                LOGGER.warn( "The portlet type {} needs a style, and the plugin xmltransformer that gives the styles is not installed", portlet.getPortletTypeId( ) );
            }
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
        }

        String strPageId = request.getParameter( PARAMETER_PAGE_ID );
        int nPageId;

        // Test format of the id and the existence of the page
        try
        {
            nPageId = Integer.parseInt( strPageId );

            if ( !PageHome.checkPageExist( nPageId ) )
            {
                return AdminMessageService.getMessageUrl( request, MESSAGE_INVALID_PAGE_ID, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
            }
        }
        catch( NumberFormatException e )
        {
            LOGGER.debug( "The page id of a portlet is not a number" );

            return AdminMessageService.getMessageUrl( request, MESSAGE_INVALID_PAGE_ID, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
        }

        // the template is mandatory when templates are registered for the portlet type, and must be one of them
        String strTemplatePortletTypeId = StringUtils.isNotBlank( strPortletTypeId ) ? strPortletTypeId : portlet.getPortletTypeId( );
        ReferenceList listTemplates = PortletTemplateHome.findReferenceList( strTemplatePortletTypeId );
        int nIdTemplate = PortletTemplateHome.NO_TEMPLATE_ID;

        if ( !listTemplates.isEmpty( ) )
        {
            if ( StringUtils.isBlank( strIdTemplate ) )
            {
                return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
            }

            if ( !StringUtils.isNumeric( strIdTemplate ) || listTemplates.stream( ).noneMatch( item -> item.getCode( ).equals( strIdTemplate ) ) )
            {
                return AdminMessageService.getMessageUrl( request, MESSAGE_INVALID_TEMPLATE, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
            }

            nIdTemplate = Integer.parseInt( strIdTemplate );
        }

        int nOrder = Integer.parseInt( strOrder );
        int nColumn = Integer.parseInt( strColumn );
        int nAcceptAlias = Integer.parseInt( strAcceptAlias );
        int nAcceptPortletTitle = Integer.parseInt( strAcceptPortletTitle );

        int nStyleId = portlet.isContentGeneratedByXmlAndXsl( ) ? Integer.parseInt( strStyleId ) : 0;

        int nDeviceDisplayFlags = getDeviceDisplayFlags( request );

        // The common form of the portlet carries a token of the creation or of the modification; checked last, so that a form sent back
        // after an error can be sent again
        String strTokenError = checkPortletToken( request, portlet );

        if ( strTokenError != null )
        {
            return strTokenError;
        }

        portlet.setName( strName );
        portlet.setOrder( nOrder );
        portlet.setColumn( nColumn );
        portlet.setStyleId( nStyleId );
        portlet.setIdTemplate( nIdTemplate );
        portlet.setPageId( nPageId );
        portlet.setAcceptAlias( nAcceptAlias );
        portlet.setDisplayPortletTitle( nAcceptPortletTitle );
        portlet.setPortletTypeId( strPortletTypeId );
        portlet.setRole( strRole );
        portlet.setDeviceDisplayFlags( nDeviceDisplayFlags );

        return strErrorKey;
    }

    /**
     * Reads the device display flags posted by the common form of a portlet
     *
     * @param request
     *            the HTTP request
     * @return the device display flags
     */
    protected static int getDeviceDisplayFlags( HttpServletRequest request )
    {
        int nDeviceDisplayFlags = 0;

        if ( request.getParameter( Parameters.DISPLAY_ON_SMALL_DEVICE ) != null )
        {
            nDeviceDisplayFlags |= Portlet.FLAG_DISPLAY_ON_SMALL_DEVICE;
        }

        if ( request.getParameter( Parameters.DISPLAY_ON_NORMAL_DEVICE ) != null )
        {
            nDeviceDisplayFlags |= Portlet.FLAG_DISPLAY_ON_NORMAL_DEVICE;
        }

        if ( request.getParameter( Parameters.DISPLAY_ON_LARGE_DEVICE ) != null )
        {
            nDeviceDisplayFlags |= Portlet.FLAG_DISPLAY_ON_LARGE_DEVICE;
        }

        if ( request.getParameter( Parameters.DISPLAY_ON_XLARGE_DEVICE ) != null )
        {
            nDeviceDisplayFlags |= Portlet.FLAG_DISPLAY_ON_XLARGE_DEVICE;
        }

        return nDeviceDisplayFlags;
    }

    /**
     * Initializes the page: the portlet and the page given by the request (portlet_id, page_id) must be in the perimeter of the user,
     * for every portlet type of the core and of the plugins
     *
     * {@inheritDoc}
     */
    @Override
    public void init( HttpServletRequest request, String strRight ) throws AccessDeniedException
    {
        super.init( request, strRight );

        int nPortletId = NumberUtils.toInt( request.getParameter( PARAMETER_PORTLET_ID ), -1 );
        Portlet portlet = ( nPortletId > 0 ) ? PortletHome.findByPrimaryKey( nPortletId ) : null;

        if ( ( portlet != null ) && !isPageInPerimeter( portlet.getPageId( ), getUser( ) ) )
        {
            throw new AccessDeniedException( "User " + getUser( ) + " may not see the page of the portlet " + nPortletId );
        }

        int nPageId = NumberUtils.toInt( request.getParameter( PARAMETER_PAGE_ID ), -1 );

        if ( ( nPageId >= 0 ) && !isPageInPerimeter( nPageId, getUser( ) ) )
        {
            throw new AccessDeniedException( "User " + getUser( ) + " may not see the page " + nPageId );
        }
    }

    /**
     * Tells whether a page is in the perimeter of an administrator: the PAGE VIEW permission on its authorization node. The page tree and
     * the preview show these pages only; a page that does not exist is not checked here.
     *
     * @param nPageId
     *            the page id
     * @param user
     *            the administrator
     * @return true if the administrator may see the page
     */
    public static boolean isPageInPerimeter( int nPageId, AdminUser user )
    {
        return !PageHome.checkPageExist( nPageId )
                || CDI.current( ).select( IPageService.class ).get( ).isAuthorizedAdminPage( nPageId, PageResourceIdService.PERMISSION_VIEW, user );
    }

    /**
     * Checks that the current user may act on a portlet of the given type on the given pages: the permission on the portlet type, and the
     * pages in his perimeter
     *
     * @param request
     *            the HTTP request
     * @param strPortletTypeId
     *            the portlet type
     * @param strPermission
     *            the permission on the portlet type (PortletResourceIdService.PERMISSION_CREATE or PERMISSION_MANAGE)
     * @param pageIds
     *            the pages of the portlet (the current page and the posted one for a modification)
     * @return the URL of the access denied message, or null if allowed
     */
    protected String checkPortletPermission( HttpServletRequest request, String strPortletTypeId, String strPermission, int... pageIds )
    {
        AdminUser user = getUser( );
        boolean bAllowed = RBACService.isAuthorized( PortletType.RESOURCE_TYPE, strPortletTypeId, strPermission, (User) user );

        for ( int nPageId : pageIds )
        {
            bAllowed = bAllowed && isPageInPerimeter( nPageId, user );
        }

        if ( !bAllowed )
        {
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_ACCESS_DENIED, SecurityRefusalLog.REASON_NOT_ALLOWED, ( user != null ) ? user.getAccessCode( ) : null,
                    request, "portlet:" + LoggedName.of( strPortletTypeId ) + ":" + strPermission + ":pages:"
                            + java.util.Arrays.stream( pageIds ).mapToObj( String::valueOf ).collect( java.util.stream.Collectors.joining( "," ) ) );

            return AdminMessageService.getMessageUrl( request, Messages.USER_ACCESS_DENIED, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
        }

        return null;
    }

    /**
     * Checks the token of the common form of a portlet: the token of the creation for a new portlet, of the modification otherwise
     *
     * @param request
     *            the HTTP request
     * @param portlet
     *            the portlet created (id 0) or modified
     * @return the URL of the access denied message, or null if the token is valid
     */
    protected static String checkPortletToken( HttpServletRequest request, Portlet portlet )
    {
        String strTokenKey = ( portlet.getId( ) == 0 ) ? TEMPLATE_CREATE_PORTLET : TEMPLATE_MODIFY_PORTLET;

        if ( !CDI.current( ).select( SecurityTokenHandler.class ).get( ).validate( request, strTokenKey ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.USER_ACCESS_DENIED, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
        }

        return null;
    }

    /**
     * Checks the page id posted by the common form of a portlet
     *
     * @param request
     *            the HTTP request
     * @return the id of an existing page, or -1 if the page id is not valid or the page does not exist
     */
    protected static int getPostedPageId( HttpServletRequest request )
    {
        int nPageId = NumberUtils.toInt( request.getParameter( PARAMETER_PAGE_ID ), -1 );

        return ( ( nPageId >= 0 ) && PageHome.checkPageExist( nPageId ) ) ? nPageId : -1;
    }

    /**
     * Returns the URL of the message of an invalid page id
     *
     * @param request
     *            the HTTP request
     * @return the URL of the message
     */
    protected static String getInvalidPageIdMessageUrl( HttpServletRequest request )
    {
        return AdminMessageService.getMessageUrl( request, MESSAGE_INVALID_PAGE_ID, JSP_ADMIN_SITE_WITH_PATH, AdminMessage.TYPE_STOP );
    }

    /**
     * The maximum length of the title of a portlet: the setting of the site, at most the length of the column
     *
     * @return the maximum length
     */
    private static int getNameMaxLength( )
    {
        int nMaxLength = NumberUtils.toInt( DatastoreService.getDataValue( DSKEY_NAME_MAX_LENGTH, null ), NAME_COLUMN_LENGTH );

        return ( nMaxLength > 0 ) ? Math.min( nMaxLength, NAME_COLUMN_LENGTH ) : NAME_COLUMN_LENGTH;
    }

    /**
     * Puts in the model the token of the creation or of the modification of a portlet, posted by the common form as _csrftoken (the
     * specific part of a portlet form may post its own token)
     *
     * @param model
     *            the model
     * @param strTokenKey
     *            the key of the token
     */
    private void putPortletToken( Map<String, Object> model, String strTokenKey )
    {
        HttpServletRequest request = LocalVariables.getRequest( );

        if ( request != null )
        {
            model.put( MARK_PORTLET_TOKEN, getSecurityTokenService( ).getToken( request, strTokenKey ) );
        }
    }

    /**
     * Fills templates with common values shared by portlet creation form
     *
     * @param strPageId
     *            the page identifier
     * @param strPortletTypeId
     *            the Portlet type identifier
     * @return the template filled
     */
    protected HtmlTemplate getCreateTemplate( String strPageId, String strPortletTypeId )
    {
        return getCreateTemplate( strPageId, strPortletTypeId, new HashMap<>( ) );
    }

    /**
     * Fills templates with common values shared by portlet creation form
     *
     * @param strPageId
     *            the page identifier
     * @param strPortletTypeId
     *            the Portlet type identifier
     * @param model
     *            Specific data stored in a hashtable
     * @return the template filled
     */
    protected HtmlTemplate getCreateTemplate( String strPageId, String strPortletTypeId, Map<String, Object> model )
    {
        PortletType portletType = PortletTypeHome.findByPrimaryKey( strPortletTypeId );
        Locale locale = getLocale( );

        if ( portletType.getId( ) == null )
        {
            return AppTemplateService.getTemplate( TEMPLATE_PORTLET_TYPE_NOT_FOUND, locale );
        }

        portletType.setLocale( locale );

        putPortletToken( model, TEMPLATE_CREATE_PORTLET );
        model.put( MARK_PORTLET_TYPE, portletType );
        model.put( MARK_PORTLET_PAGE_ID, strPageId );
        model.put( MARK_PORTLET_ORDER_COMBO, getOrdersList( ) );
        model.put( MARK_PORTLET_COLUMNS_COMBO, getColumnsList( ) );
        model.put( MARK_PORTLET_STYLES_COMBO, PortletHome.getStylesList( strPortletTypeId ) );
        model.put( MARK_PORTLET_TEMPLATES_COMBO, PortletTemplateHome.findReferenceList( strPortletTypeId ) );
        model.put( MARK_PORTLET_ROLES_COMBO, RoleHome.getRolesList( getUser( ) ) );

        // The page is the one the portlet is created on: its name, and the places its columns offer
        if ( StringUtils.isNumeric( strPageId ) )
        {
            int nPageId = Integer.parseInt( strPageId );
            Page page = PageHome.getPage( nPageId );
            model.put( MARK_PORTLET_PAGE_NAME, ( page != null ) ? page.getName( ) : "" );
            putColumnPlaces( model, nPageId, null );
        }
        else
        {
            model.put( MARK_PORTLET_COLUMN_PLACES, new LinkedHashMap<String, List<Portlet>>( ) );
        }

        return AppTemplateService.getTemplate( TEMPLATE_CREATE_PORTLET, locale, model );
    }

    /**
     * Fills update template with portlet values
     *
     * @param portlet
     *            the object to update
     * @return the update template filled, or a message telling that the portlet does not exist when it is null
     */
    protected HtmlTemplate getModifyTemplate( Portlet portlet )
    {
        return getModifyTemplate( portlet, new HashMap<>( ) );
    }

    /**
     * Fills update template with portlet values
     *
     * @param portlet
     *            the object to update
     * @param model
     *            The Data model
     * @return the update template filled, or a message telling that the portlet does not exist when it is null
     */
    protected HtmlTemplate getModifyTemplate( Portlet portlet, Map<String, Object> model )
    {
        if ( portlet == null )
        {
            return AppTemplateService.getTemplate( TEMPLATE_PORTLET_NOT_FOUND, getLocale( ) );
        }

        PortletType portletType = PortletTypeHome.findByPrimaryKey( portlet.getPortletTypeId( ) );
        portletType.setLocale( getLocale( ) );
        model.put( MARK_PORTLET_TYPE, portletType );
        model.put( MARK_PORTLET, portlet );
        model.put( MARK_PORTLET_ORDER_COMBO, getOrdersList( ) );
        model.put( MARK_PORTLET_COLUMNS_COMBO, getColumnsList( ) );
        model.put( MARK_PORTLET_STYLES_COMBO, PortletHome.getStylesList( portlet.getPortletTypeId( ) ) );
        model.put( MARK_PORTLET_TEMPLATES_COMBO, PortletTemplateHome.findReferenceList( portlet.getPortletTypeId( ) ) );
        model.put( MARK_PORTLET_ROLES_COMBO, RoleHome.getRolesList( getUser( ) ) );
        model.put( MARK_PORTLET_PAGES_LIST, getPagesTree( portlet.getPageId( ) ) );
        putColumnPlaces( model, portlet.getPageId( ), portlet );
        putCheckBox( model, MARK_SMALL_CHECKED, portlet.hasDeviceDisplayFlag( Portlet.FLAG_DISPLAY_ON_SMALL_DEVICE ) );
        putCheckBox( model, MARK_NORMAL_CHECKED, portlet.hasDeviceDisplayFlag( Portlet.FLAG_DISPLAY_ON_NORMAL_DEVICE ) );
        putCheckBox( model, MARK_LARGE_CHECKED, portlet.hasDeviceDisplayFlag( Portlet.FLAG_DISPLAY_ON_LARGE_DEVICE ) );
        putCheckBox( model, MARK_XLARGE_CHECKED, portlet.hasDeviceDisplayFlag( Portlet.FLAG_DISPLAY_ON_XLARGE_DEVICE ) );
        putPortletToken( model, TEMPLATE_MODIFY_PORTLET );
        model.put( MARK_STATUS_PUBLISHED, Portlet.STATUS_PUBLISHED );
        model.put( MARK_STATUS_UNPUBLISHED, Portlet.STATUS_UNPUBLISHED );
        // The switch of the status saves it at once: the form gets the security token of its first change, when the request is known
        HttpServletRequest request = LocalVariables.getRequest( );
        if ( request != null )
        {
            model.put( MARK_STATUS_TOKEN, getSecurityTokenService( ).getToken( request, AdminPagePortletJspBean.JSP_DO_MODIFY_STATUS ) );
        }

        return AppTemplateService.getTemplate( TEMPLATE_MODIFY_PORTLET, getLocale( ), model );
    }

    /**
     * The pages of the site the user may view, in the order of its tree (as the tree of the site administration shows it), each name
     * indented by its level, for the page a portlet moves to
     *
     * @param nCurrentPageId
     *            the page of the portlet, listed even when the user may not view it
     * @return the pages, the identifier as code
     */
    private ReferenceList getPagesTree( int nCurrentPageId )
    {
        ReferenceList listPages = new ReferenceList( );
        boolean bCurrentListed = false;

        for ( MenuItem item : AdminMapJspBean.getMapItems( getUser( ), null ) )
        {
            listPages.addItem( item.getPageId( ), getPageLabel( item.getPageId( ), item.getPageName( ), item.getLevel( ) ) );
            bCurrentListed |= ( item.getPageId( ) == nCurrentPageId );
        }

        if ( !bCurrentListed )
        {
            Page current = PageHome.getPageWithoutImageContent( nCurrentPageId );

            if ( current.getId( ) == nCurrentPageId )
            {
                listPages.addItem( current.getId( ), getPageLabel( current.getId( ), current.getName( ), 0 ) );
            }
        }

        return listPages;
    }

    /**
     * The label of a page in the list: indented by non-breaking spaces, the identifier telling apart the pages of the same name
     *
     * @param nPageId
     *            the page
     * @param strName
     *            its name
     * @param nLevel
     *            its depth
     * @return the label
     */
    private static String getPageLabel( int nPageId, String strName, int nLevel )
    {
        return "\u00a0\u00a0\u00a0".repeat( nLevel ) + strName + " (" + nPageId + ")";
    }

    /**
     * Puts the places a portlet can take in each column of a page: the other portlets of the column, after which it can go, and the
     * current place of the portlet in its column
     *
     * @param model
     *            the model
     * @param nPageId
     *            the page
     * @param portlet
     *            the portlet modified, left out of the places, or null for a portlet being created
     */
    private static void putColumnPlaces( Map<String, Object> model, int nPageId, Portlet portlet )
    {
        Map<String, List<Portlet>> mapPlaces = new LinkedHashMap<>( );
        int nPlace = 1;
        int nColumnNumMax = AppPropertiesService.getPropertyInt( PROPERTY_COLUMN_NUM_MAX, 1 );

        if ( portlet != null )
        {
            nColumnNumMax = Math.max( nColumnNumMax, portlet.getColumn( ) );
        }

        for ( int nColumn = 1; nColumn <= nColumnNumMax; nColumn++ )
        {
            List<Portlet> listOthers = new ArrayList<>( );

            for ( Portlet columnPortlet : PortletHome.getColumnPositions( nPageId, nColumn ) )
            {
                if ( portlet != null && columnPortlet.getId( ) == portlet.getId( ) )
                {
                    nPlace = listOthers.size( ) + 1;
                }
                else
                {
                    listOthers.add( columnPortlet );
                }
            }

            mapPlaces.put( String.valueOf( nColumn ), listOthers );
        }

        model.put( MARK_PORTLET_COLUMN_PLACES, mapPlaces );
        model.put( MARK_PORTLET_PLACE, nPlace );
    }

    /**
     * Put check box.
     *
     * @param model
     *            the model
     * @param strMarkerChecked
     *            the str marker checked
     * @param bChecked
     *            the b checked
     */
    protected void putCheckBox( Map<String, Object> model, String strMarkerChecked, boolean bChecked )
    {
        String strChecked = ( bChecked ) ? VALUE_CHECKED : VALUE_UNCHECKED;
        model.put( strMarkerChecked, strChecked );
    }

    /**
     * Gets the page URL
     * 
     * @param nIdPage
     *            Page ID
     * @return The page URL
     */
    protected String getPageUrl( int nIdPage )
    {
        return JSP_ADMIN_SITE + "?" + PARAMETER_PAGE_ID + "=" + nIdPage;
    }
}
