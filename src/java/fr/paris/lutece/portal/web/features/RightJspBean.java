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
package fr.paris.lutece.portal.web.features;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import fr.paris.lutece.util.html.*;
import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.math.NumberUtils;

import fr.paris.lutece.portal.business.right.Level;
import fr.paris.lutece.portal.business.right.LevelHome;
import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.right.RightHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.admin.AdminFeaturesPageJspBean;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.portal.web.util.LocalizedPaginator;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.sort.AttributeComparator;
import fr.paris.lutece.util.url.UrlItem;

/**
 * This class provides the user interface to manage rights features ( manage, create, modify )
 */
@SessionScoped
@Named
public class RightJspBean extends AdminFeaturesPageJspBean
{
    private static final long serialVersionUID = 8074788265698162631L;

    // Right
    public static final String RIGHT_MANAGE_RIGHTS = "CORE_RIGHT_MANAGEMENT";

    // Properties
    private static final String PROPERTY_MANAGE_RIGHTS_PAGETITLE = "portal.features.manage_rights.pageTitle";
    private static final String PROPERTY_ASSIGN_USERS_PAGETITLE = "portal.features.assign_users.pageTitle";
    private static final String PROPERTY_USERS_PER_PAGE = "paginator.user.itemsPerPage";
    private static final String PROPERTY_CORE_LABEL = "portal.features.manage_rights.coreLabel";
    private static final String PROPERTY_ALL_PLUGINS = "portal.features.manage_rights.filterAllPlugins";
    private static final String PROPERTY_ALL_LEVELS = "portal.features.manage_rights.filterAllLevels";

    // Markers
    private static final String MARK_RIGHTS_LIST = "rights_list";
    private static final String MARK_RIGHT = "right";
    private static final String MARK_AVAILABLE_USERS_LIST = "available_users_list";
    private static final String MARK_ASSIGNED_USERS_LIST = "assigned_users_list";
    private static final String MARK_ASSIGNED_USERS_NUMBER = "assigned_users_number";
    private static final String MARK_USER_LEVELS_LIST = "user_levels";
    private static final String MARK_ITEM_NAVIGATOR = "item_navigator";
    private static final String MARK_PAGINATOR = "paginator";
    private static final String MARK_NB_ITEMS_PER_PAGE = "nb_items_per_page";
    private static final String MARK_SORTED_ATTRIBUTE_NAME = "sorted_attribute_name";
    private static final String MARK_ASC_SORT = "asc_sort";
    private static final String MARK_SEARCH = "search";
    private static final String MARK_SELECTED_LEVEL = "selected_level";
    private static final String MARK_PLUGINS_LIST = "plugins_list";
    private static final String MARK_LEVELS_LIST = "levels_list";
    private static final String MARK_SELECTED_PLUGIN = "selected_plugin";

    // Parameters
    private static final String PARAMETER_ID_RIGHT = "id_right";
    private static final String PARAMETER_AVAILABLE_USER_LIST = "available_users_list";
    private static final String PARAMETER_ID_USER = "id_user";
    private static final String PARAMETER_ANCHOR = "anchor";
    private static final String PARAMETER_SEARCH = "search";
    private static final String PARAMETER_LEVEL = "level";
    private static final String PARAMETER_PLUGIN = "plugin";

    // Templates files path
    private static final String TEMPLATE_MANAGE_RIGHTS = "admin/features/manage_rights.html";
    private static final String TEMPLATE_ASSIGN_USERS = "admin/features/assign_users_right.html";

    // JSP
    private static final String JSP_URL_ASSIGN_USERS_TO_RIGHT = "jsp/admin/features/AssignUsersRight.jsp";
    private static final String JSP_ASSIGN_USERS_TO_RIGHT = "AssignUsersRight.jsp";

    // Sort and pagination
    /** Attribute used to sort the rights when no sort is requested */
    private static final String DEFAULT_SORT_ATTRIBUTE = "name";
    /** Default number of rights displayed per page */
    private static final int DEFAULT_RIGHTS_PER_PAGE = 20;
    /** Index of the first page of the paginator */
    private static final String FIRST_PAGE_INDEX = "1";
    /** Value of the plugin filter selecting the core rights */
    private static final String FILTER_CORE_PLUGIN = "core";
    /** Value of the level filter selecting all the levels */
    private static final int ALL_LEVELS = -1;

    // Variables
    /** Number of items displayed per page */
    private int _nItemsPerPage;
    /** Index of the current page */
    private String _strCurrentPageIndex;
    /** Navigator between rights */
    private ItemNavigator _itemNavigator;
    /** Number of rights displayed per page */
    private int _nRightsPerPage;
    /** Index of the current page of the rights list */
    private String _strRightsPageIndex;
    /** Text searched in the rights list */
    private String _strRightsSearch = StringUtils.EMPTY;
    /** Level selected in the rights list */
    private String _strRightsLevel = StringUtils.EMPTY;
    /** Plugin selected in the rights list */
    private String _strRightsPlugin = StringUtils.EMPTY;

    /**
     * Returns the list of rights
     *
     * @param request
     *            The Http request
     * @return the html code for display the rights list
     */
    public String getManageRights( HttpServletRequest request )
    {
        setPageTitleProperty( PROPERTY_MANAGE_RIGHTS_PAGETITLE );
        // Reinit session
        reinitItemNavigator( );

        _strRightsPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strRightsPageIndex );
        _nRightsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nRightsPerPage, DEFAULT_RIGHTS_PER_PAGE );

        updateFilters( request );

        if ( isNewSort( request ) )
        {
            _strRightsPageIndex = FIRST_PAGE_INDEX;
        }

        UrlItem url = new UrlItem( request.getRequestURI( ) );
        List<Right> listRights = new ArrayList<>( I18nService.localizeCollection( RightHome.getRightsList( ), getLocale( ) ) );
        ReferenceList listPlugins = getPluginsReferenceList( listRights );
        int nLevel = NumberUtils.toInt( _strRightsLevel, ALL_LEVELS );
        listRights = filterRights( _strRightsSearch, nLevel, _strRightsPlugin, listRights );
        sortRights( request, listRights, url );

        LocalizedPaginator<Right> paginator = new LocalizedPaginator<>( listRights, _nRightsPerPage, url.getUrl( ),
                AbstractPaginator.PARAMETER_PAGE_INDEX, _strRightsPageIndex, getLocale( ) );

        Map<String, Object> model = new HashMap<>( );
        model.put( MARK_RIGHTS_LIST, paginator.getPageItems( ) );
        model.put( MARK_PAGINATOR, paginator );
        model.put( MARK_NB_ITEMS_PER_PAGE, Integer.toString( _nRightsPerPage ) );
        model.put( MARK_SEARCH, _strRightsSearch );
        model.put( MARK_LEVELS_LIST, getLevelsReferenceList( ) );
        model.put( MARK_SELECTED_LEVEL, _strRightsLevel );
        model.put( MARK_PLUGINS_LIST, listPlugins );
        model.put( MARK_SELECTED_PLUGIN, _strRightsPlugin );
        model.put( MARK_SORTED_ATTRIBUTE_NAME, request.getParameter( Parameters.SORTED_ATTRIBUTE_NAME ) );
        model.put( MARK_ASC_SORT, request.getParameter( Parameters.SORTED_ASC ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_MANAGE_RIGHTS, getLocale( ), model );

        return getAdminPage( template.getHtml( ) );
    }

    /**
     * Updates the filters of the rights list from the request and goes back to the first page when a filter changes. A filter absent from the request keeps
     * its previous value.
     *
     * @param request
     *            The Http request
     */
    private void updateFilters( HttpServletRequest request )
    {
        String strSearch = request.getParameter( PARAMETER_SEARCH );
        String strLevel = request.getParameter( PARAMETER_LEVEL );
        String strPlugin = request.getParameter( PARAMETER_PLUGIN );

        if ( strSearch != null )
        {
            _strRightsSearch = strSearch.trim( );
        }

        if ( strLevel != null )
        {
            _strRightsLevel = strLevel;
        }

        if ( strPlugin != null )
        {
            _strRightsPlugin = strPlugin;
        }

        if ( strSearch != null || strLevel != null || strPlugin != null )
        {
            _strRightsPageIndex = FIRST_PAGE_INDEX;
        }
    }

    /**
     * Builds the list of the plugins owning rights, for the plugin filter
     *
     * @param listRights
     *            The list of all the rights
     * @return the plugins list, starting with the "all plugins" and "core" items
     */
    private ReferenceList getPluginsReferenceList( List<Right> listRights )
    {
        ReferenceList listPlugins = new ReferenceList( );
        listPlugins.addItem( StringUtils.EMPTY, I18nService.getLocalizedString( PROPERTY_ALL_PLUGINS, getLocale( ) ) );
        listPlugins.addItem( FILTER_CORE_PLUGIN, I18nService.getLocalizedString( PROPERTY_CORE_LABEL, getLocale( ) ) );

        listRights.stream( )
                .map( Right::getPluginName )
                .filter( StringUtils::isNotBlank )
                .distinct( )
                .sorted( )
                .forEach( strPluginName -> listPlugins.addItem( strPluginName, strPluginName ) );

        return listPlugins;
    }

    /**
     * Builds the list of the rights levels, for the level filter
     *
     * @return the levels list, starting with the "all levels" item
     */
    private ReferenceList getLevelsReferenceList( )
    {
        ReferenceList listLevels = new ReferenceList( );
        listLevels.addItem( StringUtils.EMPTY, I18nService.getLocalizedString( PROPERTY_ALL_LEVELS, getLocale( ) ) );
        LevelHome.getLevelsList( ).forEach( level -> listLevels.add( level.getReferenceItem( ) ) );

        return listLevels;
    }

    /**
     * Filters the rights list on the searched text, the selected level and the selected plugin
     *
     * @param strSearch
     *            The searched text
     * @param nLevel
     *            The selected level, ALL_LEVELS for all levels
     * @param strPlugin
     *            The selected plugin, empty for all plugins
     * @param listRights
     *            The list of rights to filter
     * @return the rights of the selected level and plugin whose name, plugin or description contains the searched text
     */
    private List<Right> filterRights( String strSearch, int nLevel, String strPlugin, List<Right> listRights )
    {
        String strCoreLabel = I18nService.getLocalizedString( PROPERTY_CORE_LABEL, getLocale( ) );

        return listRights.stream( )
                .filter( right -> nLevel == ALL_LEVELS || right.getLevel( ) == nLevel )
                .filter( right -> StringUtils.isBlank( strPlugin )
                        || ( FILTER_CORE_PLUGIN.equals( strPlugin ) ? StringUtils.isBlank( right.getPluginName( ) )
                                : strPlugin.equals( right.getPluginName( ) ) ) )
                .filter( right -> StringUtils.isBlank( strSearch )
                        || Strings.CI.contains( right.getName( ), strSearch )
                        || Strings.CI.contains( right.getPluginName( ), strSearch )
                        || ( StringUtils.isBlank( right.getPluginName( ) ) && Strings.CI.contains( strCoreLabel, strSearch ) )
                        || Strings.CI.contains( right.getDescription( ), strSearch ) )
                .collect( Collectors.toList( ) );
    }

    /**
     * Sorts the rights list and adds the sort parameters to the paginator URL
     *
     * @param request
     *            The Http request
     * @param listRights
     *            The list of rights to sort
     * @param url
     *            The paginator URL
     */
    private static void sortRights( HttpServletRequest request, List<Right> listRights, UrlItem url )
    {
        String strSortedAttributeName = request.getParameter( Parameters.SORTED_ATTRIBUTE_NAME );

        if ( strSortedAttributeName == null )
        {
            listRights.sort( new AttributeComparator( DEFAULT_SORT_ATTRIBUTE, true ) );
            return;
        }

        String strAscSort = request.getParameter( Parameters.SORTED_ASC );
        boolean bIsAscSort = Boolean.parseBoolean( strAscSort );
        listRights.sort( new AttributeComparator( strSortedAttributeName, bIsAscSort ) );
        url.addParameter( Parameters.SORTED_ATTRIBUTE_NAME, strSortedAttributeName );
        url.addParameter( Parameters.SORTED_ASC, strAscSort );
    }

    /**
     * Checks if a new sort has been requested
     *
     * @param request
     *            The Http request
     * @return true if a sort is requested without a page index, false otherwise
     */
    private static boolean isNewSort( HttpServletRequest request )
    {
        return request.getParameter( Parameters.SORTED_ATTRIBUTE_NAME ) != null
                && request.getParameter( AbstractPaginator.PARAMETER_PAGE_INDEX ) == null;
    }

    /**
     * Returns the users assignation form
     *
     * @param request
     *            The Http request
     * @return the html code for display the modes list
     */
    public String getAssignUsers( HttpServletRequest request )
    {
        Map<String, Object> model = new HashMap<>( );
        setPageTitleProperty( PROPERTY_ASSIGN_USERS_PAGETITLE );

        String strBaseUrl = AppPathService.getBaseUrl( request ) + JSP_URL_ASSIGN_USERS_TO_RIGHT;
        UrlItem url = new UrlItem( strBaseUrl );

        // RIGHT
        String strIdRight = request.getParameter( PARAMETER_ID_RIGHT );
        Right right = RightHome.findByPrimaryKey( strIdRight );

        if ( right == null )
        {
            return getManageRights( request );
        }

        right.setLocale( getLocale( ) );

        // ASSIGNED USERS
        // Add users with higher level then connected user or add all users if connected
        // user is administrator
        List<AdminUser> listAssignedUsers = AdminUserHome.findByRight( strIdRight ).stream( ).filter( this::isUserHigherThanConnectedUser )
                .collect( Collectors.toList( ) );

        List<AdminUser> listFilteredUsers = AdminUserService.getFilteredUsersInterface( listAssignedUsers, request, model, url );

        // AVAILABLE USERS
        ReferenceList listAvailableUsers = new ReferenceList( );

        for ( AdminUser user : AdminUserHome.findUserList( ) )
        {
            final ReferenceItem itemUser = new ReferenceItem( );
            itemUser.setCode( Integer.toString( user.getUserId( ) ) );
            itemUser.setName( user.getFirstName( ) + " " + user.getLastName( ) + "(" + user.getAccessCode( ) + ")" );

            boolean bAssigned = listAssignedUsers.stream( )
                    .anyMatch( assignedUser -> Integer.toString( assignedUser.getUserId( ) ).equals( itemUser.getCode( ) ) );

            // Add users with higher level then connected user or add all users if connected
            // user is administrator
            if ( !bAssigned && isUserHigherThanConnectedUser( user ) && ( user.getUserLevel( ) <= right.getLevel( ) ) )
            {
                listAvailableUsers.add( itemUser );
            }
        }

        // SORT
        String strSortedAttributeName = request.getParameter( Parameters.SORTED_ATTRIBUTE_NAME );
        String strAscSort = null;

        if ( strSortedAttributeName != null )
        {
            strAscSort = request.getParameter( Parameters.SORTED_ASC );

            boolean bIsAscSort = Boolean.parseBoolean( strAscSort );

            Collections.sort( listFilteredUsers, new AttributeComparator( strSortedAttributeName, bIsAscSort ) );
        }

        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        int defaultItemsPerPage = AppPropertiesService.getPropertyInt( PROPERTY_USERS_PER_PAGE, 50 );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, defaultItemsPerPage );

        if ( strSortedAttributeName != null )
        {
            url.addParameter( Parameters.SORTED_ATTRIBUTE_NAME, strSortedAttributeName );
        }

        if ( strAscSort != null )
        {
            url.addParameter( Parameters.SORTED_ASC, strAscSort );
        }

        // ITEM NAVITATOR
        setItemNavigator( strIdRight, url.getUrl( ) );

        // PAGINATOR
        url.addParameter( PARAMETER_ID_RIGHT, right.getId( ) );

        LocalizedPaginator<AdminUser> paginator = new LocalizedPaginator<>( listFilteredUsers, _nItemsPerPage, url.getUrl( ),
                AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex, getLocale( ) );

        // USER LEVEL
        Collection<Level> filteredLevels = LevelHome.getLevelsList( ).stream( )
                .filter( level -> getUser( ).isAdmin( ) || getUser( ).hasRights( level.getId( ) ) ).collect( Collectors.toList( ) );

        model.put( MARK_RIGHT, right );
        model.put( MARK_USER_LEVELS_LIST, filteredLevels );
        model.put( MARK_AVAILABLE_USERS_LIST, listAvailableUsers );
        model.put( MARK_ASSIGNED_USERS_LIST, paginator.getPageItems( ) );
        model.put( MARK_ASSIGNED_USERS_NUMBER, listAssignedUsers.size( ) );
        model.put( MARK_ITEM_NAVIGATOR, _itemNavigator );
        model.put( MARK_PAGINATOR, paginator );
        model.put( MARK_NB_ITEMS_PER_PAGE, Integer.toString( _nItemsPerPage ) );
        model.put( SecurityTokenService.MARK_TOKEN, getSecurityTokenService( ).getToken( request, TEMPLATE_ASSIGN_USERS ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ASSIGN_USERS, getLocale( ), model );

        return getAdminPage( template.getHtml( ) );
    }

    /**
     * Process the data capture form for assign users to a role
     *
     * @param request
     *            The HTTP Request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             if the security token is invalid
     */
    public String doAssignUsers( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !getSecurityTokenService( ).validate( request, TEMPLATE_ASSIGN_USERS ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        String strIdRight = request.getParameter( PARAMETER_ID_RIGHT );
        Right right = RightHome.findByPrimaryKey( strIdRight );

        if ( right == null )
        {
            throw new AccessDeniedException( "Unknown right " + strIdRight );
        }

        // retrieve the selected portlets ids
        String [ ] arrayUsersIds = request.getParameterValues( PARAMETER_AVAILABLE_USER_LIST );

        if ( ( arrayUsersIds != null ) )
        {
            for ( String arrayUsersId : arrayUsersIds )
            {
                int nUserId = Integer.parseInt( arrayUsersId );
                AdminUser user = AdminUserHome.findByPrimaryKey( nUserId );

                // Only the users the form offers: a lower level than the current user, and a level that may hold the right
                if ( ( user == null ) || !isUserHigherThanConnectedUser( user ) || ( user.getUserLevel( ) > right.getLevel( ) ) )
                {
                    throw new AccessDeniedException( "The right " + strIdRight + " may not be given to the user " + nUserId );
                }

                if ( !AdminUserHome.hasRight( user, strIdRight ) )
                {
                    AdminUserHome.createRightForUser( nUserId, strIdRight );
                    // one line per user, once the right is given: a refused user stops the loop
                    logAdminAction( AccessLoggerConstants.EVENT_TYPE_RIGHTS, "lutece.admin.assignRight", Map.of( "right", String.valueOf( strIdRight ), "id_user", nUserId ) );
                }
            }
        }

        return JSP_ASSIGN_USERS_TO_RIGHT + "?" + PARAMETER_ID_RIGHT + "=" + strIdRight;
    }

    /**
     * unassigns user from role
     * 
     * @param request
     *            The HttpRequest
     * @return the HTML code of list assignations
     * @throws AccessDeniedException
     *             if the security token is invalid
     */
    public String doUnAssignUser( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !getSecurityTokenService( ).validate( request, TEMPLATE_ASSIGN_USERS ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        String strIdRight = request.getParameter( PARAMETER_ID_RIGHT );
        int nIdUser = Integer.parseInt( request.getParameter( PARAMETER_ID_USER ) );
        String strAnchor = request.getParameter( PARAMETER_ANCHOR );

        AdminUser adminUser = AdminUserHome.findByPrimaryKey( nIdUser );

        if ( ( adminUser != null ) && isUserHigherThanConnectedUser( adminUser ) )
        {
            boolean bHadRight = AdminUserHome.hasRight( adminUser, strIdRight );
            AdminUserHome.removeRightForUser( nIdUser, strIdRight );

            if ( bHadRight )
            {
                logAdminAction( AccessLoggerConstants.EVENT_TYPE_RIGHTS, "lutece.admin.unassignRight", Map.of( "right", String.valueOf( strIdRight ), "id_user", nIdUser ) );
            }
        }

        return JSP_ASSIGN_USERS_TO_RIGHT + "?" + PARAMETER_ID_RIGHT + "=" + strIdRight + "#" + strAnchor;
    }

    /**
     * Get the item navigator
     * 
     * @param strIdRight
     *            the id right
     * @param strUrl
     *            the url
     */
    private void setItemNavigator( String strIdRight, String strUrl )
    {
        if ( _itemNavigator == null )
        {
            List<String> listIdsRight = new ArrayList<>( );
            int nCurrentItemId = 0;
            int nIndex = 0;

            for ( Right right : RightHome.getRightsList( ) )
            {
                if ( ( right != null ) && StringUtils.isNotBlank( right.getId( ) ) )
                {
                    listIdsRight.add( right.getId( ) );

                    if ( right.getId( ).equals( strIdRight ) )
                    {
                        nCurrentItemId = nIndex;
                    }

                    nIndex++;
                }
            }

            _itemNavigator = new ItemNavigator( listIdsRight, nCurrentItemId, strUrl, PARAMETER_ID_RIGHT );
        }
        else
        {
            _itemNavigator.setCurrentItemId( strIdRight );
        }
    }

    /**
     * Reinit the item navigator
     */
    private void reinitItemNavigator( )
    {
        _itemNavigator = null;
    }
}
