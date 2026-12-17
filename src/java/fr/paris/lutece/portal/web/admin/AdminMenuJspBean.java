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

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.service.template.HtmlMarkup;
import freemarker.core.TemplateHTMLOutputModel;
import fr.paris.lutece.portal.business.right.FeatureGroup;
import fr.paris.lutece.portal.business.right.FeatureGroupHome;
import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.portal.business.user.menu.AccessibilityModeAdminUserMenuItemProvider;
import fr.paris.lutece.portal.business.user.menu.LanguageAdminUserMenuItemProvider;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminAuthenticationService;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import jakarta.servlet.http.HttpSession;
import fr.paris.lutece.util.http.SecurityUtil;
import fr.paris.lutece.portal.business.user.log.UserLogHome;
import fr.paris.lutece.portal.business.user.log.UserLog;
import fr.paris.lutece.portal.service.admin.HomeShortcutService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.dashboard.DashboardService;
import fr.paris.lutece.portal.service.dashboard.IDashboardComponent;
import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.init.AppInfo;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.user.menu.AdminUserMenuService;
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.constants.Markers;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.portal.web.dashboard.DashboardJspBean;
import fr.paris.lutece.portal.web.l10n.LocaleService;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.password.IPassword;
import fr.paris.lutece.util.password.IPasswordFactory;

/**
 * This class provides the user interface to manage admin features ( manage, create, modify, remove)
 */
@RequestScoped
@Named
public class AdminMenuJspBean implements Serializable
{
    // ///////////////////////////////////////////////////////////////////////////////
    // Constants
    private static final String ERROR_INVALID_TOKEN = "Invalid security token";
    public static final String PROPERTY_LOGOUT_URL = "lutece.admin.logout.url";
    public static final String PROPERTY_MENU_DEFAULT_POS = "top";
    public static final String PROPERTY_MENU_DATASTORE_POS = "portal.site.site_property.menu.position";
    private static final String DEFAULT_FEATURE_GROUP_ID = "DEFAULT";
    private static final String DEFAULT_FEATURE_GROUP_LABEL_KEY = "portal.features.group.default.label";
    private static final String DEFAULT_FEATURE_GROUP_DESCRIPTION_KEY = "portal.features.group.default.description";
    private static final String DEFAULT_FEATURE_GROUP_ICON = "ti ti-dots";
    private static final int DEFAULT_FEATURE_GROUP_ORDER = 99;
    private static final long serialVersionUID = -8939026727319948581L;

    // Markers
    private static final String MARK_FEATURE_GROUP_LIST = "feature_group_list";
    private static final String MARK_USER = "user";
    private static final String MARK_ADMIN_URL = "admin_url";
    private static final String MARK_PROD_BASE_URL = "prod_base_url";
    private static final String MARK_ADMIN_LOGOUT_URL = "admin_logout_url";
    private static final String MARK_SITE_NAME = "site_name";
    private static final String MARK_MENU_POS = "menu_pos";
    private static final String MARK_DASHBOARD_ZONE = "dashboard_zone_";
    private static final String MARK_DASHBOARD_ZONE_USER = "dashboard_zone_user";
    private static final String MARK_DASHBOARD_ZONE_NOTIFICATION = "dashboard_zone_notification";
    private static final String MARK_JAVASCRIPT_FILE = "javascript_file";
    private static final String MARK_JAVASCRIPT_FILES = "javascript_files";
    private static final String MARK_PLUGIN_NAME = "plugin_name";
    private static final String MARK_PLUGINS_LIST = "plugins_list";
    private static final String MARK_ADMIN_AVATAR = "adminAvatar";
    private static final String MARK_MINIMUM_PASSWORD_SIZE = "minimumPasswordSize";
    private static final String MARK_USER_MENU_ITEMS = "userMenuItems";
    private static final String MARK_USE_ADVANCED_SECURITY_PARAMETERS = "use_advanced_security_parameters";
    private static final String MARK_PASSWORD_FORMAT_UPPER_LOWER_CASE = "password_format_upper_lower_case";
    private static final String MARK_PASSWORD_FORMAT_NUMERO = "password_format_numero";
    private static final String MARK_PASSWORD_FORMAT_SPECIAL_CHARACTERS = "password_format_special_characters";
    private static final String MARK_HOME_SHORTCUTS = "home_shortcuts";
    private static final String MARK_HOME_SHORTCUT_GROUPS = "home_shortcut_groups";
    private static final String MARK_HOME_SHORTCUTS_OWN = "home_shortcuts_own";
    private static final String MARK_HOME_SHORTCUTS_CAN_SET_DEFAULT = "home_shortcuts_can_set_default";
    private static final String MARK_HOME_SHORTCUTS_MAX = "home_shortcuts_max";
    private static final String MARK_HOME_SHORTCUTS_USER_ENABLED = "home_shortcuts_user_enabled";


    // Templates
    private static final String TEMPLATE_ADMIN_HOME = "admin/user/admin_home.html";
    private static final String TEMPLATE_ADMIN_MENU_HEADER = "admin/user/admin_header.html";
    private static final String TEMPLATE_ADMIN_MENU_FOOTER = "admin/user/admin_footer.html";
    private static final String TEMPLATE_MODIFY_PASSWORD_DEFAULT_MODULE = "admin/user/modify_password_default_module.html";
    private static final String TEMPLATE_STYLESHEET_LINK = "admin/stylesheet_link.html";
    private static final String TEMPLATE_JAVASCRIPT_FILE = "admin/javascript_file.html";

    // Parameter
    private static final String PARAMETER_LANGUAGE = "language";
    private static final String PARAMETER_SHORTCUT = "shortcut";
    private static final String PARAMETER_SHORTCUT_ACTION = "shortcut_action";
    private static final String SHORTCUT_ACTION_RESET = "reset";
    private static final String SHORTCUT_ACTION_DEFAULT = "default";

    // Properties
    private static final String PROPERTY_DEFAULT_FEATURE_ICON = "lutece.admin.feature.default.icon";
    // The default icon of the plugins up to v7, removed from the core: the plugins that still declare it get the default icon of today
    private static final String LEGACY_DEFAULT_FEATURE_ICON = "images/admin/skin/feature_default_icon.png";
    private static final String REFERER = "referer";

    // Jsp
    private static final String PROPERTY_JSP_URL_ADMIN_LOGOUT = "lutece.admin.logout.url";
    private static final String MESSAGE_CONTROL_PASSWORD_NO_CORRESPONDING = "portal.users.message.password.confirm.error";
    private static final String PASSWORD_ERROR = "portal.users.message.password.wrong.current";
    private static final String PASSWORD_CURRENT_ERROR = "portal.users.message.password.new.equals.current";
    private static final String MESSAGE_PASSWORD_REDIRECT = "portal.users.message.password.ok.redirect";
    private static final String LOGGER_ACCESS = "lutece.adminaccess";
    private static final String JSP_URL_MODIFY_DEFAULT_USER_PASSWORD = "jsp/admin/user/ModifyDefaultUserPassword.jsp";

    private static String _strStylesheets;
    private static boolean _bResetAdminStylesheets;
    private static String _strJavascripts;
    private boolean _bAdminAvatar = PluginService.isPluginEnable( "adminavatar" );
    private static Logger _loggerAccess = LogManager.getLogger( LOGGER_ACCESS );
    private static final Set<String> _setRightsHiddenFromMenu = ConcurrentHashMap.newKeySet( );
    private static final Set<String> _setRightsWithWrongPluginName = ConcurrentHashMap.newKeySet( );
    @Inject
    private DashboardService _dashboardService;
    @Inject
    private ISecurityTokenService _securityTokenService;
    @Inject
    private HomeShortcutService _homeShortcutService;
    
    /**
     * Returns the Administration header menu
     *
     * @param request
     *            The HttpServletRequest
     * @return The html code of the header
     */
    public String getAdminMenuHeader( HttpServletRequest request )
    {
        Map<String, Object> model = new HashMap<>( );
        String strSiteName = PortalService.getSiteName( );
        AdminUser user = AdminUserService.getAdminUser( request );
        List<FeatureGroup> aFeaturesGroupList = getFeatureGroupsList( user );

        // Displays the menus according to the rights of the users
        model.put( MARK_SITE_NAME, strSiteName );
        model.put( MARK_MENU_POS, DatastoreService.getInstanceDataValue( PROPERTY_MENU_DATASTORE_POS, PROPERTY_MENU_DEFAULT_POS ) );
        model.put( MARK_FEATURE_GROUP_LIST, aFeaturesGroupList );
        model.put( MARK_ADMIN_URL, AppPathService.getBaseUrl( request ) + AppPathService.getAdminMenuUrl( ) );
        model.put( MARK_PROD_BASE_URL, AppPathService.getProdUrl( request ) );
        model.put( MARK_USER, user );

        // The Apps menu of the header: the shortcuts chosen by the user (or the default ones), and whether the user can change them
        model.put( MARK_HOME_SHORTCUTS, _homeShortcutService.getShortcuts( user, aFeaturesGroupList ) );
        model.put( MARK_HOME_SHORTCUTS_CAN_SET_DEFAULT, user.checkRight( DashboardJspBean.RIGHT_MANAGE_DASHBOARD ) );
        model.put( MARK_HOME_SHORTCUTS_USER_ENABLED, _homeShortcutService.isUserShortcutsEnabled( ) );

        String strLogoutUrl = AppPropertiesService.getProperty( PROPERTY_LOGOUT_URL );
        model.put( MARK_ADMIN_LOGOUT_URL, ( strLogoutUrl == null ) ? "" : strLogoutUrl );

        // The dashboards of the user menu and of the notifications menu
        int nUserZone = _dashboardService.getUserZone( );
        // HTML rendered by the dashboard templates: handed as markup, or the template would escape it
        TemplateHTMLOutputModel userZoneData = HtmlMarkup.of( _dashboardService.getDashboardData( user, nUserZone, request ) );
        model.put( MARK_DASHBOARD_ZONE_USER, userZoneData );
        // Kept for the headers overridden by a site, written before the zone had a name
        model.put( MARK_DASHBOARD_ZONE + nUserZone, userZoneData );
        // Trimmed, so that a zone holding only blanks reads as empty to ?has_content
        model.put( MARK_DASHBOARD_ZONE_NOTIFICATION,
                HtmlMarkup.of( StringUtils.trim( _dashboardService.getDashboardData( user, _dashboardService.getNotificationZone( ), request ) ) ) );

        model.put( MARK_ADMIN_AVATAR, _bAdminAvatar );
        AdminUserMenuService registry = CDI.current().select(AdminUserMenuService.class ).get( );
        model.put( MARK_USER_MENU_ITEMS, registry.getItems( request ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_MENU_HEADER, user.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Returns the Administration footer menu
     *
     * @param request
     *            The HttpServletRequest
     * @return The html code of the header
     */
    public String getAdminMenuFooter( HttpServletRequest request )
    {
        Map<String, Object> model = new HashMap<>( );
        String strFooterVersion = AppInfo.getVersion( );
        String strFooterSiteName = PortalService.getSiteName( );
        AdminUser user = AdminUserService.getAdminUser( request );
        Locale locale = ( user != null ) ? user.getLocale( ) : LocaleService.getDefault( );
        model.put( Markers.VERSION, strFooterVersion );
        model.put( MARK_SITE_NAME, strFooterSiteName );
        model.put( MARK_JAVASCRIPT_FILES, HtmlMarkup.of( getAdminJavascripts( ) ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_MENU_FOOTER, locale, model );

        traceAdminAccess( request );

        return template.getHtml( );
    }

    /**
     * Returns the html code of the menu of the users
     * 
     * @param request
     *            The Http request
     * @return The html code of the users menu
     */
    public String getAdminMenuUser( HttpServletRequest request )
    {
        AdminUser user = AdminUserService.getAdminUser( request );

        Map<String, Object> model = new HashMap<>( );
        // The home greets the user and offers the features it has the right of
        model.put( MARK_USER, user );

        // The shortcuts of the header, and what the dialog that changes them needs: the menu of the user to pick from
        List<FeatureGroup> listFeatureGroups = getFeatureGroupsList( user );
        model.put( MARK_HOME_SHORTCUTS, _homeShortcutService.getShortcuts( user, listFeatureGroups ) );
        model.put( MARK_HOME_SHORTCUT_GROUPS, listFeatureGroups );
        model.put( MARK_HOME_SHORTCUTS_OWN, _homeShortcutService.hasOwnShortcuts( user ) );
        model.put( MARK_HOME_SHORTCUTS_CAN_SET_DEFAULT, user.checkRight( DashboardJspBean.RIGHT_MANAGE_DASHBOARD ) );
        model.put( MARK_HOME_SHORTCUTS_MAX, HomeShortcutService.MAX_SHORTCUTS );
        model.put( MARK_HOME_SHORTCUTS_USER_ENABLED, _homeShortcutService.isUserShortcutsEnabled( ) );
        model.put( SecurityTokenService.MARK_TOKEN, _securityTokenService.getToken( request, TEMPLATE_ADMIN_HOME ) );

        setDashboardData( model, user, request );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_HOME, user.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Add dashboard data to the template's model
     * 
     * @param model
     *            The template's model
     * @param user
     *            The Admin User
     * @param request
     *            HttpServletRequest
     */
    private void setDashboardData( Map<String, Object> model, AdminUser user, HttpServletRequest request )
    {
        List<IDashboardComponent> listDashboards = _dashboardService.getDashboards( user, request );
        int nZoneMax = _dashboardService.getZoneCount( );

        if ( CollectionUtils.isNotEmpty( listDashboards ) )
        {
            int nColumnCount = _dashboardService.getColumnCount( );

            // Personnalized dashboards for the nColumnCount first zones
            for ( int i = 1; i <= nColumnCount; i++ )
            {
                model.put( MARK_DASHBOARD_ZONE + i, HtmlMarkup.of( _dashboardService.getDashboardData( listDashboards, user, i, request ) ) );
            }

            // Default dashboards for the nColumnCount to nZoneMax zones
            for ( int i = nColumnCount + 1; i < nZoneMax; i++ )
            {
                model.put( MARK_DASHBOARD_ZONE + i, HtmlMarkup.of( _dashboardService.getDashboardData( user, i, request ) ) );
            }
        }
        else
        {
            for ( int i = 1; i < nZoneMax; i++ )
            {
                model.put( MARK_DASHBOARD_ZONE + i, HtmlMarkup.of( _dashboardService.getDashboardData( user, i, request ) ) );
            }
        }
    }

    /**
     * Returns an array that contains all feature groups corresponding to the user
     *
     * @param user
     *            The Admin user
     * @return An array of FeatureGroup objects
     */
    private List<FeatureGroup> getFeatureGroupsList( AdminUser user )
    {
        // structure that will be returned
        ArrayList<FeatureGroup> aOutFeatureGroupList = new ArrayList<>( );

        // get the list of user's features
        Map<String, Right> featuresMap = user.getRights( );
        List<Right> features = new ArrayList<>( featuresMap.values( ) );

        List<Right> rightsToDelete = new ArrayList<>( );

        // delete features which have a null URL or whose plugin is no longer deployed : these features do not have to be displayed in the menu
        for ( Right right : features )
        {
            if ( right.getUrl( ) == null || isPluginMissing( right ) )
            {
                rightsToDelete.add( right );
            }
        }

        features.removeAll( rightsToDelete );

        Collections.sort( features );

        // for each group, load the features
        for ( FeatureGroup featureGroup : FeatureGroupHome.getFeatureGroupsList( ) )
        {
            ArrayList<Right> aLeftFeatures = new ArrayList<>( );

            for ( Right right : features )
            {
                right.setLocale( user.getLocale( ) );
                right.setIconUrl( getFeatureIcon( right ) );

                String strFeatureGroup = right.getFeatureGroup( );

                if ( featureGroup.getId( ).equalsIgnoreCase( strFeatureGroup ) )
                {
                    featureGroup.addFeature( right );
                }
                else
                {
                    aLeftFeatures.add( right );
                }
            }

            if ( !featureGroup.isEmpty( ) )
            {
                featureGroup.setLocale( user.getLocale( ) );
                aOutFeatureGroupList.add( featureGroup );
            }

            features = aLeftFeatures;
        }

        if ( CollectionUtils.isNotEmpty( features ) )
        {
            FeatureGroup targetFeatureGroup;

            if ( CollectionUtils.isNotEmpty( aOutFeatureGroupList ) )
            {
                targetFeatureGroup = aOutFeatureGroupList.get( aOutFeatureGroupList.size( ) - 1 );
            }
            else
            {
                targetFeatureGroup = buildDefaultFeatureGroup( user.getLocale( ) );
                aOutFeatureGroupList.add( targetFeatureGroup );
            }

            for ( Right right : features )
            {
                targetFeatureGroup.addFeature( right );
            }
        }

        return aOutFeatureGroupList;
    }

    /**
     * Checks if the right belongs to a plugin that is no longer deployed.
     *
     * @param right
     *            The right
     * @return true if the plugin of the right is not deployed, false otherwise
     */
    private static boolean isPluginMissing( Right right )
    {
        return isOrphanRight( right, PluginService::getPlugin, PluginService.getPluginList( ), PluginService.getCore( ) );
    }

    /**
     * Tells whether a right is orphan: its plugin name is not a deployed plugin and no deployed plugin declares it in its
     * plugin.xml. The plugin name of a right is set from the plugin.xml only when the plugin is installed from the back
     * office; a plugin activated by its init SQL keeps the name written in its script, which may be wrong. Such a right is
     * kept, with a warning written once, so that the site can correct its data. The deployed plugins are only scanned for
     * the rights whose plugin name is not a deployed plugin.
     *
     * @param right
     *            The right
     * @param pluginByName
     *            the deployed plugin of a name, or null
     * @param deployedPlugins
     *            the deployed plugins
     * @param core
     *            the core, or null
     * @return true if the right is orphan and must not be shown
     */
    static boolean isOrphanRight( Right right, Function<String, Plugin> pluginByName, Collection<Plugin> deployedPlugins, Plugin core )
    {
        String strPluginName = right.getPluginName( );

        if ( right.isExternalFeature( ) || StringUtils.isBlank( strPluginName ) || pluginByName.apply( strPluginName ) != null )
        {
            return false;
        }

        if ( core != null && strPluginName.equals( core.getName( ) ) )
        {
            return false;
        }

        String strDeclaringPlugin = findPluginDeclaringRight( right.getId( ), deployedPlugins );

        if ( strDeclaringPlugin != null )
        {
            if ( _setRightsWithWrongPluginName.add( right.getId( ) ) )
            {
                AppLogService.getLogger( ).warn( "Right {} : plugin_name '{}' is not a deployed plugin, declared by '{}'", right.getId( ), strPluginName,
                        strDeclaringPlugin );
            }

            return false;
        }

        if ( _setRightsHiddenFromMenu.add( right.getId( ) ) )
        {
            AppLogService.info( "Feature {} hidden from the menu : plugin {} not deployed", right.getId( ), strPluginName );
        }

        return true;
    }

    /**
     * Finds the deployed plugin that declares a right in its plugin.xml.
     *
     * @param strRightId
     *            the id of the right
     * @param deployedPlugins
     *            the deployed plugins
     * @return the name of the plugin, or null if no deployed plugin declares the right
     */
    private static String findPluginDeclaringRight( String strRightId, Collection<Plugin> deployedPlugins )
    {
        for ( Plugin plugin : deployedPlugins )
        {
            List<Right> listRights = plugin.getRights( );

            if ( listRights != null && listRights.stream( ).anyMatch( r -> strRightId.equals( r.getId( ) ) ) )
            {
                return plugin.getName( );
            }
        }

        return null;
    }

    /**
     * Builds a fallback feature group that receives the features whose feature group is null or matches no declared
     * group, so that a user whose rights all fall outside every declared group still sees those features in the
     * administration menu instead of an empty menu.
     *
     * @param locale
     *            the locale used to localize the group label and description
     * @return a feature group ready to receive the features that match no declared group
     */
    private FeatureGroup buildDefaultFeatureGroup( Locale locale )
    {
        FeatureGroup featureGroup = new FeatureGroup( );
        featureGroup.setId( DEFAULT_FEATURE_GROUP_ID );
        featureGroup.setLabelKey( DEFAULT_FEATURE_GROUP_LABEL_KEY );
        featureGroup.setDescriptionKey( DEFAULT_FEATURE_GROUP_DESCRIPTION_KEY );
        featureGroup.setIcon( DEFAULT_FEATURE_GROUP_ICON );
        featureGroup.setOrder( DEFAULT_FEATURE_GROUP_ORDER );
        featureGroup.setLocale( locale );

        return featureGroup;
    }

    /**
     * Changes the shortcuts of the home page: saves the list of the user, resets it to the default (both when the site property
     * portal.site.site_property.bo.shortcuts.checkbox is on), or saves it as the default for everyone (right CORE_DASHBOARD_MANAGEMENT)
     *
     * @param request
     *            The HTTP request
     * @return The forward Url
     * @throws AccessDeniedException
     *             if the security token is invalid, if the user may not set the default list, or if the users may not choose their own
     */
    public String doModifyHomeShortcuts( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !_securityTokenService.validate( request, TEMPLATE_ADMIN_HOME ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }

        AdminUser user = AdminUserService.getAdminUser( request );
        String strAction = request.getParameter( PARAMETER_SHORTCUT_ACTION );
        String [ ] strShortcuts = request.getParameterValues( PARAMETER_SHORTCUT );
        List<String> listIds = ( strShortcuts != null ) ? Arrays.asList( strShortcuts ) : Collections.emptyList( );

        // A list of one's own only when the site lets the users choose their shortcuts
        if ( !SHORTCUT_ACTION_DEFAULT.equals( strAction ) && !_homeShortcutService.isUserShortcutsEnabled( ) )
        {
            throw new AccessDeniedException( "The users may not choose their own shortcuts" );
        }

        if ( SHORTCUT_ACTION_RESET.equals( strAction ) )
        {
            _homeShortcutService.resetUserShortcuts( user );
        }
        else
            if ( SHORTCUT_ACTION_DEFAULT.equals( strAction ) )
            {
                if ( !user.checkRight( DashboardJspBean.RIGHT_MANAGE_DASHBOARD ) )
                {
                    throw new AccessDeniedException( "The user " + user.getAccessCode( ) + " may not set the default shortcuts" );
                }

                _homeShortcutService.saveDefaultShortcuts( listIds, getFeatureGroupsList( user ) );
            }
            else
            {
                _homeShortcutService.saveUserShortcuts( user, listIds, getFeatureGroupsList( user ) );
            }

        return AppPathService.getBaseUrl( request ) + AppPathService.getAdminMenuUrl( );
    }

    /**
     * Change the current language of the user
     *
     * @param request
     *            The HTTP request
     * @return The forward Url
     * @throws AccessDeniedException
     *             if the security token is invalid
     */
    public String doChangeLanguage( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !_securityTokenService.validate( request, LanguageAdminUserMenuItemProvider.TEMPLATE ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        String strLanguage = request.getParameter( PARAMETER_LANGUAGE );
        AdminUser user = AdminUserService.getAdminUser( request );

        // Only a language of the back office: the code is written in the pages
        I18nService.getAdminAvailableLocales( ).stream( ).filter( locale -> locale.getLanguage( ).equals( strLanguage ) ).findFirst( )
                .ifPresent( user::setLocale );

        return AppPathService.getBaseUrl( request ) + AppPathService.getAdminMenuUrl( );
    }

    /**
     * Gets the feature icon
     * 
     * @param right
     *            The right
     * @return The icon
     */
    private String getFeatureIcon( Right right )
    {
        String strIconUrl = AppPropertiesService.getProperty( PROPERTY_DEFAULT_FEATURE_ICON );

        if ( ( right.getIconUrl( ) != null ) && ( !right.getIconUrl( ).equals( "" ) ) )
        {
            strIconUrl = right.getIconUrl( );
        }
        else
        {
            String strPluginName = right.getPluginName( );
            Plugin plugin = PluginService.getPlugin( strPluginName );

            if ( plugin != null && StringUtils.isNotBlank( plugin.getIconUrl( ) ) && !LEGACY_DEFAULT_FEATURE_ICON.equals( plugin.getIconUrl( ) ) )
            {
                strIconUrl = plugin.getIconUrl( );
            }
        }

        return strIconUrl;
    }

    /**
     * Display the modification form for user password. This is used only by the default module. For other modules, custom implementation should be provided.
     * 
     * @param request
     *            the http request
     * @return the form allowing the modification of the user's password
     */
   public String getModifyDefaultAdminUserPassword( HttpServletRequest request )
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        Locale locale = user.getLocale( );
        Map<String, Object> model = new HashMap<>( );
        model.put( MARK_MINIMUM_PASSWORD_SIZE, AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_PASSWORD_MINIMUM_LENGTH ) );

        boolean bUseAdvancedSecurityParameters = AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_USE_ADVANCED_SECURITY_PARAMETERS );
        model.put( MARK_USE_ADVANCED_SECURITY_PARAMETERS, bUseAdvancedSecurityParameters );

        if ( bUseAdvancedSecurityParameters )
        {
            model.put( MARK_PASSWORD_FORMAT_UPPER_LOWER_CASE, AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_PASSWORD_FORMAT_UPPER_LOWER_CASE ) );
            model.put( MARK_PASSWORD_FORMAT_NUMERO, AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_PASSWORD_FORMAT_NUMERO ) );
            model.put( MARK_PASSWORD_FORMAT_SPECIAL_CHARACTERS, AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_PASSWORD_FORMAT_SPECIAL_CHARACTERS ) );
        }

        model.put( SecurityTokenService.MARK_TOKEN, _securityTokenService.getToken( request, TEMPLATE_MODIFY_PASSWORD_DEFAULT_MODULE ) );
        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_MODIFY_PASSWORD_DEFAULT_MODULE, locale, model );

        return template.getHtml( );
    }

    /**
     * Records a wrong current password as a login failure of the account and tells whether the account has reached the maximum number of
     * failures within the interval (advanced security parameters access_failures_max and access_failures_interval)
     *
     * @param request
     *            the HTTP request
     * @param user
     *            the signed in administrator
     * @return true if the account is now locked
     */
    private static boolean isLockedAfterFailure( HttpServletRequest request, AdminUser user )
    {
        UserLog userLog = new UserLog( );
        userLog.setAccessCode( user.getAccessCode( ) );
        userLog.setIpAddress( SecurityUtil.getRealIp( request ) );
        userLog.setDateLogin( new java.sql.Timestamp( System.currentTimeMillis( ) ) );
        userLog.setLoginStatus( UserLog.LOGIN_DENIED );
        UserLogHome.addUserLog( userLog );

        int nMaxFailed = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_MAX );
        int nIntervalMinutes = AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_ACCES_FAILURES_INTERVAL );

        return ( nMaxFailed > 0 ) && ( nIntervalMinutes > 0 ) && ( UserLogHome.getLoginErrorsByAccessCode( userLog, nIntervalMinutes ) >= nMaxFailed );
    }

    /**
     * Perform the user password modification. This is used only by the default module. For other modules, custom implementation should be provided.
     * 
     * @param request
     *            the http request
     * @return the form allowing the modification of the user's password
     * @throws AccessDeniedException
     *             if the security token is invalid
     */
    public String doModifyDefaultAdminUserPassword( HttpServletRequest request ) throws AccessDeniedException
    {
        AdminUser user = AdminUserService.getAdminUser( request );

        if ( user == null )
        {
            // public URL (reached during a forced password change): without a signed in administrator, back to the login page, absolute
            // (the JSP is under jsp/admin/user/; the login page of an external authentication module may already be absolute)
            return AppPathService.getAbsoluteUrl( request, AdminAuthenticationService.getInstance( ).getLoginPageUrl( ) );
        }

        // the token first: without it, no answer tells a right current password from a wrong one
        if ( !_securityTokenService.validate( request, TEMPLATE_MODIFY_PASSWORD_DEFAULT_MODULE ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }

        String strCurrentPassword = request.getParameter( Parameters.PASSWORD_CURRENT );
        String strNewPassword = request.getParameter( Parameters.NEW_PASSWORD );
        String strConfirmNewPassword = request.getParameter( Parameters.CONFIRM_NEW_PASSWORD );

        LuteceDefaultAdminUser userStored = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( user.getUserId( ) );

        IPassword password = userStored.getPassword( );

        // Mandatory Fields
        if ( StringUtils.isEmpty( strCurrentPassword ) || StringUtils.isEmpty( strNewPassword ) || StringUtils.isEmpty( strConfirmNewPassword ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, JSP_URL_MODIFY_DEFAULT_USER_PASSWORD, AdminMessage.TYPE_STOP );
        }

        // Test the difference between the two fields of new password
        if ( !strNewPassword.equals( strConfirmNewPassword ) )
        {
            return AdminMessageService.getMessageUrl( request, MESSAGE_CONTROL_PASSWORD_NO_CORRESPONDING, JSP_URL_MODIFY_DEFAULT_USER_PASSWORD,
                    AdminMessage.TYPE_STOP );
        }

        String strUrl = AdminUserService.checkPassword( request, strNewPassword, user.getUserId( ) );

        if ( StringUtils.isNotEmpty( strUrl ) )
        {
            AdminMessage checkMessage = AdminMessageService.getMessage( request );
            if ( checkMessage != null )
            {
                checkMessage.setUrl( JSP_URL_MODIFY_DEFAULT_USER_PASSWORD );
            }
            return strUrl;
        }

        // Test of the value of the current password: a wrong one counts as a login failure of the account; once the maximum of failures
        // is reached, the session is signed out (the login is then locked as after failed logins)
        if ( !password.check( strCurrentPassword ) )
        {
            if ( isLockedAfterFailure( request, user ) )
            {
                AdminAuthenticationService.getInstance( ).logoutUser( request );
                // also when logoutUser could not read the user (external authentication module): the user leaves the session and the
                // cache of the request
                AdminAuthenticationService.getInstance( ).unregisterUser( request );
                HttpSession session = request.getSession( false );
                if ( session != null )
                {
                    session.invalidate( );
                }

                return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_AUTH_FAILURE, AdminAuthenticationService.getInstance( ).getLoginPageUrl( ),
                        AdminMessage.TYPE_STOP );
            }

            return AdminMessageService.getMessageUrl( request, PASSWORD_ERROR, JSP_URL_MODIFY_DEFAULT_USER_PASSWORD, AdminMessage.TYPE_STOP );
        }

        // Test of control of difference between the new password and the current one
        if ( strCurrentPassword.equals( strNewPassword ) )
        {
            return AdminMessageService.getMessageUrl( request, PASSWORD_CURRENT_ERROR, JSP_URL_MODIFY_DEFAULT_USER_PASSWORD, AdminMessage.TYPE_STOP );
        }
        // Successful tests
        IPasswordFactory passwordFactory = CDI.current().select( IPasswordFactory.class ).get( );
        userStored.setPassword( passwordFactory.getPasswordFromCleartext( strNewPassword ) );
        userStored.setPasswordReset( Boolean.FALSE );
        userStored.setPasswordMaxValidDate( AdminUserService.getPasswordMaxValidDate( ) );
        AdminUserHome.update( userStored );
        AdminUserHome.insertNewPasswordInHistory( userStored.getPassword( ), userStored.getUserId( ) );

        return AdminMessageService.getMessageUrl( request, MESSAGE_PASSWORD_REDIRECT, AppPropertiesService.getProperty( PROPERTY_JSP_URL_ADMIN_LOGOUT ),
                AdminMessage.TYPE_INFO );
    }

    /**
     * Change the mode accessibility
     * 
     * @param request
     *            {@link HttpServletRequest}
     * @return The forward Url
     * @throws AccessDeniedException
     *             if the security token is invalid
     */
    public String doModifyAccessibilityMode( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !_securityTokenService.validate( request, AccessibilityModeAdminUserMenuItemProvider.TEMPLATE ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        AdminUser user = AdminUserService.getAdminUser( request );

        if ( user != null )
        {
            boolean bIsAccessible = !user.getAccessibilityMode( );
            user.setAccessibilityMode( bIsAccessible );
            AdminUserHome.update( user );
        }

        String strReferer = request.getHeader( REFERER );

        if ( StringUtils.isNotBlank( strReferer ) )
        {
            return strReferer;
        }

        return AppPathService.getBaseUrl( request ) + AppPathService.getAdminMenuUrl( );
    }

    /**
     * Return the stylesheets block to include in the footer
     * 
     * @return the stylesheets files block to include in the footer
     * @since 5.1
     */
    public String getAdminStyleSheets( )
    {
        loadStylesheets( );
        return _strStylesheets;
    }

    private static synchronized void loadStylesheets( )
    {
        if ( _strStylesheets == null || _bResetAdminStylesheets )
        {
            List<Plugin> listPlugins = new ArrayList<>( );
            listPlugins.add( PluginService.getCore( ) );
            listPlugins.addAll( PluginService.getPluginList( ) );

            Map<String, Object> model = new HashMap<>( );
            model.put( MARK_PLUGINS_LIST, listPlugins );

            _strStylesheets = AppTemplateService.getTemplate( TEMPLATE_STYLESHEET_LINK, LocaleService.getDefault( ), model ).getHtml( );
            _bResetAdminStylesheets = false;
        }
    }

    public static void resetAdminStylesheets( )
    {
        _bResetAdminStylesheets = true;
    }

    /**
     * Return the javascript files block to include in the footer
     * 
     * @return the javascript files block to include in the footer
     * @since 5.1
     */
    private static synchronized String getAdminJavascripts( )
    {
        if ( _strJavascripts == null )
        {
            StringBuilder sbJavascripts = new StringBuilder( );
            List<Plugin> listPlugins = new ArrayList<>( );
            listPlugins.add( PluginService.getCore( ) );
            listPlugins.addAll( PluginService.getPluginList( ) );

            for ( Plugin plugin : listPlugins )
            {
                if ( plugin.getAdminJavascriptFiles( ) != null )
                {
                    for ( String strJavascript : plugin.getAdminJavascriptFiles( ) )
                    {
                        Map<String, Object> model = new HashMap<>( );
                        model.put( MARK_JAVASCRIPT_FILE, strJavascript );
                        model.put( MARK_PLUGIN_NAME, plugin.getName( ) );
                        sbJavascripts.append( AppTemplateService.getTemplate( TEMPLATE_JAVASCRIPT_FILE, LocaleService.getDefault( ), model ).getHtml( ) );
                    }
                }
            }

            _strJavascripts = sbJavascripts.toString( );
        }

        return _strJavascripts;
    }

    /**
     * Trace in a log file URL accessed by the current admin user
     * 
     * @param request
     *            The HTTP request
     */
    private void traceAdminAccess( HttpServletRequest request )
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        if ( user != null )
        {
            StringBuilder sbAccessLog = new StringBuilder( );
            sbAccessLog.append( "USER id:" ).append( user.getUserId( ) ).append( ", name: " ).append( user.getFirstName( ) ).append( " " )
                    .append( user.getLastName( ) ).append( ", ip: " ).append( request.getRemoteAddr( ) ).append( ", url: " ).append( request.getScheme( ) )
                    .append( "://" ).append( request.getServerName( ) ).append( ':' ).append( request.getServerPort( ) ).append( request.getRequestURI( ) );
            String strQuery = request.getQueryString( );
            if ( strQuery != null )
            {
                sbAccessLog.append( "?" ).append( strQuery );
            }
            _loggerAccess.info( sbAccessLog.toString( ) );

        }
    }
}
